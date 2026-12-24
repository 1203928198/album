from __future__ import annotations

import logging
import hashlib
import math
import secrets
import socket
from collections import Counter, deque
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from threading import Event, Lock, Thread
import time
from dataclasses import dataclass
from datetime import datetime, timedelta, timezone
from typing import TYPE_CHECKING, Any, Callable, Dict, List, Optional, Tuple
from urllib.parse import urljoin, urlparse

import httpx
from PIL import Image
from PIL import UnidentifiedImageError

from app.admission import TokenBucketRateLimiter
from app.heartbeat import (
    DEFAULT_HEARTBEAT_INTERVAL_SECONDS,
    HeartbeatEmitter,
    resolve_heartbeat_interval_seconds,
)
from app.pipeline_overlap import iter_prefetched_windows
from app.sync_tuning import (
    resolve_burst_capacity,
    resolve_claim_batch_size,
    resolve_sync_pipeline_download_workers,
    resolve_sync_pipeline_prefetch_depth,
)
from app.canonical_embedding import normalize_sha256
from app.image_safety import (
    DEFAULT_IMAGE_DOWNLOAD_USER_AGENT,
    ImageTooLargeError,
    NotImageResponseError,
    canonicalize_image_pixels,
    decode_image_limited,
    ensure_image_response_content_type,
    pixel_sha256,
    resolve_image_download_referer,
    validate_download_url,
)
from app.image_size import DEFAULT_IMAGE_MAX_EMBED_PIXELS, ImageSizeMetrics, measure_image
# 取图域名的熔断/冷却（2026-11-01）：识别 403/429/567 与 EdgeOne 拦截并按域名退避，
# 见 app/host_circuit.py 的模块 docstring（含 dev 服务器实测证据）。
from app.host_circuit import (
    BLOCKED_SERVER_MARKERS,
    BLOCKED_STATUS_CODES,
    HostBlockedError,
    HostCircuitBreaker,
    HostCoolingDownError,
    host_of,
)
from app.utils import coalesce_str, join_base_and_path

if TYPE_CHECKING:
    # 仅用于构造参数的类型标注。运行时由 main.py 创建并传入实例；避免导入 Worker
    # 模块时就加载 torch/transformers，使不涉及模型推理的统计单元测试可以轻量运行。
    from app.embedding import ImageEmbedder
    from app.mysql_repo import MySqlRepo, ProductImageIndexRow, SyncTaskRow, SysDocRow
    from app.qdrant_repo import QdrantRepo

logger = logging.getLogger(__name__)

VIDEO_MIME_TYPES = {
    "mp4",
    "mov",
    "m4v",
    "avi",
    "3gp",
    "webm",
    "mpeg",
    "mpg",
    "quicktime",
}

REDIRECT_STATUS_CODES = {301, 302, 303, 307, 308}

# 区分"调用方没有提供预取 payload"与"预取结果为 None（点不存在）"的哨兵值。
_PAYLOAD_UNSET = object()


def is_video_mime_type(mime_type: Optional[str]) -> bool:
    value = (mime_type or "").strip().lower().split(";", 1)[0].strip()
    return value.startswith("video/") or value.removeprefix(".") in VIDEO_MIME_TYPES


def is_video_ext(ext: Optional[str]) -> bool:
    value = (ext or "").strip().lower().removeprefix(".")
    return value in VIDEO_MIME_TYPES


def is_video_path(path: Optional[str]) -> bool:
    value = (path or "").strip().lower()
    if not value:
        return False
    value = value.split("?", 1)[0].split("#", 1)[0].rstrip("/")
    suffix = value.rsplit(".", 1)[-1] if "." in value else ""
    return suffix in VIDEO_MIME_TYPES


def is_video_row(row: ProductImageIndexRow | SysDocRow) -> bool:
    return (
        is_video_ext(getattr(row, "ext", None))
        or is_video_path(getattr(row, "oss_key", None))
        or is_video_path(getattr(row, "local_key", None))
        or is_video_path(getattr(row, "cos_key", None))
    )


@dataclass(frozen=True)
class PreparedEmbedItem:
    row: ProductImageIndexRow
    payload: dict
    image: Image.Image
    # 图片大小事实（字节数/原图宽高/缩略后宽高/像素预算），取自既有下载+解码结果，
    # 不额外拉图也不额外解码；None = 尚未采集（如复用旧 payload 的分支）。
    metrics: Optional[ImageSizeMetrics] = None


def _image_download_proxy():
    """图片下载专用代理（可选，默认不启用）。

    背景：源图 CDN（腾讯 EdgeOne）会按来源 IP 拒绝正式 Worker 所在的服务器，
    图片全部下载失败（HTTP 567），导致同步与统计停摆。这里只给"下载图片"这一路
    挂代理：不设全局 HTTPS_PROXY，因为 Worker 对 ES/Qdrant 的调用也走 httpx，
    设全局代理会把内部调用绕进代理，风险更大。

    取值顺序：环境变量 IMAGE_DOWNLOAD_PROXY → 文件 /app/image_download_proxy。
    两者都没有时返回 None，行为与改动前完全一致。
    """
    import os

    value = (os.environ.get("IMAGE_DOWNLOAD_PROXY") or "").strip()
    if not value:
        try:
            with open("/app/image_download_proxy", "r", encoding="utf-8") as handle:
                value = handle.read().strip()
        except OSError:
            value = ""
    return value or None


@dataclass(frozen=True)
class CanonicalPreparedItem:
    task: SyncTaskRow
    row: ProductImageIndexRow
    image_url: str
    content_sha256: str
    embedding_id: int
    lease_token: str
    image: Image.Image
    # 图片大小事实（字节数/原图宽高/缩略后宽高/像素预算），取自本方法内既有的
    # 下载字节 + 解码结果，不额外拉图也不额外解码；None = 本次没有下载
    # （复用既有 embedding 的分支），此时不覆盖库里已有的值。
    metrics: Optional[ImageSizeMetrics] = None


@dataclass(frozen=True)
class CanonicalDeferredTask:
    """A healthy task that must wait for a peer-owned canonical embedding."""

    reason: str
    retry_after_seconds: int


def _discard_canonical_results(results: Optional[list]) -> None:
    """流水线重叠提前退出时，释放队列里**未被消费**的那一窗已解码位图。

    仅用于 ``iter_prefetched_windows`` 的 ``on_discard``（消费者异常退出 / 生成器被
    close）。这些条目在 MySQL 里已占着 embedding 租约但没有被标记完成，
    因此租约到期后会被正常重试——这里只负责把解码位图的内存立刻还回去，
    不改变任何租约/重试语义。
    """
    if not results:
        return
    for _task, result, _error in results:
        if isinstance(result, CanonicalPreparedItem):
            try:
                result.image.close()
            except Exception:
                logger.debug("discard prepared image failed", exc_info=True)


class StageLatencyMetrics:
    """Thread-safe bounded latency samples for lightweight Worker diagnostics."""

    def __init__(self, max_samples: int = 256):
        self._max_samples = max(16, int(max_samples))
        self._samples: dict[str, deque[float]] = {}
        self._lock = Lock()

    def record_seconds(self, stage: str, seconds: float) -> None:
        milliseconds = max(0.0, float(seconds) * 1000.0)
        with self._lock:
            samples = self._samples.setdefault(
                stage, deque(maxlen=self._max_samples)
            )
            samples.append(milliseconds)

    def p95_ms(self, stage: str) -> float:
        with self._lock:
            samples = sorted(self._samples.get(stage, ()))
        if not samples:
            return 0.0
        index = max(0, math.ceil(len(samples) * 0.95) - 1)
        return round(samples[index], 2)


class LeaseRenewalGuard:
    """Periodically renew active task and embedding leases."""

    def __init__(
        self,
        mysql_repo: MySqlRepo,
        lease_seconds: int,
        interval_seconds: float,
    ):
        self._mysql = mysql_repo
        self._lease_seconds = max(1, int(lease_seconds))
        self._interval_seconds = max(0.05, float(interval_seconds))
        self._tasks: dict[tuple[int, str, str], SyncTaskRow] = {}
        self._embeddings: dict[tuple[int, str], tuple[int, str]] = {}
        self._lock = Lock()
        self._stop_event = Event()
        self._thread: Optional[Thread] = None

    def add_tasks(self, tasks: list[SyncTaskRow]) -> None:
        with self._lock:
            for task in tasks:
                self._tasks[(int(task.id), task.task_key, task.lease_token)] = task

    def remove_tasks(self, tasks: list[SyncTaskRow]) -> None:
        with self._lock:
            for task in tasks:
                self._tasks.pop(
                    (int(task.id), task.task_key, task.lease_token), None
                )

    def add_embeddings(self, items: list[tuple[int, str]]) -> None:
        with self._lock:
            for embedding_id, lease_token in items:
                key = (int(embedding_id), lease_token)
                self._embeddings[key] = key

    def remove_embeddings(self, items: list[tuple[int, str]]) -> None:
        with self._lock:
            for embedding_id, lease_token in items:
                self._embeddings.pop((int(embedding_id), lease_token), None)

    def start(self) -> None:
        if self._thread is not None:
            return
        self._thread = Thread(
            target=self._run,
            name="worker-lease-renewal",
            daemon=True,
        )
        self._thread.start()

    def stop(self) -> None:
        self._stop_event.set()
        if self._thread is not None:
            self._thread.join(timeout=min(5.0, self._interval_seconds + 1.0))

    def renew_now(self) -> None:
        with self._lock:
            tasks = list(self._tasks.values())
            embeddings = list(self._embeddings.values())
        if tasks:
            renewed = self._mysql.renew_sync_task_leases(
                tasks, self._lease_seconds
            )
            if renewed != len(tasks):
                logger.info(
                    "lease renewal skipped inactive sync tasks expected=%s renewed=%s",
                    len(tasks),
                    renewed,
                )
        if embeddings:
            renewed = self._mysql.renew_embedding_leases(
                embeddings, self._lease_seconds
            )
            if renewed != len(embeddings):
                logger.info(
                    "lease renewal skipped inactive embeddings expected=%s renewed=%s",
                    len(embeddings),
                    renewed,
                )

    def _run(self) -> None:
        while not self._stop_event.wait(self._interval_seconds):
            try:
                self.renew_now()
            except Exception:
                logger.exception("background lease renewal failed")


