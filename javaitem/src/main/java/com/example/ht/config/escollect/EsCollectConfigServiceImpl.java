package com.example.ht.config.escollect;

import com.example.ht.canal.CanalEsDeadLetterQueue;
import com.example.ht.canal.CanalEsFallbackStatus;
import com.example.ht.canal.CanalEsSyncMetrics;
import com.example.ht.config.ElasticsearchConfig;
import com.example.ht.product.service.EsFullSyncRunner;
import com.example.ht.config.ElasticsearchRestClientFactory;
import com.example.ht.config.ImageSearchClientConfig;
import com.example.ht.product.service.FullSyncTrigger;
import com.example.ht.productsync.service.EsFullSyncRoundService;
import com.example.ht.newdata.entity.SystemConfig;
import com.example.ht.newdata.service.SystemConfigService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * ES 采集配置读写与健康查询实现。
 *
 * <p><b>零业务改动</b>：本类只读写 system_config 与既有配置 Bean，
 * 不修改 {@code ProductEsServiceImpl}、{@code ProductCanalHandler} 等任何业务类。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EsCollectConfigServiceImpl implements EsCollectConfigService {

    /** 端口探测超时（ms） */
    private static final int PORT_PROBE_TIMEOUT_MS = 3000;

    private final SystemConfigService systemConfigService;
    private final ElasticsearchConfig elasticsearchConfig;
    private final ImageSearchClientConfig imageSearchClientConfig;
    private final CanalEsSyncMetrics canalEsSyncMetrics;
    private final CanalEsFallbackStatus canalEsFallbackStatus;
    private final CanalEsDeadLetterQueue canalEsDeadLetterQueue;
    private final EsFullSyncRunner esFullSyncRunner;
    private final EsFullSyncRoundService roundService;
    private final ObjectMapper objectMapper;

    /** 健康探测用客户端缓存（ES 地址变化时重建，避免每次新建连接池） */
    private volatile RestTemplate healthRestTemplate;
    private volatile String healthRestTemplateKey;

    // ==================== 读取 ====================

    @Override
    public Map<String, Object> getSnapshot() {
        Map<String, String> dbValues = loadDbValues();
        List<Map<String, Object>> params = new ArrayList<>();
        for (EsCollectParam def : EsCollectConfigKeys.PARAMS) {
            params.add(toViewItem(def, dbValues));
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("group", EsCollectConfigKeys.GROUP);
        result.put("params", params);
        return result;
    }

    private Map<String, Object> toViewItem(EsCollectParam def, Map<String, String> dbValues) {
        boolean fromDb = dbValues.containsKey(def.getKey());
        String raw = fromDb ? dbValues.get(def.getKey()) : def.getDefaultValue();

        Map<String, Object> item = new LinkedHashMap<>();
        item.put("key", def.getKey());
        item.put("name", def.getName());
        item.put("type", def.getType());
        item.put("description", def.getDescription());
        item.put("defaultValue", def.getDefaultValue());
        item.put("min", def.getMin());
        item.put("max", def.getMax());
        item.put("group", def.getGroup());
        item.put("restartRequired", def.isRestartRequired());
        item.put("sort", def.getSort());
        item.put("source", fromDb ? "db" : "default");
        if ("password".equals(def.getType())) {
            // 密码只回传掩码，避免明文出现在浏览器与日志
            item.put("value", StringUtils.hasText(raw) ? EsCollectConfigKeys.PASSWORD_MASK : "");
        } else {
            item.put("value", raw == null ? "" : raw);
        }
        return item;
    }

    // ==================== 保存 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> update(Map<String, String> values) {
        if (values == null || values.isEmpty()) {
            return getSnapshot();
        }
        Map<String, SystemConfig> existing = loadDbEntities();
        Map<String, String> applied = new LinkedHashMap<>();

        for (EsCollectParam def : EsCollectConfigKeys.PARAMS) {
            if (!values.containsKey(def.getKey())) {
                continue;
            }
            String newValue = values.get(def.getKey());
            if (newValue == null) {
                continue;
            }
            newValue = newValue.trim();

            if ("password".equals(def.getType())
                    && (newValue.isEmpty() || EsCollectConfigKeys.PASSWORD_MASK.equals(newValue))) {
                continue;
            }
            if ("number".equals(def.getType())) {
                newValue = clampNumber(def, newValue);
            }

            SystemConfig entity = existing.get(def.getKey());
            if (entity == null) {
                entity = new SystemConfig();
                entity.setGroupData(EsCollectConfigKeys.GROUP);
                entity.setConfigKey(def.getKey());
                entity.setName(def.getName());
                entity.setConfigDesc(def.getDescription());
                entity.setConfigValue(newValue);
                systemConfigService.addSystemConfig(entity);
            } else {
                entity.setConfigValue(newValue);
                systemConfigService.updateSystemConfig(entity);
            }
            applied.put(def.getKey(), newValue);
        }

        applyRuntimeSwitches(applied);
        log.info("[es-collect] 配置已保存，生效键: {}", applied.keySet());
        return getSnapshot();
    }

    /**
     * 数值越界收敛到允许区间，非法值回落默认值。
     */
    private String clampNumber(EsCollectParam def, String raw) {
        try {
            long value = Long.parseLong(raw);
            if (def.getMin() != null) {
                value = Math.max(def.getMin(), value);
            }
            if (def.getMax() != null) {
                value = Math.min(def.getMax(), value);
            }
            return String.valueOf(value);
        } catch (NumberFormatException e) {
            log.warn("[es-collect] 配置项 {} 取值非法({})，回落默认值 {}", def.getKey(), raw, def.getDefaultValue());
            return def.getDefaultValue();
        }
    }

    /**
     * 开关类参数同步到运行时 Bean，保存后立即生效。
     *
     * <p>这里只调用既有 {@code ElasticsearchConfig} 的 setter，业务代码无需改动 ——
     * 因为业务类本来就每次读取这些字段。
     * {@code COLLECT_ENABLED} 控制 Canal Handler 的 Bean 注册，无法运行时切换，故不在此处理。
     */
    private void applyRuntimeSwitches(Map<String, String> values) {
        applyBoolean(values, EsCollectConfigKeys.ES_ENABLED, elasticsearchConfig::setEnabled);
        applyBoolean(values, EsCollectConfigKeys.ES_PRODUCT_ENABLED, elasticsearchConfig::setProductEnabled);
        applyBoolean(values, EsCollectConfigKeys.ES_CATEGORY_ENABLED, elasticsearchConfig::setCategoryEnabled);
        applyBoolean(values, EsCollectConfigKeys.ES_FALLBACK_ENABLED, elasticsearchConfig::setMysqlFallbackEnabled);
        applyInteger(values, EsCollectConfigKeys.FULL_SYNC_CONCURRENCY, elasticsearchConfig::setFullSyncConcurrency);
        applyFullSyncSwitch(values);
    }

    /**
     * 全量同步开关（任务开关）：开=后台启动一次全量同步，关=请求停止。
     *
     * <p>执行体复用 {@link EsFullSyncRunner}（与 {@code /product/es-sync/sync-all}、启动自动同步
     * 同一份循环体、同一把分布式锁、同一个进度文件）。停止后已同步进度保留，再次打开从断点续跑。</p>
     *
     * <p><b>自动关闭</b>：一轮（开启 → 关闭）结束后由
     * {@link #autoDisableFullSyncSwitch(EsFullSyncRunner.FullSyncResult)} 把开关回写为 false，
     * 覆盖「跑完 / 手动停止 / 连续错误中断 / 前置条件未满足」全部结束方式。</p>
     */
    private void applyFullSyncSwitch(Map<String, String> values) {
        String raw = values.get(EsCollectConfigKeys.FULL_SYNC_ENABLED);
        if (raw == null) {
            return;
        }
        if (Boolean.parseBoolean(raw.trim())) {
            esFullSyncRunner.start(FullSyncTrigger.SWITCH, this::autoDisableFullSyncSwitch);
        } else {
            esFullSyncRunner.stop();
            // 用户关开关时做一次自愈：若本地已无同步在跑，而 DB 里还残留状态为 running 的轮次
            // （进程被中断时来不及收尾），直接收敛为「进程中断」，避免页面一直显示「同步中」。
            if (!esFullSyncRunner.isRunning()) {
                roundService.markStaleRunningAsInterrupted();
            }
        }
    }

    /**
     * 本轮全量同步结束后自动把「全量同步」开关置回关闭。
     *
     * <p>它表示的是「此刻是否有一轮同步在跑」，跑完就应回到关闭态，
     * 用户下次需要时再打开即可（会从进度文件断点续跑）。</p>
     *
     * <p><b>竞态保护</b>：仅当开关当前仍为开启、且没有新一轮同步正在执行时才回写 ——
     * 覆盖「本轮刚结束、用户紧接着又打开了开关」的场景，避免把新一轮误关掉。</p>
     */
    private void autoDisableFullSyncSwitch(EsFullSyncRunner.FullSyncResult result) {
        try {
            if (!Boolean.parseBoolean(resolveEffective(EsCollectConfigKeys.FULL_SYNC_ENABLED))) {
                log.info("[es-collect] 全量同步开关已是关闭状态，跳过自动关闭");
                return;
            }
            if (esFullSyncRunner.isRunning()) {
                log.info("[es-collect] 检测到新一轮全量同步已启动，跳过自动关闭，避免误关新一轮");
                return;
            }
            persistConfigValue(EsCollectConfigKeys.FULL_SYNC_ENABLED, "false");
            log.info("[es-collect] 本轮全量同步结束（outcome={}），已自动关闭「全量同步」开关",
                    result == null ? "-" : result.getOutcome());
        } catch (Exception e) {
            log.error("[es-collect] 自动关闭「全量同步」开关失败", e);
        }
    }

    /**
     * 写回单个配置项（复用与 {@link #update(Map)} 相同的 SystemConfig 读写方式）。
     * 不存在时按 {@link EsCollectConfigKeys#PARAMS} 的元数据补一条记录。
     */
    private void persistConfigValue(String key, String value) {
        try {
            SystemConfig entity = loadDbEntities().get(key);
            if (entity == null) {
                EsCollectParam def = EsCollectConfigKeys.PARAMS.stream()
                        .filter(param -> key.equals(param.getKey()))
                        .findFirst()
                        .orElse(null);
                entity = new SystemConfig();
                entity.setGroupData(EsCollectConfigKeys.GROUP);
                entity.setConfigKey(key);
                entity.setName(def == null ? key : def.getName());
                entity.setConfigDesc(def == null ? "" : def.getDescription());
                entity.setConfigValue(value);
                systemConfigService.addSystemConfig(entity);
            } else {
                entity.setConfigValue(value);
                systemConfigService.updateSystemConfig(entity);
            }
        } catch (Exception e) {
            log.error("[es-collect] 回写配置项失败, key={}", key, e);
        }
    }

    private void applyBoolean(Map<String, String> values, String key, Consumer<Boolean> setter) {
        String raw = values.get(key);
        if (raw == null) {
            return;
        }
        setter.accept(Boolean.parseBoolean(raw));
    }

    /**
     * 整数类参数同步到运行时 Bean（如全量同步并发段数）。非法值仅告警、不改变现有值。
     */
    private void applyInteger(Map<String, String> values, String key, Consumer<Integer> setter) {
        String raw = values.get(key);
        if (raw == null) {
            return;
        }
        try {
            setter.accept(Integer.parseInt(raw.trim()));
        } catch (NumberFormatException e) {
            log.warn("[es-collect] 配置项 {} 取值非法({})，忽略", key, raw);
        }
    }

    // ==================== 连通性测试 ====================

    @Override
    public Map<String, Object> testConnection() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("es", probeEsCluster());
        result.put("canal", probeCanalPort());
        return result;
    }

    /**
     * 探测 ES 集群：{@code GET /_cluster/health}。
     *
     * <p>目标是运行时生效地址（由 EnvironmentPostProcessor 从 DB 注入），
     * 这样"改 DB 未重启"时能直观看到运行时仍指向旧地址。
     */
    private Map<String, Object> probeEsCluster() {
        Map<String, Object> info = new LinkedHashMap<>();
        String url = imageSearchClientConfig.getElasticsearchUrl();
        String baseUrl = url == null ? "" : url.trim().replaceAll("/+$", "");
        // 运行中地址：启动时由 EnvironmentPostProcessor 从 DB 注入，改库后需重启才会变化
        info.put("url", baseUrl);
        // 已保存地址：DB 中的最新值，供管理端提示"已保存待重启生效"
        String configured = resolveEffective(EsCollectConfigKeys.ES_URI);
        info.put("configuredUrl", configured == null ? "" : configured.trim().replaceAll("/+$", ""));
        long start = System.currentTimeMillis();
        try {
            RestTemplate restTemplate = resolveHealthRestTemplate(baseUrl);
            ResponseEntity<String> response = restTemplate.getForEntity(baseUrl + "/_cluster/health", String.class);
            JsonNode body = objectMapper.readTree(response.getBody() == null ? "{}" : response.getBody());
            String status = body.path("status").asText("");
            info.put("ok", "green".equals(status) || "yellow".equals(status));
            info.put("status", status);
            info.put("clusterName", body.path("cluster_name").asText(""));
            info.put("numberOfNodes", body.path("number_of_nodes").asInt(0));
            info.put("activeShards", body.path("active_shards").asInt(0));
            info.put("unassignedShards", body.path("unassigned_shards").asInt(0));
        } catch (Exception e) {
            info.put("ok", false);
            info.put("status", "unreachable");
            info.put("error", rootMessage(e));
        } finally {
            info.put("responseTimeMs", System.currentTimeMillis() - start);
        }
        return info;
    }

    private RestTemplate resolveHealthRestTemplate(String baseUrl) {
        RestTemplate cached = healthRestTemplate;
        if (cached != null && baseUrl.equals(healthRestTemplateKey)) {
            return cached;
        }
        synchronized (this) {
            if (healthRestTemplate == null || !baseUrl.equals(healthRestTemplateKey)) {
                healthRestTemplate = ElasticsearchRestClientFactory.create(imageSearchClientConfig);
                healthRestTemplateKey = baseUrl;
            }
            return healthRestTemplate;
        }
    }

    /**
     * 探测 Canal 服务端口连通性（Canal 无 HTTP 健康端点，只能做 TCP 探测）。
     */
    private Map<String, Object> probeCanalPort() {
        Map<String, Object> info = new LinkedHashMap<>();
        String server = resolveEffective(EsCollectConfigKeys.CANAL_SERVER);
        info.put("server", server);
        long start = System.currentTimeMillis();
        try {
            String[] parts = server.split(":");
            if (parts.length < 2) {
                throw new IllegalArgumentException("服务地址格式应为 host:port");
            }
            String host = parts[0].trim();
            int port = Integer.parseInt(parts[1].trim());
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(host, port), PORT_PROBE_TIMEOUT_MS);
            }
            info.put("ok", true);
        } catch (Exception e) {
            info.put("ok", false);
            info.put("error", rootMessage(e));
        } finally {
            info.put("responseTimeMs", System.currentTimeMillis() - start);
        }
        return info;
    }

    // ==================== 健康监控 ====================

    @Override
    public Map<String, Object> getHealth() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("es", probeEsCluster());
        result.put("canal", canalMetrics());
        result.put("switches", currentSwitches());
        result.put("updatedAt", System.currentTimeMillis());
        return result;
    }

    /**
     * Canal 采集指标（数据源：{@link CanalEsSyncMetrics}、{@link CanalEsFallbackStatus}）。
     *
     * <p>分四组，回答运维真正关心的四个问题：</p>
     * <ol>
     *     <li><b>链通不通</b>：Canal Server TCP 探测（{@code server}）</li>
     *     <li><b>在不在采</b>：收到事件数 / 最近事件时间 / 最近写入成功时间</li>
     *     <li><b>采得顺不顺</b>：近 60s 成功失败增量、延迟、批量缓冲与死信积压</li>
     *     <li><b>有没有漏</b>：MySQL 与 ES 的{@code watermark}水位差（由兜底巡检每 60s 刷新）</li>
     * </ol>
     *
     * <p>累计值重启清零；多实例部署时为当前实例数据。</p>
     */
    private Map<String, Object> canalMetrics() {
        Map<String, Object> metrics = new LinkedHashMap<>();
        try {
            // 1) Canal Server 连通性：与 ES 集群对称，是判断「为什么全是 0」的第一入口
            metrics.put("server", probeCanalPort());

            // 2) 链路活性：只要业务表有变更就会推进，长期不动说明采集停摆
            long lastEventAt = canalEsSyncMetrics.getLastEventAt();
            long lastFlushAt = canalEsSyncMetrics.getLastFlushSuccessAt();
            metrics.put("eventsReceivedTotal", canalEsSyncMetrics.getEventsReceivedTotal());
            metrics.put("lastEventAt", lastEventAt > 0 ? lastEventAt : null);
            metrics.put("lastEventAgeSeconds", lastEventAt > 0 ? (System.currentTimeMillis() - lastEventAt) / 1000 : null);
            metrics.put("lastFlushAt", lastFlushAt > 0 ? lastFlushAt : null);
            metrics.put("lastFlushAgeSeconds", lastFlushAt > 0 ? (System.currentTimeMillis() - lastFlushAt) / 1000 : null);

            // 3) 吞吐与延迟：窗口增量比累计值更能反映「当前是否正在出问题」
            metrics.put("windowSuccessDelta", canalEsSyncMetrics.getWindowSuccessDelta());
            metrics.put("windowFailureDelta", canalEsSyncMetrics.getWindowFailureDelta());
            metrics.put("successTotal", canalEsSyncMetrics.getSyncSuccessTotal());
            metrics.put("failureTotal", canalEsSyncMetrics.getSyncFailureTotal());
            metrics.put("avgLatencySeconds", canalEsSyncMetrics.getAvgSyncLatencySeconds());
            metrics.put("p95LatencySeconds", canalEsSyncMetrics.getP95SyncLatencySeconds());

            // 4) 积压与失败
            metrics.put("deadLetterSize", safeDeadLetterSize());
            metrics.put("batchBufferSize", canalEsSyncMetrics.getBatchBufferSize());
            metrics.put("discardedTotal", canalEsSyncMetrics.getDeadLetterDiscardedTotal());
            long lastErrorAt = canalEsSyncMetrics.getLastBatchErrorAt();
            metrics.put("lastErrorOperation", canalEsSyncMetrics.getLastBatchErrorOperation());
            metrics.put("lastError", canalEsSyncMetrics.getLastBatchError());
            metrics.put("lastErrorAt", lastErrorAt > 0 ? lastErrorAt : null);

            // 5) 数据水位：直接回答「ES 比 MySQL 落后多少」，事件根本没被收到时也能看出来
            //    纯读取兜底巡检的最近一轮结果，不在接口侧触发巡检，避免改变生产行为
            metrics.put("watermark", canalEsFallbackStatus.snapshot());
        } catch (Exception e) {
            metrics.put("error", rootMessage(e));
        }
        return metrics;
    }

    /**
     * 实时读取死信积压量并顺带刷新 gauge。
     *
     * <p>不用 {@link CanalEsSyncMetrics#getDeadLetterSize()}：那是 {@code CanalEsMonitorTask}
     * 每 60s 才刷新一次的缓存值，启动后首分钟恒为 0，会让面板误报。</p>
     */
    private long safeDeadLetterSize() {
        try {
            Long size = canalEsDeadLetterQueue.size();
            long value = size == null ? 0L : size;
            canalEsSyncMetrics.refreshDeadLetterSize(value);
            return value;
        } catch (Exception e) {
            log.warn("[es-collect] 读取死信队列大小失败，回退到缓存值", e);
            return canalEsSyncMetrics.getDeadLetterSize();
        }
    }

    private Map<String, Object> currentSwitches() {
        Map<String, Object> switches = new LinkedHashMap<>();
        switches.put("esEnabled", elasticsearchConfig.isEnabled());
        switches.put("productEnabled", elasticsearchConfig.isProductEnabled());
        switches.put("categoryEnabled", elasticsearchConfig.isCategoryEnabled());
        switches.put("mysqlFallbackEnabled", elasticsearchConfig.isMysqlFallbackEnabled());
        switches.put("collectEnabled",
                Boolean.parseBoolean(resolveEffective(EsCollectConfigKeys.COLLECT_ENABLED)));
        switches.put("fullSyncEnabled",
                Boolean.parseBoolean(resolveEffective(EsCollectConfigKeys.FULL_SYNC_ENABLED)));
        switches.put("fullSyncRunning", esFullSyncRunner.isRunning());
        // 策略开关：重启时是否自动跑一轮（与上面的任务开关相互独立）
        switches.put("fullSyncOnBoot",
                Boolean.parseBoolean(resolveEffective(EsCollectConfigKeys.FULL_SYNC_ON_BOOT)));
        // 全量同步并发段数（运行时值，供面板展示当前生效并行度）
        switches.put("fullSyncConcurrency", elasticsearchConfig.getFullSyncConcurrency());
        // 运行中进度：running / synced / failed / total / percent
        switches.put("fullSyncProgress", esFullSyncRunner.progressSnapshot());
        return switches;
    }

    // ==================== 数据访问 ====================

    private Map<String, String> loadDbValues() {
        Map<String, String> map = new LinkedHashMap<>();
        for (SystemConfig config : loadDbEntities().values()) {
            map.put(config.getConfigKey(), config.getConfigValue() == null ? "" : config.getConfigValue());
        }
        return map;
    }

    private Map<String, SystemConfig> loadDbEntities() {
        Map<String, SystemConfig> map = new LinkedHashMap<>();
        List<SystemConfig> configs = systemConfigService.getConfigsByGroup(EsCollectConfigKeys.GROUP);
        if (configs != null) {
            for (SystemConfig config : configs) {
                if (StringUtils.hasText(config.getConfigKey())) {
                    map.put(config.getConfigKey(), config);
                }
            }
        }
        return map;
    }

    /** DB 值优先，缺失回退内置默认值 */
    private String resolveEffective(String key) {
        Map<String, String> dbValues = loadDbValues();
        String value = dbValues.get(key);
        if (!StringUtils.hasText(value)) {
            value = EsCollectConfigKeys.DEFAULTS.get(key);
        }
        return value == null ? "" : value;
    }

    private String rootMessage(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }
}
