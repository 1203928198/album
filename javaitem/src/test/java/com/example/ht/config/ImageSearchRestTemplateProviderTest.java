package com.example.ht.config;

import com.example.ht.imagesearch.entity.ImageSearchServiceConfig;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * 验证「搜图超时」的生效优先级：DB {@code timeout_ms} &gt; env/yml。
 *
 * <p>回归的是死配置缺陷：管理端把 {@code image_search_service_config.timeout_ms} 改成任意值，
 * 用户搜图的 HTTP 客户端都必须按新值超时。</p>
 */
class ImageSearchRestTemplateProviderTest {

    private static ImageSearchServiceConfig serviceConfigWithTimeout(Integer timeoutMs) {
        ImageSearchServiceConfig config = new ImageSearchServiceConfig();
        config.setTimeoutMs(timeoutMs);
        return config;
    }

    @Test
    void dbTimeoutWinsOverYmlConfiguredValue() {
        ImageSearchClientConfig bound = new ImageSearchClientConfig();
        bound.setHttpCallTimeoutMs(8000);
        ImageSearchRestTemplateProvider provider = new ImageSearchRestTemplateProvider(bound);

        assertEquals(3000, provider.resolveCallTimeoutMs(serviceConfigWithTimeout(3000)));
        assertEquals(15000, provider.resolveCallTimeoutMs(serviceConfigWithTimeout(15000)));
    }

    @Test
    void fallsBackToEnvYmlValueWhenDbIsAbsentOrNonPositive() {
        ImageSearchClientConfig bound = new ImageSearchClientConfig();
        bound.setHttpCallTimeoutMs(8000);
        ImageSearchRestTemplateProvider provider = new ImageSearchRestTemplateProvider(bound);

        assertEquals(8000, provider.resolveCallTimeoutMs(null));
        assertEquals(8000, provider.resolveCallTimeoutMs(serviceConfigWithTimeout(null)));
        // DB 里的 0 / 负数按"没配"处理，不能变成"立刻超时"
        assertEquals(8000, provider.resolveCallTimeoutMs(serviceConfigWithTimeout(0)));
        assertEquals(8000, provider.resolveCallTimeoutMs(serviceConfigWithTimeout(-1)));
    }

    @Test
    void clampsToSaneRange() {
        ImageSearchClientConfig bound = new ImageSearchClientConfig();
        ImageSearchRestTemplateProvider provider = new ImageSearchRestTemplateProvider(bound);

        // 下限 500ms：防止管理端手滑填 1 把搜图全打成超时
        assertEquals(500, provider.resolveCallTimeoutMs(serviceConfigWithTimeout(1)));
        // 上限 120000ms：防止一个请求把线程池占死
        assertEquals(120000, provider.resolveCallTimeoutMs(serviceConfigWithTimeout(999999)));
    }

    @Test
    void memoizesOneClientPerTimeoutValueAndKeepsDistinctTimeouts() {
        ImageSearchClientConfig bound = new ImageSearchClientConfig();
        ImageSearchRestTemplateProvider provider = new ImageSearchRestTemplateProvider(bound);

        RestTemplate a = provider.restTemplate(3000);
        RestTemplate b = provider.restTemplate(3000);
        RestTemplate c = provider.restTemplate(15000);

        assertSame(a, b, "同一超时值必须复用同一个客户端（含连接池）");
        assertNotSame(a, c, "不同超时值必须是不同客户端：OkHttp 超时是 client 级的");
        assertSame(c, provider.restTemplate(15000));
    }
}
