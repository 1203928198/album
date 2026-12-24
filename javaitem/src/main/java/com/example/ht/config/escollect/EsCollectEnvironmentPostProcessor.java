package com.example.ht.config.escollect;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 启动时从 system_config(group_data=17) 读取 ES 采集配置并注入 Environment。
 *
 * <p><b>目的</b>：让 yaml 中的 {@code spring.elasticsearch.*}、{@code image-search.elasticsearch-*}、
 * {@code canal.*}、{@code elasticsearch.*}、{@code feature.canal.enabled} 整段可删除，
 * 同时保持业务代码零改动 —— 因为 Spring Boot 自动配置、javatool starter、
 * {@code @ConfigurationProperties}、{@code @ConditionalOnProperty} 全部从 Environment 取值，
 * 注入后它们照常工作，感知不到值已改由 DB 提供。
 *
 * <p><b>统一地址</b>：ES 只有一份连接参数，通过
 * {@link EsCollectConfigKeys#ENV_KEY_MAPPING} 同时注入两条链路的 key。
 *
 * <p><b>容错</b>：数据库不可达或表未初始化时记录警告并回退内置默认值，绝不阻断应用启动。
 *
 * <p><b>2026-10-24 补充</b>：DB 为空时，{@link #CONNECTION_OVERRIDABLE_KEYS} 中的连接参数
 * 若已在 yml / 环境变量中显式配置，则不再被内置默认值覆盖（详见
 * {@link #postProcessEnvironment} 内的注释）。开关类配置不参与该规则，保持原有语义。
 */
public class EsCollectEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    private static final Logger log = LoggerFactory.getLogger(EsCollectEnvironmentPostProcessor.class);

    /** 登录/查询超时（秒）：避免数据库不可达时启动长时间挂起 */
    private static final int LOGIN_TIMEOUT_SECONDS = 5;
    private static final int QUERY_TIMEOUT_SECONDS = 10;

    /**
     * 允许"显式配置优先于内置默认值"的 DB 键集合 —— 只有连接参数。
     *
     * <p><b>为什么要有白名单</b>：本类在 DB 读不到值时用 {@link EsCollectConfigKeys#DEFAULTS}
     * 兜底，并用 {@code addFirst} 把结果放到最高优先级。这会把 yml 里的显式 ES 地址覆盖成
     * {@code http://localhost:9200}，导致本地（DB 空表）永远连不上 19201 的 ES。</p>
     *
     * <p><b>为什么只放这 4 个</b>：地址 / 账号 / 密码 / 超时属于"部署方说了算"的连接参数，
     * yml 里写了具体值就该以 yml 为准；而 {@code es_collect_enabled}、
     * {@code es_collect_es_enabled} 等开关在 yml 里存在"预留占位"（如
     * {@code application.yml} 的 {@code feature.canal.enabled: true}），一旦让它们也
     * "尊重 yml"，就会改变 DB 为空时的开关结论 —— 那不属于本次修复的范围。</p>
     *
     * <p><b>安全性</b>：生产/测试库第 17 组有值（见 {@code V20260917__es_collect_config.sql}），
     * {@code fromDatabase=true} 时该集合完全不参与判断，行为与改动前一致。</p>
     */
    private static final Set<String> CONNECTION_OVERRIDABLE_KEYS = Collections.unmodifiableSet(
            new HashSet<String>(Arrays.asList(
                    EsCollectConfigKeys.ES_URI,
                    EsCollectConfigKeys.ES_USERNAME,
                    EsCollectConfigKeys.ES_PASSWORD,
                    EsCollectConfigKeys.ES_CONN_TIMEOUT_MS,
                    EsCollectConfigKeys.ES_SOCKET_TIMEOUT_MS
            )));

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        Map<String, String> dbValues = Collections.emptyMap();
        boolean loaded = false;
        try {
            dbValues = loadFromDatabase(environment);
            loaded = true;
        } catch (Exception e) {
            log.warn("[es-collect] 从 system_config 读取 ES 采集配置失败，使用内置默认值启动: {}", e.getMessage());
        }

        // 纯逻辑部分抽到静态方法，便于单测直接覆盖三条分支（不连 DB、不起 Spring 容器）
        Map<String, Object> resolved = resolveConfig(environment, dbValues);

        // 置于最高优先级，覆盖 yaml 中残留的同名配置（DB 有值时的原有语义）
        environment.getPropertySources().addFirst(new MapPropertySource("esCollectConfig", resolved));
        log.info("[es-collect] ES 采集配置已注入 Environment（来源={}），共 {} 项",
                loaded ? "system_config" : "内置默认值", resolved.size());
    }

    /**
     * 计算最终要注入 Environment 的配置（纯函数，不触碰数据库、不修改入参）。
     *
     * <p><b>用途</b>：把 {@link #postProcessEnvironment} 里"该不该覆盖"的决策逻辑单独抽出来，
     * 使单测可以脱离 Docker/MySQL 直接断言三种分支。线上行为与内联版本完全一致。</p>
     *
     * <p><b>参数</b>：
     * <ul>
     *   <li>{@code environment} —— 启动早期环境，只读，用于判断某个 key 是否已被
     *       yml / 环境变量显式配置；传 null 表示"什么都没有"（等价于原逻辑）。</li>
     *   <li>{@code dbValues} —— 从 system_config 第 17 组读到的键值对；DB 不可达时传空 Map。</li>
     * </ul>
     *
     * <p><b>返回</b>：key 为 Spring 配置名、value 为最终值的 LinkedHashMap，
     * 顺序与 {@link EsCollectConfigKeys#ENV_KEY_MAPPING} 一致。</p>
     *
     * <p><b>规则</b>（见方法内注释）：DB 优先 → 其次显式配置（仅连接参数） → 最后内置默认值。
     * 连接参数白名单见 {@link #CONNECTION_OVERRIDABLE_KEYS}，开关类配置不参与
     * "显式配置优先"规则，以保持测试/生产语义不变。</p>
     *
     * @param environment 只读的启动环境，可为 null
     * @param dbValues    数据库读到的配置，不能为 null（可为空 Map）
     * @return 需要注入 PropertySource 的键值对
     */
    static Map<String, Object> resolveConfig(ConfigurableEnvironment environment, Map<String, String> dbValues) {
        Map<String, Object> resolved = new LinkedHashMap<>();
        Map<String, String> safeDbValues = dbValues == null ? Collections.<String, String>emptyMap() : dbValues;

        for (Map.Entry<String, List<String>> entry : EsCollectConfigKeys.ENV_KEY_MAPPING.entrySet()) {
            String dbKey = entry.getKey();
            String raw = safeDbValues.get(dbKey);
            if (raw == null || raw.trim().isEmpty()) {
                raw = EsCollectConfigKeys.DEFAULTS.get(dbKey);
            }
            if (raw == null) {
                continue;
            }
            String value = normalizeValue(dbKey, raw);

            /*
             * ------------------------------------------------------------------
             * 2026-10-24 修复：连接参数不再用「内置默认值」覆盖显式的 yml / 环境变量配置
             * ------------------------------------------------------------------
             * 【改动前的行为】
             *   无论 DB 能否读到值，都会把 es_collect_uri 的兜底默认值
             *   http://localhost:9200（见 EsCollectConfigKeys.ES_URI 的 defaultValue）
             *   写入 spring.elasticsearch.uris 与 image-search.elasticsearch-url，
             *   并且整段 PropertySource 用 addFirst 置于最高优先级。
             *
             * 【为什么这是 bug】
             *   本地 13307 库的 system_config 表是空的，loadFromDatabase 成功但读不到值，
             *   于是走 DEFAULTS 兜底 → localhost:9200 被强行注入。
             *   这会把 application-local.yml 里显式写的
             *   spring.elasticsearch.uris=http://127.0.0.1:19201 整个盖掉。
             *   而本机 localhost 优先解析到 IPv6 ::1，ES 8 的 Docker 端口映射只监听
             *   127.0.0.1（IPv4），于是每次健康检查都报
             *   java.net.ConnectException: Connection refused（而非 9200 的 timeout），
             *   且反复 WARN，掩盖真实问题。
             *
             * 【改动后的规则 —— 刻意把范围收窄到"连接参数"】
             *   只有 {@link #CONNECTION_OVERRIDABLE_KEYS} 里列出的 5 个连接参数
             *   （地址 / 账号 / 密码 / 连接超时 / 读取超时）参与下面这条新规则：
             *     - DB 里读到值 → 仍然注入（运维在管理端配置的地址优先级最高，行为不变）；
             *     - DB 没读到、但 Environment 里已有同名 key 的显式值 → 跳过注入，尊重显式配置；
             *     - DB 没读到、Environment 里也没有 → 才用 DEFAULTS 兜底（与原行为一致）。
             *   其余所有键（Canal 连接参数、feature.canal.enabled、elasticsearch.enabled 等开关）
             *   一律走原路径、无条件注入，保证测试/生产的开关语义与改动前逐字一致。
             *
             * 【为什么只收窄到连接参数】
             *   开关类键在各 profile 的 yml 里可能存在"占位值"（例如 application.yml 的
             *   feature.canal.enabled: true 只是预留开关），而 DEFAULTS 是 false。
             *   若让开关也参与"尊重 yml"，就会改变 DB 为空时的开关结论 —— 这是不该由
             *   一次本地修复顺带改掉的行为。连接参数则相反：yml 里写了具体地址，
             *   本来就应当以 yml 为准。
             *
             * 【副作用与边界】
             *   * 生产/测试库 system_config 第 17 组有值（见 V20260917__es_collect_config.sql），
             *     fromDatabase=true，新分支根本不会进入，行为零变化。
             *   * addFirst 仍然保留：DB 有值时优先级与改动前完全一致。
             *   * hasExplicitValue 内部吞掉解析异常（返回 false），最差退化为原行为，不影响启动。
             */
            boolean fromDatabase = safeDbValues.get(dbKey) != null && !safeDbValues.get(dbKey).trim().isEmpty();
            boolean connectionParam = CONNECTION_OVERRIDABLE_KEYS.contains(dbKey);
            for (String envKey : entry.getValue()) {
                if (connectionParam && !fromDatabase && hasExplicitValue(environment, envKey)) {
                    // 本地/部署方已经显式配置了该连接参数，保留其值，不用内置默认值覆盖
                    log.info("[es-collect] 连接参数 {} 已有显式配置，跳过内置默认值 {} 的注入",
                            envKey, value);
                    continue;
                }
                resolved.put(envKey, value);
            }
        }
        return resolved;
    }

    /**
     * 原生 JDBC 读取配置：本阶段 Spring 容器尚未启动，DataSource 不可用。
     */
    private Map<String, String> loadFromDatabase(ConfigurableEnvironment environment) throws Exception {
        String url = environment.getProperty("spring.datasource.url");
        String username = environment.getProperty("spring.datasource.username");
        String password = environment.getProperty("spring.datasource.password");
        String driver = environment.getProperty("spring.datasource.driver-class-name", "com.mysql.cj.jdbc.Driver");
        if (url == null || url.trim().isEmpty()) {
            throw new IllegalStateException("spring.datasource.url 未配置，无法读取 ES 采集配置");
        }

        Class.forName(driver);
        DriverManager.setLoginTimeout(LOGIN_TIMEOUT_SECONDS);

        Map<String, String> result = new LinkedHashMap<>();
        try (Connection connection = DriverManager.getConnection(url, username, password);
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT config_key, config_value FROM system_config WHERE group_data = ?")) {
            statement.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
            statement.setInt(1, EsCollectConfigKeys.GROUP);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    String key = rs.getString("config_key");
                    String value = rs.getString("config_value");
                    if (key != null && !key.trim().isEmpty()) {
                        result.put(key, value == null ? "" : value);
                    }
                }
            }
        }
        return result;
    }

    /**
     * 值归一化：超时类键 DB 存毫秒数字，Spring 需要 Duration 文本。
     *
     * <p>改成 static：{@link #resolveConfig} 是静态方法，需要调用它；
     * 行为与改动前完全一致（只在末尾追加 {@code ms}）。</p>
     */
    private static String normalizeValue(String dbKey, String raw) {
        String value = raw.trim();
        if (EsCollectConfigKeys.ES_CONN_TIMEOUT_MS.equals(dbKey)
                || EsCollectConfigKeys.ES_SOCKET_TIMEOUT_MS.equals(dbKey)) {
            return value + "ms";
        }
        return value;
    }

    /**
     * 判断某个 Spring 配置 key 是否已经被「显式配置」（yml / 环境变量 / 命令行参数）过。
     *
     * <p><b>为什么需要这个方法</b>：本类原本无条件用 {@link EsCollectConfigKeys#DEFAULTS}
     * 兜底并 addFirst 到最高优先级，会把使用方在 application-local.yml 里写的
     * {@code spring.elasticsearch.uris=http://127.0.0.1:19201} 覆盖成默认的
     * {@code http://localhost:9200}，导致本地 ES（Docker 映射在 19201）永远连不上，
     * 健康检查刷 {@code Connection refused}。这个方法用来在兜底前确认"是不是真的没人配"。</p>
     *
     * <p><b>判断口径</b>：{@code environment.getProperty(key)} 返回非空即视为显式配置。
     * {@code application-*.yml} 里像 {@code ${SPRING_ELASTICSEARCH_URIS:http://...}} 这样的
     * 占位符会被 Spring 展开成默认值，因此"yml 里写了带默认值的占位符"也算显式配置 ——
     * 这正是我们要的：yml 写了就用 yml 的，没写才回退到本类的内置默认值。</p>
     *
     * <p><b>边界</b>：只读，不修改 Environment；{@code environment} 为 null（单测场景）或
     * 解析抛异常（如占位符循环引用）时保守返回 false，交由调用方走原有的内置默认值路径，
     * 避免阻断启动。</p>
     *
     * @param environment 启动早期的 ConfigurableEnvironment，可为 null
     * @param key         待检查的配置键，如 {@code spring.elasticsearch.uris}
     * @return true 表示使用方已显式配置该键，不应被内置默认值覆盖
     */
    private static boolean hasExplicitValue(ConfigurableEnvironment environment, String key) {
        if (environment == null) {
            // 单元测试里允许传 null，语义等价于"Environment 里什么都没配"
            return false;
        }
        try {
            String value = environment.getProperty(key);
            return value != null && !value.trim().isEmpty();
        } catch (RuntimeException e) {
            log.debug("[es-collect] 解析配置 {} 失败，按未配置处理: {}", key, e.getMessage());
            return false;
        }
    }

    /**
     * 低优先级：确保 application.yml 已加载（需要读取其中的 datasource 配置）。
     */
    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
