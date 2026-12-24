package com.example.ht.config.escollect;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * ES 采集配置的键定义（存储于 system_config，group_data = 17）。
 *
 * <p><b>统一地址</b>：ES 只有一套连接参数，同时供两条链路使用
 * <ul>
 *   <li>{@code spring.elasticsearch.*} —— Spring Data 客户端（商品/分类索引）</li>
 *   <li>{@code image-search.elasticsearch-*} —— 裸 REST 客户端（搜图/统计/动态）</li>
 * </ul>
 * 由 {@link EsCollectEnvironmentPostProcessor} 在启动时把同一份值分别注入两组 key，
 * 因此 yaml 中的对应配置段可整段删除，业务代码零改动。
 *
 * <p><b>生效时机</b>：连接类参数由 Spring/starter 在启动期绑定，修改后需重启；
 * 开关类由 {@code ElasticsearchConfig} 在运行时读取，保存后立即生效。
 */
public final class EsCollectConfigKeys {

    /** system_config 分组号（3/4/5/6/8/9/10/11/12/13/16 已被占用） */
    public static final int GROUP = 17;

    /** 密码脱敏展示值 */
    public static final String PASSWORD_MASK = "******";

    // ==================== ES 连接（两条链路共用） ====================
    public static final String ES_URI = "es_collect_uri";
    public static final String ES_USERNAME = "es_collect_username";
    public static final String ES_PASSWORD = "es_collect_password";
    public static final String ES_CONN_TIMEOUT_MS = "es_collect_conn_timeout_ms";
    public static final String ES_SOCKET_TIMEOUT_MS = "es_collect_socket_timeout_ms";

    // ==================== Canal 采集 ====================
    public static final String CANAL_SERVER = "es_collect_canal_server";
    public static final String CANAL_DESTINATION = "es_collect_canal_destination";
    public static final String CANAL_USERNAME = "es_collect_canal_username";
    public static final String CANAL_PASSWORD = "es_collect_canal_password";
    public static final String CANAL_BATCH_SIZE = "es_collect_canal_batch_size";
    public static final String CANAL_FILTER = "es_collect_canal_filter";

    // ==================== 开关 ====================
    /** 采集总开关：取代原 feature.canal.enabled（控制 Handler 注册，需重启） */
    public static final String COLLECT_ENABLED = "es_collect_enabled";
    /**
     * 全量同步开关（<b>任务开关</b>）：开=后台执行一次全量同步，关=停止（进度保留，再次开启续跑）。
     * 运行时读取，保存即生效；执行体复用 {@code EsFullSyncRunner}。
     *
     * <p>一轮（开启 → 关闭）结束后由系统自动回写为 false，因此它表示的是
     * 「此刻是否有一轮全量同步在跑」，而不是常驻开关。</p>
     */
    public static final String FULL_SYNC_ENABLED = "es_collect_full_sync_enabled";
    /**
     * 启动自动全量同步开关（<b>策略开关</b>）：控制后端 Java 服务重启时是否自动开始一次全量同步。
     *
     * <p>与 {@link #FULL_SYNC_ENABLED} 相互独立：它只决定「重启时要不要跑」，
     * 保存时不触发任何同步动作，也不会被自动关闭。由 {@code ProductEsSyncListener}
     * 在 {@code ApplicationReadyEvent} 从 Environment 读取，故<b>需重启生效</b>。</p>
     */
    public static final String FULL_SYNC_ON_BOOT = "es_collect_full_sync_on_boot";
    /**
     * 全量同步并发段数（<b>性能参数</b>）：将商品 ID 区间切成 N 段并行扫描写入 ES，提速明显。
     * 与「全量同步」任务开关相互独立：保存后立即生效（下一次开启全量同步时读取）。
     * 受数据库 HikariCP 连接池约束，过大会导致连接争抢；默认 2，上限 8。
     */
    public static final String FULL_SYNC_CONCURRENCY = "es_collect_full_sync_concurrency";
    /** ES 查询总开关：取代原 elasticsearch.enabled */
    public static final String ES_ENABLED = "es_collect_es_enabled";
    public static final String ES_PRODUCT_ENABLED = "es_collect_es_product_enabled";
    public static final String ES_CATEGORY_ENABLED = "es_collect_es_category_enabled";
    public static final String ES_FALLBACK_ENABLED = "es_collect_es_fallback_enabled";

