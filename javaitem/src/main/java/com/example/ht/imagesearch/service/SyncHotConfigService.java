package com.example.ht.imagesearch.service;

import java.util.Map;

/**
 * 搜图同步/统计参数热更读取与保存服务（需求 9-1 后端能力）。
 *
 * <p>同步相关参数（商品文档索引重建、ES 投影、同步统计自动刷新）除既有的环境变量
 * {@code image-search.*} 默认值外，还可写入 {@code system_config} 表实现"改库即时生效、
 * 无需重启"：{@link #setSyncParam} 保存，各 {@code getXxx()} 方法在 worker 每次轮询时
 * 按 {@code config_key}（全局唯一 {@code uk_config_key}）直接读取并解析；未配置或数值
 * 非法时回退到现有 env/yml 默认值（见实现内常量注释），非法值记 warn。
 *
 * <p>复用现有 {@code system_config} 键值表（不新增表/字段）；写入沿用
 * {@link com.example.ht.newdata.service.SystemConfigService} 的 add/update 先例，
 * 其写缓存失效 AOP 会在保存后清空 {@code getConfigValueByKey} 的短缓存；
 * 读取则绕过该缓存、每次直查 DB，保证外部改库最迟一个轮询周期内生效。
 *
 * <p>管理端修改界面由 admin-panel 负责（本仓库仅提供读取/保存后端能力），
 * 键的增删与参数含义变更需与本接口及实现同步维护。
 */
public interface SyncHotConfigService {

    /** system_config 分组号：搜图同步/统计动态参数（仅供管理端按分组浏览，读取均按 key） */
    int CONFIG_GROUP = 16;

    // ==================== 商品文档索引重建（供 ImageSearchProductRebuildTaskService） ====================
    String KEY_PRODUCT_REBUILD_BATCH_SIZE = "sync_product_rebuild_batch_size";
    String KEY_PRODUCT_REBUILD_CONCURRENCY = "sync_product_rebuild_concurrency";
    String KEY_PRODUCT_REBUILD_POLL_DELAY_MS = "sync_product_rebuild_poll_delay_ms";
    String KEY_PRODUCT_REBUILD_MAX_RETRIES = "sync_product_rebuild_max_retries";

    // ==================== ES 投影（供 ImageSearchEsProjectionWorker） ====================
    String KEY_ES_PROJECTION_BATCH_SIZE = "sync_es_projection_batch_size";
    String KEY_ES_PROJECTION_POLL_DELAY_MS = "sync_es_projection_poll_delay_ms";

    // ==================== 同步统计自动刷新（将来定时刷 Python /stats 用） ====================
    String KEY_SYNC_STATS_AUTO_REFRESH_ENABLED = "sync_stats_auto_refresh_enabled";
    String KEY_SYNC_STATS_AUTO_REFRESH_INTERVAL_MS = "sync_stats_auto_refresh_interval_ms";

    // ==================== Python 侧（向量服务容器 env/启动读取）：图片大小优化与限速 ====================
    //
    // 甲方需求原文（2026-09-19 第 2 条）：「搜图同步向量图片大小优化最低（目前每个图片同步向量
    // 大小是多少kb）」。这些键**只被 Python 向量服务消费**，Java 不读它们做任何判断，
    // 暴露到管理端只是为了"阈值可配 + 看得见"：
    //   * system_config 里保存的值由 Python 在**进程启动时**读取并覆盖同名 env/默认
    //     （见 tu/vector-service/app/runtime_config_overrides.py），
    //     因此保存后必须**重建 Worker/API 容器**才生效（快照里带 requiresRestart=true）。
    //   * 读接口会带上 pythonSide=true / envKey，供管理端渲染"Python 侧 · 需重建容器生效"标识。

    /** 向量化输入像素上限（图片大小优化的核心阈值；Python 默认 4,000,000 ≈ 2000×2000） */
    String KEY_IMAGE_MAX_EMBED_PIXELS = "sync_image_max_embed_pixels";

    /** 解码像素上限（防解压炸弹；Python 默认 40,000,000） */
    String KEY_IMAGE_MAX_PIXELS = "sync_image_max_pixels";

