package com.example.ht.config;

import okhttp3.ConnectionPool;
import okhttp3.Dispatcher;
import okhttp3.OkHttpClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.OkHttp3ClientHttpRequestFactory;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

/** 搜图 Python API 专用 HTTP 客户端，避免与支付等外部调用共享连接和超时策略。 */
@Configuration
public class ImageSearchRestTemplateConfig {

    @Bean
    @Qualifier("imageSearchRestTemplate")
    public RestTemplate imageSearchRestTemplate(ImageSearchClientConfig config) {
        return build(config, null);
    }

    /**
     * 按给定的「总超时」构造一个搜图 RestTemplate。
     *
     * <p>抽成静态工厂，是为了让 {@link ImageSearchRestTemplateProvider}（负责把管理端 DB 配置
     * {@code image_search_service_config.timeout_ms} 变成客户端超时）与默认 Bean
     * 用<b>同一份构造逻辑</b>，避免两处超时口径漂移。</p>
     *
     * @param callTimeoutOverrideMs 覆盖总超时（毫秒）；{@code null} 或 {@code <= 0} 表示沿用
     *                              {@link ImageSearchClientConfig} 绑定的值。
     */
    static RestTemplate build(ImageSearchClientConfig config, Integer callTimeoutOverrideMs) {
        int connectTimeoutMs = bounded(config.getHttpConnectTimeoutMs(), 1500, 100, 30000);
        int callTimeoutMs = callTimeoutOverrideMs == null || callTimeoutOverrideMs <= 0
                ? bounded(config.getHttpCallTimeoutMs(), 8000, 100, 120000)
                : bounded(callTimeoutOverrideMs, 8000, 100, 120000);
        // 读/写超时必须不早于总超时触发。
        //
        // OkHttp 的 readTimeout 是「单次读操作」的超时，不是整次调用的超时：冷启动的上游在
        // 6s 内一个字节都不发（实测空闲后首次 total_ms 可达 21~40s），于是 readTimeout=6000
        // 会在 callTimeout 之前先把请求掐掉 —— "总超时 10000ms" 实际上是 6000ms，
        // 管理端把 timeout_ms 配成 15000 只会看到一个永远不生效的数字。抬到与总超时同宽后，
        // 由 callTimeout 唯一决定整次调用能等多久。
        int readTimeoutMs = Math.max(bounded(config.getHttpReadTimeoutMs(), 6000, 100, 120000), callTimeoutMs);
        int writeTimeoutMs = Math.max(bounded(config.getHttpWriteTimeoutMs(), 6000, 100, 120000), callTimeoutMs);

        Dispatcher dispatcher = new Dispatcher();
        dispatcher.setMaxRequests(bounded(config.getHttpMaxRequests(), 64, 1, 256));
        dispatcher.setMaxRequestsPerHost(bounded(config.getHttpMaxRequestsPerHost(), 16, 1, 128));

        OkHttpClient client = new OkHttpClient.Builder()
                .dispatcher(dispatcher)
                .connectTimeout(Duration.ofMillis(connectTimeoutMs))
                .readTimeout(Duration.ofMillis(readTimeoutMs))
                .writeTimeout(Duration.ofMillis(writeTimeoutMs))
                .callTimeout(Duration.ofMillis(callTimeoutMs))
                .connectionPool(new ConnectionPool(
                        bounded(config.getHttpConnectionPoolSize(), 16, 1, 128),
                        bounded(config.getHttpKeepAliveSeconds(), 90, 1, 3600),
                        TimeUnit.SECONDS
                ))
                .retryOnConnectionFailure(true)
                .build();

        RestTemplate restTemplate = new RestTemplate(new OkHttp3ClientHttpRequestFactory(client));
        restTemplate.getMessageConverters().stream()
                .filter(converter -> converter instanceof StringHttpMessageConverter)
                .forEach(converter -> ((StringHttpMessageConverter) converter)
                        .setDefaultCharset(StandardCharsets.UTF_8));
        return restTemplate;
    }

    private static int bounded(Integer value, int fallback, int minimum, int maximum) {
        int resolved = value == null ? fallback : value;
        return Math.max(minimum, Math.min(maximum, resolved));
    }
}