    private EsCollectConfigKeys() {
    }

    /** 全部配置项定义（顺序即页面展示顺序） */
    public static final List<EsCollectParam> PARAMS = Collections.unmodifiableList(Arrays.asList(
            // ---- ES 连接 ----
            new EsCollectParam(ES_URI, "ES 服务地址", "string",
                    "两条链路共用的同一个 ES 集群地址，如 http://localhost:9200 或 https://es.100xc.top",
                    "http://localhost:9200", null, null, "connection", true, 1),
            new EsCollectParam(ES_USERNAME, "ES 账号", "string",
                    "ES Basic Auth 账号，无鉴权时留空",
                    "", null, null, "connection", true, 2),
            new EsCollectParam(ES_PASSWORD, "ES 密码", "password",
                    "ES Basic Auth 密码；接口返回掩码，留空表示不修改",
                    "", null, null, "connection", true, 3),
            new EsCollectParam(ES_CONN_TIMEOUT_MS, "连接超时(ms)", "number",
                    "建立 ES 连接的超时时间",
                    "5000", 100, 60000, "connection", true, 4),
            new EsCollectParam(ES_SOCKET_TIMEOUT_MS, "读取超时(ms)", "number",
                    "等待 ES 响应的超时时间",
                    "30000", 100, 300000, "connection", true, 5),

            // ---- Canal 采集 ----
            new EsCollectParam(CANAL_SERVER, "Canal 服务地址", "string",
                    "格式 host:port",
                    "210.16.181.197:11111", null, null, "canal", true, 10),
            new EsCollectParam(CANAL_DESTINATION, "Canal destination", "string",
                    "Canal 实例名",
                    "example", null, null, "canal", true, 11),
            new EsCollectParam(CANAL_USERNAME, "Canal 账号", "string",
                    "无鉴权时留空",
                    "", null, null, "canal", true, 12),
            new EsCollectParam(CANAL_PASSWORD, "Canal 密码", "password",
                    "无鉴权时留空；留空表示不修改",
                    "", null, null, "canal", true, 13),
            new EsCollectParam(CANAL_FILTER, "订阅表 filter", "string",
                    "正则匹配 库名.表名，多个用逗号分隔；user_follow 用于关注变更后秒级刷新粉丝数，"
                            + "shop_stat 用于店铺统计各指标（人气/上新/全部数量/今日动态）秒级刷新",
                    ".*\\.sys_product,.*\\.product_category,.*\\.user_follow,.*\\.shop_stat",
                    null, null, "canal", true, 14),
            new EsCollectParam(CANAL_BATCH_SIZE, "同步批量大小", "number",
                    "单轮从 Canal 拉取的 binlog 事件数",
                    "1000", 1, 10000, "canal", true, 15),

            // ---- 开关 ----
            new EsCollectParam(COLLECT_ENABLED, "启用采集", "bool",
                    "关闭后不再消费 binlog，ES 中的商品/分类数据停止更新。控制 Canal Handler 的 Bean 注册，修改后需重启生效",
                    "false", null, null, "switch", true, 20),
            new EsCollectParam(ES_ENABLED, "ES 查询总开关", "bool",
                    "关闭后商品/分类查询直接走 MySQL，保存后立即生效",
                    "false", null, null, "switch", false, 21),
            new EsCollectParam(ES_PRODUCT_ENABLED, "商品索引", "bool",
                    "商品索引的读写开关，保存后立即生效",
                    "false", null, null, "switch", false, 22),
            new EsCollectParam(ES_CATEGORY_ENABLED, "分类索引", "bool",
                    "分类索引的读写开关，保存后立即生效",
                    "false", null, null, "switch", false, 23),
            new EsCollectParam(ES_FALLBACK_ENABLED, "查询失败降级 MySQL", "bool",
                    "ES 查询异常时是否回落到 MySQL 查询，保存后立即生效",
                    "true", null, null, "switch", false, 24),
            new EsCollectParam(FULL_SYNC_ENABLED, "全量同步", "bool",
                    "开=后台开始全量同步商品到 ES（分批执行，可在进度文件断点续跑）；关=停止，"
                            + "已同步部分保留，再次打开从断点继续。本轮结束（跑完/停止/中断）后系统会自动置回关闭，"
                            + "并在「同步轮次」中生成一份本轮统计。保存后立即生效",
                    "false", null, null, "switch", false, 25),
            new EsCollectParam(FULL_SYNC_ON_BOOT, "重启时自动同步", "bool",
                    "控制后端 Java 服务重启时是否自动开始一次全量同步，与「全量同步」开关相互独立："
                            + "开启后每次重启都会自动跑一轮（同样支持断点续跑）。保存不会立即触发同步，需重启后端才生效",
                    "false", null, null, "switch", true, 26),
            new EsCollectParam(FULL_SYNC_CONCURRENCY, "全量同步并发段数", "number",
                    "将商品 ID 区间切成 N 段并行扫描写入 ES 以加速全量同步。受数据库 HikariCP 连接池约束，"
                            + "过大会导致连接争抢；默认 2，上限 8，test 环境建议保持默认，dev/prod 可按连接池上调",
                    "2", 1, 8, "switch", true, 27)
    ));