    /** 单图下载字节上限（超限的图记下载失败；Python 默认 20MB=20,971,520） */
    String KEY_IMAGE_DOWNLOAD_MAX_BYTES = "sync_image_download_max_bytes";

    /** 搜图上传（查询图）字节上限（Python 默认 20MB=20,971,520） */
    String KEY_IMAGE_UPLOAD_MAX_BYTES = "sync_image_upload_max_bytes";

    /** 同步限速（张/秒，单进程令牌桶上限；Python 默认 4.0） */
    String KEY_SYNC_IMAGES_PER_SECOND = "sync_images_per_second";
    String KEY_WORKER_INTERVAL_SECONDS = "sync_interval_seconds";
    String KEY_WORKER_BATCH_SIZE = "sync_batch_size";
    String KEY_WORKER_CLAIM_BATCH_SIZE = "sync_task_claim_batch_size";

    // ==================== 商品文档索引重建参数 ====================

    /** 每轮认领并重建的商品任务数，范围 [1,500]，缺省 env image-search.product-rebuild-batch-size(50) */
    int getProductRebuildBatchSize();

    /** 并行处理线程数，范围 [1,32]，缺省 env image-search.product-rebuild-concurrency(4) */
    int getProductRebuildConcurrency();

    /** 轮询间隔 ms，范围 [1000,3600000]，缺省 env image-search.product-rebuild-poll-delay-ms(5000) */
    long getProductRebuildPollDelayMs();

    /** 失败最大重试次数，范围 [1,100]，缺省 env image-search.product-rebuild-max-retries(8) */
    int getProductRebuildMaxRetries();

    // ==================== ES 投影参数 ====================

    /** 每轮认领的投影任务数，范围 [1,500]，缺省 env image-search.elasticsearch-task-batch-size(200) */
    int getEsProjectionBatchSize();

    /** 轮询间隔 ms，范围 [1000,3600000]，缺省 env image-search.elasticsearch-task-poll-delay-ms(5000) */
    long getEsProjectionPollDelayMs();

    // ==================== 同步统计自动刷新参数 ====================

    /**
     * 是否自动定时刷新搜图统计（向 Python /stats/refresh 发起 incremental 刷新）。
     * 缺省 env image-search.sync-stats-auto-refresh-enabled(false)——默认由 Python 侧自行周期刷新，
     * 仅在管理端显式开启后本服务才会启动定时触发。
     */
    boolean isSyncStatsAutoRefreshEnabled();

    /** 自动刷新间隔 ms，范围 [10000,86400000]，缺省 env image-search.sync-stats-auto-refresh-interval-ms(300000) */
    long getSyncStatsAutoRefreshIntervalMs();

    // ==================== 保存 ====================

    /**
     * 校验一条同步参数是否允许保存：key 必须在已知参数白名单内，value 必须符合该参数的
     * 类型与范围（{@code Meta.min} / {@code Meta.max}）。
     *
     * <p>管理端保存前应先整体校验一遍（见 {@code AdminImageSearchSyncConfigController}），
     * 避免"边校验边写"导致前几项已落库、后面才发现非法值的半生效状态。
     */
    boolean validateSyncParam(String configKey, String configValue);

    /**
     * 保存/更新一条同步参数到 system_config（key 不存在则新增，存在则更新值）。
     *
     * <p><b>只接受白名单内的已知键</b>：{@code system_config} 是全局通用配置表，
     * {@code base_domain}、微信支付密钥、短信 SecretKey 都在同一张表里，若允许透传
     * 任意 key，本接口的权限就被放大成"可改任意系统配置"。键外的写入一律返回 false。
     * 值同样按 {@link #validateSyncParam} 的类型/范围校验，非法值不落库。
     *
     * @return true=保存成功；false=键不在白名单、值非法或写库失败
     */
    boolean setSyncParam(String configKey, String configValue);

    // ==================== 读取快照（供管理端 GET 展示） ====================

    /**
     * 返回全部已知参数的有效值快照 + 该分组下已保存的原始行，
     * 供 admin-panel 管理界面渲染"读取/保存配置"页面使用。
     */
    Map<String, Object> getSnapshot();
}
