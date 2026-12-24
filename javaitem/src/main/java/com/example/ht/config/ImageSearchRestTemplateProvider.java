package com.example.ht.config;

import com.example.ht.imagesearch.entity.ImageSearchServiceConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * 把「搜图服务超时」真正接到 HTTP 客户端上。
 *
 * <p><b>背景（2026-09-23 只读审计结论）</b>：管理端「搜图服务配置」里的 {@code timeout_ms}
 * （表 {@code image_search_service_config}，实体 {@link ImageSearchServiceConfig}）此前是<b>死配置</b> ——
 * {@code getTimeoutMs()} 只被管理端"测试连接/状态探测"与统计接口读取，
 * 没有任何一处把它传给用户搜图用的 HTTP 客户端；用户搜图固定走启动期建好的
 * {@code imageSearchRestTemplate} Bean（超时来自 yml/env）。于是管理端把 {@code timeout_ms}
 * 从 3000 改成 15000，搜图超时<b>一点不变</b>，且没有任何提示。</p>
 *
 * <p><b>生效优先级（本类实现）</b>：DB {@code image_search_service_config.timeout_ms}
 * &gt; env {@code IMAGE_SEARCH_HTTP_CALL_TIMEOUT_MS}
 * &gt; yml {@code image-search.http-call-timeout-ms}。
 * 中间两级由 {@code application.yml} 的占位符 {@code ${IMAGE_SEARCH_HTTP_CALL_TIMEOUT_MS:...}}
 * 天然折叠成一个已绑定值，因此代码里只需判「DB 有没有给正值」一次。</p>
 *
 * <p><b>为什么按超时值缓存 RestTemplate</b>：OkHttp 的超时是 client 级（不可按调用覆盖），
 * 所以每个不同的超时值需要各自的 {@link RestTemplate}。取值集合实际只有管理端配置的那几个数字，
 * 用 {@link ConcurrentHashMap} 记忆化即可；连接池与 Dispatcher 在各自 client 内独立，
 * 不会因为多一个超时档位而互相抢连接。</p>
 *
 * <p><b>改动可见性</b>：DB 值经 {@code ImageSearchServiceEndpointResolver} 缓存 5s（且管理端
 * 增删改会主动 evict），所以管理端改完 {@code timeout_ms} 最多 5s 后对本类生效，无需重启 Java。</p>
 */
@Component
@Slf4j
public class ImageSearchRestTemplateProvider {

    /** DB 未配置 timeout_ms 时沿用 yml 绑定的值；连 yml 都没有时的兜底。 */
    static final int DEFAULT_CALL_TIMEOUT_MS = 8000;
    private static final int MIN_CALL_TIMEOUT_MS = 500;
    private static final int MAX_CALL_TIMEOUT_MS = 120000;

    private final ImageSearchClientConfig config;
    private final ConcurrentMap<Integer, RestTemplate> templates = new ConcurrentHashMap<>();

    /** 只在生效值发生变化时打一次日志，避免每个请求都刷。 */
    private volatile Integer lastLoggedCallTimeoutMs;

    public ImageSearchRestTemplateProvider(ImageSearchClientConfig config) {
        this.config = config;
    }

    /**
     * 解析本次请求应当使用的「总超时」（毫秒）。
     *
     * @param serviceConfig 当前生效的搜图服务配置（来自 DB；可为 null）
     * @return 生效的 callTimeout 毫秒数，已收敛到 [{@value #MIN_CALL_TIMEOUT_MS},
     *         {@value #MAX_CALL_TIMEOUT_MS}]
     */
    public int resolveCallTimeoutMs(ImageSearchServiceConfig serviceConfig) {
        Integer dbTimeoutMs = serviceConfig == null ? null : serviceConfig.getTimeoutMs();
        int effective;
        String source;
        if (dbTimeoutMs != null && dbTimeoutMs > 0) {
            effective = clamp(dbTimeoutMs);
            source = "db:image_search_service_config.timeout_ms";
        } else {
            Integer bound = config.getHttpCallTimeoutMs();
            effective = clamp(bound == null ? DEFAULT_CALL_TIMEOUT_MS : bound);
            source = "env/yml:IMAGE_SEARCH_HTTP_CALL_TIMEOUT_MS|image-search.http-call-timeout-ms";
        }
        if (!Integer.valueOf(effective).equals(lastLoggedCallTimeoutMs)) {
            lastLoggedCallTimeoutMs = effective;
            log.info("image_search_timeout_effective callTimeoutMs={} source={}", effective, source);
        }
        return effective;
    }

    /**
     * 取按该总超时构造的客户端（记忆化）。
     *
     * @param callTimeoutMs {@code <= 0} 表示「用配置默认值」
     */
    public RestTemplate restTemplate(int callTimeoutMs) {
        int key = callTimeoutMs <= 0 ? resolveCallTimeoutMs(null) : clamp(callTimeoutMs);
        return templates.computeIfAbsent(key, ms -> ImageSearchRestTemplateConfig.build(config, ms));
    }

    private static int clamp(int value) {
        return Math.max(MIN_CALL_TIMEOUT_MS, Math.min(MAX_CALL_TIMEOUT_MS, value));
    }
}