    /** key -> 内置默认值 */
    public static final Map<String, String> DEFAULTS;

    static {
        Map<String, String> map = new LinkedHashMap<>();
        for (EsCollectParam param : PARAMS) {
            map.put(param.getKey(), param.getDefaultValue());
        }
        DEFAULTS = Collections.unmodifiableMap(map);
    }

    /**
     * DB 键 -> Environment 键的映射（一对多，实现"一个地址供两条链路使用"）。
     *
     * <p>{@code canal.mode} 不在此列：它是 javatool starter 的技术开关，固定 simple，
     * 不属于运维可改项，保留在 yaml。
     */
    public static final Map<String, List<String>> ENV_KEY_MAPPING;

    static {
        Map<String, List<String>> map = new LinkedHashMap<>();
        // ES 连接：一套值注入两条链路
        map.put(ES_URI, Arrays.asList("spring.elasticsearch.uris", "image-search.elasticsearch-url"));
        map.put(ES_USERNAME, Arrays.asList("spring.elasticsearch.username", "image-search.elasticsearch-username"));
        map.put(ES_PASSWORD, Arrays.asList("spring.elasticsearch.password", "image-search.elasticsearch-password"));
        map.put(ES_CONN_TIMEOUT_MS, Collections.singletonList("spring.elasticsearch.connection-timeout"));
        map.put(ES_SOCKET_TIMEOUT_MS, Collections.singletonList("spring.elasticsearch.socket-timeout"));
        // Canal
        map.put(CANAL_SERVER, Collections.singletonList("canal.server"));
        map.put(CANAL_DESTINATION, Collections.singletonList("canal.destination"));
        map.put(CANAL_USERNAME, Collections.singletonList("canal.username"));
        map.put(CANAL_PASSWORD, Collections.singletonList("canal.password"));
        map.put(CANAL_FILTER, Collections.singletonList("canal.filter"));
        map.put(CANAL_BATCH_SIZE, Collections.singletonList("canal.batch-size"));
        // 开关
        map.put(COLLECT_ENABLED, Collections.singletonList("feature.canal.enabled"));
        map.put(ES_ENABLED, Collections.singletonList("elasticsearch.enabled"));
        map.put(ES_PRODUCT_ENABLED, Collections.singletonList("elasticsearch.product-enabled"));
        map.put(ES_CATEGORY_ENABLED, Collections.singletonList("elasticsearch.category-enabled"));
        map.put(ES_FALLBACK_ENABLED, Collections.singletonList("elasticsearch.mysql-fallback-enabled"));
        // 全量同步开关：无对应的 Spring 原生配置项，注入到自定义 key，
        // 供 ProductEsSyncListener 在 ApplicationReadyEvent（DataSource 可用前）读取
        map.put(FULL_SYNC_ENABLED, Collections.singletonList("es.collect.full-sync-enabled"));
        // 启动自动全量同步开关：同为自定义 key，仅由 ProductEsSyncListener 在启动时读取一次
        map.put(FULL_SYNC_ON_BOOT, Collections.singletonList("es.collect.full-sync-on-boot"));
        // 全量同步并发段数：注入到 elasticsearch.full-sync-concurrency，由 @ConfigurationProperties 绑定
        map.put(FULL_SYNC_CONCURRENCY, Collections.singletonList("elasticsearch.full-sync-concurrency"));
        ENV_KEY_MAPPING = Collections.unmodifiableMap(map);
    }
}
