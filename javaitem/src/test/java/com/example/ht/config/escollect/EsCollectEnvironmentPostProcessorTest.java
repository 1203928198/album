package com.example.ht.config.escollect;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link EsCollectEnvironmentPostProcessor#resolveConfig} 的纯逻辑单测。
 *
 * <p><b>为什么不启动 Spring 容器</b>：被测试的决策逻辑（"DB 值 / 显式配置 / 内置默认值"
 * 三者谁优先）不需要数据库、不需要 Spring 上下文。用 {@link StandardEnvironment} 加一个
 * 假的 PropertySource 就足够模拟 yml 里"写了 ES 地址"的场景，测试可以在任何机器上跑。</p>
 *
 * <p><b>覆盖的三条分支</b>（对应 2026-10-24 的修复）：
 * <ol>
 *   <li>DB 有值 → 无条件注入，输出就是 DB 的值（与改动前一致，保护测试/生产）；</li>
 *   <li>DB 空 + yml 有显式值 → 连接参数跳过注入（修复本地连不上 19201 的问题），
 *       但开关类配置仍然注入默认值（保证行为不变）；</li>
 *   <li>DB 空 + yml 也没有 → 全部走内置默认值（与改动前一致）。</li>
 * </ol>
 * </p>
 */
class EsCollectEnvironmentPostProcessorTest {

    /** 构造一个只包含指定键值对的启动环境，模拟 application-local.yml 里的显式配置。 */
    private static StandardEnvironment envWith(Map<String, Object> properties) {
        StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().addFirst(
                new MapPropertySource("testExplicitConfig", properties));
        return environment;
    }

    @Test
    @DisplayName("分支1：DB 有值时输出 DB 的值，且 addFirst 覆盖 yml（生产/测试环境的主路径）")
    void databaseValueWinsOverEverything() {
        Map<String, String> dbValues = new LinkedHashMap<String, String>();
        dbValues.put(EsCollectConfigKeys.ES_URI, "https://es.100xc.top");

        // 即使 yml 里也写了本地地址，DB 有值时应以 DB 为准（这是改动前后都保持的语义）
        StandardEnvironment environment = envWith(Collections.<String, Object>singletonMap(
                "spring.elasticsearch.uris", "http://127.0.0.1:19201"));

        Map<String, Object> resolved = EsCollectEnvironmentPostProcessor.resolveConfig(environment, dbValues);

        assertEquals("https://es.100xc.top", resolved.get("spring.elasticsearch.uris"),
                "DB 有值时 spring.elasticsearch.uris 必须是 DB 的值");
        assertEquals("https://es.100xc.top", resolved.get("image-search.elasticsearch-url"),
                "同一条 DB 配置要同时注入两条链路的 key");
    }

    @Test
    @DisplayName("分支2a：DB 空但 yml 写了 ES 地址 → 连接参数不被内置默认值覆盖（本次修复的 bug）")
    void explicitConnectionConfigIsNotOverwrittenWhenDatabaseEmpty() {
        // 模拟本地：system_config 第 17 组是空表
        Map<String, String> dbValues = new LinkedHashMap<String, String>();

        Map<String, Object> properties = new LinkedHashMap<String, Object>();
        properties.put("spring.elasticsearch.uris", "http://127.0.0.1:19201");
        properties.put("image-search.elasticsearch-url", "http://127.0.0.1:19201");
        StandardEnvironment environment = envWith(properties);

        Map<String, Object> resolved = EsCollectEnvironmentPostProcessor.resolveConfig(environment, dbValues);

        // 跳过注入 = 结果里没有这个 key，Environment 中原有的 yml 值自然生效
        assertFalse(resolved.containsKey("spring.elasticsearch.uris"),
                "DB 为空且 yml 已配置时，不应再用内置默认值 localhost:9200 覆盖");
        assertFalse(resolved.containsKey("image-search.elasticsearch-url"),
                "搜图链路的 ES 地址同样不应被覆盖");
    }

    @Test
    @DisplayName("分支2b：DB 空 + yml 有地址时，开关类配置仍然注默认值（保证测试/生产行为不变）")
    void switchKeysKeepOldBehaviourEvenWithExplicitConfig() {
        Map<String, String> dbValues = new LinkedHashMap<String, String>();

        Map<String, Object> properties = new LinkedHashMap<String, Object>();
        properties.put("spring.elasticsearch.uris", "http://127.0.0.1:19201");
        // 模拟 application.yml 里的预留占位：feature.canal.enabled: true
        properties.put("feature.canal.enabled", "true");
        StandardEnvironment environment = envWith(properties);

        Map<String, Object> resolved = EsCollectEnvironmentPostProcessor.resolveConfig(environment, dbValues);

        // 开关不在白名单里 → 仍然无条件注入默认值 false，与改动前逐字一致
        assertEquals("false", resolved.get("feature.canal.enabled"),
                "开关类配置不参与\"显式配置优先\"规则，必须保持原语义");
        assertEquals("false", resolved.get("elasticsearch.enabled"),
                "其余 ES 开关同样保持原语义");
    }

    @Test
    @DisplayName("分支3：DB 空 + yml 也没配 → 全部走内置默认值（改动前的容错路径）")
    void emptyDatabaseAndNoExplicitConfigFallsBackToDefaults() {
        Map<String, String> dbValues = new LinkedHashMap<String, String>();
        StandardEnvironment environment = envWith(Collections.<String, Object>emptyMap());

        Map<String, Object> resolved = EsCollectEnvironmentPostProcessor.resolveConfig(environment, dbValues);

        assertEquals("http://localhost:9200", resolved.get("spring.elasticsearch.uris"),
                "完全没配置时应回退到内置默认值，避免启动失败");
        assertEquals("http://localhost:9200", resolved.get("image-search.elasticsearch-url"));
        assertEquals("false", resolved.get("feature.canal.enabled"));
        assertEquals("true", resolved.get("elasticsearch.mysql-fallback-enabled"));
    }

    @Test
    @DisplayName("超时类默认值要归一化成 Duration 文本（5000 → 5000ms）")
    void timeoutValuesAreNormalizedToDurationText() {
        Map<String, String> dbValues = new LinkedHashMap<String, String>();
        StandardEnvironment environment = envWith(Collections.<String, Object>emptyMap());

        Map<String, Object> resolved = EsCollectEnvironmentPostProcessor.resolveConfig(environment, dbValues);

        assertEquals("5000ms", resolved.get("spring.elasticsearch.connection-timeout"));
        assertEquals("30000ms", resolved.get("spring.elasticsearch.socket-timeout"));
    }

    @Test
    @DisplayName("边界：environment 传 null 时等价于\"什么都没配\"，不抛异常")
    void nullEnvironmentIsTreatedAsEmpty() {
        Map<String, String> dbValues = new LinkedHashMap<String, String>();

        Map<String, Object> resolved = EsCollectEnvironmentPostProcessor.resolveConfig(null, dbValues);

        assertEquals("http://localhost:9200", resolved.get("spring.elasticsearch.uris"),
                "null 环境不应导致连接参数丢失");
    }

    @Test
    @DisplayName("边界：dbValues 传 null 时不抛空指针")
    void nullDbValuesIsTreatedAsEmpty() {
        StandardEnvironment environment = envWith(Collections.<String, Object>emptyMap());

        Map<String, Object> resolved = EsCollectEnvironmentPostProcessor.resolveConfig(environment, null);

        assertTrue(resolved.containsKey("spring.elasticsearch.uris"));
        assertEquals("http://localhost:9200", resolved.get("spring.elasticsearch.uris"));
    }
}
