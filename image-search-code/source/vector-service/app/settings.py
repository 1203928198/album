import logging

from pydantic import field_validator
from pydantic_settings import BaseSettings, SettingsConfigDict

from app.image_safety import DEFAULT_IMAGE_DOWNLOAD_USER_AGENT
from app.seed_order_tuning import (
    DEFAULT_SYNC_SEED_BATCH,
    DEFAULT_SYNC_SEED_ORDER,
    coerce_sync_seed_order,
)
from app.sync_tuning import (
    DEFAULT_SYNC_CLAIM_ORDER,
    DEFAULT_SYNC_PIPELINE_DOWNLOAD_WORKERS,
    DEFAULT_SYNC_PIPELINE_OVERLAP_ENABLED,
    DEFAULT_SYNC_PIPELINE_PREFETCH_DEPTH,
    coerce_sync_claim_order,
    coerce_sync_pipeline_overlap_enabled,
)

logger = logging.getLogger(__name__)

# WORKER_NODE_IP 的模板占位符。生产模板（deploy/*/.env.example）里写的是
# REPLACE_WITH_PRIVATE_IP，本地 .env.example 写的是 REPLACE_WITH_NODE_IP；
# 这些值一旦原样上线，管理端所有节点的 IP 会一模一样，多节点排查时直接失去区分度。
WORKER_NODE_IP_PLACEHOLDERS = frozenset(
    {
        "replace_with_node_ip",
        "replace_with_private_ip",
        "your_node_ip",
        "your-ip",
        "changeme",
        "todo",
        "tbd",
        "unknown",
        "null",
        "none",
    }
)


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_file=".env", env_file_encoding="utf-8", extra="ignore")

    service_mode: str = "worker"
    schema_auto_create_enabled: bool = False

    log_level: str = "INFO"

    mysql_dsn: str
    mysql_connect_timeout: float = 3.0

    image_base_url: str = "http://127.0.0.1:9999"
    image_path_prefix: str = "/api/files/"
    image_download_trusted_hosts: str = ""

    qdrant_url: str = "http://localhost:6333"
    qdrant_collection: str = "sys_product_images"
    qdrant_vector_size: int = 512
    qdrant_vector_datatype: str = "float32"
    qdrant_timeout: float = 3.0
    qdrant_vectors_on_disk: bool = False
    qdrant_scalar_quantization_enabled: bool = False
    qdrant_scalar_quantization_quantile: float = 0.99
    qdrant_scalar_quantization_always_ram: bool = True
    # Float16 already reduces storage. Enabling an additional INT8 search copy
    # is therefore an explicit, opt-in performance trade-off rather than an
    # accidental default.
    qdrant_float16_scalar_quantization_allowed: bool = False
    qdrant_search_hnsw_ef: int = 0
    qdrant_search_quantization_rescore: bool = True
    qdrant_search_quantization_oversampling: float = 1.0
    qdrant_read_only: bool = False
    qdrant_point_read_retry_attempts: int = 3
    qdrant_point_read_retry_delay_seconds: float = 0.2
    qdrant_search_retry_attempts: int = 2
    qdrant_search_retry_delay_seconds: float = 0.05

    embedding_model_name: str = "openai/clip-vit-base-patch32"
    embedding_model_key: str = "clip"
    embedding_model_version: str = "clip-vit-base-patch32-v1"
    embedding_preprocess_version: str = "v1"
    canonical_pixel_hash_enabled: bool = False
    source_sha256_trusted: bool = False
    embedding_device: str = "cpu"
    embedding_warmup_enabled: bool = False
    # 周期保温（"空闲后第一搜 3~4 秒"）：见 app/keep_warm.py。
    # 默认开，但仍与 embedding_warmup_enabled 一起受 app/runtime_policy.should_warmup_embedder 约束
    # （api 模式 + 未暂停 + EMBEDDING_WARMUP_ENABLED），所以裸 Settings() 与 worker 都不会启动它。
    keep_warm_enabled: bool = True
    keep_warm_interval_seconds: float = 240.0
    qdrant_search_warmup_enabled: bool = True
    qdrant_search_warmup_top_k: int = 200
    qdrant_search_warmup_batch_size: int = 4
    # CLIP(CPU) 单算子线程数的代码兜底值，必须与部署模板一致取 2，不要留 0。
    # 0 会被 app/embedding.py 当成"不设置"，交给 PyTorch 自动按 CPU 核数取线程，
    # 等于按核数填——正是 2026-09-18 生产事故的形态：4 核机器 + 同机 mysqld 常驻吃
    # 1 核时，OpenMP 线程互相争抢使单张 CLIP 推理从 121ms（2 线程）劣化到 923ms
    # （4 线程，慢 7.6 倍），整链路拍照搜图 4-5 秒。
    # ⚠️ 不要按 CPU 核数填：规则见 deploy/*/*/.env.example 与
    # runbooks/image-search-runtime-latency-20260827.md 的「2026-09-18」小节。
    # docker-compose.yml 的 "${...:-2}" 与 .env 显式值仍可覆盖本默认值。
    embedding_torch_num_threads: int = 2
    embedding_torch_num_interop_threads: int = 0

    api_host: str = "127.0.0.1"
    api_port: int = 8000
    api_node_ip: str = ""
    api_version: str = "1.0.0"
    api_max_concurrency: int = 4
    api_queue_size: int = 16
    api_server_limit_concurrency: int = 64
    management_api_token: str = ""
    maintenance_operations_enabled: bool = False

    sync_interval_seconds: int = 300
    sync_batch_size: int = 200
    sync_max_errors_before_sleep: int = 20
    sync_max_item_failures: int = 3
    sync_failed_batch_size: int = 20
    embedding_batch_size: int = 4
    stats_refresh_interval_seconds: int = 300
    stats_qdrant_exact_counts_enabled: bool = False
    # 概览接口（/stats/overview）的结果缓存秒数。
    #
    # 【2026-10-31 调整｜管理端统计页很慢】原为 5.0 秒。概览要实时聚合 424 万行
    # search_stat（冷查实测 5.8~7.3 秒），而管理端每 30 秒才轮询一次 —— 5 秒缓存意味着
    # 每次轮询都必然 miss、每次都吃满一次冷查。提到 30 秒后与轮询间隔对齐；配合 Java 侧
    # ImageSearchStatsSwrCache 的 SWR 缓存，页面不再等冷查。
    # 可用环境变量 STATS_OVERVIEW_CACHE_TTL_SECONDS 覆盖（本仓库 .env 里已配为 30），
    # 设为 0 表示关闭该缓存。
    stats_overview_cache_ttl_seconds: float = 30.0
    stats_runtime_publish_interval_seconds: int = 60
    worker_stats_history_enabled: bool = True
    worker_stats_history_max_hours: int = 720
    stats_rollup_backfill_enabled: bool = False
    stats_rollup_backfill_batch_size: int = 500
    # Management image-search statistics are authoritative in search_stat.
    # Fail closed by default so a missing override cannot re-enable the
    # legacy MySQL full-table statistics path.
    stats_store: str = "es"

    elasticsearch_url: str = "http://127.0.0.1:19200"
    elasticsearch_username: str = ""
    elasticsearch_password: str = ""
    elasticsearch_ca_certificate_path: str = ""
    elasticsearch_verify_tls: bool = True
    elasticsearch_timeout: float = 3.0
    search_stat_alias: str = "search_stat"
    shop_product_alias: str = "products"

    http_connect_timeout: float = 3.0
    http_read_timeout: float = 10.0
    http_max_retries: int = 2
    image_download_max_bytes: int = 20 * 1024 * 1024
    image_download_concurrency: int = 4
    # 取图请求的浏览器身份（UA + Referer）——OSS/CDN 反爬加固，缺了会被判定为爬虫：
    # 源图 CDN（腾讯 EdgeOne）对非浏览器 UA 返回 HTTP 200 + text/html 的反爬页，
    # 只看状态码会把它当"下载成功"，到 PIL 解码才失败（白烧配额 + CPU，并把被反爬
    # 记成普通坏图）。UA 默认值即真实浏览器 UA，可被 IMAGE_DOWNLOAD_USER_AGENT 覆盖。
    image_download_user_agent: str = DEFAULT_IMAGE_DOWNLOAD_USER_AGENT
    # Referer：留空（默认）时由 IMAGE_BASE_URL 的站点源推导（如 https://q.wwyxc.xyz/），
    # 推导不出才不发该头（= 改动前行为）。见 app/image_safety.resolve_image_download_referer。
    image_download_referer: str = ""
    image_upload_max_bytes: int = 20 * 1024 * 1024
    image_max_pixels: int = 40_000_000
    # 向量化(embedding)前图片像素上限：原图更大时先等比缩略到该面积内再喂模型。
    # 仅影响推理输入与内存占用，不参与内容哈希/去重，不改源图。默认 2000x2000。
    image_max_embed_pixels: int = 4_000_000

    state_job_name: str = "sys_product_image_vector"
    state_table: str = "vector_sync_state"
    failure_table: str = "vector_sync_failed_item"

    auto_label_enabled: bool = False
    auto_label_candidates: str = ""

    search_default_roles: str = "0,1,2,3"
    search_role_score_weights: str = "0:1.10,1:1.00,2:0.95"
    search_default_min_score: float | None = 0.7
    search_query_variant_max: int = 4

    canonical_enabled: bool = False
    canonical_dual_write: bool = False
    canonical_collection: str = "sys_product_image_embeddings_v2"
    # Canonical storage can be migrated independently while the legacy
    # collection remains float32. Unset optional values inherit QDRANT_*.
    canonical_vector_datatype: str | None = None
    canonical_vectors_on_disk: bool | None = None
    canonical_scalar_quantization_enabled: bool | None = None
    canonical_scalar_quantization_quantile: float | None = None
    canonical_scalar_quantization_always_ram: bool | None = None
    canonical_float16_scalar_quantization_allowed: bool = False
    canonical_search_hnsw_ef: int = 0
    canonical_search_quantization_rescore: bool = True
    canonical_search_quantization_oversampling: float = 1.0
    embedding_claim_lease_seconds: int = 600
    worker_lease_renew_interval_seconds: int = 60
    sync_task_claim_batch_size: int = 200
    # 认领批次推导：>0 时按"限速 × 秒数"解析本轮认领任务数（受 lease/上限约束），
    # 0 表示关闭推导、沿用上面的显式批次（缺省行为，与改动前一致）。
    # 见 app/sync_tuning.py 与 deploy/*/prod/.env.example 的机器规格表。
    sync_task_claim_seconds: float = 0.0
    sync_task_claim_batch_max: int = 5000
    # 认领顺序（SYNC_CLAIM_ORDER）——决定"积压队列里先认领谁"。
    # 语义：
    #   fifo（**默认**）= 加速用户、套餐 level、最旧任务依次优先，与改动前一致；
    # ⚠️ newest 的风险：**持续高到达**（新任务生成速度 ≥ 消费速度）时队列不收敛，
    #    老任务可能被无限期推后（饿死/饥饿）。它是"积压数十万条时要立刻看到新商品"的
    #   newest = 全局最新任务优先；用于验证刚保存的图片，旧任务可能暂时等待。
    #    这是应急手段，不是长期稳态配置；出现旧任务饥饿迹象就切回 fifo 兜底。
    #    诊断：`SELECT MIN(id) FROM image_search_sync_task WHERE status IN (0,3)` 持续不下降。
    # 非法值不抛异常：回落 fifo 并 log.warning（规则见 app/sync_tuning.py）。
    sync_claim_order: str = DEFAULT_SYNC_CLAIM_ORDER
    sync_task_max_retries: int = 8
    incremental_fact_batch_size: int = 1000
    # 两键默认打开（甲方 2026-09-20 批准：三处"为新商品建同步任务"的开关默认就该开）。
    # incremental_fact_bootstrap：按源表 watermark 增量补/刷新 image_search_image_fact（INNER JOIN
    #   sys_product/sys_doc，只处理"产品与文档都还在"的可解析行，不会扫到孤儿历史行）。
    # recovery_task_seed：从 fact 表把"需要同步"的行播种成 image_search_sync_task 任务。
    # 二者是 Java 侧 sync-task-publish-enabled 之外的兜底/修复通道。
    # ⚠️ 需要停止自动建任务时：把对应环境变量设为 false（或本行改回 False）后只重建 Worker 容器。
    incremental_fact_bootstrap_enabled: bool = True
    recovery_task_seed_enabled: bool = True
    # 播种顺序（SYNC_SEED_ORDER）——决定"新商品多久能被排到"的核心开关。
    # 语义：enqueue_pending_index_tasks 是 `INSERT ... SELECT ... ORDER BY <方向> LIMIT n`
    #   的有界取数；`newest` -> `ORDER BY fact.index_id DESC`（新数据优先，**默认**），
    #   `oldest` -> `ORDER BY fact.index_id ASC`（改动前的历史 FIFO 语义）。
    # ⚠️ oldest 的风险：fact 表已在千万级（实测 950 万行）、新数据 index_id 达 1.06 亿+，
    #    而 ASC 从最小 index_id 起播、会先把更老的（且多数已不可解析的）行跑完才轮到新商品
    #    ——按 8.66 条/秒约等于**数天**，就是 2026-09 "新商品同步任务排不上队"的卡点。
    #    只有明确要做"按 id 顺序的历史回填"时才切 oldest，且应配合
    #    HISTORICAL_BACKFILL_ENABLED（仍保持 false）。
    # 非法值不抛异常：回落 newest 并 log.warning（规则见 app/seed_order_tuning.py）。
    sync_seed_order: str = DEFAULT_SYNC_SEED_ORDER
    # 单次播种的行数硬上限（SYNC_SEED_BATCH）。enqueue_pending_index_tasks 实际取
    #   `max(1, min(调用方 limit, 本值))`，所以本键是**上限**而非目标值：
    #   调用方（Worker 认领批量 / POST /sync/seed-pending / 手工脚本）仍是主要控制手段。
    #   默认 5000 与 SYNC_TASK_CLAIM_BATCH_MAX 及 /sync/seed-pending 的 `le=5000` 一致，
    #   不改变任何现存路径的批量，只防止未来新增调用方一次把任务队列灌爆。
    sync_seed_batch: int = DEFAULT_SYNC_SEED_BATCH
    # 每轮**播种预算**（2026-09-30 甲方反馈"下发任务未修复、一小时只有一千多"）：
    #   改动前 Worker 每轮只播种 `max(SYNC_BATCH_SIZE, 认领批次)`（线上 = 20 条），而事实是
    #   待同步 fact 行有 54.8 万条、其中最新 5 万条里 49,639 条**根本没有任务行**（99.3%）
    #   —— 队列长期见底，"下发任务"看起来没在动。
    #   现在 Worker 的每轮播种预算**就是本键**（队列见底即上一轮没认满时，一次最多补种本值）；
    #   同时它仍是 `enqueue_pending_index_tasks` 的单次硬上限（两处语义一致，不必配两个键）。
    #   0 = 关闭拆分，回落到改动前的 `max(SYNC_BATCH_SIZE, 认领批次)` 口径。
    # 辅助任务的**限频**（秒）：这两个任务改动前**每轮都跑**，而一轮只有几秒的取图+推理，
    #   于是它们把每轮预算吃掉大头（实测活跃节点：每轮 20 张却要 60 秒）。
    #   0 = 每轮都跑（改动前行为）。
    sync_retry_failed_interval_seconds: float = 60.0
    sync_stats_rollup_backfill_interval_seconds: float = 300.0
    # 下载前去重（2026-10-03）：允许用「本行自己的 content_sha256」或「同一 doc_id 的
    # 已入库兄弟行的 content_sha256」在**下载之前**命中已有向量。
    #   为什么：同一张图常被多个商品/索引行引用（实测全库 3.05 行/唯一内容、当前积压
    #   2.76 行/图），改动前这些重复行必须先下载才能算出哈希、然后才发现向量已存在，
    #   约 2/3 的取图带宽白烧；而这两个哈希都是**我们自己**下载后算的，不依赖源表
    #   （源表 sys_doc.sha256 实测 781 万行里只有 2,863 行有值）。
    #   设为 false 可一键回到改动前行为。
    allow_sibling_hash_reuse: bool = True
    search_candidate_max: int = 500
    embedding_gc_retention_days: int = 30
    sync_task_retention_days: int = 14
    sync_task_cleanup_interval_seconds: int = 3600
    sync_task_cleanup_batch_size: int = 500
    sync_task_cleanup_max_batches: int = 10
    # ---- 取图域名熔断（2026-11-01）----
    # 第三方图床（xcimg.szwego.com / 腾讯 EdgeOne）对 dev 出口 IP 返回 HTTP 567，
    # 改动前 worker 把 20 小时里 23 万次重试全打在这个已被封的域名上，一个新向量都没产出。
    # 现在：403/429/567 与 EdgeOne 响应头一律判定为「源站封禁」，按域名冷却，
    # 冷却期间该域名不发任何请求，任务退回队列（不消耗 retry_count）。
    #   image_host_cooldown_seconds      首次冷却秒数（连续被封按 2 倍递增）
    #   image_host_cooldown_max_seconds  冷却上限秒数
    # 细节见 app/host_circuit.py。
    image_host_cooldown_seconds: int = 300
    image_host_cooldown_max_seconds: int = 1800
    # 被封域名的日志节流窗口（秒）：同一域名在一个窗口内最多输出一条汇总 WARNING，
    # 期间被压掉的条数会在下一次输出时一并报出。默认 60 秒，0 = 不节流（仅调试用）。
    # 细节见 app/sync_worker.py 的 _log_blocked_throttled。
    image_host_blocked_log_interval_seconds: float = 60.0
    # ---- 索引行兜底播种（2026-11-01，方案 A）----
    # 目的：补「有 sys_product_doc_index 行、却没有 image_search_image_fact 行」的数据。
    # 原播种器只从 fact 表播种，fact 缺失的行永远不会进队列（fact → task → fact 闭环）。
    # 实测 2026-11-01 当天 87.9 万条索引行属于这种"隐形"状态。
    #   sync_index_row_seed_enabled           总开关，默认 false（关闭时行为与改动前一致）
    #   sync_index_row_seed_batch             单轮最多播种行数（1..10000）
    #   sync_index_row_seed_min_id            首次运行的起扫 index_id；0 = 从当前最大 id 起
    #   sync_index_row_seed_interval_seconds  节点内限频（秒），0 = 每轮都跑
    sync_index_row_seed_enabled: bool = False
    sync_index_row_seed_batch: int = 2000
    sync_index_row_seed_min_id: int = 0
    sync_index_row_seed_interval_seconds: float = 60.0
    # 被封域名"让路"：本轮认领到的任务若命中"该域名冷却中"，整批退回队列而不再
    # 逐条走取图准备流程。默认 true；设为 false 回退到逐条 defer 的老路径。
    # 细节见 app/sync_worker.py 的 _defer_cooling_host_tasks。
    sync_blocked_host_fast_defer_enabled: bool = True
    sync_images_per_second: float = 4.0
    # 取图/推理流水线重叠（SYNC_PIPELINE_OVERLAP_ENABLED）——**这里才是真正的提速点**。
    # false（**默认**）= 改动前行为："先取一窗图 → 再串行推理这一窗"，两段不重叠。
    # true          = 取图（下载/解码，独立线程池，I/O 为主）与推理（主线程 CLIP）
    #                 重叠：生产者线程最多领先 prefetch_depth 个窗口。
    # 本机实测依据（4 核 4G，同机 mysqld 常驻）：纯推理天花板 29.6 张/秒、
    # 纯取图上限 7.37 张/秒（取图占端到端耗时约 60%），而"先取再串行推理"生产实测
    # 只有 4.0~4.5 张/秒。重叠后端到端耗时 ≈ max(取图, 推理) → 逼近 7.37 张/秒（≈2.65 万/小时）。
    # ⚠️ 线程预算：总线程数应 ≈ CLIP 可用核数（本机 ≈2.8 = 4 核 − mysqld 常驻 ~1.2 核）。
    #    因此**不要**按核数设 EMBEDDING_TORCH_NUM_THREADS=4（同机争抢下 4 线程比 2 线程
    #    慢 7 倍，2026-09-18 生产事故已复现，见 runbooks/image-search-runtime-latency-20260827.md）。
    #    本开关只增加"I/O 取图线程"，不增加推理线程，所以不会放大该事故。
    # ⚠️ 内存：容器上限 2560MiB、单进程 4 并发流峰值约 2064MiB。预取会让"已解码待推理"
    #    的位图同时驻留 ≈ prefetch_depth × 窗口 张，因此深度有硬上限（32 张在飞图），
    #    不要靠加大深度换吞吐。
    # ⚠️ 限速语义不变：SYNC_IMAGES_PER_SECOND 仍是单进程令牌桶上限，本开关不绕过它。
    #    想让流水线跑到 7 张/秒以上，必须把限速也放到 8 以上（实测 8/s 只被跑到 50~57%）。
    sync_pipeline_overlap_enabled: bool = DEFAULT_SYNC_PIPELINE_OVERLAP_ENABLED
    # 预取深度：生产者线程最多领先消费者的窗口数（窗口 =
    #   max(IMAGE_DOWNLOAD_CONCURRENCY, EMBEDDING_BATCH_SIZE)）。默认 2（够让消费者
    #   永远不等下一窗）；上界 = min(8, 32 // 窗口)，非法/<=0 回落默认值。
    sync_pipeline_prefetch_depth: int = DEFAULT_SYNC_PIPELINE_PREFETCH_DEPTH
    # 取图线程数：<=0（默认）沿用 IMAGE_DOWNLOAD_CONCURRENCY（= 与改动前线程数一致），
    #   **只在本开关打开时生效**；上界 8（解码是 CPU 工作，超了会和 CLIP 抢核）。
    sync_pipeline_download_workers: int = DEFAULT_SYNC_PIPELINE_DOWNLOAD_WORKERS
    # 默认即消费任务（甲方 2026-09-20 要求：Worker 默认打开，任何环境按默认起来就在跑）。
    # ⚠️ 临时停 Worker 的**唯一**正确做法：把环境变量 SYNC_WORKER_PAUSED 设为 true（或本行改回 True），
    #    然后只重建 Worker 容器。此时进程只发心跳、不认领任何任务（sync_worker.py:521-525 paused 分支），
    #    队列里的任务保持 status=0 不丢，下次启动继续消费。
    sync_worker_paused: bool = False
    worker_heartbeat_file: str = "/tmp/vector-worker.heartbeat"
    worker_heartbeat_timeout_seconds: int = 180
    worker_node_id: str = ""
    worker_node_ip: str = ""
    # 本键**不影响能否消费任务**：全仓只有 sync_worker.py:398 用它，且仅用于门控"历史回填"
    # （requested_historical_backfill and self._worker_role == "primary"）。保持默认 "worker"
    # 可确保该节点即使在 HISTORICAL_BACKFILL_ENABLED=true 时也不去跑历史回填。
    worker_role: str = "worker"
    historical_backfill_enabled: bool = False
    historical_backfill_job_name: str = "sys_product_image_vector_backfill_v2"
    historical_backfill_batch_size: int = 500
    historical_backfill_queue_high_watermark: int = 2000
    historical_backfill_min_index_id: int = 1

    @field_validator("worker_node_ip", mode="before")
    @classmethod
    def sanitize_worker_node_ip(cls, value: object) -> str:
        """把模板占位符当成"未配置"，不要让 ``REPLACE_WITH_NODE_IP`` 当 IP 上报。

        生产模板（``deploy/*/.env.example``）写的是 ``REPLACE_WITH_PRIVATE_IP``，
        部署时忘了改就会原样写进 search_stat，管理端「Worker 同步统计」里所有节点
        的 IP 都是这串占位符——多节点时根本分不清谁是谁，看起来就像"统计串了"。

        这里只做"别把占位符当数据"这一件事：返回空串，由 Worker 启动日志提示运维
        去补配置；不猜 IP（容器内拿到的 172.x 地址跨主机还会重复，比空值更误导）。
        """
        text = str(value or "").strip()
        if not text:
            logger.warning(
                "WORKER_NODE_IP 未配置：管理端「Worker 同步统计」的节点 IP 将显示为空；"
                "多节点部署请给每台机器配置本机私网 IP"
            )
            return ""
        normalized = text.lower()
        if normalized in WORKER_NODE_IP_PLACEHOLDERS or normalized.startswith("replace_with"):
            logger.warning(
                "WORKER_NODE_IP=%s 是模板占位符，已按未配置处理；"
                "请填入本机私网 IP，否则管理端节点 IP 会显示为空",
                text,
            )
            return ""
        return text

    @field_validator("qdrant_vector_datatype", mode="before")
    @classmethod
    def validate_qdrant_vector_datatype(cls, value: object) -> str:
        normalized = str(value or "float32").strip().lower()
        if normalized not in {"float32", "float16"}:
            raise ValueError(
                "QDRANT_VECTOR_DATATYPE must be one of: float32, float16"
            )
        return normalized

    @field_validator("canonical_vector_datatype", mode="before")
    @classmethod
    def validate_canonical_vector_datatype(cls, value: object) -> str | None:
        if value is None or not str(value).strip():
            return None
        normalized = str(value).strip().lower()
        if normalized not in {"float32", "float16"}:
            raise ValueError(
                "CANONICAL_VECTOR_DATATYPE must be one of: float32, float16"
            )
        return normalized

    @field_validator("stats_store", mode="before")
    @classmethod
    def management_statistics_require_es(cls, value: object) -> str:
        normalized = str(value or "es").strip().lower()
        if normalized != "es":
            raise ValueError(
                "STATS_STORE must be es; legacy MySQL/shadow management statistics are disabled"
            )
        return normalized

    @field_validator("sync_seed_order", mode="before")
    @classmethod
    def sanitize_sync_seed_order(cls, value: object) -> str:
        """播种顺序的兜底：非法值不启动即崩，而是回落到 newest 并 log.warning。

        与 ``MySqlRepo`` 构造器共用 ``coerce_sync_seed_order``，保证
        "环境变量配错"和"直接构造 repo"两条路径行为一致。
        """
        return coerce_sync_seed_order(value, log=logger)

    @field_validator("sync_claim_order", mode="before")
    @classmethod
    def sanitize_sync_claim_order(cls, value: object) -> str:
        """认领顺序的兜底：非法值不启动即崩，而是回落 fifo 并 log.warning。

        与 ``MySqlRepo`` 构造器共用 ``coerce_sync_claim_order``，保证
        "环境变量配错"和"直接构造 repo"两条路径行为一致。回落 fifo（而非 newest）
        是安全方向：fifo 就是改动前的行为，且不会造成老任务饥饿。
        """
        return coerce_sync_claim_order(value, log=logger)

    @field_validator("sync_pipeline_overlap_enabled", mode="before")
    @classmethod
    def sanitize_sync_pipeline_overlap_enabled(cls, value: object) -> bool:
        """流水线重叠开关的兜底：无法解析的值回落 **false**（= 改动前行为）。"""
        return coerce_sync_pipeline_overlap_enabled(value)

    @field_validator(
        "sync_pipeline_prefetch_depth",
        "sync_pipeline_download_workers",
        mode="before",
    )
    @classmethod
    def sanitize_sync_pipeline_int(cls, value: object) -> int:
        """深度/取图线程数的兜底：非法值不启动即崩，而是回落 0 并 log.warning。

        ``0`` 对这两个键都表示"按默认解析"：深度回到
        ``DEFAULT_SYNC_PIPELINE_PREFETCH_DEPTH``，取图线程回到
        ``IMAGE_DOWNLOAD_CONCURRENCY``（见 ``app/sync_tuning.resolve_sync_pipeline_*``）。
        这样"env 里多打了一个字母"不会让 Worker 起不来。
        """
        if value is None or (isinstance(value, str) and not value.strip()):
            return 0
        try:
            return int(str(value).strip())
        except (TypeError, ValueError):
            logger.warning(
                "SYNC_PIPELINE_PREFETCH_DEPTH/SYNC_PIPELINE_DOWNLOAD_WORKERS=%r is not an "
                "integer; using 0 (= resolve to the safe default)",
                value,
            )
            return 0
