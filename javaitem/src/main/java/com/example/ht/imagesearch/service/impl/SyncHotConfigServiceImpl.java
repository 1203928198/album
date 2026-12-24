package com.example.ht.imagesearch.service.impl;

import com.example.ht.config.ImageSearchClientConfig;
import com.example.ht.imagesearch.service.SyncHotConfigService;
import com.example.ht.newdata.entity.SystemConfig;
import com.example.ht.newdata.mapper.SystemConfigMapper;
import com.example.ht.newdata.service.SystemConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 搜图同步/统计参数热更服务实现（需求 9-1 后端）。
 *
 * <p>读取完全绕过 {@code SystemConfigService.getConfigValueByKey}（其带 5 分钟缓存切点），
 * 每次经 {@link SystemConfigMapper#findByConfigKey} 直查 {@code system_config}，
 * 因此外部改库（管理端保存或直改 DB）最迟一个 worker 轮询周期即生效，无需重启。
 *
 * <p>键名/分组见 {@link SyncHotConfigService}；全部键落在现有 system_config 表
 * （config_key 全局唯一 uk_config_key），不新增表结构。数值非法（非数字/越界）回退默认并记
 * warn（同键限频每分钟一次，避免 worker 高频轮询刷日志）；越界数值收敛到允许范围
 * （与既有 worker bounded()/Math.max 行为一致）。
 *
 * <p>保存复用 {@link SystemConfigServiceImpl#addSystemConfig}/{@code updateSystemConfig}
 * 公开先例：写后内部 refreshAllConfigCaches，且命中 {@code SystemConfigServiceCacheAspect}
 * 写切点清空通用配置读缓存，保证通用 /admin/system-config 查询视角一致。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SyncHotConfigServiceImpl implements SyncHotConfigService {

    // ==================== 依赖与回退默认（env/yml 仍为兜底，见 application.yml image-search.*） ====================

    private final SystemConfigService systemConfigService;
    private final SystemConfigMapper systemConfigMapper;
    private final ImageSearchClientConfig config;

    /** 商品文档索引重建并发数回退默认（环境变量 image-search.product-rebuild-concurrency，缺省 4） */
    @Value("${image-search.product-rebuild-concurrency:4}")
    private int defaultProductRebuildConcurrency;

    /** 商品文档索引重建轮询间隔回退默认（image-search.product-rebuild-poll-delay-ms，缺省 5000） */
    @Value("${image-search.product-rebuild-poll-delay-ms:5000}")
    private long defaultProductRebuildPollDelayMs;

    /** ES 投影轮询间隔回退默认（image-search.elasticsearch-task-poll-delay-ms，缺省 5000） */
    @Value("${image-search.elasticsearch-task-poll-delay-ms:5000}")
    private long defaultEsProjectionPollDelayMs;

    /** 搜图统计自动刷新开关回退默认（image-search.sync-stats-auto-refresh-enabled，缺省 false：Python 侧默认自行刷新） */
    @Value("${image-search.sync-stats-auto-refresh-enabled:false}")
    private boolean defaultSyncStatsAutoRefreshEnabled;

    /** 搜图统计自动刷新间隔回退默认（image-search.sync-stats-auto-refresh-interval-ms，缺省 300000） */
    @Value("${image-search.sync-stats-auto-refresh-interval-ms:300000}")
    private long defaultSyncStatsAutoRefreshIntervalMs;

    // ==================== 数值窗口（与既有 worker 内部 bounded 保持一致） ====================

    private static final int MIN_BATCH_SIZE = 1;
    private static final int MAX_BATCH_SIZE = 500;
    private static final int MIN_CONCURRENCY = 1;
    private static final int MAX_CONCURRENCY = 32;
    private static final long MIN_POLL_DELAY_MS = 1000L;
    private static final long MAX_POLL_DELAY_MS = 3600000L;
    private static final int MIN_MAX_RETRIES = 1;
    private static final int MAX_MAX_RETRIES = 100;
    private static final long MIN_STATS_INTERVAL_MS = 10000L;
    private static final long MAX_STATS_INTERVAL_MS = 86400000L;

    /** 同键非法值 warn 限频：至少间隔 60s */
    private static final long WARN_THROTTLE_MS = 60_000L;
    private final Map<String, Long> lastWarnAtMillis = new ConcurrentHashMap<>();

    /** 已知参数元数据（顺序即快照展示顺序） */
    private static final List<Meta> KNOWN_PARAMS = new ArrayList<>();

    /**
     * Python 侧（向量服务容器）参数元数据：只有 Python 读，Java 不消费。
     *
     * <p>保存后写 system_config（复用同一套 {@code setSyncParam}）。生效方式分两档：
     * <ul>
     *   <li>标记了 {@code hotReload()} 的键：Python 侧运行期周期（10 秒）重读并热更，
     *       快照 {@code requiresRestart=false}，管理端渲染成"Python 侧 · 热更"；</li>
     *   <li>未标记的键：仅启动时读一次，{@code requiresRestart=true}。</li>
     * </ul>
     * 2026-10-19 起图片阈值 4 项（像素/字节上限）已改为热更，不再需要重建容器。
     */
    private static final List<Meta> PYTHON_PARAMS = new ArrayList<>();

    static {
        KNOWN_PARAMS.add(new Meta(KEY_PRODUCT_REBUILD_BATCH_SIZE, "商品文档索引重建批大小",
                "商品文档索引重建每轮认领并并行处理的任务数（范围 1-500）。", "int", MIN_BATCH_SIZE, MAX_BATCH_SIZE));
        KNOWN_PARAMS.add(new Meta(KEY_PRODUCT_REBUILD_CONCURRENCY, "商品文档索引重建并发数",
                "商品文档索引重建并行工作线程数（范围 1-32，热更后下一轮生效）。", "int", MIN_CONCURRENCY, MAX_CONCURRENCY));
        KNOWN_PARAMS.add(new Meta(KEY_PRODUCT_REBUILD_POLL_DELAY_MS, "商品文档索引重建轮询间隔(ms)",
                "商品文档索引重建两轮轮询最小间隔（范围 1000-3600000）。", "long", MIN_POLL_DELAY_MS, MAX_POLL_DELAY_MS));
        KNOWN_PARAMS.add(new Meta(KEY_PRODUCT_REBUILD_MAX_RETRIES, "商品文档索引重建最大重试次数",
                "商品文档索引重建任务失败重试上限，超过置失败（范围 1-100）。", "int", MIN_MAX_RETRIES, MAX_MAX_RETRIES));
        KNOWN_PARAMS.add(new Meta(KEY_ES_PROJECTION_BATCH_SIZE, "ES 投影批大小",
                "ES 投影每轮认领并处理的投影任务数（范围 1-500）。", "int", MIN_BATCH_SIZE, MAX_BATCH_SIZE));
        KNOWN_PARAMS.add(new Meta(KEY_ES_PROJECTION_POLL_DELAY_MS, "ES 投影轮询间隔(ms)",
                "ES 投影两轮轮询最小间隔（范围 1000-3600000）。", "long", MIN_POLL_DELAY_MS, MAX_POLL_DELAY_MS));
        KNOWN_PARAMS.add(new Meta(KEY_SYNC_STATS_AUTO_REFRESH_ENABLED, "同步统计自动刷新开关",
                "true/false。默认 false（由 Python 侧周期刷新 /stats）；置 true 后本服务按间隔定时触发 Python /stats/refresh 增量刷新。", "boolean", 0, 1));
        KNOWN_PARAMS.add(new Meta(KEY_SYNC_STATS_AUTO_REFRESH_INTERVAL_MS, "同步统计自动刷新间隔(ms)",
                "自动刷新间隔（范围 10000-86400000，缺省 300000）。", "long", MIN_STATS_INTERVAL_MS, MAX_STATS_INTERVAL_MS));

        // ---------------- Python 侧：图片大小优化（甲方需求「搜图同步向量图片大小优化最低」） ----------------
        // 这 5 个键决定"同步向量时用多大的图"，全部由 Python 向量服务消费。
        // 2026-10-19 起全部支持热更：Python 侧 hot-config-refresher 线程每 10 秒重读
        // system_config，同步到 settings / ImageEmbedder / SyncWorker 三处消费方，
        // 保存后无需重建容器（原先只有 sync_images_per_second 是热更的）。
        PYTHON_PARAMS.add(new Meta(KEY_IMAGE_MAX_EMBED_PIXELS, "向量化输入像素上限（图片大小优化）",
                "超过该像素数（宽×高）的原图会先等比缩略再喂 CLIP，降低解码/推理内存与耗时。"
                        + "默认 4,000,000（≈2000×2000，环境变量 IMAGE_MAX_EMBED_PIXELS）。"
                        + "管理端「商品图片明细」的「大小优化」列就是按这个阈值判定是否被缩略。"
                        + "调小=更省内存/更快，但输入更模糊（CLIP 最终只吃 224×224，实测再评估召回率）。"
                        + "保存后最迟 10 秒内生效，无需重建容器。",
                "int", 10_000L, 100_000_000L)
                .pythonSide("IMAGE_MAX_EMBED_PIXELS", "4000000").hotReload());
        PYTHON_PARAMS.add(new Meta(KEY_IMAGE_MAX_PIXELS, "解码像素上限（防解压炸弹）",
                "解码后像素总数超过该值的图直接判为过大并记为失败（不写入向量库）。"
                        + "默认 40,000,000（环境变量 IMAGE_MAX_PIXELS）。保存后最迟 10 秒内生效。",
                "int", 1_000_000L, 1_000_000_000L)
                .pythonSide("IMAGE_MAX_PIXELS", "40000000").hotReload());
        PYTHON_PARAMS.add(new Meta(KEY_IMAGE_DOWNLOAD_MAX_BYTES, "单图下载字节上限",
                "取图时单张图片允许的最大字节数，超过即下载失败（该图同步失败、不产向量）。"
                        + "默认 20MB=20,971,520（环境变量 IMAGE_DOWNLOAD_MAX_BYTES）。保存后最迟 10 秒内生效。",
                "int", 1024L, 536_870_912L)
                .pythonSide("IMAGE_DOWNLOAD_MAX_BYTES", "20971520").hotReload());
        PYTHON_PARAMS.add(new Meta(KEY_IMAGE_UPLOAD_MAX_BYTES, "搜图上传字节上限",
                "小程序/APP 上传查询图允许的最大字节数，超过返回 413。"
                        + "默认 20MB=20,971,520（环境变量 IMAGE_UPLOAD_MAX_BYTES）。保存后最迟 10 秒内生效。",
                "int", 1024L, 536_870_912L)
                .pythonSide("IMAGE_UPLOAD_MAX_BYTES", "20971520").hotReload());
        PYTHON_PARAMS.add(new Meta(KEY_SYNC_IMAGES_PER_SECOND, "同步限速(张/秒)",
                "Worker 单进程令牌桶上限，决定下游取图/推理的节流强度。"
                        + "默认 4（环境变量 SYNC_IMAGES_PER_SECOND）。"
                        + "注意它只是上限：实测 8/s 时真实吞吐常只有 50~57%。",
                "float", 1L, 1000L)
                .pythonSide("SYNC_IMAGES_PER_SECOND", "4").hotReload());
        PYTHON_PARAMS.add(new Meta(KEY_WORKER_INTERVAL_SECONDS, "Worker空闲轮询间隔(秒)",
                "无任务时两轮领取之间的等待时间；保存后所有 Worker 最迟 10 秒内生效。",
                "int", 1L, 3600L).pythonSide("SYNC_INTERVAL_SECONDS", "30").hotReload());
        PYTHON_PARAMS.add(new Meta(KEY_WORKER_BATCH_SIZE, "Worker每轮处理批次",
                "单个 Worker 每轮最多处理的任务数；保存后最迟 10 秒内生效。",
                "int", 1L, 5000L).pythonSide("SYNC_BATCH_SIZE", "200").hotReload());
        PYTHON_PARAMS.add(new Meta(KEY_WORKER_CLAIM_BATCH_SIZE, "Worker每轮领取批次",
                "单个 Worker 每轮从任务表领取的数量；保存后最迟 10 秒内生效。",
                "int", 1L, 5000L).pythonSide("SYNC_TASK_CLAIM_BATCH_SIZE", "200").hotReload());
    }

    // ==================== 商品文档索引重建参数 ====================

    @Override
    public int getProductRebuildBatchSize() {
        return readInt(KEY_PRODUCT_REBUILD_BATCH_SIZE,
                valueOr(config.getProductRebuildBatchSize(), 50), MIN_BATCH_SIZE, MAX_BATCH_SIZE);
    }

    @Override
    public int getProductRebuildConcurrency() {
        return readInt(KEY_PRODUCT_REBUILD_CONCURRENCY,
                defaultProductRebuildConcurrency, MIN_CONCURRENCY, MAX_CONCURRENCY);
    }

    @Override
    public long getProductRebuildPollDelayMs() {
        return readLong(KEY_PRODUCT_REBUILD_POLL_DELAY_MS,
                defaultProductRebuildPollDelayMs, MIN_POLL_DELAY_MS, MAX_POLL_DELAY_MS);
    }

    @Override
    public int getProductRebuildMaxRetries() {
        return readInt(KEY_PRODUCT_REBUILD_MAX_RETRIES,
                valueOr(config.getProductRebuildMaxRetries(), 8), MIN_MAX_RETRIES, MAX_MAX_RETRIES);
    }

    // ==================== ES 投影参数 ====================

    @Override
    public int getEsProjectionBatchSize() {
        return readInt(KEY_ES_PROJECTION_BATCH_SIZE,
                valueOr(config.getElasticsearchTaskBatchSize(), 200), MIN_BATCH_SIZE, MAX_BATCH_SIZE);
    }

    @Override
    public long getEsProjectionPollDelayMs() {
        return readLong(KEY_ES_PROJECTION_POLL_DELAY_MS,
                defaultEsProjectionPollDelayMs, MIN_POLL_DELAY_MS, MAX_POLL_DELAY_MS);
    }

    // ==================== 同步统计自动刷新参数 ====================

    @Override
    public boolean isSyncStatsAutoRefreshEnabled() {
        return readBoolean(KEY_SYNC_STATS_AUTO_REFRESH_ENABLED, defaultSyncStatsAutoRefreshEnabled);
    }

    @Override
    public long getSyncStatsAutoRefreshIntervalMs() {
        return readLong(KEY_SYNC_STATS_AUTO_REFRESH_INTERVAL_MS,
                defaultSyncStatsAutoRefreshIntervalMs, MIN_STATS_INTERVAL_MS, MAX_STATS_INTERVAL_MS);
    }

    // ==================== 保存 ====================

    @Override
    public boolean validateSyncParam(String configKey, String configValue) {
        if (!StringUtils.hasText(configKey) || configValue == null) {
            return false;
        }
        Meta meta = metaOf(configKey.trim());
        return meta != null && isValidValue(meta, configValue);
    }

    @Override
    public boolean setSyncParam(String configKey, String configValue) {
        if (!StringUtils.hasText(configKey) || configValue == null) {
            log.warn("同步热更配置保存参数不完整: key={}, value={}", configKey, configValue);
            return false;
        }
        String key = configKey.trim();
        Meta meta = metaOf(key);
        if (meta == null) {
            // 白名单外一律拒绝：system_config 是全局通用配置表，base_domain / 微信支付
            // v3 key / 短信 SecretKey 都在这张表里。允许透传任意 key，等于把"改搜图
            // 同步参数"的权限放大成"改任意系统配置"。
            log.warn("拒绝保存非白名单同步参数: key={}", key);
            return false;
        }
        String value = configValue.trim();
        if (!isValidValue(meta, value)) {
            // 范围校验必须在服务端做：管理端 el-input-number 的 min/max 只是 UI 约束，
            // 直接 PUT 可绕过。把下载上限写成 1 会让全部图片同步失败，写成 10^12
            // 则等于取消上限（取图无界 → 内存/带宽打满）。
            log.warn("拒绝保存非法同步参数: key={}, value={}, type={}, min={}, max={}",
                    key, configValue, meta.type, meta.min, meta.max);
            return false;
        }
        return upsertSystemConfig(key, value, meta.name, meta.description);
    }

    /**
     * 按参数类型校验取值：boolean 类只认 true/false/1/0/yes/no/on/off，
     * 其余一律按数值解析并要求落在 {@code meta.min..meta.max} 闭区间内。
     * NaN/Infinity 由 {@link Double#isFinite(double)} 挡掉。
     */
    private boolean isValidValue(Meta meta, String raw) {
        if (!StringUtils.hasText(raw)) {
            return false;
        }
        String trimmed = raw.trim();
        if ("boolean".equals(meta.type)) {
            return isBooleanToken(trimmed);
        }
        try {
            double parsed = Double.parseDouble(trimmed);
            if (!Double.isFinite(parsed)) {
                return false;
            }
            return parsed >= meta.min && parsed <= meta.max;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private boolean upsertSystemConfig(String key, String value, String name, String desc) {
        SystemConfig existing = systemConfigMapper.findByConfigKey(key);
        if (existing != null) {
            existing.setConfigValue(value);
            existing.setName(name);
            existing.setConfigDesc(desc);
            existing.setGroupData(CONFIG_GROUP);
            existing.setUpdateTime(LocalDateTime.now());
            // 走既有公开更新方法：命中写缓存失效 AOP 切点并触发 refreshAllConfigCaches
            return systemConfigService.updateSystemConfig(existing);
        }
        SystemConfig created = new SystemConfig();
        created.setGroupData(CONFIG_GROUP);
        created.setName(name);
        created.setConfigKey(key);
        created.setConfigValue(value);
        created.setConfigDesc(desc);
        created.setCreateTime(LocalDateTime.now());
        created.setUpdateTime(LocalDateTime.now());
        // 走既有公开新增方法（内部校验 config_key 不重复后插入并失效缓存）
        return systemConfigService.addSystemConfig(created);
    }

    // ==================== 快照（供管理端 GET /admin/image-search-services/sync/config） ====================

    @Override
    public Map<String, Object> getSnapshot() {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("group", CONFIG_GROUP);
        List<Map<String, Object>> params = new ArrayList<>();
        for (Meta meta : KNOWN_PARAMS) {
            params.add(describeKnown(meta));
        }
        // Python 侧参数（图片大小优化/限速）：保存后需重建容器才生效，故单独一节渲染，
        // 并把 pythonSide/envKey/requiresRestart 一起下发，前端据此显示"需重建容器生效"。
        List<Map<String, Object>> pythonParams = new ArrayList<>();
        for (Meta meta : PYTHON_PARAMS) {
            pythonParams.add(describePythonParam(meta));
        }
        root.put("params", params);
        root.put("pythonParams", pythonParams);
        List<Map<String, Object>> rawRows = new ArrayList<>();
        for (SystemConfig row : systemConfigMapper.findByGroup(CONFIG_GROUP)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("key", row.getConfigKey());
            item.put("name", row.getName());
            item.put("configDesc", row.getConfigDesc());
            item.put("configValue", row.getConfigValue());
            rawRows.add(item);
        }
        root.put("rawRows", rawRows);
        return root;
    }

    /**
     * Python 侧参数条目。
     *
     * <p>{@code value} 只反映 **system_config 里保存了什么**——它不等于"线上正在生效的值"：
     * 热更键由 Python 侧 hot-config-refresher 线程每 10 秒重读一次，非热更键仍只在容器
     * 启动时读一次（见 {@code tu/vector-service/app/runtime_config_overrides.py}），
     * 且 /app 容器内实际 env 也可能与默认值不同。因此这里额外给出：
     * {@code storedValue}（库里的原始值，可空）、{@code defaultValue}（Python 代码默认值）、
     * {@code requiresRestart}（仅非热更键为 true）、{@code envKey}（对应环境变量名）与
     * {@code effectiveNote}，让管理端能如实展示而不冒充"当前生效值"。</p>
     */
    private Map<String, Object> describePythonParam(Meta meta) {
        String raw = readRaw(meta.key);
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("key", meta.key);
        item.put("name", meta.name);
        item.put("description", meta.description);
        item.put("type", meta.type);
        item.put("min", meta.type.equals("int") ? (long) meta.min : meta.min);
        item.put("max", meta.type.equals("int") ? (long) meta.max : meta.max);
        item.put("storedValue", raw);
        item.put("defaultValue", meta.pythonDefault);
        item.put("source", StringUtils.hasText(raw) ? "db" : "default");
        // 只回"存库值"：没存过就留空（前端显示"未配置（Python 代码默认 X）"），
        // 绝不把代码默认值冒充成线上生效值。
        item.put("value", StringUtils.hasText(raw) ? raw : "");
        item.put("pythonSide", true);
        item.put("envKey", meta.envKey);
        item.put("requiresRestart", !meta.hotReload);
        item.put("effectiveNote", meta.hotReload
                ? "Python 侧热更线程每 10 秒同步一次，保存后最迟 10 秒内生效，无需重建容器"
                : "Python 向量服务只在容器启动时读取本值：保存后需重建 Worker/API 容器才生效；"
                + "线上实际生效值取" + meta.envKey + "环境变量或本库值");
        return item;
    }

    private Map<String, Object> describeKnown(Meta meta) {
        String raw = readRaw(meta.key);
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("key", meta.key);
        item.put("name", meta.name);
        item.put("description", meta.description);
        item.put("type", meta.type);
        item.put("min", meta.type.equals("int") ? (int) meta.min : meta.min);
        item.put("max", meta.type.equals("int") ? (int) meta.max : meta.max);
        item.put("storedValue", raw);
        switch (meta.key) {
            case KEY_PRODUCT_REBUILD_BATCH_SIZE:
                fill(item, String.valueOf(valueOr(config.getProductRebuildBatchSize(), 50)),
                        String.valueOf(getProductRebuildBatchSize()), raw, (long) MIN_BATCH_SIZE, (long) MAX_BATCH_SIZE);
                break;
            case KEY_PRODUCT_REBUILD_CONCURRENCY:
                fill(item, String.valueOf(defaultProductRebuildConcurrency),
                        String.valueOf(getProductRebuildConcurrency()), raw, (long) MIN_CONCURRENCY, (long) MAX_CONCURRENCY);
                break;
            case KEY_PRODUCT_REBUILD_POLL_DELAY_MS:
                fill(item, String.valueOf(defaultProductRebuildPollDelayMs),
                        String.valueOf(getProductRebuildPollDelayMs()), raw, MIN_POLL_DELAY_MS, MAX_POLL_DELAY_MS);
                break;
            case KEY_PRODUCT_REBUILD_MAX_RETRIES:
                fill(item, String.valueOf(valueOr(config.getProductRebuildMaxRetries(), 8)),
                        String.valueOf(getProductRebuildMaxRetries()), raw, (long) MIN_MAX_RETRIES, (long) MAX_MAX_RETRIES);
                break;
            case KEY_ES_PROJECTION_BATCH_SIZE:
                fill(item, String.valueOf(valueOr(config.getElasticsearchTaskBatchSize(), 200)),
                        String.valueOf(getEsProjectionBatchSize()), raw, (long) MIN_BATCH_SIZE, (long) MAX_BATCH_SIZE);
                break;
            case KEY_ES_PROJECTION_POLL_DELAY_MS:
                fill(item, String.valueOf(defaultEsProjectionPollDelayMs),
                        String.valueOf(getEsProjectionPollDelayMs()), raw, MIN_POLL_DELAY_MS, MAX_POLL_DELAY_MS);
                break;
            case KEY_SYNC_STATS_AUTO_REFRESH_ENABLED:
                fill(item, String.valueOf(defaultSyncStatsAutoRefreshEnabled),
                        String.valueOf(isSyncStatsAutoRefreshEnabled()), raw, null, null);
                break;
            case KEY_SYNC_STATS_AUTO_REFRESH_INTERVAL_MS:
                fill(item, String.valueOf(defaultSyncStatsAutoRefreshIntervalMs),
                        String.valueOf(getSyncStatsAutoRefreshIntervalMs()), raw, MIN_STATS_INTERVAL_MS, MAX_STATS_INTERVAL_MS);
                break;
            default:
                break;
        }
        return item;
    }

    /** 补 defaultValue/value/source：source=db 表示已配置且数值合法生效，否则 default（回退默认）。 */
    private void fill(Map<String, Object> item, String defaultValue, String effective,
                      String raw, Long min, Long max) {
        item.put("defaultValue", defaultValue);
        item.put("value", effective);
        boolean valid = StringUtils.hasText(raw) && isValidRaw(raw, min, max);
        item.put("source", valid ? "db" : "default");
    }

    private boolean isValidRaw(String raw, Long min, Long max) {
        if (!StringUtils.hasText(raw)) {
            return false;
        }
        String trimmed = raw.trim();
        if (min == null && max == null) {
            return isBooleanToken(trimmed);
        }
        try {
            // 允许小数：Python 侧 key sync_images_per_second 这类键的合法值是浮点（如 8.5）。
            double parsed = Double.parseDouble(trimmed);
            return parsed >= min.doubleValue() && parsed <= max.doubleValue();
        } catch (NumberFormatException e) {
            // boolean 类参数（Meta 的 min/max 是 0/1）允许 true/false 字面量：
            // 否则库里明明存了 true，快照仍因为数值解析失败显示成"使用默认值"。
            return isBooleanToken(trimmed);
        }
    }

    // ==================== 基础读取/解析 ====================

    private String readRaw(String key) {
        SystemConfig row = systemConfigMapper.findByConfigKey(key);
        return row == null ? null : row.getConfigValue();
    }

    private int readInt(String key, int fallback, int min, int max) {
        String raw = readRaw(key);
        if (!StringUtils.hasText(raw)) {
            return clamp(fallback, min, max);
        }
        try {
            return clamp(Integer.parseInt(raw.trim()), min, max);
        } catch (NumberFormatException e) {
            warnInvalid(key, raw);
            return clamp(fallback, min, max);
        }
    }

    private long readLong(String key, long fallback, long min, long max) {
        String raw = readRaw(key);
        if (!StringUtils.hasText(raw)) {
            return clamp(fallback, min, max);
        }
        try {
            return clamp(Long.parseLong(raw.trim()), min, max);
        } catch (NumberFormatException e) {
            warnInvalid(key, raw);
            return clamp(fallback, min, max);
        }
    }

    private boolean readBoolean(String key, boolean fallback) {
        String raw = readRaw(key);
        if (!StringUtils.hasText(raw)) {
            return fallback;
        }
        String value = raw.trim().toLowerCase(java.util.Locale.ROOT);
        if ("true".equals(value) || "1".equals(value) || "yes".equals(value) || "on".equals(value)) {
            return true;
        }
        if ("false".equals(value) || "0".equals(value) || "no".equals(value) || "off".equals(value)) {
            return false;
        }
        warnInvalid(key, raw);
        return fallback;
    }

    private boolean isBooleanToken(String value) {
        String v = value.toLowerCase(java.util.Locale.ROOT);
        return "true".equals(v) || "false".equals(v) || "1".equals(v) || "0".equals(v)
                || "yes".equals(v) || "no".equals(v) || "on".equals(v) || "off".equals(v);
    }

    private void warnInvalid(String key, String raw) {
        long now = System.currentTimeMillis();
        Long last = lastWarnAtMillis.get(key);
        if (last != null && now - last < WARN_THROTTLE_MS) {
            return;
        }
        lastWarnAtMillis.put(key, now);
        log.warn("搜图同步热更配置值非法，已回退默认并记一次 warn(限频): key={}, rawValue={}", key, raw);
    }

    private Meta metaOf(String key) {
        for (Meta meta : KNOWN_PARAMS) {
            if (meta.key.equals(key)) {
                return meta;
            }
        }
        for (Meta meta : PYTHON_PARAMS) {
            if (meta.key.equals(key)) {
                return meta;
            }
        }
        return null;
    }

    private static int valueOr(Integer value, int fallback) {
        return value == null ? fallback : value;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static long clamp(long value, long min, long max) {
        return Math.max(min, Math.min(max, value));
    }

    /** 已知参数元数据 */
    private static final class Meta {
        final String key;
        final String name;
        final String description;
        final String type;
        final long min;
        final long max;
        /** Python 侧参数：对应的环境变量名（Java 侧参数为 null） */
        String envKey;
        /** Python 侧参数的代码默认值字面量（Java 侧参数为 null） */
        String pythonDefault;
        boolean hotReload;

        Meta(String key, String name, String description, String type, long min, long max) {
            this.key = key;
            this.name = name;
            this.description = description;
            this.type = type;
            this.min = min;
            this.max = max;
        }

        /** 标记为 Python 侧参数，并登记环境变量名与代码默认值（是否热更由 {@link #hotReload()} 决定）。 */
        Meta pythonSide(String envKey, String pythonDefault) {
            this.envKey = envKey;
            this.pythonDefault = pythonDefault;
            return this;
        }

        Meta hotReload() {
            this.hotReload = true;
            return this;
        }
    }
}