class SyncWorker:
    def __init__(
        self,
        mysql_repo: MySqlRepo,
        qdrant_repo: QdrantRepo,
        embedder: ImageEmbedder,
        auto_label_enabled: bool,
        auto_label_candidates: list[str],
        image_base_url: str,
        image_path_prefix: str,
        connect_timeout: float,
        read_timeout: float,
        max_retries: int,
        max_item_failures: int,
        embed_batch_size: int,
        image_download_max_bytes: int = 20 * 1024 * 1024,
        image_max_pixels: int = 40_000_000,
        image_download_trusted_hosts: str = "",
        stats_refresh_interval_seconds: int = 300,
        canonical_qdrant_repo: Optional[QdrantRepo] = None,
        canonical_enabled: bool = False,
        canonical_dual_write: bool = False,
        embedding_model_key: str = "clip",
        embedding_model_version: str = "clip-vit-base-patch32-v1",
        embedding_preprocess_version: str = "v1",
        canonical_pixel_hash_enabled: bool = False,
        source_sha256_trusted: bool = False,
        embedding_claim_lease_seconds: int = 600,
        worker_lease_renew_interval_seconds: int = 60,
        sync_task_claim_batch_size: int = 200,
        sync_task_claim_seconds: float = 0.0,
        sync_task_claim_batch_max: int = 5000,
        sync_task_max_retries: int = 8,
        incremental_fact_batch_size: int = 1000,
        incremental_fact_bootstrap_enabled: bool = False,
        recovery_task_seed_enabled: bool = False,
        schema_auto_create_enabled: bool = False,
        sync_task_retention_days: int = 14,
        sync_task_cleanup_interval_seconds: int = 3600,
        sync_task_cleanup_batch_size: int = 500,
        sync_task_cleanup_max_batches: int = 10,
        # ---- 取图域名熔断（2026-11-01）----
        # 首次被封的冷却秒数 / 冷却上限秒数。连续被封按 2 倍递增到上限，
        # 冷却期间该域名一个请求都不发（HostCoolingDownError），任务退回队列。
        # 背景：xcimg.szwego.com（腾讯 EdgeOne）对 dev 出口 IP 返回 567，
        # 改动前 20 小时里 23 万次重试全部打在这个已被封的域名上。
        image_host_cooldown_seconds: int = 300,
        image_host_cooldown_max_seconds: int = 1800,
        # 被封域名的日志节流窗口（秒）：同一域名在一个窗口内只输出一条汇总 WARNING，
        # 窗口内被压掉的条数在下一次输出时一并报出。0 = 不节流（仅调试用）。
        # 为什么需要：熔断打开后，每条任务抛出的原因完全一样（连请求都没发），
        # 逐条打日志实测能到约 1 万条/分钟（2026-11-01 dev 20 分钟 19 万行），
        # 会把真正的异常和对账信息淹掉，也会让 docker 日志轮转一直滚动。
        image_host_blocked_log_interval_seconds: float = 60.0,
        # 被封域名"让路"开关（2026-11-01）：本轮认领到的任务里，凡是命中"该域名正在
        # 冷却"的，直接整批退回队列，不再逐条走进取图/解码准备流水线。
        # 目的：23.4M 待处理任务里绝大多数指向被封域名，逐条 defer 会把 Worker 产能
        # 全部吃光（实测 67 条/秒），导致后面本可成功的图片长期得不到处理。
        # 关闭（false）时行为回退到"逐条走准备流程再 defer"，即改动前的老路径。
        blocked_host_fast_defer_enabled: bool = True,
        # ---- 索引行兜底播种（2026-11-01，方案 A）----
        # 目的：兜住「有 sys_product_doc_index 行、却没有 image_search_image_fact 行」
        # 的数据。原播种器是 fact 驱动的（mysql_repo.enqueue_pending_index_tasks），
        # fact 缺失的行永远不会被播种；实测 2026-11-01 一批搬家/批量导入写入了
        # 87.9 万条索引行、其中 874,410 行既无 fact 也无任务，在系统里完全隐形。
        # 关闭（默认 false）时行为与改动前完全一致。
        index_row_seed_enabled: bool = False,
        index_row_seed_batch: int = 2000,
        # 首次启动时从哪个 index_id 起扫；0 = 从当前最大 id 开始（只兜未来新增）。
        # 需要补历史区间时显式指定（例如 1428483000），扫完会自动推进水位。
        index_row_seed_min_id: int = 0,
        index_row_seed_interval_seconds: float = 60.0,
        sync_images_per_second: float = 4.0,
        worker_paused: bool = False,
        worker_heartbeat_file: str = "/tmp/vector-worker.heartbeat",
        worker_node_id: str = "",
        worker_node_ip: str = "",
        worker_role: str = "worker",
        historical_backfill_enabled: bool = False,
        historical_backfill_job_name: str = "sys_product_image_vector_backfill_v2",
        historical_backfill_batch_size: int = 500,
        historical_backfill_queue_high_watermark: int = 2000,
        historical_backfill_min_index_id: int = 1,
        image_download_concurrency: int = 4,
        # 取图请求的浏览器身份（UA + Referer）：OSS/CDN 反爬加固。
        # UA 默认值就是一个真实浏览器 UA（绝不能用库默认的 python-httpx/x.y）；
        # Referer 留空时由 IMAGE_BASE_URL 的站点源推导，推导不出才不发该头。
        image_download_user_agent: str = DEFAULT_IMAGE_DOWNLOAD_USER_AGENT,
        image_download_referer: str = "",
        sync_pipeline_overlap_enabled: bool = False,
        sync_pipeline_prefetch_depth: int = 2,
        sync_pipeline_download_workers: int = 0,
        stats_rollup_backfill_enabled: bool = False,
        stats_rollup_backfill_batch_size: int = 500,
        # 每轮预算拆分（2026-09-30）：播种预算独立于处理预算；辅助任务改按时间间隔触发。
        # 全部 `<= 0` 时回落到改动前的"每轮都做"，保证默认行为不变（由 main.py 传显式值）。
        sync_seed_batch_size: int = 0,
        retry_failed_interval_seconds: float = 0.0,
        stats_rollup_backfill_interval_seconds: float = 0.0,
        # 下载前去重（2026-10-03）：允许用「同一 doc_id 的已入库兄弟行」自己算出的
        # content_sha256 在**下载之前**命中已有向量。实测当前积压里 27.3% 的行属于这种
        # 重复图（全库 3.05 行/唯一内容），改前这些行必须先下载才能发现是重复的。
        allow_sibling_hash_reuse: bool = True,
        stats_refresh_enabled: bool = False,
        search_stat_admin: Optional[Any] = None,
        search_stat_index: str = "search_stat",
        stats_runtime_publish_interval_seconds: int = 60,
        worker_stats_history_enabled: bool = True,
        worker_heartbeat_interval_seconds: float = 0.0,
        hot_config_loader: Optional[Callable[[], dict[str, Any]]] = None,
        hot_config_refresh_seconds: float = 10.0,
    ):
        self._mysql = mysql_repo
        self._qdrant = qdrant_repo
        self._embedder = embedder
        self._auto_label_enabled = auto_label_enabled
        self._auto_label_candidates = auto_label_candidates
        self._image_base_url = image_base_url
        self._image_path_prefix = image_path_prefix
        self._timeout = httpx.Timeout(connect=connect_timeout, read=read_timeout, write=read_timeout, pool=read_timeout)
        self._max_retries = max_retries
        self._image_download_max_bytes = max(1024, int(image_download_max_bytes))
        self._image_max_pixels = max(1, int(image_max_pixels))
        # 取图请求的浏览器身份（反爬加固，理由见 app/image_safety.py 顶部）：
        # UA 空值回落代码默认的真实浏览器 UA；Referer 空值由 IMAGE_BASE_URL 站点源推导，
        # 推导不出才为空串（= 不发该头，与改动前行为一致）。
        self._image_download_user_agent = (
            str(image_download_user_agent or "").strip() or DEFAULT_IMAGE_DOWNLOAD_USER_AGENT
        )
        self._image_download_referer = resolve_image_download_referer(
            image_download_referer, image_base_url
        )
        self._trusted_download_hosts = {
            host.strip().lower().rstrip(".")
            for host in image_download_trusted_hosts.split(",")
            if host.strip()
        }
        image_base_host = (urlparse(image_base_url).hostname or "").lower().rstrip(".")
        if image_base_host:
            # The configured file service may intentionally be private.
            # Database-provided OSS URLs do not get this exemption.
            self._trusted_download_hosts.add(image_base_host)
        self._max_item_failures = max(1, max_item_failures)
        self._last_stats_refresh_at = 0.0
        self._embed_batch_size = max(1, int(embed_batch_size))
        self._stats_refresh_interval_seconds = max(30, int(stats_refresh_interval_seconds))
        self._stats_refresh_enabled = bool(stats_refresh_enabled)
        self._search_stat_admin = search_stat_admin
        self._search_stat_index = search_stat_index
        self._stats_runtime_publish_interval_seconds = max(
            10, int(stats_runtime_publish_interval_seconds)
        )
        self._last_stats_runtime_publish_at = 0.0
        self._stats_runtime_publish_lock = Lock()
        self._last_successful_sync_time: Optional[str] = None
        self._canonical_qdrant = canonical_qdrant_repo
        self._canonical_enabled = bool(canonical_enabled)
        self._canonical_dual_write = bool(canonical_dual_write)
        self._embedding_model_key = embedding_model_key
        self._embedding_model_version = embedding_model_version
        self._embedding_preprocess_version = embedding_preprocess_version
        self._canonical_pixel_hash_enabled = bool(canonical_pixel_hash_enabled)
        self._source_sha256_trusted = bool(source_sha256_trusted)
        self._embedding_claim_lease_seconds = max(1, int(embedding_claim_lease_seconds))
        self._worker_lease_renew_interval_seconds = max(
            1,
            min(
                int(worker_lease_renew_interval_seconds),
                max(1, self._embedding_claim_lease_seconds // 2),
            ),
        )
        self._sync_task_claim_batch_size = max(1, int(sync_task_claim_batch_size))
        self._sync_task_max_retries = max(1, int(sync_task_max_retries))
        self._incremental_fact_batch_size = max(1, int(incremental_fact_batch_size))
        self._incremental_fact_bootstrap_enabled = bool(incremental_fact_bootstrap_enabled)
        self._recovery_task_seed_enabled = bool(recovery_task_seed_enabled)
        self._schema_auto_create_enabled = bool(schema_auto_create_enabled)
        self._sync_task_retention_days = max(1, int(sync_task_retention_days))
        self._sync_task_cleanup_interval_seconds = max(300, int(sync_task_cleanup_interval_seconds))
        self._sync_task_cleanup_batch_size = max(1, min(int(sync_task_cleanup_batch_size), 5000))
        self._sync_task_cleanup_max_batches = max(1, min(int(sync_task_cleanup_max_batches), 100))
        # 取图域名熔断器：进程内状态（不落库），冷却期间直接跳过请求，
        # 退避曲线与理由见 app/host_circuit.py。
        self._host_breaker = HostCircuitBreaker(
            cooldown_seconds=image_host_cooldown_seconds,
            cooldown_max_seconds=image_host_cooldown_max_seconds,
        )
        # 封禁日志节流状态：host -> (上次输出时刻 monotonic, 期间被压掉的条数)。
        # 取图/准备阶段可能在线程池里并发执行，dict 的"读-改-写"不是原子操作，
        # 所以单独上锁；该锁只在打日志时短暂持有，不进入任何同步业务路径。
        self._blocked_log_interval_seconds = max(
            0.0, float(image_host_blocked_log_interval_seconds or 0.0)
        )
        self._blocked_log_state: Dict[str, Tuple[float, int]] = {}
        self._blocked_log_lock = Lock()
        # 被封域名"让路"开关：见构造参数注释。默认开启，可用
        # SYNC_BLOCKED_HOST_FAST_DEFER_ENABLED=false 一键回退。
        self._blocked_host_fast_defer_enabled = bool(blocked_host_fast_defer_enabled)
        # 索引行兜底播种：开关 / 批量 / 起点 / 限频。
        # 起点取 0 表示首次运行由水位表（image_search_fact_sync_state 的
        # index_row_seed 行）初始化，进程重启不会重扫。
        self._index_row_seed_enabled = bool(index_row_seed_enabled)
        self._index_row_seed_batch = max(1, min(int(index_row_seed_batch), 10000))
        self._index_row_seed_min_id = max(0, int(index_row_seed_min_id or 0))
        self._index_row_seed_interval_seconds = max(
            0.0, float(index_row_seed_interval_seconds or 0.0)
        )
        # 0.0 = 启动后第一轮就跑一次，随后按 interval 限频
        self._last_index_row_seed_at = 0.0
        self._index_row_seed_total = 0
        # Cleanup is auxiliary work. Delaying its first run keeps a restart
        # from blocking the first synchronization batch on a large task table.
        self._last_task_cleanup_at = time.monotonic()
        self._worker_paused = bool(worker_paused)
        # 2026-10-03 下载前去重：本轮"按 doc_id 复用了兄弟行哈希"的计数与缓存。
        self._allow_sibling_hash_reuse = bool(allow_sibling_hash_reuse)
        self._sibling_content_hashes: dict[int, Any] = {}
        self._sibling_hash_reused_total = 0
        self._sibling_hash_guard_missed_total = 0
        self._worker_heartbeat_file = Path(worker_heartbeat_file)
        # 需求8/B3：心跳刷新跑在**独立守护线程**里，与批次主循环彻底解耦。
        # 原实现只在主循环每轮开头 touch 一次 → 一个大批次（CDN 取图 + CLIP +
        # Qdrant/ES 批量写，swap 已用的宿主机上实测 4~5 分钟）就能把心跳间隔拖过
        # compose healthcheck 的 180s 阈值，容器被判 unhealthy（详见 app/heartbeat.py）。
        self._worker_heartbeat_interval_seconds = resolve_heartbeat_interval_seconds(
            worker_heartbeat_interval_seconds
        )
        # 本地容器健康心跳只做文件 touch，绝不夹带网络或数据库操作。
        self._heartbeat_emitter = HeartbeatEmitter(
            self._heartbeat,
            self._worker_heartbeat_interval_seconds,
        )
        # 管理端节点心跳使用第二条独立线程，只向 ES 写单个 worker runtime 文档。
        # 它不查询 MySQL/Qdrant，也不发布重统计，避免任一慢依赖把心跳拖过 180s。
        self._runtime_heartbeat_emitter = HeartbeatEmitter(
            self._publish_worker_runtime,
            self._stats_runtime_publish_interval_seconds,
            name="vector-worker-runtime-heartbeat",
        )
        self._worker_node_id = (worker_node_id or socket.gethostname()).strip()
        # 占位符/空值已由 Settings.sanitize_worker_node_ip 统一告警并清空，
        # 这里不再重复 warning（同一条配置错误只该在日志里出现一次）。
        self._worker_node_ip = (worker_node_ip or "").strip()
        self._worker_role = (worker_role or "worker").strip().lower()
        self._worker_instance_id = secrets.token_hex(8)
        self._worker_started_time = datetime.now(timezone.utc)
        self._worker_started_monotonic = time.monotonic()
        self._worker_processed_total = 0
        self._worker_advanced_total = 0
        self._worker_vector_completed_total = 0
        self._worker_failure_total = 0
        self._worker_loop_error_total = 0
        self._worker_deferred_lease_total = 0
        self._worker_failure_categories: Counter[str] = Counter()
        self._worker_failure_lock = Lock()
        self._stage_latency_metrics = StageLatencyMetrics()
        self._worker_stats_history_enabled = bool(worker_stats_history_enabled)
        self._worker_hour_bucket = self._utc_hour(self._worker_started_time)
        self._worker_hour_processed_count = 0
        self._worker_hour_advanced_count = 0
        self._worker_hour_vector_completed_count = 0
        self._worker_hour_failure_count = 0
        self._worker_hour_loop_error_count = 0
        # 滚动速率窗口要用的"上一个整点桶"计数（2026-09-24 修，见 _worker_rate_window）。
        # 只保留**紧邻当前桶的那一个**整点桶：跨了多个桶（长时间没有 _record_worker_hourly）
        # 时视为"上一桶不可用"，宁可按 0 计也不要把几个小时前的量当成窗口内的量。
        self._previous_worker_hour_counts: Optional[dict[str, Any]] = None
        self._pending_worker_hour_documents: list[dict[str, Any]] = []
        self._worker_sync_batch_size = 0
        self._worker_sync_interval_seconds = 0
        self._hot_config_loader = hot_config_loader
        self._hot_config_refresh_seconds = max(5.0, float(hot_config_refresh_seconds))
        self._last_hot_config_refresh_at = 0.0
        self._hot_config_error: Optional[str] = None
        requested_historical_backfill = bool(historical_backfill_enabled)
        self._historical_backfill_enabled = (
            requested_historical_backfill and self._worker_role == "primary"
        )
        if requested_historical_backfill and not self._historical_backfill_enabled:
            logger.info(
                "historical backfill feeder disabled for non-primary Worker role=%s node=%s",
                self._worker_role,
                self._worker_node_id,
            )
        self._historical_backfill_job_name = historical_backfill_job_name
        self._historical_backfill_batch_size = max(1, int(historical_backfill_batch_size))
        self._historical_backfill_queue_high_watermark = max(
            self._historical_backfill_batch_size,
            int(historical_backfill_queue_high_watermark),
        )
        self._historical_backfill_min_index_id = max(1, int(historical_backfill_min_index_id))
        self._image_download_concurrency = max(1, int(image_download_concurrency))
        self._stats_rollup_backfill_enabled = bool(stats_rollup_backfill_enabled)
        self._stats_rollup_backfill_batch_size = max(1, min(int(stats_rollup_backfill_batch_size), 2000))
        # =====================================================================
        # 每轮预算拆分（2026-09-30 甲方反馈"下发任务和写入向量未修复、一小时只有一千多"）
        # =====================================================================
        # 实测（管理端 /sync/workers，活跃节点 new-test-117）：
        #   syncBatchSize=20、syncIntervalSeconds=5、downloadP95≈1.06s、embeddingP95≈0.75s，
        #   但真实速率只有 **1,183 张/小时 ≈ 0.33 张/秒** —— 即"每轮 20 张要花约 60 秒"，
        #   而取图+推理只占其中几秒。被吃掉的时间来自**每轮都跑的辅助任务**：
        #   ① `retry_failed_once`（失败行扫描）② `_backfill_stats_rollup_once`（rollup 回填，
        #   批量 500）。它们与"处理图片"抢同一轮，于是处理预算被挤到每轮只有几张。
        #
        # 因此把三者**拆开**：
        #   * 播种预算 `sync_seed_batch_size`（SYNC_SEED_BATCH，默认 5000）——只决定
        #     "一轮最多把多少条 fact 行播种成任务"，与处理预算无关；
        #   * 重试/rollup 改为**按时间间隔**触发（`*_interval_seconds`），不再占每轮预算；
        #   * 处理预算仍由认领批次决定（SYNC_TASK_CLAIM_BATCH_SIZE / SYNC_BATCH_SIZE）。
        # 三个参数都遵守本仓库"缺省不改变行为"的约定：`<= 0` 时回落到改动前的每轮执行。
        self._seed_batch_size = max(0, int(sync_seed_batch_size))
        self._retry_failed_interval_seconds = max(0.0, float(retry_failed_interval_seconds))
        self._stats_rollup_backfill_interval_seconds = max(
            0.0, float(stats_rollup_backfill_interval_seconds)
        )
        # Do not run expensive maintenance queries immediately after every
        # worker restart. On large task tables the failed-task scan can take
        # several minutes and prevents fresh image tasks from being claimed.
        maintenance_started_at = time.monotonic()
        self._last_retry_failed_at = (
            maintenance_started_at if self._retry_failed_interval_seconds > 0 else 0.0
        )
        self._last_stats_rollup_backfill_at = (
            maintenance_started_at
            if self._stats_rollup_backfill_interval_seconds > 0
            else 0.0
        )
        # 上一轮是否把认领批次认满：False = 队列见底 → 下一轮才需要补种。
        # 为什么按这个信号补种而不是每轮都播种：`enqueue_pending_index_tasks` 是有界
        # SELECT + UPK，在 700 万行任务表上自身就要几百毫秒，每轮都跑等于又一次挤占预算。
        self._last_claim_filled = False
        self._sync_images_per_second = max(0.0, float(sync_images_per_second))
        self._image_rate_limiter = TokenBucketRateLimiter(
            self._sync_images_per_second,
            resolve_burst_capacity(self._sync_images_per_second, self._embed_batch_size),
        )
        # 认领批次与"限速 + 租约"耦合，因此在限速解析完毕后再解析：
        # claim_seconds<=0（缺省）时保持上面的显式批次，行为与改动前一致。
        self._sync_task_claim_seconds = max(0.0, float(sync_task_claim_seconds))
        self._sync_task_claim_batch_max = max(1, int(sync_task_claim_batch_max))
        explicit_claim_batch_size = self._sync_task_claim_batch_size
        self._sync_task_claim_batch_size = resolve_claim_batch_size(
            explicit_batch_size=explicit_claim_batch_size,
            sync_task_claim_seconds=self._sync_task_claim_seconds,
            sync_images_per_second=self._sync_images_per_second,
            lease_seconds=self._embedding_claim_lease_seconds,
            maximum=self._sync_task_claim_batch_max,
        )
        if self._sync_task_claim_batch_size != explicit_claim_batch_size:
            logger.info(
                "sync task claim batch derived: images_per_second=%s claim_seconds=%s lease_seconds=%s "
                "explicit=%s resolved=%s",
                self._sync_images_per_second,
                self._sync_task_claim_seconds,
                self._embedding_claim_lease_seconds,
                explicit_claim_batch_size,
                self._sync_task_claim_batch_size,
            )
        # 播种顺序的生效证据：newest（默认）= 新数据优先；oldest = 历史 FIFO，
        # 会让新商品排在孤儿历史行后面（见 app/seed_order_tuning.py）。
        # 运维按这行日志核对 SYNC_SEED_ORDER 是否真的生效。
        logger.info(
            "sync seed order resolved: order=%s batch=%s",
            getattr(self._mysql, "seed_order", "unknown"),
            getattr(self._mysql, "seed_batch", "unknown"),
        )
        # 认领顺序的生效证据：fifo（默认）= 套餐优先后先到先得；newest = 全局新任务优先。
        # 运维按这行日志核对 SYNC_CLAIM_ORDER 是否真的生效（契约测试同时断言 SQL 文本）。
        logger.info(
            "sync claim order resolved: order=%s t_id_direction=%s",
            getattr(self._mysql, "claim_order", "unknown"),
            getattr(self._mysql, "claim_order_direction", "unknown"),
        )
        # 取图/推理流水线重叠：**默认关闭**，关闭时下面的解析完全不参与运行路径。
        # 深度上界同时受"深度 × 窗口 ≤ 32 张在飞解码图"约束（内存），
        # 取图线程上界 8（解码是 CPU 工作，多了会和 CLIP 抢核）。
        # 语义、实测数字与回滚方式见 app/sync_tuning.py 与 app/pipeline_overlap.py。
        self._sync_pipeline_overlap_enabled = bool(sync_pipeline_overlap_enabled)
        # 单个预取窗口的任务数，与 _run_canonical_once 里的 prepare_window 保持一致：
        #   max(下载并发, 推理批)。取两者较大值是为了让"一次池并发"至少覆盖一整批推理。
        self._prepare_window_size = max(
            self._image_download_concurrency, self._embed_batch_size
        )
        self._sync_pipeline_prefetch_depth = resolve_sync_pipeline_prefetch_depth(
            sync_pipeline_prefetch_depth,
            window_size=self._prepare_window_size,
        )
        # 取图线程数：**只在重叠开启时**由 SYNC_PIPELINE_DOWNLOAD_WORKERS 接管；
        # 关闭时严格沿用 IMAGE_DOWNLOAD_CONCURRENCY——保证"关闭 = 行为与改动前一致"。
        resolved_download_workers = resolve_sync_pipeline_download_workers(
            sync_pipeline_download_workers,
            fallback=self._image_download_concurrency,
        )
        self._download_worker_count = (
            resolved_download_workers
            if self._sync_pipeline_overlap_enabled
            else self._image_download_concurrency
        )
        self._sync_pipeline_download_workers = self._download_worker_count
        logger.info(
            "sync pipeline overlap resolved: enabled=%s window=%s prefetch_depth=%s "
            "download_workers=%s embed_batch_size=%s",
            self._sync_pipeline_overlap_enabled,
            self._prepare_window_size,
            self._sync_pipeline_prefetch_depth,
            self._sync_pipeline_download_workers,
            self._embed_batch_size,
        )

    def _heartbeat(self) -> None:
        self._worker_heartbeat_file.parent.mkdir(parents=True, exist_ok=True)
        self._worker_heartbeat_file.touch()

    def _start_heartbeat_emitter(self) -> bool:
        """启动独立心跳线程（幂等）。

        ``_heartbeat_emitter`` 只在 ``__init__`` 里创建；这里额外兼容
        ``object.__new__(SyncWorker)`` 这种测试构造方式（没有跑过 ``__init__``）。
        """
        emitter = getattr(self, "_heartbeat_emitter", None)
        if emitter is None:
            emitter = HeartbeatEmitter(
                self._heartbeat,
                getattr(
                    self,
                    "_worker_heartbeat_interval_seconds",
                    DEFAULT_HEARTBEAT_INTERVAL_SECONDS,
                ),
            )
            self._heartbeat_emitter = emitter
        return emitter.start()

    def _publish_worker_runtime(self) -> None:
        """Publish the lightweight management heartbeat without heavy snapshots."""
        admin = getattr(self, "_search_stat_admin", None)
        if admin is None:
            return
        admin.publish_worker_runtime(
            self._search_stat_index,
            self._worker_runtime_document(),
        )

    def _start_runtime_heartbeat_emitter(self) -> bool:
        """Start the independent management heartbeat publisher (idempotent)."""
        emitter = getattr(self, "_runtime_heartbeat_emitter", None)
        if emitter is None:
            emitter = HeartbeatEmitter(
                self._publish_worker_runtime,
                getattr(self, "_stats_runtime_publish_interval_seconds", 60),
                name="vector-worker-runtime-heartbeat",
            )
            self._runtime_heartbeat_emitter = emitter
        return emitter.start()

    def heartbeat_emitter_stats(self) -> dict[str, Any]:
        emitter = getattr(self, "_heartbeat_emitter", None)
        if emitter is None:
            return {"running": False, "ticks": 0, "errors": 0}
        return emitter.stats()

    def runtime_heartbeat_emitter_stats(self) -> dict[str, Any]:
        emitter = getattr(self, "_runtime_heartbeat_emitter", None)
        if emitter is None:
            return {"running": False, "ticks": 0, "errors": 0}
        return emitter.stats()

    @staticmethod
    def _utc_hour(value: datetime) -> datetime:
        return value.astimezone(timezone.utc).replace(
            minute=0,
            second=0,
            microsecond=0,
        )

    def _worker_hour_document(self) -> dict[str, Any]:
        return {
            "worker_node_id": self._worker_node_id,
            "worker_node_ip": self._worker_node_ip,
            "worker_role": self._worker_role,
            "worker_instance_id": self._worker_instance_id,
            "worker_hour_bucket": self._worker_hour_bucket.isoformat(),
            "worker_hour_processed_count": self._worker_hour_processed_count,
            "worker_hour_advanced_count": self._worker_hour_advanced_count,
            "worker_hour_vector_completed_count": self._worker_hour_vector_completed_count,
            "worker_hour_failure_count": self._worker_hour_failure_count,
            "worker_hour_loop_error_count": self._worker_hour_loop_error_count,
        }

    def _roll_worker_hour_if_needed(self, now: Optional[datetime] = None) -> None:
        if not getattr(self, "_worker_stats_history_enabled", False):
            return
        bucket = self._utc_hour(now or datetime.now(timezone.utc))
        if bucket == self._worker_hour_bucket:
            return
        # 上一个整点桶：滚动 60 分钟窗口要按它的**末尾那一段**折算（见 _worker_rate_window）。
        # 必须在计数清零之前快照。
        self._previous_worker_hour_counts = {
            "bucket": self._worker_hour_bucket,
            "processed": self._worker_hour_processed_count,
            "advanced": self._worker_hour_advanced_count,
            "vectors": self._worker_hour_vector_completed_count,
            "failures": self._worker_hour_failure_count,
            "loop_errors": self._worker_hour_loop_error_count,
        }
        self._pending_worker_hour_documents.append(self._worker_hour_document())
        self._worker_hour_bucket = bucket
        self._worker_hour_processed_count = 0
        self._worker_hour_advanced_count = 0
        self._worker_hour_vector_completed_count = 0
        self._worker_hour_failure_count = 0
        self._worker_hour_loop_error_count = 0

    def _record_worker_hourly(
        self,
        *,
        processed: int = 0,
        advanced: int = 0,
        vectors: int = 0,
        failures: int = 0,
        loop_errors: int = 0,
        now: Optional[datetime] = None,
    ) -> None:
        if not getattr(self, "_worker_stats_history_enabled", False):
            return
        self._roll_worker_hour_if_needed(now)
        self._worker_hour_processed_count += max(0, int(processed))
        self._worker_hour_advanced_count += max(0, int(advanced))
        self._worker_hour_vector_completed_count += max(0, int(vectors))
        self._worker_hour_failure_count += max(0, int(failures))
        self._worker_hour_loop_error_count += max(0, int(loop_errors))

    def _worker_hour_documents(self) -> list[dict[str, Any]]:
        if not getattr(self, "_worker_stats_history_enabled", False):
            return []
        self._roll_worker_hour_if_needed()
        return [
            *self._pending_worker_hour_documents,
            self._worker_hour_document(),
        ]

    def run_forever(
        self,
        interval_seconds: int,
        batch_size: int,
        max_errors_before_sleep: int,
        failed_batch_size: int,
    ) -> None:
        self._worker_sync_batch_size = max(1, int(batch_size))
        self._worker_sync_interval_seconds = max(1, int(interval_seconds))
        # B3：先把独立心跳线程拉起来，再进入（可能长达数分钟的）批次循环。
        # 这样无论 run_once/retry_failed_once 被阻塞多久，心跳文件都会按
        # _worker_heartbeat_interval_seconds 刷新，docker healthcheck 不会再误判。
        self._start_heartbeat_emitter()
        self._start_runtime_heartbeat_emitter()
        if self._worker_paused:
            # 暂停态也已由独立 runtime heartbeat 线程持续上报 worker_paused=true，
            # 管理端会显示“已暂停”而不是误判为失联。本循环仍按低频发布重统计，
            # 但重统计是否阻塞不会再影响本地心跳或管理端节点心跳。
            # getattr 兜底：部分单元测试用 object.__new__(SyncWorker) 绕过 __init__
            # 构造极简替身，没有该属性；生产路径 __init__ 一定会写入（默认 60、下限 10）。
            publish_interval = max(
                1,
                int(getattr(self, "_stats_runtime_publish_interval_seconds", 60)),
            )
            logger.info(
                "worker started in paused mode: interval=%s publish_interval=%s",
                interval_seconds,
                publish_interval,
            )
            while True:
                self._heartbeat()
                self._publish_runtime_progress_if_due()
                time.sleep(min(max(1, int(interval_seconds)), publish_interval))

        if self._schema_auto_create_enabled:
            self._mysql.ensure_state_table()
        if self._canonical_enabled:
            if self._schema_auto_create_enabled:
                self._mysql.ensure_canonical_schema()
            self._mysql.validate_canonical_schema()
        if self._search_stat_admin is not None:
            self._search_stat_admin.ensure_index(self._search_stat_index)
        self._qdrant.ensure_collection()
        if self._canonical_enabled:
            if self._canonical_qdrant is None:
                raise RuntimeError("canonical mode requires a canonical Qdrant collection")
            self._canonical_qdrant.ensure_collection()
        if self._stats_refresh_enabled:
            self._refresh_stats(refresh_facts=False)
            self._last_stats_refresh_at = time.monotonic()
        logger.info("worker started: interval=%s batch=%s", interval_seconds, batch_size)
        error_streak = 0
        while True:
            batch_size, interval_seconds = self._refresh_hot_config(batch_size, interval_seconds)
            self._heartbeat()
            # 心跳**先于干活的**上报：run_once 里可能夹着分钟级的慢查询
            # （INCREMENTAL_FACT_BOOTSTRAP_ENABLED=true 时的增量 JOIN）或慢取图，
            # 原来把它排在 run_once 之后，会让一个健康节点的心跳间隔被拖到 5~6 分钟，
            # 超过 180s 判活阈值 → 页面在"运行中/心跳超时"之间来回跳。
            # 这里提前发布一次（内部按 STATS_RUNTIME_PUBLISH_INTERVAL_SECONDS 限频，
            # 每轮重复调用不会多写文档）。
            self._publish_runtime_progress_if_due()
            try:
                self._retry_failed_if_due(batch_size=failed_batch_size)
                processed, advanced = self.run_once(batch_size=batch_size)
                self._worker_processed_total += max(0, int(processed))
                self._worker_advanced_total += max(0, int(advanced))
                self._record_worker_hourly(processed=processed, advanced=advanced)
                if processed > 0 or advanced > 0:
                    self._last_successful_sync_time = datetime.now(timezone.utc).isoformat()
                    logger.info("sync run: processed=%s advanced=%s", processed, advanced)
                self._publish_runtime_progress_if_due()
                self._refresh_stats_if_due()
                self._backfill_stats_rollup_if_due()
                self._cleanup_tasks_if_due()
                error_streak = 0
            except Exception:
                logger.exception("sync run failed")
                self._worker_loop_error_total += 1
                self._record_worker_hourly(loop_errors=1)
                error_streak += 1
                if error_streak >= max_errors_before_sleep:
                    logger.warning("too many errors, sleeping %s seconds", interval_seconds)
                    error_streak = 0
                time.sleep(interval_seconds)
                continue

            if processed == 0 and advanced == 0:
                time.sleep(interval_seconds)

    def _refresh_hot_config(self, batch_size: int, interval_seconds: int) -> tuple[int, int]:
        """Apply safe operational settings between batches; retain old values on DB errors."""
        loader = self._hot_config_loader
        now = time.monotonic()
        if loader is None or now - self._last_hot_config_refresh_at < self._hot_config_refresh_seconds:
            return batch_size, interval_seconds
        self._last_hot_config_refresh_at = now
        try:
            values = loader() or {}
            new_interval = max(1, min(int(values.get("sync_interval_seconds", interval_seconds)), 3600))
            new_batch = max(1, min(int(values.get("sync_batch_size", batch_size)), 5000))
            new_claim = max(1, min(int(values.get("sync_task_claim_batch_size", self._sync_task_claim_batch_size)), 5000))
            new_rate = max(0.1, min(float(values.get("sync_images_per_second", self._sync_images_per_second)), 1000.0))
            changed = (new_interval != interval_seconds or new_batch != batch_size
                       or new_claim != self._sync_task_claim_batch_size
                       or new_rate != self._sync_images_per_second)
            interval_seconds, batch_size = new_interval, new_batch
            self._worker_sync_interval_seconds = new_interval
            self._worker_sync_batch_size = new_batch
            self._sync_task_claim_batch_size = new_claim
            if new_rate != self._sync_images_per_second:
                self._sync_images_per_second = new_rate
                self._image_rate_limiter.reconfigure(
                    new_rate, resolve_burst_capacity(new_rate, self._embed_batch_size)
                )
            self._hot_config_error = None
            if changed:
                logger.info("worker hot config applied: interval=%s batch=%s claim_batch=%s images_per_second=%s",
                            new_interval, new_batch, new_claim, new_rate)
        except Exception as exc:
            self._hot_config_error = f"{type(exc).__name__}: {exc}"
            logger.warning("worker hot config refresh failed; keeping current values: %s", exc)
        return batch_size, interval_seconds

    def _refresh_stats_if_due(self) -> None:
        if not self._stats_refresh_enabled:
            return
        now = time.monotonic()
        if now - self._last_stats_refresh_at < self._stats_refresh_interval_seconds:
            return
        if self._refresh_stats(refresh_facts=False):
            self._last_stats_refresh_at = now

    def _retry_failed_if_due(self, batch_size: int) -> None:
        """死信重试：按 ``SYNC_RETRY_FAILED_INTERVAL_SECONDS`` 限频（``<=0`` = 每轮都跑）。

        为什么必须限频（2026-09-30 实测）：活跃节点每轮 20 张图要花约 60 秒，而取图+推理
        只占几秒 —— 差额被"每轮都跑"的辅助任务吃掉，其中就包括这个失败行扫描。
        它按 `next_retry_time` 挑待重试的失败行，本身是有界查询，但没有必要每轮执行一次。
        """
        interval = getattr(self, "_retry_failed_interval_seconds", 0.0)
        if interval > 0:
            now = time.monotonic()
            if now - getattr(self, "_last_retry_failed_at", 0.0) < interval:
                return
            self._last_retry_failed_at = now
        try:
            retried, retry_success = self.retry_failed_once(batch_size=batch_size)
        except Exception:
            # 失败重试是辅助任务：它出错不能影响本轮真正的同步（原来由外层 try 吞掉，
            # 但那会把本轮的处理也一起跳过）。这里就地兜住并继续。
            logger.exception("failure retry run failed")
            return
        if retried > 0:
            logger.info("failure retry run: retried=%s success=%s", retried, retry_success)

    def _backfill_stats_rollup_if_due(self) -> None:
        """统计 rollup 回填：按 ``SYNC_STATS_ROLLUP_BACKFILL_INTERVAL_SECONDS`` 限频。"""
        interval = getattr(self, "_stats_rollup_backfill_interval_seconds", 0.0)
        if interval > 0:
            now = time.monotonic()
            if now - getattr(self, "_last_stats_rollup_backfill_at", 0.0) < interval:
                return
            self._last_stats_rollup_backfill_at = now
        self._backfill_stats_rollup_once()

    def _backfill_stats_rollup_once(self) -> None:
        if not self._stats_refresh_enabled or not self._stats_rollup_backfill_enabled:
            return
        result = self._mysql.backfill_incremental_stats(self._stats_rollup_backfill_batch_size)
        if int(result.get("processed") or 0) > 0 or bool(result.get("ready")):
            logger.info("incremental stats rollup backfill=%s", result)

    def _refresh_stats(self, refresh_facts: bool = False) -> bool:
        qdrant_points: Optional[int] = None
        valid_points: Optional[int] = None
        try:
            stats_repo = self._canonical_qdrant if self._canonical_enabled and self._canonical_qdrant else self._qdrant
            qdrant_points = stats_repo.count_points(exact=False)
            valid_points = qdrant_points if self._canonical_enabled else stats_repo.count_valid_points(exact=False)
        except Exception:
            logger.warning("qdrant stats refresh failed")
        return self._mysql.refresh_stats_snapshot(
            refresh_facts=refresh_facts,
            qdrant_vector_count=qdrant_points,
            qdrant_valid_vector_count=valid_points,
        )

    def _publish_runtime_progress_if_due(self) -> None:
        # getattr 兜底：object.__new__(SyncWorker) 构造的极简测试替身没有这些属性；
        # 生产路径由 __init__ 写入。缺 admin 客户端时应当直接跳过（不发布）。
        if getattr(self, "_search_stat_admin", None) is None:
            return
        publish_lock = getattr(self, "_stats_runtime_publish_lock", None)
        if publish_lock is None:
            publish_lock = Lock()
            self._stats_runtime_publish_lock = publish_lock
        if not publish_lock.acquire(blocking=False):
            return
        try:
            self._publish_runtime_progress_locked()
        finally:
            publish_lock.release()

    def _publish_runtime_progress_locked(self) -> None:
        """Publish heavy progress snapshots; caller holds the non-blocking lock."""
        now = time.monotonic()
        if (
            now - getattr(self, "_last_stats_runtime_publish_at", 0.0)
            < getattr(self, "_stats_runtime_publish_interval_seconds", 60)
        ):
            return
        self._last_stats_runtime_publish_at = now
        try:
            # 小时历史必须同时发布“已结束小时”和“正在进行的当前小时”。旧逻辑只发
            # pending（跨过整点后才进入），因此大批量同步期间当前小时在管理端一直
            # 是 0；若实例在整点前重启，该小时的内存计数甚至永远不会落到 ES。
            # 当前小时文档 ID 由 node + instance + hour 稳定生成，重复发布是覆盖更新，
            # 所以可以安全地随运行时快照按间隔刷新。
            worker_hours = self._worker_hour_documents()
            pending_hour_count = max(0, len(worker_hours) - 1) if worker_hours else 0
            historical = self._mysql.historical_backfill_overview(
                job_name=self._historical_backfill_job_name,
                min_index_id=self._historical_backfill_min_index_id,
            )
            stats_repo = (
                self._canonical_qdrant
                if self._canonical_enabled and self._canonical_qdrant is not None
                else self._qdrant
            )
            qdrant_points = stats_repo.count_points(exact=False)
            valid_points = (
                qdrant_points
                if self._canonical_enabled
                else stats_repo.count_valid_points(exact=False)
            )
            self._search_stat_admin.publish_runtime_progress(
                self._search_stat_index,
                historical=historical,
                qdrant_vector_count=qdrant_points,
                qdrant_valid_vector_count=valid_points,
                historical_enabled=self._historical_backfill_enabled,
                worker_last_success_time=self._last_successful_sync_time,
                worker_hours=worker_hours or None,
            )
            # 只有发布成功才删除已经发送的前缀；失败时保留，下一轮重试。
            # 最后一项是仍在增长的当前小时，不能从任何队列删除。
            if pending_hour_count and hasattr(self, "_pending_worker_hour_documents"):
                del self._pending_worker_hour_documents[:pending_hour_count]
        except Exception:
            logger.exception("search_stat runtime progress publish failed")

    def _worker_rate_window(self, now: Optional[datetime] = None) -> dict[str, Any]:
        """「任务/小时」「唯一向量/小时」的**滚动 60 分钟窗口**口径（2026-09-24 修）。

        缺陷背景
        --------
        改动前这两个字段是**生命周期均值**::

            worker_*_per_hour = total * 3600 / uptime_seconds

        它有两个致命性质，导致甲方看到的数字完全无法用来判断"加速买得值不值"：

        1. **重启即归零**：实例刚起来时 uptime 很小，均值会瞬时虚高（实测新实例
           863~1,412 唯一向量/小时），随后被整段生命周期稀释；
        2. **旧账稀释当前速率**：一个跑了 10 小时、前 9 小时空转的实例，即使最近
           10 分钟跑得很快，页面也只会显示一个被历史摊薄的均值 —— 甲方截图里的
           "436" 与后来的 "101.97" 就是这么来的（同一个健康系统、同样的实时速率，
           两个数差 4 倍，谁也说不清）。

        新口径
        ------
        取**最近 60 分钟**的计数，换算成"每小时"。数据源是**既有的 worker 小时桶**
        （``worker_hour_bucket`` + 四个 hour 计数），不新增任何表/字段：

        * 当前这个**尚未走完**的整点桶：整桶计数全部落在窗口内 → 全额计入；
        * 上一个整点桶：只有末尾 ``60 - 当前桶已过分钟数`` 分钟落在窗口内 →
          按该比例**线性折算**（小时桶内没有分钟级数据，这是唯一可行的重建口径）；
        * 上一个桶不是"紧邻的整点"（跨了多桶、长时间没有记录）时按 0 计 ——
          宁可少算，也不要把几小时前的量当成窗口内的量。

        返回值里的 ``window_seconds`` 是**实际覆盖到的时长**
        ``min(3600, uptime)``：实例刚启动（uptime < 60 分钟）时按已覆盖时长外推，
        于是"刚重启"显示的是当前速率而不是被稀释的均值。此时页面口径应标注
        "数据从实例启动开始累计"（小时桶本身不做回溯）。

        ``rate_mode`` 为 ``"rolling_60m"``；若小时统计被关掉
        （``WORKER_STATS_HISTORY_ENABLED=false``，此时四个 hour 计数恒为 0），
        本方法返回 ``rate_mode="lifetime_average"`` 并让调用方回退到旧的均值口径 ——
        否则滚动窗口会恒显示 0，比旧口径更误导。

        :param now: 可注入的"当前时间"（测试用）；缺省取当前 UTC 时间
        :return: ``{"processed", "vectors", "window_seconds", "rate_mode"}``
        """
        moment = now or datetime.now(timezone.utc)
        if moment.tzinfo is None:
            moment = moment.replace(tzinfo=timezone.utc)
        uptime_seconds = max(1, int(time.monotonic() - self._worker_started_monotonic))
        if not getattr(self, "_worker_stats_history_enabled", False):
            return {
                "processed": None,
                "vectors": None,
                "window_seconds": uptime_seconds,
                "rate_mode": "lifetime_average",
            }

        # 先把桶滚到"当前整点"，保证下面的计数与 bucket_start 一致。
        self._roll_worker_hour_if_needed(moment)
        bucket_start = self._utc_hour(moment)
        elapsed_in_current = max(
            0.0, min(3600.0, (moment - bucket_start).total_seconds())
        )
        previous_covered_seconds = max(0.0, 3600.0 - elapsed_in_current)

        processed = 0.0
        vectors = 0.0
        if getattr(self, "_worker_hour_bucket", None) == bucket_start:
            processed += float(self._worker_hour_processed_count)
            vectors += float(self._worker_hour_vector_completed_count)

        previous = getattr(self, "_previous_worker_hour_counts", None)
        if (
            previous
            and previous.get("bucket") == bucket_start - timedelta(hours=1)
            and previous_covered_seconds > 0
        ):
            weight = previous_covered_seconds / 3600.0
            processed += float(previous.get("processed") or 0) * weight
            vectors += float(previous.get("vectors") or 0) * weight

        return {
            "processed": processed,
            "vectors": vectors,
            # 窗口下限 60 秒：刚启动的实例如果只覆盖了几秒，按几秒外推会把
            # 1~2 条的正常启动抖动放大成"每小时几万条"。60 秒既保留"重启后显示
            # 当前速率而不是被稀释的均值"这个设计意图，又不会产生量级失真的数字。
            "window_seconds": max(60, min(3600, uptime_seconds)),
            "rate_mode": "rolling_60m",
        }

    def _worker_runtime_document(self) -> dict[str, Any]:
        uptime_seconds = max(1, int(time.monotonic() - self._worker_started_monotonic))
        rate_window = self._worker_rate_window()
        rate_seconds = max(1, int(rate_window["window_seconds"]))
        if rate_window["rate_mode"] == "rolling_60m":
            # 滚动 60 分钟窗口：窗口内计数 ÷ 实际覆盖时长 × 3600。
            processed_per_hour = round(float(rate_window["processed"]) * 3600.0 / rate_seconds, 2)
            vectors_per_hour = round(float(rate_window["vectors"]) * 3600.0 / rate_seconds, 2)
        else:
            # 回退（小时统计被关掉）：沿用旧的"生命周期均值"，并把口径一并上报，
            # 让页面/排查能看出"这个数是均值，不是最近一小时"。
            processed_per_hour = round(
                self._worker_processed_total * 3600.0 / uptime_seconds, 2
            )
            vectors_per_hour = round(
                self._worker_vector_completed_total * 3600.0 / uptime_seconds, 2
            )
        return {
            "worker_node_id": self._worker_node_id,
            "worker_node_ip": self._worker_node_ip,
            "worker_role": self._worker_role,
            "worker_instance_id": self._worker_instance_id,
            "worker_started_time": self._worker_started_time.isoformat(),
            "worker_last_heartbeat_time": datetime.now(timezone.utc).isoformat(),
            "worker_last_success_time": self._last_successful_sync_time,
            "worker_uptime_seconds": uptime_seconds,
            "worker_processed_total": self._worker_processed_total,
            "worker_advanced_total": self._worker_advanced_total,
            "worker_vector_completed_total": self._worker_vector_completed_total,
            "worker_failure_total": self._worker_failure_total,
            "worker_loop_error_total": self._worker_loop_error_total,
            "worker_deferred_lease_total": getattr(
                self, "_worker_deferred_lease_total", 0
            ),
            "worker_failure_download_total": self._failure_category_total("download"),
            "worker_failure_decode_total": self._failure_category_total("decode"),
            # HTTP 200 但响应体不是图片（CDN 反爬页）：单独计数，便于与普通 download/decode
            # 失败区分（值持续上涨 = 源图 CDN 在按 UA/IP 反爬，先看 UA/Referer 与下载代理）。
            "worker_failure_not_image_total": self._failure_category_total("not_image"),
            "worker_failure_embedding_total": self._failure_category_total("embedding"),
            "worker_failure_qdrant_total": self._failure_category_total("qdrant"),
            "worker_failure_mysql_finalize_total": self._failure_category_total("mysql_finalize"),
            "worker_failure_lease_total": self._failure_category_total("lease"),
            "worker_failure_other_total": self._failure_category_total("other"),
            "worker_download_p95_ms": self._stage_p95_ms("download"),
            "worker_decode_p95_ms": self._stage_p95_ms("decode"),
            "worker_embedding_p95_ms": self._stage_p95_ms("embedding"),
            "worker_qdrant_p95_ms": self._stage_p95_ms("qdrant"),
            "worker_mysql_finalize_p95_ms": self._stage_p95_ms("mysql_finalize"),
            "worker_processed_per_hour": processed_per_hour,
            "worker_vectors_per_hour": vectors_per_hour,
            # 速率口径的**显式来源**（2026-09-24）：页面「任务/小时」「唯一向量/小时」
            # 现在是滚动 60 分钟窗口，不再是"生命周期均值"（重启归零、旧账稀释当前速率）。
            # 这三个键同样受 search_stat 的 dynamic: strict 约束，必须登记在
            # app/search_stat_schema.py。窗口时长取 min(3600, uptime)，因此实例刚启动时
            # 展示的是"从启动到现在"外推出来的速率。
            "worker_rate_window_mode": str(rate_window["rate_mode"]),
            "worker_rate_window_seconds": rate_seconds,
            "worker_processed_window_total": (
                int(round(float(rate_window["processed"])))
                if rate_window["processed"] is not None
                else 0
            ),
            "worker_vector_completed_window_total": (
                int(round(float(rate_window["vectors"])))
                if rate_window["vectors"] is not None
                else 0
            ),
            "worker_sync_batch_size": self._worker_sync_batch_size,
            "worker_sync_interval_seconds": self._worker_sync_interval_seconds,
            "worker_image_download_concurrency": self._image_download_concurrency,
            "worker_embedding_batch_size": self._embed_batch_size,
            "worker_images_per_second": self._sync_images_per_second,
            "worker_sync_task_claim_batch_size": self._sync_task_claim_batch_size,
            "worker_sync_task_claim_seconds": self._sync_task_claim_seconds,
            # 每轮预算拆分后的生效证据（运维据此核对"改了 env 是否真的生效"）：
            #   seed = 每轮播种上限（0 = 未启用拆分，回落到改动前的 max(batch, claim)）
            #   retryFailedInterval / statsRollupInterval = 辅助任务的限频秒数（0 = 每轮都跑）
            # getattr 兜底：测试替身（object.__new__）没有这些属性。
            "worker_sync_seed_batch_size": getattr(self, "_seed_batch_size", 0),
            # 下载前去重（改动②）计数：reused = 靠兄弟节点已入库的 content_sha256
            # 直接命中向量、**没有下载图片**的行数；guardMissed = 时间戳不一致而主动
            # 放弃复用的行数。两者都可远程读，A/B 对比"下载张数 ÷ 新增向量"用。
            "worker_sibling_hash_reuse_enabled": bool(
                getattr(self, "_allow_sibling_hash_reuse", False)
            ),
            "worker_sibling_hash_reused_rows": getattr(
                self, "_sibling_hash_reused_total", 0
            ),
            "worker_sibling_hash_guard_missed_rows": getattr(
                self, "_sibling_hash_guard_missed_total", 0
            ),
            "worker_retry_failed_interval_seconds": getattr(
                self, "_retry_failed_interval_seconds", 0.0
            ),
            "worker_stats_rollup_backfill_interval_seconds": getattr(
                self, "_stats_rollup_backfill_interval_seconds", 0.0
            ),
            # 认领顺序与流水线重叠的**生效证据**（运维核对"改了 env 是否真的生效"）：
            # mapping 是 dynamic: strict，这几个键必须同时登记在 app/search_stat_schema.py。
            "worker_sync_claim_order": getattr(self._mysql, "claim_order", "unknown"),
            "worker_pipeline_overlap_enabled": self._sync_pipeline_overlap_enabled,
            "worker_pipeline_prefetch_depth": self._sync_pipeline_prefetch_depth,
            "worker_pipeline_download_workers": self._sync_pipeline_download_workers,
            # 主动暂停标记：true 时管理端显示"已暂停"，并且**不计入**心跳超时
            # （见 app/search_stat_repo.py:worker_stats 与前端 P.stale 告警）。
            # mapping 是 dynamic: strict，该键已登记在 app/search_stat_schema.py。
            "worker_paused": self._worker_paused,
        }

    def _cleanup_tasks_if_due(self) -> None:
        now = time.monotonic()
        if now - self._last_task_cleanup_at < self._sync_task_cleanup_interval_seconds:
            return
        deleted = self._mysql.purge_terminal_sync_tasks(
            self._sync_task_retention_days,
            limit=self._sync_task_cleanup_batch_size,
            max_batches=self._sync_task_cleanup_max_batches,
            minimum_interval_seconds=self._sync_task_cleanup_interval_seconds,
        )
        self._last_task_cleanup_at = now
        if deleted > 0:
            logger.info("purged terminal sync tasks: count=%s", deleted)

    def run_once(self, batch_size: int) -> Tuple[int, int]:
        if self._worker_paused:
            return 0, 0
        self.refresh_incremental_facts()
        if self._canonical_enabled:
            return self._run_canonical_once(batch_size)
        watermark_time, watermark_id = self._mysql.get_watermark()
        rows = list(self._mysql.fetch_product_image_index_batch(watermark_time, watermark_id, batch_size))
        if not rows:
            return 0, 0

        client = httpx.Client(proxy=_image_download_proxy(), timeout=self._timeout, follow_redirects=False)
        try:
            processed, advanced = self._process_rows(client, rows, update_watermark=True)
        finally:
            client.close()

        return processed, advanced

    def seed_incremental_tasks(self, limit: Optional[int] = None, force: bool = False) -> int:
        if not self._recovery_task_seed_enabled and not force:
            return 0
        return self._mysql.enqueue_pending_index_tasks(limit or self._sync_task_claim_batch_size)

    def refresh_incremental_facts(self, force: bool = False) -> int:
        # Task publishing is the normal online path. The JOIN-based watermark
        # scanner is reserved for controlled bootstrap/repair windows because
        # even an incremental predicate across three large tables can be costly.
        if not self._incremental_fact_bootstrap_enabled:
            return 0
        return self._mysql.refresh_image_search_image_fact_incremental(self._incremental_fact_batch_size)

    def _seed_index_row_tasks_if_due(self) -> None:
        """索引行兜底播种（限频调用）：把「有索引行、却没有 fact 行」的行播成同步任务。

        【为什么需要（2026-11-01 实测）】
        队列播种 enqueue_pending_index_tasks 是 **fact 驱动**的（只查
        image_search_image_fact），而 fact 行只能由「任务被处理」或「管理端全量重建」
        产生 —— 于是形成闭环 fact → task → fact。任何一条绕过应用发布器写入的索引行
        （批量导库、搬家批量补索引、外部同步服务）既没有任务、也没有 fact，系统里
        完全看不见它。实测 2026-11-01：
          * 当天新增索引行 889,888 行，其中 879,062 行无 fact；
          * 这 879,062 行里只有 4,652 行有任务，874,410 行零任务零 fact；
          * 同一天 source_type=4（自动转存）的 4,614 行**100% 有任务**
            （走的是 Java 发布器），说明不是全局开关问题，而是写入路径漏了发布。
        本方法按 index_id 水位扫源表直接补任务，不依赖 fact 行，把这条路补上。

        【与 fact 播种的分工】
        * enqueue_pending_index_tasks：管「已有 fact 行」的待同步数据（正常积压）；
        * 本方法：管「连 fact 行都没建出来」的数据（结构性漏采）。
        两者互不重复：本方法 LEFT JOIN fact 且只取 fact 为 NULL 的行。

        【为什么必须限频 + 水位】
        源表 1.03 亿行，全表扫会拖垮 DB。所以：①按 index_id 升序（主键顺序、无排序
        开销）限量取；②水位存 image_search_fact_sync_state，进程重启不重扫；③节点内
        限频（默认 60s 一轮），避免每轮都跑一次重语句。
        """
        if not getattr(self, "_index_row_seed_enabled", False):
            return
        now = time.monotonic()
        last = float(getattr(self, "_last_index_row_seed_at", 0.0) or 0.0)
        interval = float(getattr(self, "_index_row_seed_interval_seconds", 60.0) or 0.0)
        if interval > 0 and (now - last) < interval:
            return
        self._last_index_row_seed_at = now
        try:
            enqueued = self._mysql.enqueue_index_row_tasks(
                self._index_row_seed_batch,
                min_index_id=getattr(self, "_index_row_seed_min_id", 0),
            )
        except Exception:
            # 兜底通道失败绝不能影响主链路（认领/取图/推理）：记日志，下一轮再试。
            logger.exception("index row seed failed")
            return
        if enqueued:
            self._index_row_seed_total = int(getattr(self, "_index_row_seed_total", 0)) + int(enqueued)
            logger.info(
                "index row seed: enqueued=%s total=%s",
                enqueued,
                self._index_row_seed_total,
            )

    def _run_canonical_once(self, batch_size: int) -> Tuple[int, int]:
        if self._historical_backfill_enabled:
            enqueued = self._mysql.enqueue_historical_backfill_tasks(
                job_name=self._historical_backfill_job_name,
                batch_size=self._historical_backfill_batch_size,
                queue_high_watermark=self._historical_backfill_queue_high_watermark,
                min_index_id=self._historical_backfill_min_index_id,
            )
            if enqueued:
                logger.info("historical backfill feeder: enqueued=%s", enqueued)
        # 播种预算与处理预算**分开**（2026-09-30）。
        #
        # 改动前：每轮播种 `max(batch_size, claim_batch)`（线上 = 20 条），于是
        # "待同步 fact 行 → 任务行"这条路每轮最多推进 20 条 —— 实测待同步 fact 行有
        # 54.8 万条，其中最新 5 万条里 **49,639 条根本没有任务行**（99.3%），队列因此长期见底，
        # 表现成"下发任务没在动"。
        # 现在：播种上限单独由 SYNC_SEED_BATCH（默认 5000）决定，并且**只在队列见底时**补种
        # （上一轮没把认领批次认满 = 队列快空了）。这样既能把积压灌进队列，又不会每轮都跑一遍
        # 有界播种 SELECT（700 万行任务表上它自身要几百毫秒）。
        # getattr 兜底：`object.__new__(SyncWorker)` 造的测试替身没有这些属性（本文件既有约定）。
        seed_budget = int(getattr(self, "_seed_batch_size", 0) or 0)
        # 2026-10-03 限频：播种是重语句（INSERT..SELECT..ON DUPLICATE KEY UPDATE + NOT EXISTS，
        # 实测在 800 万行任务表 + 1231 万行 fact 表上单条可达数十秒）。队列见底时每个节点
        # 每轮都去试一次，会形成持续锁竞争；这里再加一层节点内限频（默认 20s），
        # 配合 mysql_repo 的集群级 GET_LOCK，保证同一时刻只有一台在真正播种。
        now_monotonic = time.monotonic()
        seed_interval = float(getattr(self, "_seed_min_interval_seconds", 20.0) or 0.0)
        seed_due = (
            now_monotonic - float(getattr(self, "_last_seed_attempt_at", 0.0) or 0.0)
        ) >= seed_interval
        if seed_budget > 0 and not getattr(self, "_last_claim_filled", False) and seed_due:
            self._last_seed_attempt_at = now_monotonic
            self.seed_incremental_tasks(seed_budget)
        elif seed_budget <= 0 and seed_due:
            # 缺省（未配置）→ 保持改动前的每轮播种口径
            self._last_seed_attempt_at = now_monotonic
            self.seed_incremental_tasks(max(batch_size, self._sync_task_claim_batch_size))
        # 索引行兜底播种（2026-11-01，方案 A）：补「有索引行、没有 fact 行」的数据。
        # 与上面的 fact 播种并列、互不重复（只取 fact 为 NULL 的行）；默认关闭
        # （SYNC_INDEX_ROW_SEED_ENABLED），打开后才生效，关闭时行为与改动前一致。
        self._seed_index_row_tasks_if_due()
        claim_limit = max(
            1, min(int(batch_size), self._sync_task_claim_batch_size)
        )
        tasks = self._mysql.claim_sync_tasks(
            limit=claim_limit,
            lease_seconds=self._embedding_claim_lease_seconds,
        )
        # 记下"这一轮队列是否被认满"：False 表示队列见底，下一轮才需要补种。
        self._last_claim_filled = len(tasks) >= claim_limit
        if not tasks:
            return 0, 0
        rows = self._mysql.fetch_product_image_index_rows(
            [task.index_id for task in tasks if task.index_id is not None]
        )
        rows_by_index = {row.index_id: row for row in rows}
        # ---- 被封域名"让路"（2026-11-01）----
        # 在进入取图/解码流水线之前，先把本轮命中"冷却中域名"的任务整批退回队列。
        # 为什么放在这里：_prepare_canonical_row 虽然会在发请求前就抛
        # HostCoolingDownError，但每条任务仍要单独建 URL、走线程池、单独开一次
        # 事务写 defer（实测约 67 条/秒）。而这一轮里 99% 的任务都属于这种情况，
        # 于是 Worker 的产能被"已知必然失败"的任务全部占住。
        # 整批退回后：本轮的剩余产能立刻交给其它域名/可成功的任务；被退回的任务
        # 在冷却到期前不会再被认领（next_retry_time=future），语义与逐条 defer 一致。
        tasks = self._defer_cooling_host_tasks(tasks, rows_by_index)
        if not tasks:
            # 整轮都是冷却中的域名：本轮没有可做的事情，直接返回让主循环进入下一拍。
            return 0, 0
        # 2026-10-03：本轮按 doc_id 预取"已入库兄弟行"的内容哈希（下载前去重）。
        self._load_sibling_content_hashes(rows)
        processed = 0

        def prepare_task(
            task: SyncTaskRow,
        ) -> tuple[
            SyncTaskRow,
            bool | CanonicalPreparedItem | CanonicalDeferredTask | None,
            Exception | None,
        ]:
            row = rows_by_index.get(task.index_id)
            try:
                if row is None:
                    if task.index_id is not None:
                        self._mysql.mark_missing_index_invalid(task.index_id)
                    if not self._mysql.complete_sync_task(task.id, task.task_key, task.lease_token):
                        raise RuntimeError("sync task lease expired before missing-index completion")
                    return task, None, None
                if row.fact_needs_refresh:
                    self._mysql.upsert_fact_from_source_row(
                        row,
                        source_sha256_trusted=self._source_sha256_trusted,
                    )
                return task, self._prepare_canonical_row(download_client, task, row), None
            except Exception as exc:
                # 封禁/冷却中的失败是"按域名"事件而不是"按任务"事件：熔断一旦打开，
                # 后续每条任务抛出的原因完全一致（HostCoolingDownError 连请求都没发）。
                # 若仍用 logger.exception() 逐条打，会以每条 6 行堆栈的速度刷屏。
                # 因此这里改为按域名节流的单行 WARNING、且不带堆栈；异常仍原样返回给
                # 调用方，由 _defer_blocked_task 退回队列——同步语义与改动前完全一致，
                # 只有日志密度变了。
                if isinstance(exc, (HostBlockedError, HostCoolingDownError)):
                    self._log_blocked_throttled(exc, index_id=task.index_id)
                else:
                    logger.exception("canonical task prepare failed index_id=%s", task.index_id)
                return task, None, exc

        # Decoded images are much larger than their encoded source files. A window is
        # both the unit of one parallel download pass and the unit of one lease renewal.
        prepare_window = self._prepare_window_size
        # 只给图片下载挂代理（见文件顶部 _image_download_proxy 的说明）：
        # 源图 CDN 会按来源 IP 拒绝本服务器，不能给 Worker 设全局 HTTPS_PROXY
        # （那会把对 ES/Qdrant 的调用也绕进代理）。
        download_client = httpx.Client(
            proxy=_image_download_proxy(),
            timeout=self._timeout,
            follow_redirects=False,
            limits=httpx.Limits(
                max_connections=max(4, self._image_download_concurrency * 2),
                max_keepalive_connections=max(2, self._image_download_concurrency),
            ),
        )
        lease_guard = LeaseRenewalGuard(
            self._mysql,
            lease_seconds=self._embedding_claim_lease_seconds,
            interval_seconds=self._worker_lease_renew_interval_seconds,
        )
        lease_guard.add_tasks(tasks)
        lease_guard.start()
        try:
            with ThreadPoolExecutor(
                max_workers=min(self._download_worker_count, len(tasks))
            ) as pool:
                def prepare_window_tasks(task_window):
                    """取图一窗（下载 + 解码 + claim_embedding）。

                    ``None`` 表示这一窗的**任务租约在取图前就已失效**：调用方按
                    "整窗失败"处理（与改动前 ``continue`` 前的处理逐条一致）。
                    """
                    renewed = self._mysql.renew_sync_task_leases(
                        task_window, self._embedding_claim_lease_seconds
                    )
                    if renewed != len(task_window):
                        return None
                    return list(pool.map(prepare_task, task_window))

                if self._sync_pipeline_overlap_enabled:
                    # 流水线重叠（SYNC_PIPELINE_OVERLAP_ENABLED=true）：
                    # 生产者线程按窗口顺序取图，本线程同时对**已就绪**的窗口做推理，
                    # 于是每窗耗时 ≈ max(取图, 推理)，而不是二者之和。
                    # 上限与风险（线程/内存/饥饿）见 app/pipeline_overlap.py 与
                    # app/sync_tuning.py；默认关闭，关闭时走下面的串行路径。
                    windows = [
                        tasks[start:start + prepare_window]
                        for start in range(0, len(tasks), prepare_window)
                    ]
                    pipeline = iter_prefetched_windows(
                        windows,
                        prepare_window_tasks,
                        depth=self._sync_pipeline_prefetch_depth,
                        on_discard=_discard_canonical_results,
                    )
                    try:
                        for task_window, results in pipeline:
                            processed += self._consume_canonical_window(
                                task_window, results, lease_guard
                            )
                    finally:
                        # 显式 close：立刻停生产者并释放队列里残留的已解码图片，
                        # 不等 GC（异常提前退出时同样生效）。
                        pipeline.close()
                else:
                    # 改动前的串行路径（默认）：先取完这一窗图，再串行推理这一窗。
                    for task_start in range(0, len(tasks), prepare_window):
                        task_window = tasks[task_start:task_start + prepare_window]
                        results = prepare_window_tasks(task_window)
                        processed += self._consume_canonical_window(
                            task_window, results, lease_guard
                        )
        finally:
            lease_guard.stop()
            download_client.close()
        return processed, processed

    def _consume_canonical_window(
        self,
        task_window: list[SyncTaskRow],
        results: Optional[list[tuple[SyncTaskRow, Any, Optional[Exception]]]],
        lease_guard: LeaseRenewalGuard,
    ) -> int:
        """消费一窗取图结果：分类 → 落库 → 推理 → 释放图片。返回本窗完成条数。

        这段逻辑与改动前主循环里的一窗处理**逐条一致**，只是抽成方法以便"串行"与
        "流水线重叠"两条路径共用（避免两份实现漂移）：

        * ``results is None``：本窗任务租约在取图前已失效，整窗记失败并移出续约集；
        * 否则逐条分类：失败/完成/延迟/交给另一 Worker/待推理；
        * 待推理项按 ``EMBEDDING_BATCH_SIZE`` 分批串行推理与落库（限速令牌桶在此获取，
          ``SYNC_IMAGES_PER_SECOND`` 语义不变），最后统一 close 掉解码位图。
        """
        if results is None:
            for task in task_window:
                self._fail_canonical_task(
                    task,
                    "sync task lease expired before image preparation",
                    category="lease",
                )
            lease_guard.remove_tasks(task_window)
            return 0
        processed = 0
        prepared: list[CanonicalPreparedItem] = []
        completed_index_ids: list[int] = []
        for task, result, error in results:
            if error is not None:
                # 源站封禁（403/429/567）或域名冷却中：**退回队列**而不是记失败。
                # 这不是"这条数据有问题"，而是我们的出口 IP 被对端风控盯上：计入
                # retry_count 会把这批本来有救的图在 8 次之后打成死信（实测死信
                # 40 万里 97.9% 是 567）。冷却期间其它域名的任务照常处理，不会
                # 被这一个域名拖死。
                if isinstance(error, (HostBlockedError, HostCoolingDownError)):
                    self._defer_blocked_task(task, error)
                    lease_guard.remove_tasks([task])
                else:
                    self._fail_canonical_task(
                        task,
                        f"{type(error).__name__}: {error}",
                        terminal=self._is_terminal_canonical_failure(error),
                        category=self._classify_failure(error),
                    )
                    lease_guard.remove_tasks([task])
            elif result is True:
                if not self._mysql.complete_sync_task(
                    task.id, task.task_key, task.lease_token
                ):
                    self._fail_canonical_task(
                        task,
                        "sync task lease expired before completion",
                        category="lease",
                    )
                else:
                    processed += 1
                    if task.index_id is not None:
                        completed_index_ids.append(int(task.index_id))
                lease_guard.remove_tasks([task])
            elif isinstance(result, CanonicalDeferredTask):
                self._defer_canonical_task(
                    task,
                    result.reason,
                    result.retry_after_seconds,
                )
                lease_guard.remove_tasks([task])
            elif result is False:
                self._fail_canonical_task(
                    task,
                    "canonical row is leased by another worker",
                    category="lease",
                )
                lease_guard.remove_tasks([task])
            elif isinstance(result, CanonicalPreparedItem):
                prepared.append(result)
            else:
                lease_guard.remove_tasks([task])

        self._sync_completed_search_stat_associations(completed_index_ids)
        lease_guard.add_embeddings(
            [
                (item.embedding_id, item.lease_token)
                for item in prepared
            ]
        )
        try:
            self._mysql.renew_sync_task_leases(
                [item.task for item in prepared],
                self._embedding_claim_lease_seconds,
            )
            self._mysql.renew_embedding_leases(
                [(item.embedding_id, item.lease_token) for item in prepared],
                self._embedding_claim_lease_seconds,
            )
            for start in range(0, len(prepared), self._embed_batch_size):
                batch = prepared[start:start + self._embed_batch_size]
                try:
                    completed = self._flush_canonical_batch(batch)
                    self._worker_vector_completed_total += completed
                    self._record_worker_hourly(vectors=completed)
                    processed += completed
                finally:
                    lease_guard.remove_tasks(
                        [item.task for item in batch]
                    )
                    lease_guard.remove_embeddings(
                        [
                            (item.embedding_id, item.lease_token)
                            for item in batch
                        ]
                    )
        finally:
            for item in prepared:
                item.image.close()
        return processed

    def _fail_canonical_task(
        self,
        task: SyncTaskRow,
        message: str,
        terminal: bool = False,
        category: Optional[str] = None,
    ) -> None:
        self._worker_failure_total += 1
        self._record_failure_category(category or self._classify_failure(message))
        self._record_worker_hourly(failures=1)
        self._mysql.fail_sync_task(
            task.id,
            task.task_key,
            task.lease_token,
            message,
            retry_after_seconds=min(3600, 30 * (2 ** min(task.retry_count, 7))),
            max_retries=1 if terminal else self._sync_task_max_retries,
        )

    @staticmethod
    def _is_terminal_canonical_failure(error: object) -> bool:
        """Return whether a download/prepare failure can never succeed on retry.

        A source image returning 404 or 410 has been removed from its origin.
        Retrying it consumes worker capacity forever while the business image
        reference remains invalid, so move its task to the terminal queue on
        the first failure.  Timeouts, 5xx and anti-bot pages remain retryable.
        """
        if isinstance(error, ImageTooLargeError):
            return True
        if not isinstance(error, httpx.HTTPStatusError):
            return False
        response = error.response
        return response is not None and response.status_code in (404, 410)

    def _defer_canonical_task(
        self,
        task: SyncTaskRow,
        reason: str,
        retry_after_seconds: int,
    ) -> None:
        deferred = self._mysql.defer_sync_task(
            task.id,
            task.task_key,
            task.lease_token,
            reason,
            retry_after_seconds=retry_after_seconds,
        )
        if deferred:
            self._worker_deferred_lease_total += 1

    def _log_blocked_throttled(self, error: Exception, index_id: object = None) -> None:
        """按域名节流地记录"源站封禁 / 冷却中"日志，且**不打异常堆栈**。

        输入：
            error      HostBlockedError 或 HostCoolingDownError（二者都带 .host 属性）
            index_id   本次失败对应的索引行 id，仅用于日志上下文，可为 None
        输出：无。

        为什么要节流（2026-11-01 dev 实测）：
            熔断器打开后，同一域名在冷却期内不会再发请求，每条任务抛出的
            HostCoolingDownError 除了 host/remaining 之外完全一样。逐条记录会让
            日志以约 1 万条/分钟的速度增长（20 分钟 19 万行），既淹没有用告警，
            也让 docker json-file 日志持续轮转。真实信息量只有"某域名被封、
            多久后重试"一条，因此按域名做时间窗口节流。

        节流规则：
            * 同一 host 在 IMAGE_HOST_BLOCKED_LOG_INTERVAL_SECONDS（默认 60s）内
              最多输出一条；
            * 窗口内被压掉的次数累加，下一次输出时以 suppressed=N 一并报出，
              保证"压掉了多少"可回溯，不是静默丢弃；
            * 间隔配成 0/负数 = 关闭节流（调试用，每条都打）；
            * 不同 host 各自独立计时，一个域名刷屏不影响另一个域名的日志。

        副作用：只读写进程内的 self._blocked_log_state（带锁），不碰数据库、
        不碰熔断器状态、不改变任务处理结果。
        """
        host = str(getattr(error, "host", "") or "").strip() or "unknown"
        interval = float(getattr(self, "_blocked_log_interval_seconds", 60.0) or 0.0)
        now = time.monotonic()
        suppressed = 0
        emit = True
        lock = getattr(self, "_blocked_log_lock", None)
        states = getattr(self, "_blocked_log_state", None)
        if lock is not None and states is not None:
            with lock:
                last_at, skipped = states.get(host, (0.0, 0))
                if interval > 0 and last_at > 0 and (now - last_at) < interval:
                    # 窗口内：只累加被压掉的条数，不输出。
                    states[host] = (last_at, skipped + 1)
                    emit = False
                else:
                    # 窗口外（或首次）：输出，并把上一窗口压掉的条数一起报出。
                    suppressed = skipped
                    states[host] = (now, 0)
        if not emit:
            return
        logger.warning(
            "image host blocked (throttled): host=%s suppressed=%s last_index_id=%s reason=%s",
            host,
            suppressed,
            index_id,
            str(error)[:200],
        )

    def _defer_cooling_host_tasks(
        self,
        tasks: List[SyncTaskRow],
        rows_by_index: Dict[int, ProductImageIndexRow],
    ) -> List[SyncTaskRow]:
        """把本轮里"图片所在域名正在冷却"的任务整批退回队列，返回剩余可处理的任务。

        输入：
            tasks          本轮已认领的任务（持有租约）
            rows_by_index  index_id -> 源行（含 oss/local key，用来推导图片 URL）
        输出：
            仍需正常处理的任务列表（可能为空）。

        判定方式：
            用 _build_image_url 推导本轮任务实际要下载的地址 → host_of 取域名 →
            问熔断器 is_cooling_down(host)。冷却中即"让路"，**不发起任何网络请求**。

        为什么这是安全的：
            * 不改失败判定：这些任务本来就是 HostCoolingDownError 的必然结果，
              只是把"逐条走到下载再抛错"提前到"认领后立刻退回"；
            * 不改重试语义：status=3 + next_retry_time=冷却到期时刻 + retry_count 不动，
              与 _defer_blocked_task 写出的结果完全一致（SQL 见 mysql_repo.defer_sync_tasks_bulk）；
            * 失败兜底：批量 UPDATE 抛异常时把这批任务原样还给调用方，让它们走原有
              逐条路径（不会出现任务卡在 status=1 没人管的情况）；
            * 计数/日志与原路径保持一致：失败计数、blocked 分类、按域名节流日志照旧。

        副作用：一轮最多产生"域名数量"级的数据库往返（通常 1~2 次），而改动前是
        每条任务一次。
        """
        if not getattr(self, "_blocked_host_fast_defer_enabled", True):
            return list(tasks)
        buckets: Dict[Tuple[str, int], List[SyncTaskRow]] = {}
        active: List[SyncTaskRow] = []
        for task in tasks:
            row = rows_by_index.get(task.index_id) if task.index_id is not None else None
            if row is None:
                # 缺行的任务交给原流程处理（那里有 missing-index 的收尾逻辑）。
                active.append(task)
                continue
            try:
                _source_type, image_url = self._build_image_url(row)
            except Exception:
                active.append(task)
                continue
            host = host_of(image_url) if image_url else ""
            if not host:
                # 自有存储等无法解析出域名的，保持原路径。
                active.append(task)
                continue
            cooling, remaining = self._host_breaker.is_cooling_down(host)
            if not cooling:
                active.append(task)
                continue
            retry_after = max(1, min(int(remaining or 60), 3600))
            buckets.setdefault((host, retry_after), []).append(task)

        if not buckets:
            return active

        for (host, retry_after), parked in buckets.items():
            items = [(t.id, t.task_key, t.lease_token) for t in parked]
            try:
                updated = self._mysql.defer_sync_tasks_bulk(
                    items,
                    "image host blocked: cooling down",
                    retry_after_seconds=retry_after,
                )
            except Exception:
                # 批量退回失败：交回原路径逐条处理，避免任务卡在"已认领"状态。
                logger.exception("bulk defer cooling host tasks failed: host=%s", host)
                active.extend(parked)
                continue
            if updated <= 0:
                # 一条都没更新成功（租约可能已过期/被抢走），交给原路径收尾。
                active.extend(parked)
                continue
            self._worker_failure_total += updated
            self._record_failure_category("blocked", count=updated)
            self._record_worker_hourly(failures=updated)
            # 日志：一条"按域名节流"的汇总，口径与逐条路径的 _defer_blocked_task 对齐。
            self._log_blocked_throttled(
                HostCoolingDownError(host, retry_after),
                index_id=parked[0].index_id if parked else None,
            )
        return active

    def _defer_blocked_task(self, task: SyncTaskRow, error: Exception) -> None:
        """把「被源站封禁」的任务退回队列（不消耗重试次数）。

        输入：
            task   已持租约的任务行；
            error  HostBlockedError（本次确实被拒）或 HostCoolingDownError（冷却中未发请求）。
        输出：无。异常只记日志、绝不向上抛 —— 一条任务退不掉不应让整轮同步崩掉。

        与 _fail_canonical_task 的差别（也是本方法存在的理由）：
        * 不动 retry_count：封禁是外部原因（出口 IP 被风控），不该耗掉这条数据的
          重试预算——否则这批本来有救的图会在 8 次之后被打成永久死信；
        * next_retry_time 设为冷却到期时刻，冷却结束后任务自然回到可认领状态；
        * 仍然累加失败计数与 blocked 分类，管理端能看出「不是没干活，是被墙了」。
        """
        if isinstance(error, HostBlockedError):
            retry_after = int(error.cooldown_seconds)
        else:
            retry_after = int(getattr(error, "remaining_seconds", 60) or 60)
        # 上限 1 小时：再长也没意义（冷却最长 1800s），下限 1s 防 0 值死循环。
        retry_after = max(1, min(int(retry_after), 3600))
        self._worker_failure_total += 1
        self._record_failure_category("blocked")
        self._record_worker_hourly(failures=1)
        try:
            self._mysql.defer_sync_task(
                task.id,
                task.task_key,
                task.lease_token,
                "image host blocked: %s" % (str(error)[:200],),
                retry_after_seconds=retry_after,
            )
        except Exception:
            logger.exception("defer blocked sync task failed: task_id=%s", task.id)

    @staticmethod
    def _classify_failure(error: object) -> str:
        # 源站封禁/冷却：独立类别 blocked（既不是 download 也不是 not_image），
        # 便于在日志与计数上区分被墙和图片本身损坏。
        if isinstance(error, (HostBlockedError, HostCoolingDownError)):
            return "blocked"
        if isinstance(error, NotImageResponseError):
            # HTTP 200 但内容不是图片（CDN 反爬页）：**独立类别**，
            # 既不是 download（请求本身成功了）也不是 decode（没走到解码）。
            return "not_image"
        if isinstance(error, httpx.HTTPError):
            return "download"
        if isinstance(error, (ImageTooLargeError, UnidentifiedImageError)):
            return "decode"
        message = str(error or "").lower()
        if any(token in message for token in ("lease", "leased", "租约")):
            return "lease"
        if any(token in message for token in ("qdrant", "upsert point")):
            return "qdrant"
        if any(token in message for token in ("mysql", "finalize", "image fact changed")):
            return "mysql_finalize"
        if any(token in message for token in ("embedding", "embedder", "vector dim")):
            return "embedding"
        # 反爬的判别必须在 download 之前：下面 download 的 token 里含 "content-type"，
        # 而 "not an image"/"cdn anti-bot" 都来自 NotImageResponseError 的同一句消息。
        if any(
            token in message
            for token in ("not_image", "not an image", "cdn anti-bot", "antibot")
        ):
            return "not_image"
        if any(token in message for token in ("decode", "cannot identify image", "image too large")):
            return "decode"
        if any(token in message for token in ("download", "http status", "content-type", "redirect")):
            return "download"
        return "other"

    def _record_failure_category(self, category: str, count: int = 1) -> None:
        """累加某个失败分类的计数。

        count 支持一次加多条（批量让路时一轮会退回成百上千条），默认 1 保持
        原有调用点行为不变。
        """
        safe_category = category if category in {
            "download", "decode", "embedding", "qdrant", "mysql_finalize", "lease",
            "not_image", "blocked", "other"
        } else "other"
        lock = getattr(self, "_worker_failure_lock", None)
        categories = getattr(self, "_worker_failure_categories", None)
        if categories is None:
            categories = Counter()
            self._worker_failure_categories = categories
        if lock is None:
            lock = Lock()
            self._worker_failure_lock = lock
        with lock:
            # 用 max(1, ...) 兜住异常入参，避免出现 0 或负数把计数改坏。
            categories[safe_category] += max(1, int(count or 1))

    def _failure_category_total(self, category: str) -> int:
        categories = getattr(self, "_worker_failure_categories", None)
        if categories is None:
            return 0
        lock = getattr(self, "_worker_failure_lock", None)
        if lock is None:
            return int(categories.get(category, 0))
        with lock:
            return int(categories.get(category, 0))

    def _record_stage_seconds(self, stage: str, seconds: float) -> None:
        metrics = getattr(self, "_stage_latency_metrics", None)
        if metrics is None:
            metrics = StageLatencyMetrics()
            self._stage_latency_metrics = metrics
        metrics.record_seconds(stage, seconds)

    def _stage_p95_ms(self, stage: str) -> float:
        metrics = getattr(self, "_stage_latency_metrics", None)
        return metrics.p95_ms(stage) if metrics is not None else 0.0

    def _load_sibling_content_hashes(self, rows: Iterable[Any]) -> dict[int, Any]:
        """本轮按 `doc_id` 预取「已入库兄弟行」的内容哈希（下载前去重）。

        只对**本行自己没有 content_sha256** 的行去查（自己有就不需要），一次批量查库，
        失败只降级为"没有兄弟哈希"（回落为下载后自己算），绝不影响主流程。
        """
        self._sibling_content_hashes = {}
        if not getattr(self, "_allow_sibling_hash_reuse", False):
            return {}
        pending = sorted(
            {
                int(row.doc_id)
                for row in rows
                if getattr(row, "doc_id", None) is not None
                and normalize_sha256(getattr(row, "content_sha256", None)) is None
            }
        )
        if not pending:
            return {}
        try:
            fetched = self._mysql.sibling_content_hashes(pending)
        except Exception:
            logger.exception("sibling content hash prefetch failed docs=%s", len(pending))
            return {}
        self._sibling_content_hashes = dict(fetched or {})
        if self._sibling_content_hashes:
            logger.info(
                "sibling hash prefetch: docs=%s hits=%s",
                len(pending),
                len(self._sibling_content_hashes),
            )
        return self._sibling_content_hashes

    def _sibling_content_sha256(self, row: Any) -> Optional[str]:
        """取本行可用的「兄弟行」内容哈希，并做一致性护栏。

        护栏：同一个 `doc_id` 若被换过文件（`sys_doc` 指向了新对象），兄弟行算出的哈希就
        不代表当前内容 —— 此时 `doc_update_time` / `product_update_time` 会变，
        必须回落为"下载后自己算"。
        """
        if not getattr(self, "_allow_sibling_hash_reuse", False):
            return None
        sibling = (getattr(self, "_sibling_content_hashes", None) or {}).get(
            getattr(row, "doc_id", None)
        )
        if sibling is None:
            return None
        if getattr(row, "doc_update_time", None) != getattr(sibling, "doc_update_time", None):
            self._sibling_hash_guard_missed_total = (
                getattr(self, "_sibling_hash_guard_missed_total", 0) + 1
            )
            return None
        if getattr(row, "product_update_time", None) != getattr(
            sibling, "product_update_time", None
        ):
            self._sibling_hash_guard_missed_total = (
                getattr(self, "_sibling_hash_guard_missed_total", 0) + 1
            )
            return None
        return sibling.content_sha256

    def _known_content_sha256_for_row(self, row: Any) -> Optional[str]:
        """本行「已知的内容哈希」：优先本行自己的，其次同 doc 兄弟行的（带护栏）。"""
        known = normalize_sha256(getattr(row, "content_sha256", None))
        if known is not None:
            return known
        sibling = self._sibling_content_sha256(row)
        if sibling is not None:
            self._sibling_hash_reused_total = getattr(self, "_sibling_hash_reused_total", 0) + 1
        return sibling

    def sibling_hash_stats(self) -> dict[str, Any]:
        return {
            "enabled": bool(getattr(self, "_allow_sibling_hash_reuse", False)),
            "prefetched_docs": len(getattr(self, "_sibling_content_hashes", {}) or {}),
            "reused_rows": getattr(self, "_sibling_hash_reused_total", 0),
            "guard_missed_rows": getattr(self, "_sibling_hash_guard_missed_total", 0),
        }

    def _prepare_canonical_row(
        self,
        client: httpx.Client,
        task: SyncTaskRow,
        row: ProductImageIndexRow,
    ) -> bool | CanonicalPreparedItem | CanonicalDeferredTask:
        source_type, image_url = self._build_image_url(row)
        if source_type != "OSS" and not self._is_doc_valid(row):
            self._mark_invalid(row)
            return True
        if is_video_path(image_url) or not image_url:
            self._mark_invalid(row)
            return True

        known_content_sha256 = self._known_content_sha256_for_row(row)
        if self._source_sha256_trusted and not self._canonical_pixel_hash_enabled:
            known_content_sha256 = known_content_sha256 or normalize_sha256(row.sha256)

        # 图片大小采集用的「既有事实」：本次下载到的字节 + 解码结果。
        # 先声明在函数作用域最前面，好让下面每一条复用分支都能按「本次到底有没有
        # 拿到图」自动决定是否顺带写图片大小（没有下载时 compute 结果为 None，
        # 绝不会覆盖库里已有值，也绝不额外拉图/额外解码）。
        img_bytes: Optional[bytes] = None
        image: Optional[Image.Image] = None

        if row.embedding_status == 1 and row.embedding_id is not None and known_content_sha256:
            if self._reuse_canonical_point(
                row,
                image_url,
                known_content_sha256,
                row.embedding_id,
                row.embedding_id,
                metrics=self._measure_image_size(img_bytes, image),
            ):
                return True

        # 2026-10-03 下载前去重：已知内容哈希时（本行自己的、或同 doc 兄弟行的）
        # 直接拿它去查向量表 —— 命中就复用、**一个字节都不下载**；未命中则照原路下载，
        # 下载后若实际字节哈希与假定的不一致，下面既有的 "source sha256 mismatch" 分支
        # 会自动 fail 掉占位 embedding 并用真实哈希重新认领（这套回退逻辑本来就有）。
        content_sha256 = known_content_sha256
        if content_sha256 is None and self._source_sha256_trusted and not self._canonical_pixel_hash_enabled:
            content_sha256 = normalize_sha256(row.sha256)
        active_embedding_id: Optional[int] = None
        active_embedding_lease_token: Optional[str] = None
        try:
            if content_sha256 is None:
                img_bytes = self._download_with_retries(client, image_url)
                self._mysql.renew_sync_task_leases([task], self._embedding_claim_lease_seconds)
                image = self._decode_image(img_bytes)
                content_sha256 = (
                    pixel_sha256(image)
                    if self._canonical_pixel_hash_enabled
                    else hashlib.sha256(img_bytes).hexdigest()
                )

            embedding_id, status, point_id, lease_token, claimed = self._mysql.claim_embedding(
                content_sha256=content_sha256,
                model_key=self._embedding_model_key,
                model_version=self._embedding_model_version,
                preprocess_version=self._embedding_preprocess_version,
                vector_dim=getattr(self._embedder, "expected_dim", 0) or 0,
                lease_seconds=self._embedding_claim_lease_seconds,
            )
            active_embedding_id = embedding_id
            active_embedding_lease_token = lease_token or None
            if status == 1 and point_id is not None:
                if self._reuse_canonical_point(
                    row,
                    image_url,
                    content_sha256,
                    embedding_id,
                    int(point_id),
                    metrics=self._measure_image_size(img_bytes, image),
                ):
                    if image is not None:
                        image.close()
                    return True
                self._mysql.reopen_embedding_if_point_missing(embedding_id, int(point_id))
                if image is not None:
                    image.close()
                return CanonicalDeferredTask(
                    reason="canonical point reconciliation pending",
                    retry_after_seconds=3 + (int(task.id) % 5),
                )
            if not claimed or not lease_token:
                # Another worker owns the hash lease.  Leave the task retryable
                # instead of marking the fact complete prematurely.
                if image is not None:
                    image.close()
                return CanonicalDeferredTask(
                    reason="canonical embedding lease owned by peer",
                    retry_after_seconds=5 + (int(task.id) % 11),
                )

            # A previous worker may have written Qdrant just before losing its
            # DB lease. Reconcile that point instead of calculating it again.
            assert self._canonical_qdrant is not None
            existing_point = self._canonical_qdrant.get_point_data(embedding_id)
            existing_payload = existing_point.get("payload") if existing_point else None
            if (
                existing_payload
                and existing_payload.get("content_sha256") == content_sha256
                and existing_payload.get("model_key") == self._embedding_model_key
                and existing_payload.get("model_version") == self._embedding_model_version
                and existing_payload.get("preprocess_version") == self._embedding_preprocess_version
                and (not self._canonical_dual_write or bool(existing_point.get("vector")))
                and self._mysql.complete_embedding(embedding_id, lease_token, embedding_id)
            ):
                active_embedding_lease_token = None
                reused = self._reuse_canonical_point(
                    row,
                    image_url,
                    content_sha256,
                    embedding_id,
                    embedding_id,
                    point_data=existing_point,
                    metrics=self._measure_image_size(img_bytes, image),
                )
                if image is not None:
                    image.close()
                return reused

            if image is None:
                img_bytes = self._download_with_retries(client, image_url)
                self._mysql.renew_sync_task_leases([task], self._embedding_claim_lease_seconds)
                renewed = self._mysql.renew_embedding_leases(
                    [(embedding_id, lease_token)], self._embedding_claim_lease_seconds
                )
                if renewed != 1:
                    active_embedding_lease_token = None
                    raise RuntimeError(
                        "embedding lease expired during image download"
                    )
                image = self._decode_image(img_bytes)
                actual_sha256 = (
                    pixel_sha256(image)
                    if self._canonical_pixel_hash_enabled
                    else hashlib.sha256(img_bytes).hexdigest()
                )
                if actual_sha256 != content_sha256:
                    # The stored hash was stale/untrusted.  Claim the actual
                    # byte hash before calculating the vector.
                    content_sha256 = actual_sha256
                    self._mysql.fail_embedding(embedding_id, lease_token, "source sha256 mismatch")
                    embedding_id, second_status, second_point_id, lease_token, claimed = self._mysql.claim_embedding(
                        content_sha256=content_sha256,
                        model_key=self._embedding_model_key,
                        model_version=self._embedding_model_version,
                        preprocess_version=self._embedding_preprocess_version,
                        vector_dim=getattr(self._embedder, "expected_dim", 0) or 0,
                        lease_seconds=self._embedding_claim_lease_seconds,
                    )
                    active_embedding_id = embedding_id
                    active_embedding_lease_token = lease_token or None
                    if second_status == 1 and second_point_id is not None:
                        if self._reuse_canonical_point(
                            row,
                            image_url,
                            content_sha256,
                            embedding_id,
                            int(second_point_id),
                            metrics=self._measure_image_size(img_bytes, image),
                        ):
                            image.close()
                            return True
                        self._mysql.reopen_embedding_if_point_missing(embedding_id, int(second_point_id))
                        image.close()
                        return CanonicalDeferredTask(
                            reason="canonical point reconciliation pending",
                            retry_after_seconds=3 + (int(task.id) % 5),
                        )
                    if not claimed or not lease_token:
                        image.close()
                        return CanonicalDeferredTask(
                            reason="canonical embedding lease owned by peer",
                            retry_after_seconds=5 + (int(task.id) % 11),
                        )
            assert image is not None
            if self._canonical_pixel_hash_enabled:
                image = canonicalize_image_pixels(image)
            return CanonicalPreparedItem(
                task=task,
                row=row,
                image_url=image_url,
                content_sha256=content_sha256,
                embedding_id=embedding_id,
                lease_token=lease_token,
                image=image,
                # 图片大小事实就在这里落袋：img_bytes 是本次下载到的原始字节，
                # image 是马上要喂给 embed_pils 的那张位图（已按 EXIF 转正），
                # 因此 embed_width/height 与嵌入器真正使用的尺寸同源。
                metrics=self._measure_image_size(img_bytes, image),
            )
        except Exception as exc:
            if active_embedding_id is not None and active_embedding_lease_token:
                self._mysql.fail_embedding(active_embedding_id, active_embedding_lease_token, str(exc))
            # 同上：封禁/冷却类异常走按域名节流，避免同一原因逐条刷屏；
            # 其余真实异常保持原有 WARNING 粒度不变（它们是逐条有价值的）。
            if isinstance(exc, (HostBlockedError, HostCoolingDownError)):
                self._log_blocked_throttled(exc, index_id=row.index_id)
            else:
                logger.warning("canonical embedding failed index_id=%s: %s", row.index_id, exc)
            raise

    def _reuse_canonical_point(
        self,
        row: ProductImageIndexRow,
        image_url: str,
        content_sha256: str,
        embedding_id: int,
        point_id: int,
        point_data: Optional[dict] = None,
        metrics: Optional[ImageSizeMetrics] = None,
    ) -> bool:
        """复用已存在的 canonical 向量点，并把该行（及同内容的其它行）标记完成。

        ``metrics`` 只在**本次确实下载并解码过这张图**时才非 None（调用方用
        ``_measure_image_size(img_bytes, image)`` 现算），因此这里不需要、也不会
        额外拉图；为 None 时 SQL 用 COALESCE 保留库里已有值，绝不抹掉。
        """
        assert self._canonical_qdrant is not None
        if point_data is not None:
            point = point_data
        elif self._canonical_dual_write:
            point = self._canonical_qdrant.get_point_data(point_id)
        else:
            payload = self._canonical_qdrant.get_payload(point_id)
            point = None if payload is None else {"payload": payload, "vector": None}
        if not point:
            return False
        payload = point.get("payload") or {}
        if not (
            payload.get("content_sha256") == content_sha256
            and payload.get("model_key") == self._embedding_model_key
            and payload.get("model_version") == self._embedding_model_version
            and payload.get("preprocess_version") == self._embedding_preprocess_version
        ):
            return False
        if self._canonical_dual_write:
            vector = point.get("vector")
            if not isinstance(vector, list) or not vector:
                return False
            self._dual_write_legacy_references(
                content_sha256,
                vector,
                current_row=row,
                current_image_url=image_url,
            )
        attached = self._mysql.attach_embedding_to_indexes(
            [row.index_id], content_sha256, embedding_id, metrics
        )
        if attached < 1:
            return False
        self._mysql.attach_embedding_to_matching_content(
            content_sha256, embedding_id, metrics=metrics
        )
        return True

    def _flush_canonical_batch(self, batch: list[CanonicalPreparedItem]) -> int:
        if not batch:
            return 0
        if self._mysql.renew_sync_task_leases(
            [item.task for item in batch], self._embedding_claim_lease_seconds
        ) != len(batch):
            for item in batch:
                self._fail_canonical_task(
                    item.task,
                    "sync task lease expired before embedding",
                    category="lease",
                )
            return 0
        if self._mysql.renew_embedding_leases(
            [(item.embedding_id, item.lease_token) for item in batch],
            self._embedding_claim_lease_seconds,
        ) != len(batch):
            for item in batch:
                self._fail_canonical_task(
                    item.task,
                    "embedding lease expired before embedding",
                    category="lease",
                )
            return 0
        batch_started_at = time.monotonic()
        embedding_started_at = batch_started_at
        try:
            self._image_rate_limiter.acquire(len(batch))
            vectors = self._embedder.embed_pils([item.image for item in batch])
            if len(vectors) != len(batch):
                raise RuntimeError(f"embedding batch size mismatch: {len(vectors)} != {len(batch)}")
        except Exception as batch_exc:
            logger.warning("canonical batch embedding failed; falling back to single items: %s", batch_exc)
            vectors = []
            for item in batch:
                try:
                    vectors.append(self._embedder.embed_pil(item.image))
                except Exception as exc:
                    self._mysql.fail_embedding(item.embedding_id, item.lease_token, str(exc))
                    self._fail_canonical_task(
                        item.task, f"embedding failed: {exc}", category="embedding"
                    )
                    vectors.append([])

        valid = [(item, vector) for item, vector in zip(batch, vectors) if vector]
        embedding_seconds = time.monotonic() - embedding_started_at
        self._record_stage_seconds("embedding", embedding_seconds)
        if not valid:
            return 0
        if self._mysql.renew_sync_task_leases(
            [item.task for item, _vector in valid], self._embedding_claim_lease_seconds
        ) != len(valid):
            for item, _vector in valid:
                self._fail_canonical_task(
                    item.task,
                    "sync task lease expired before Qdrant upsert",
                    category="lease",
                )
            return 0
        if self._mysql.renew_embedding_leases(
            [(item.embedding_id, item.lease_token) for item, _vector in valid],
            self._embedding_claim_lease_seconds,
        ) != len(valid):
            for item, _vector in valid:
                self._fail_canonical_task(
                    item.task,
                    "embedding lease expired before Qdrant upsert",
                    category="lease",
                )
            return 0
        assert self._canonical_qdrant is not None
        qdrant_started_at = time.monotonic()
        try:
            self._canonical_qdrant.upsert_points(
                [
                    (
                        item.embedding_id,
                        vector,
                        {
                            "content_sha256": item.content_sha256,
                            "embedding_id": item.embedding_id,
                            "model_key": self._embedding_model_key,
                            "model_version": self._embedding_model_version,
                            "preprocess_version": self._embedding_preprocess_version,
                            "vector_dim": len(vector),
                        },
                    )
                    for item, vector in valid
                ]
            )
            if self._canonical_dual_write:
                for item, vector in valid:
                    self._dual_write_legacy_references(
                        item.content_sha256,
                        vector,
                        current_row=item.row,
                        current_image_url=item.image_url,
                    )
        except Exception as exc:
            for item, _vector in valid:
                self._mysql.fail_embedding(item.embedding_id, item.lease_token, str(exc))
                self._fail_canonical_task(
                    item.task, f"qdrant upsert failed: {exc}", category="qdrant"
                )
            return 0
        finally:
            qdrant_seconds = time.monotonic() - qdrant_started_at
            self._record_stage_seconds("qdrant", qdrant_seconds)

        finalize_started_at = time.monotonic()
        completed_items: list[CanonicalPreparedItem] = []
        try:
            try:
                # 每项多带一个 ``metrics``：把「本次取图/解码时顺带量到的图片大小」
                # 与「标记该行同步完成」放进同一条 UPDATE，所以 canonical 分支
                # 也会落 image_bytes/image_width/image_height/embed_width/
                # embed_height/embed_max_pixels（此前这里完全没有写这几列，
                # 正是管理端「每张图多少 KB」一直是 0 的原因）。
                self._mysql.complete_embeddings_and_attach_indexes_batch(
                    [
                        (
                            item.embedding_id,
                            item.lease_token,
                            int(item.row.index_id),
                            item.content_sha256,
                            item.metrics,
                        )
                        for item, _vector in valid
                    ]
                )
            except Exception as exc:
                for item, _vector in valid:
                    self._fail_canonical_task(
                        item.task,
                        f"embedding batch finalize failed: {exc}",
                        category="mysql_finalize",
                    )
                return 0

            for item, _vector in valid:
                try:
                    # 同 content_sha256 的其它引用行是**同一张图**，字节数与宽高
                    # 完全一致，因此把同一份 metrics 顺带写下去（同样不额外拉图）。
                    self._mysql.attach_embedding_to_matching_content(
                        item.content_sha256, item.embedding_id, metrics=item.metrics
                    )
                    completed_items.append(item)
                except Exception as exc:
                    self._fail_canonical_task(
                        item.task,
                        f"embedding matching-content finalize failed: {exc}",
                        category="mysql_finalize",
                    )

            try:
                self._mysql.complete_sync_tasks_batch(
                    [item.task for item in completed_items]
                )
            except Exception as exc:
                for item in completed_items:
                    self._fail_canonical_task(
                        item.task,
                        f"sync task batch finalize failed: {exc}",
                        category="mysql_finalize",
                    )
                completed_items = []
        finally:
            self._record_stage_seconds(
                "mysql_finalize", time.monotonic() - finalize_started_at
            )

        completed_index_ids = [int(item.row.index_id) for item in completed_items]
        if completed_index_ids:
            self._mysql.sync_incremental_stats(completed_index_ids)
        self._sync_completed_search_stat_associations(completed_index_ids)
        logger.info(
            "canonical batch: requested=%s vectors=%s completed=%s embed_seconds=%.3f qdrant_seconds=%.3f total_seconds=%.3f",
            len(batch),
            len(valid),
            len(completed_items),
            embedding_seconds,
            qdrant_seconds,
            time.monotonic() - batch_started_at,
        )
        return len(completed_items)

    def _sync_completed_search_stat_associations(
        self, index_ids: list[int]
    ) -> None:
        if self._search_stat_admin is None or not index_ids:
            return
        unique_index_ids = sorted({int(value) for value in index_ids})
        try:
            rows = self._mysql.fetch_product_image_index_rows(unique_index_ids)
            documents = []
            for row in rows:
                if int(row.embedding_status or 0) != 1 or row.embedding_id is None:
                    continue
                documents.append({
                    "index_id": int(row.index_id),
                    "product_id": int(row.product_id),
                    "doc_id": int(row.doc_id),
                    "owner_user_id": int(row.owner_user_id),
                    "source_type": int(
                        row.source_type if row.source_type is not None else 9
                    ),
                    "role": int(row.role or 0),
                    "sort_num": int(row.sort_num or 0),
                    "product_deleted": 0,
                    "doc_deleted": int(row.doc_deleted or 0),
                    "is_video": int(is_video_row(row)),
                    "storage_type": int(row.storage_type or 0),
                    "ext": row.ext,
                    "mime_type": row.mime_type,
                    "local_key": row.local_key,
                    "cos_key": row.cos_key,
                    "oss_key": row.oss_key,
                    "content_sha256": row.content_sha256,
                    "embedding_id": int(row.embedding_id),
                    "qdrant_point_id": str(row.embedding_id),
                    "index_update_time": row.index_update_time,
                    "product_update_time": row.product_update_time,
                    "doc_update_time": row.doc_update_time,
                    "update_time": row.effective_update_time,
                })
            if not documents:
                return
            synced_at = datetime.now(timezone.utc).isoformat()
            result = self._search_stat_admin.sync_completed_associations(
                self._search_stat_index,
                documents,
                synced_at=synced_at,
            )
            logger.info(
                "search_stat completion sync: updated=%s transitions=%s new=%s",
                result.get("updated", 0),
                result.get("transitions", 0),
                result.get("new_associations", 0),
            )
        except Exception:
            # Vector completion is already durable in MySQL and Qdrant. Do not
            # reopen the task here; log the projection failure for reconciliation.
            logger.exception(
                "search_stat completion sync failed index_ids=%s",
                unique_index_ids[:20],
            )

    def _decode_image(self, img_bytes: bytes) -> Image.Image:
        started_at = time.monotonic()
        try:
            return decode_image_limited(img_bytes, self._image_max_pixels)
        finally:
            self._record_stage_seconds("decode", time.monotonic() - started_at)

    @staticmethod
    def _canonical_payload(row: ProductImageIndexRow, image_url: str) -> dict:
        return {"index_id": row.index_id, "product_id": row.product_id, "doc_id": row.doc_id, "image_url": image_url}

    @staticmethod
    def _legacy_payload(row: ProductImageIndexRow, image_url: str, content_sha256: str) -> dict:
        return {
            "index_id": row.index_id,
            "product_id": row.product_id,
            "doc_id": row.doc_id,
            "role": row.role,
            "sort_num": row.sort_num,
            "product_status": row.product_status,
            "owner_user_id": row.owner_user_id,
            "source_type": row.source_type,
            "sha256": content_sha256,
            "image_url": image_url,
            "doc_valid": True,
        }

    def _dual_write_legacy_references(
        self,
        content_sha256: str,
        vector: list[float],
        current_row: ProductImageIndexRow,
        current_image_url: str,
    ) -> None:
        """Backfill every same-content legacy index before fan-out completes.

        The legacy collection is keyed by index_id, so canonical reuse alone is
        insufficient while Java is still reading `/search/products`.
        """
        after_index_id = 0
        current_written = False
        while True:
            rows = self._mysql.matching_content_rows(
                content_sha256,
                after_index_id=after_index_id,
                limit=500,
            )
            points = []
            for item in rows:
                _source_type, image_url = self._build_image_url(item)
                if item.index_id == current_row.index_id:
                    image_url = current_image_url
                    current_written = True
                if not image_url:
                    continue
                points.append(
                    (
                        item.index_id,
                        vector,
                        self._legacy_payload(item, image_url, content_sha256),
                    )
                )
            if points:
                self._qdrant.upsert_points(points)
            if not rows or len(rows) < 500:
                break
            after_index_id = rows[-1].index_id

        # The current task may not have been inserted into the fact table yet.
        # Dual-write it explicitly so the old query path remains complete during
        # the migration window.
        if not current_written and current_image_url:
            self._qdrant.upsert_points(
                [
                    (
                        current_row.index_id,
                        vector,
                        self._legacy_payload(current_row, current_image_url, content_sha256),
                    )
                ]
            )

    def _mark_synced(
        self,
        row: ProductImageIndexRow,
        metrics: Optional[ImageSizeMetrics] = None,
    ) -> None:
        self._mysql.clear_failure(row.index_id)
        self._mysql.mark_image_synced(row, metrics)

    def _embed_max_embed_pixels(self) -> int:
        """当前生效的向量化像素预算（甲方需求「图片大小优化最低」的核心阈值）。

        直接读 embedder 上的生效值（``IMAGE_MAX_EMBED_PIXELS`` / system_config 覆盖后），
        与 ``embed_pils`` 真正使用的预算同源，避免"采集口径"与"实际缩略"不一致。
        """
        return int(
            getattr(self._embedder, "max_embed_pixels", DEFAULT_IMAGE_MAX_EMBED_PIXELS)
            or DEFAULT_IMAGE_MAX_EMBED_PIXELS
        )

    def _measure_image_size(
        self, img_bytes: Optional[bytes], image: Optional[Image.Image]
    ) -> Optional[ImageSizeMetrics]:
        """用既有下载字节 + 解码结果算图片大小事实（不额外拉图/解码）。"""
        if img_bytes is None or image is None:
            return None
        try:
            return measure_image(
                len(img_bytes),
                getattr(image, "size", None),
                self._embed_max_embed_pixels(),
            )
        except Exception:  # noqa: BLE001 - 采集失败绝不影响同步主流程
            logger.warning("采集图片大小失败（不影响同步）: index_id 未知", exc_info=True)
            return None

    def _mark_invalid(self, row: ProductImageIndexRow) -> None:
        self._mysql.clear_failure(row.index_id)
        self._mysql.mark_image_deleted_or_invalid(row)

    def retry_failed_once(self, batch_size: int) -> Tuple[int, int]:
        rows = list(self._mysql.fetch_failed_product_image_index_batch(batch_size, self._max_item_failures))
        if not rows:
            return 0, 0

        client = httpx.Client(proxy=_image_download_proxy(), timeout=self._timeout, follow_redirects=False)
        try:
            success, retried = self._process_rows(
                client,
                rows,
                is_failure_retry=True,
                update_watermark=False,
            )
        finally:
            client.close()

        return retried, success

    def _prefetch_existing_payloads(
        self, rows: list[ProductImageIndexRow]
    ) -> Optional[dict[int, Optional[dict]]]:
        """一次批量 retrieve 取回本批所有行的 Qdrant payload（消除逐行 get_payload 的 N+1）。

        返回值：
        * ``dict``：``index_id -> payload 或 None``（None=该点不存在，与逐行语义一致）；
        * ``None``：批量读取失败，调用方逐行回退到原 ``get_payload`` 路径。

        与逐行读取的唯一差别是**快照时间**：本批开始时读一次，而不是每行处理到该分支时读一次。
        因此 payload 可能"稍旧"：更旧只会让本行走"重新下载 + 重新推理 + upsert"的保守路径
        （幂等，不会漏同步）；只有在同一批内该点被外部并发改写时才可能出现"旧值判定为可复用"
        而跳过重算，窗口从"单行瞬间"放大到"单批时长"，下一轮事件（图片/文档/商品变更）即自愈，
        且不会删除任何向量。
        """
        point_ids = [int(row.index_id) for row in rows if row.index_id is not None]
        if not point_ids:
            return {}
        try:
            return self._qdrant.get_payloads(point_ids)
        except Exception:
            logger.warning(
                "batch qdrant payload prefetch failed; falling back to per-row retrieve: count=%s",
                len(point_ids),
                exc_info=True,
            )
            return None

    def _process_rows(
        self,
        client: httpx.Client,
        rows: list[ProductImageIndexRow],
        is_failure_retry: bool = False,
        update_watermark: bool = True,
    ) -> Tuple[int, int]:
        processed = 0
        advanced = 0
        last_advanced_time: Optional[datetime] = None
        last_advanced_id: Optional[int] = None
        pending: list[PreparedEmbedItem] = []
        # 本批一次批量 retrieve 取代"每行一次 get_payload"的 N+1：
        # None 表示批量读取失败（Qdrant 不可用/重试耗尽），此时逐行退回原逻辑，
        # 保持"读失败即记录日志并跳出本批、留待下轮重试"的既有语义。
        existing_payloads = self._prefetch_existing_payloads(rows)

        def existing_payload_for(row: ProductImageIndexRow):
            """优先用本批预取的 payload；未预取/主键缺失时退回逐行读取（与改动前一致）。"""
            if existing_payloads is not None and row.index_id is not None:
                return existing_payloads.get(int(row.index_id))
            return self._qdrant.get_payload(point_id=row.index_id)

        def flush_pending() -> Tuple[bool, int, int, Optional[datetime], Optional[int]]:
            if not pending:
                return True, 0, 0, None, None
            try:
                images = [item.image for item in pending]
                self._image_rate_limiter.acquire(len(images))
                vectors = self._embedder.embed_pils(images)
                if len(vectors) != len(pending):
                    raise ValueError(
                        f"embedding batch size mismatch: got {len(vectors)} expected {len(pending)}"
                    )
            except Exception as e:
                logger.warning("batch embedding failed, fallback to single image processing: %s: %s", type(e).__name__, e)
                fallback_items = list(pending)
                pending.clear()
                fallback_processed = 0
                fallback_advanced = 0
                fallback_last_time: Optional[datetime] = None
                fallback_last_id: Optional[int] = None
                for item in fallback_items:
                    ok, advance = self._process_one(client, item.row, is_failure_retry=is_failure_retry)
                    if ok:
                        fallback_processed += 1
                    if advance:
                        fallback_advanced += 1
                        fallback_last_time = item.row.effective_update_time
                        fallback_last_id = item.row.index_id
                    else:
                        return False, fallback_processed, fallback_advanced, fallback_last_time, fallback_last_id
                return True, fallback_processed, fallback_advanced, fallback_last_time, fallback_last_id

            batch_processed = 0
            batch_advanced = 0
            batch_last_time: Optional[datetime] = None
            batch_last_id: Optional[int] = None
            prepared_points: list[tuple[PreparedEmbedItem, list[float], dict]] = []
            for item, vector in zip(pending, vectors):
                payload = dict(item.payload)
                if self._auto_label_enabled and self._auto_label_candidates:
                    try:
                        label, label_score = self._embedder.classify_vector(vector, self._auto_label_candidates)
                        payload["auto_label"] = label
                        payload["auto_label_score"] = label_score
                    except Exception:
                        logger.warning("auto label failed index_id=%s", item.row.index_id)
                prepared_points.append((item, vector, payload))

            try:
                self._qdrant.upsert_points(
                    [(item.row.index_id, vector, payload) for item, vector, payload in prepared_points]
                )
            except Exception:
                logger.exception("batch qdrant upsert failed, fallback to single points: count=%s", len(prepared_points))
                for item, vector, payload in prepared_points:
                    try:
                        self._qdrant.upsert_point(point_id=item.row.index_id, vector=vector, payload=payload)
                    except Exception:
                        logger.exception("retry later: qdrant upsert failed index_id=%s", item.row.index_id)
                        if is_video_row(item.row):
                            self._mark_invalid(item.row)
                            batch_processed += 1
                            batch_advanced += 1
                            batch_last_time = item.row.effective_update_time
                            batch_last_id = item.row.index_id
                            continue
                        pending.clear()
                        return False, batch_processed, batch_advanced, batch_last_time, batch_last_id
                    self._mark_synced(item.row, item.metrics)
                    batch_processed += 1
                    batch_advanced += 1
                    batch_last_time = item.row.effective_update_time
                    batch_last_id = item.row.index_id
                pending.clear()
                return True, batch_processed, batch_advanced, batch_last_time, batch_last_id

            for item, _vector, _payload in prepared_points:
                try:
                    self._mark_synced(item.row, item.metrics)
                except Exception:
                    logger.warning("clear failure failed index_id=%s", item.row.index_id)
                batch_processed += 1
                batch_advanced += 1
                batch_last_time = item.row.effective_update_time
                batch_last_id = item.row.index_id

            pending.clear()
            return True, batch_processed, batch_advanced, batch_last_time, batch_last_id

        def apply_flush_result(result: Tuple[bool, int, int, Optional[datetime], Optional[int]]) -> bool:
            nonlocal processed, advanced, last_advanced_time, last_advanced_id
            ok, batch_processed, batch_advanced, batch_last_time, batch_last_id = result
            processed += batch_processed
            advanced += batch_advanced
            if batch_last_time is not None and batch_last_id is not None:
                last_advanced_time = batch_last_time
                last_advanced_id = batch_last_id
            return ok

        for row in rows:
            source_type, image_url = self._build_image_url(row)
            if source_type == 'OSS':
                doc_valid = True
            else:
                doc_valid = self._is_doc_valid(row)

            payload = {
                "index_id": row.index_id,
                "product_id": row.product_id,
                "doc_id": row.doc_id,
                "role": row.role,
                "sort_num": row.sort_num,
                "product_status": row.product_status,
                "owner_user_id": row.owner_user_id,
                "source_type": row.source_type,
                "storage_type": row.storage_type,
                "local_key": row.local_key,
                "cos_key": row.cos_key,
                "oss_key": row.oss_key,
                "sha256": row.sha256,
                "mime_type": row.mime_type,
                "ext": row.ext,
                "doc_status": row.doc_status,
                "doc_deleted": row.doc_deleted,
                "doc_update_time": row.doc_update_time.isoformat(sep=" ", timespec="seconds"),
                "index_update_time": row.index_update_time.isoformat(sep=" ", timespec="seconds"),
                "update_time": row.effective_update_time.isoformat(sep=" ", timespec="seconds"),
                "image_url": image_url,
                "doc_valid": doc_valid,
            }

            if not doc_valid:
                if pending and not apply_flush_result(flush_pending()):
                    break
                ok, advance = self._process_doc_only(
                    row, payload, existing_payload=existing_payload_for(row)
                )
                if ok:
                    processed += 1
                if advance:
                    advanced += 1
                    last_advanced_time = row.effective_update_time
                    last_advanced_id = row.index_id
                else:
                    break
                continue

            if is_video_path(image_url):
                if pending and not apply_flush_result(flush_pending()):
                    break
                self._mark_invalid(row)
                processed += 1
                advanced += 1
                last_advanced_time = row.effective_update_time
                last_advanced_id = row.index_id
                logger.info("skip video url: index_id=%s url=%s", row.index_id, image_url)
                continue

            if not image_url:
                if pending and not apply_flush_result(flush_pending()):
                    break
                ok, advance = self._record_item_failure(row, "missing_key", "missing image key", is_failure_retry)
                if ok:
                    processed += 1
                if advance:
                    advanced += 1
                    last_advanced_time = row.effective_update_time
                    last_advanced_id = row.index_id
                else:
                    break
                continue

            try:
                existing = existing_payload_for(row)
                if existing and existing.get("sha256") == row.sha256 and existing.get("doc_id") == row.doc_id:
                    if pending and not apply_flush_result(flush_pending()):
                        break
                    self._qdrant.set_payload(point_id=row.index_id, payload=payload)
                    self._mark_synced(row)
                    processed += 1
                    advanced += 1
                    last_advanced_time = row.effective_update_time
                    last_advanced_id = row.index_id
                    continue
            except Exception:
                logger.exception("retry later: qdrant retrieve/set payload failed index_id=%s", row.index_id)
                if pending and not apply_flush_result(flush_pending()):
                    break
                if is_video_row(row):
                    self._mark_invalid(row)
                    processed += 1
                    advanced += 1
                    last_advanced_time = row.effective_update_time
                    last_advanced_id = row.index_id
                    continue
                break

            try:
                img_bytes = self._download_with_retries(client, image_url)
            except httpx.HTTPStatusError as e:
                if pending and not apply_flush_result(flush_pending()):
                    break
                ok, advance = self._record_item_failure(row, "http_status", f"http {e.response.status_code} url={image_url}", is_failure_retry)
                if ok:
                    processed += 1
                if advance:
                    advanced += 1
                    last_advanced_time = row.effective_update_time
                    last_advanced_id = row.index_id
                else:
                    break
                continue
            except httpx.TimeoutException:
                if pending and not apply_flush_result(flush_pending()):
                    break
                ok, advance = self._record_item_failure(row, "download_timeout", f"timeout url={image_url}", is_failure_retry)
                if ok:
                    processed += 1
                if advance:
                    advanced += 1
                    last_advanced_time = row.effective_update_time
                    last_advanced_id = row.index_id
                else:
                    break
                continue
            except NotImageResponseError as e:
                # HTTP 200 但 Content-Type 不是 image/*（典型：CDN 反爬页）。
                # 独立 error_type=not_image：不计入 invalid_image/decode_failed，
                # 且因为压根没有字节返回，这里也不会写入向量库。
                if pending and not apply_flush_result(flush_pending()):
                    break
                ok, advance = self._record_item_failure(row, "not_image", f"{e}", is_failure_retry)
                if ok:
                    processed += 1
                if advance:
                    advanced += 1
                    last_advanced_time = row.effective_update_time
                    last_advanced_id = row.index_id
                else:
                    break
                continue
            except Exception as e:
                if pending and not apply_flush_result(flush_pending()):
                    break
                ok, advance = self._record_item_failure(row, "download_failed", f"{type(e).__name__}: {e} url={image_url}", is_failure_retry)
                if ok:
                    processed += 1
                if advance:
                    advanced += 1
                    last_advanced_time = row.effective_update_time
                    last_advanced_id = row.index_id
                else:
                    break
                continue

            try:
                image = self._decode_image(img_bytes)
            except (UnidentifiedImageError, OSError):
                if pending and not apply_flush_result(flush_pending()):
                    break
                ok, advance = self._record_item_failure(row, "invalid_image", f"invalid image url={image_url}", is_failure_retry)
                if ok:
                    processed += 1
                if advance:
                    advanced += 1
                    last_advanced_time = row.effective_update_time
                    last_advanced_id = row.index_id
                else:
                    break
                continue
            except Exception as e:
                if pending and not apply_flush_result(flush_pending()):
                    break
                ok, advance = self._record_item_failure(row, "decode_failed", f"{type(e).__name__}: {e} url={image_url}", is_failure_retry)
                if ok:
                    processed += 1
                if advance:
                    advanced += 1
                    last_advanced_time = row.effective_update_time
                    last_advanced_id = row.index_id
                else:
                    break
                continue

            pending.append(
                PreparedEmbedItem(
                    row=row,
                    payload=payload,
                    image=image,
                    metrics=self._measure_image_size(img_bytes, image),
                )
            )
            if len(pending) >= self._embed_batch_size:
                if not apply_flush_result(flush_pending()):
                    break

        if pending:
            apply_flush_result(flush_pending())

        if update_watermark and advanced > 0 and last_advanced_time is not None and last_advanced_id is not None:
            self._mysql.set_watermark(last_advanced_time, last_advanced_id)

        return processed, advanced

    def _process_doc_only(
        self,
        row: ProductImageIndexRow,
        payload: dict,
        existing_payload: Any = _PAYLOAD_UNSET,
    ) -> Tuple[bool, bool]:
        try:
            existing = (
                self._qdrant.get_payload(point_id=row.index_id)
                if existing_payload is _PAYLOAD_UNSET
                else existing_payload
            )
            if existing is None:
                self._mark_invalid(row)
                return False, True
            self._qdrant.set_payload(point_id=row.index_id, payload=payload)
        except Exception:
            logger.exception("retry later: qdrant set payload failed index_id=%s", row.index_id)
            if is_video_row(row):
                self._mark_invalid(row)
                return True, True
            return False, False
        self._mark_invalid(row)
        return True, True

    def _build_image_url(self, row: ProductImageIndexRow | SysDocRow) -> Optional[str]:
        key = coalesce_str(row.oss_key)
        if key is not None:
            return "OSS",key
        key = coalesce_str(row.local_key, row.cos_key)
        if key is None:
            return 'LOCAL',None
        path = f"{self._image_path_prefix}{key}"
        return 'LOCAL',join_base_and_path(self._image_base_url, path)

    def _is_doc_valid(self, row: ProductImageIndexRow) -> bool:
        if row.doc_deleted != 0:
            return False
        if row.doc_status != 1:
            return False
        return True

    def _record_item_failure(
        self,
        row: ProductImageIndexRow,
        error_type: str,
        error_message: str,
        is_failure_retry: bool,
    ) -> Tuple[bool, bool]:
        if is_video_row(row):
            self._mark_invalid(row)
            logger.info(
                "video processing failed but marked completed: index_id=%s mime_type=%s ext=%s error_type=%s",
                row.index_id,
                row.mime_type,
                row.ext,
                error_type,
            )
            return True, True

        retry_count = self._mysql.record_failure(
            row,
            error_type=error_type,
            error_message=error_message,
            increment_retry=is_failure_retry,
        )
        self._mysql.mark_image_failed(row, error_type=error_type, error_message=error_message)
        if is_failure_retry:
            if retry_count >= self._max_item_failures:
                logger.warning(
                    "failed item reached retry limit: index_id=%s retry_count=%s error_type=%s error=%s",
                    row.index_id,
                    retry_count,
                    error_type,
                    error_message,
                )
            else:
                logger.warning(
                    "failed item retry later: index_id=%s retry_count=%s/%s error_type=%s error=%s",
                    row.index_id,
                    retry_count,
                    self._max_item_failures,
                    error_type,
                    error_message,
                )
            return False, True

        logger.warning(
            "skip index and record failure: index_id=%s error_type=%s error=%s",
            row.index_id,
            error_type,
            error_message,
        )
        return False, True

    def _process_one(self, client: httpx.Client, row: ProductImageIndexRow, is_failure_retry: bool = False) -> Tuple[bool, bool]:
        source_type, image_url = self._build_image_url(row)
        if source_type == 'OSS':
            doc_valid= True
        else:
            doc_valid = self._is_doc_valid(row)
        payload = {
            "index_id": row.index_id,
            "product_id": row.product_id,
            "doc_id": row.doc_id,
            "role": row.role,
            "sort_num": row.sort_num,
            "product_status": row.product_status,
            "owner_user_id": row.owner_user_id,
            "source_type": row.source_type,
            "storage_type": row.storage_type,
            "local_key": row.local_key,
            "cos_key": row.cos_key,
            "oss_key": row.oss_key,
            "sha256": row.sha256,
            "mime_type": row.mime_type,
            "ext": row.ext,
            "doc_status": row.doc_status,
            "doc_deleted": row.doc_deleted,
            "doc_update_time": row.doc_update_time.isoformat(sep=" ", timespec="seconds"),
            "index_update_time": row.index_update_time.isoformat(sep=" ", timespec="seconds"),
            "update_time": row.effective_update_time.isoformat(sep=" ", timespec="seconds"),
            "image_url": image_url,
            "doc_valid": doc_valid,
        }
        if not doc_valid:
            try:
                existing = self._qdrant.get_payload(point_id=row.index_id)
                if existing is None:
                    self._mark_invalid(row)
                    return False, True
                self._qdrant.set_payload(point_id=row.index_id, payload=payload)
            except Exception:
                logger.exception("retry later: qdrant set payload failed index_id=%s", row.index_id)
                if is_video_row(row):
                    self._mark_invalid(row)
                    return True, True
                return False, False
            self._mark_invalid(row)
            return True, True

        if not image_url:
            logger.warning("skip index: missing key index_id=%s doc_id=%s", row.index_id, row.doc_id)
            return self._record_item_failure(row, "missing_key", "missing image key", is_failure_retry)

        try:
            existing = self._qdrant.get_payload(point_id=row.index_id)
            if existing and existing.get("sha256") == row.sha256 and existing.get("doc_id") == row.doc_id:
                self._qdrant.set_payload(point_id=row.index_id, payload=payload)
                self._mark_synced(row)
                return True, True
        except Exception:
            logger.exception("retry later: qdrant retrieve/set payload failed index_id=%s", row.index_id)
            if is_video_row(row):
                self._mark_invalid(row)
                return True, True
            return False, False

        try:
            img_bytes = self._download_with_retries(client, image_url)
        except httpx.HTTPStatusError as e:
            status = e.response.status_code
            return self._record_item_failure(row, "http_status", f"http {status} url={image_url}", is_failure_retry)
        except httpx.TimeoutException:
            return self._record_item_failure(row, "download_timeout", f"timeout url={image_url}", is_failure_retry)
        except NotImageResponseError as e:
            # HTTP 200 但 Content-Type 不是 image/*（典型：CDN 反爬页）：单列 not_image，
            # 不混进 decode/invalid_image；没有字节返回 ⇒ 不会写入向量库。
            return self._record_item_failure(row, "not_image", f"{e}", is_failure_retry)
        except Exception as e:
            return self._record_item_failure(row, "download_failed", f"{type(e).__name__}: {e} url={image_url}", is_failure_retry)

        try:
            image = self._decode_image(img_bytes)
        except (UnidentifiedImageError, OSError):
            return self._record_item_failure(row, "invalid_image", f"invalid image url={image_url}", is_failure_retry)
        except Exception as e:
            return self._record_item_failure(row, "decode_failed", f"{type(e).__name__}: {e} url={image_url}", is_failure_retry)

        try:
            vector = self._embedder.embed_pil(image)
        except Exception as e:
            return self._record_item_failure(row, "embed_failed", f"{type(e).__name__}: {e}", is_failure_retry)

        if self._auto_label_enabled and self._auto_label_candidates:
            try:
                label, label_score = self._embedder.classify_vector(vector, self._auto_label_candidates)
                payload["auto_label"] = label
                payload["auto_label_score"] = label_score
            except Exception:
                logger.warning("auto label failed index_id=%s", row.index_id)

        try:
            self._qdrant.upsert_point(point_id=row.index_id, vector=vector, payload=payload)
        except Exception:
            logger.exception("retry later: qdrant upsert failed index_id=%s", row.index_id)
            if is_video_row(row):
                self._mark_invalid(row)
                return True, True
            return False, False

        self._mark_synced(row, self._measure_image_size(img_bytes, image))
        return True, True

    def _download_with_retries(self, client: httpx.Client, url: str) -> bytes:
        """下载一张图片（带重试 + 域名熔断）。

        输入：
            client  httpx 客户端（超时/代理已在构造时指定）
            url     图片地址（已经过 _validate_download_url 的域名白名单校验）
        输出：图片字节。

        可能抛出：
            HostCoolingDownError   该域名仍在冷却期，**本次一个请求都没发**；
            HostBlockedError       源站明确拒绝（403/429/567 或 EdgeOne 拦截头），
                                   已把该域名置入冷却，调用方应把任务退回队列；
            NotImageResponseError  200 但内容不是图片（CDN 反爬页），不重试；
            其它异常               按原逻辑重试 HTTP_MAX_RETRIES 次后抛出。

        2026-11-01 两处改动（细节见 app/host_circuit.py）：
        1. 删掉 ``Cache-Control: no-cache`` / ``Pragma: no-cache``：这两个头等于要求 CDN
           每次都回源，对已经被风控盯上的出口 IP 只会加分；取图不需要强制刷新缓存。
        2. 封禁类响应不再重试、不再算作普通失败，而是触发**域名级冷却**——继续重试只会
           加深封锁（实测 20 小时 23 万次 567 全部无效）。
        """
        started_at = time.monotonic()
        last_exc: Optional[Exception] = None
        host = host_of(url)
        # 冷却期内直接放弃：连一次必然失败的往返都不发，任务由调用方退回队列。
        cooling, remaining = self._host_breaker.is_cooling_down(host)
        if cooling:
            raise HostCoolingDownError(host, remaining)
        # 取图请求必须带**浏览器身份**（UA + Referer）：OSS/CDN 反爬会按 UA 判定爬虫，
        # 对非浏览器 UA 返回 HTTP 200 + text/html 的反爬页（伪装成"下载成功"）。
        # UA 来自 IMAGE_DOWNLOAD_USER_AGENT（缺省即代码里的真实浏览器 UA）；
        # Referer 来自 IMAGE_DOWNLOAD_REFERER，为空时由 IMAGE_BASE_URL 站点源推导。
        headers = {
            "User-Agent": self._image_download_user_agent,
            "Accept": "image/avif,image/webp,image/apng,image/svg+xml,image/*,*/*;q=0.8",
            "Accept-Language": "zh-CN,zh;q=0.9,en;q=0.8",
        }
        if self._image_download_referer:
            headers["Referer"] = self._image_download_referer
        try:
            for attempt in range(self._max_retries + 1):
                try:
                    current_url = url
                    for redirect_count in range(4):
                        self._validate_download_url(current_url)
                        with client.stream("GET", current_url, headers=headers) as r:
                            if r.status_code in REDIRECT_STATUS_CODES:
                                location = r.headers.get("location")
                                if not location:
                                    raise ValueError("image redirect is missing location")
                                if redirect_count >= 3:
                                    raise ValueError("too many image redirects")
                                current_url = urljoin(current_url, location)
                                continue
                            r.raise_for_status()
                            # ⚠️ 200 不等于"拿到了图片"：反爬/风控页就是 200 + text/html。
                            # Content-Type 必须是 image/* 才继续读 body；否则读都别读，
                            # 直接抛 NotImageResponseError（独立失败类别 not_image）——
                            # 不返回字节 ⇒ 绝不进解码/向量化/向量库。
                            ensure_image_response_content_type(
                                r.headers.get("content-type"), current_url
                            )
                            content_length = r.headers.get("content-length")
                            if content_length and int(content_length) > self._image_download_max_bytes:
                                raise ValueError("image response exceeds size limit")
                            chunks = []
                            total = 0
                            for chunk in r.iter_bytes():
                                total += len(chunk)
                                if total > self._image_download_max_bytes:
                                    raise ValueError("image response exceeds size limit")
                                chunks.append(chunk)
                            payload = b"".join(chunks)
                            # 成功一次即清空该域名的连败计数：站点恢复后不该继续被我们
                            # 自己的退避表压着（见 HostCircuitBreaker.record_success）。
                            self._host_breaker.record_success(host)
                            return payload
                    raise ValueError("too many image redirects")
                except NotImageResponseError:
                    # 反爬页**不在这里重试**：同一 URL 再取一次只会再拿一次同样的页面，
                    # 只会多烧 CDN 配额（HTTP_MAX_RETRIES=2 → 3 倍请求）。
                    # 条目级重试仍然存在（失败队列 / 任务重试），所以不丢数据。
                    raise
                except httpx.HTTPStatusError as e:
                    # 封禁类响应（403/429/567 或 EdgeOne 拦截）：**立即熔断、不重试**。
                    # 这类失败与"网络抖动"根本不同——源站是明确在拒绝我们，重试没有收益。
                    if self._is_blocked_response(e.response):
                        status_code = int(e.response.status_code) if e.response is not None else 0
                        cooldown = self._host_breaker.record_blocked(host, status_code)
                        logger.warning(
                            "image host blocked, cooling down: host=%s status=%s cooldown=%ss",
                            host,
                            status_code,
                            cooldown,
                        )
                        raise HostBlockedError(host, status_code, cooldown) from e
                    last_exc = e
                    if attempt >= self._max_retries:
                        raise
                    time.sleep(0.5 * (attempt + 1))
                except Exception as e:
                    last_exc = e
                    if attempt >= self._max_retries:
                        raise
                    time.sleep(0.5 * (attempt + 1))
            raise last_exc if last_exc else RuntimeError("download failed")
        finally:
            self._record_stage_seconds("download", time.monotonic() - started_at)

    @staticmethod
    def _is_blocked_response(response: Optional[httpx.Response]) -> bool:
        """该响应是否属于"源站封禁/限流"，需要触发域名熔断。

        输入：httpx.Response（可能为 None，例如连接层异常不带响应）。
        输出：True 表示应先熔断该域名、且不要重试。

        判据（任一命中即算）：
        * 状态码在 BLOCKED_STATUS_CODES（403 / 429 / 567）；
        * ``server`` 响应头里带 EdgeOne 标记 —— 实测 567 的响应头是
          ``server: TencentEdgeOne``，把这条也纳入，可以对端换状态码时仍识别得出来。
        """
        if response is None:
            return False
        if response.status_code in BLOCKED_STATUS_CODES:
            return True
        server = (response.headers.get("server") or "").lower()
        return any(marker in server for marker in BLOCKED_SERVER_MARKERS)

    def _validate_download_url(self, url: str) -> None:
        validate_download_url(url, self._trusted_download_hosts)
