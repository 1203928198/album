package com.example.ht.config;

import lombok.Data;
import org.apache.http.auth.AuthScope;
import org.apache.http.auth.UsernamePasswordCredentials;
import org.apache.http.client.CredentialsProvider;
import org.apache.http.conn.ssl.NoopHostnameVerifier;
import org.apache.http.impl.client.BasicCredentialsProvider;
import org.apache.http.impl.nio.client.HttpAsyncClientBuilder;
import org.apache.http.ssl.SSLContextBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.elasticsearch.RestClientBuilderCustomizer;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.elasticsearch.repository.config.EnableElasticsearchRepositories;
import org.springframework.util.StringUtils;

import javax.net.ssl.SSLContext;
import java.util.concurrent.TimeUnit;

/**
 * Elasticsearch 配置类
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "elasticsearch")
@EnableElasticsearchRepositories(basePackages = "com.example.ht.product.repository")
public class ElasticsearchConfig {

    /**
     * 是否启用 ES 查询（默认启用）
     */
    private boolean enabled = true;

    /**
     * 是否启用商品 ES 查询
     */
    private boolean productEnabled = true;

    /**
     * 是否启用分类 ES 查询（由于版本不兼容，默认禁用）
     */
    private boolean categoryEnabled = false;

    /**
     * 降级 MySQL 查询开关：仅当 ES 查询异常（不可用）时生效。
     * 开启：ES 查询异常时降级到 MySQL 查询；
     * 关闭：不理会降级查询，直接向上抛出异常（默认开启，保持 ES 失败兜底行为）。
     */
    private boolean mysqlFallbackEnabled = true;

    /**
     * ES 全量同步并发段数（仅影响「全量同步」扫描商品的并行度，与 Canal 实时同步无关）。
     * 默认 2，可通过 es-collect 配置面板调整；上限 8，受 HikariCP 连接池约束，过大会导致连接争抢。
     */
    private int fullSyncConcurrency = 2;

    /**
     * 是否信任所有 HTTPS 证书（连接使用自签名证书的 ES 时需要开启，仅建议开发/测试环境使用）
     */
    private boolean trustAll = false;

    /**
     * ES Basic Auth 凭据（trust-all=true 时用于在自定义 callback 中重新注入，避免被覆盖）
     */
    @Value("${spring.elasticsearch.username:}")
    private String esUsername;

    @Value("${spring.elasticsearch.password:}")
    private String esPassword;

    /**
     * 自定义 ES REST 客户端：
     * <ul>
     *   <li>trust-all=true 时跳过 SSL 证书校验（用于自签名 HTTPS 证书的开发/测试 ES）</li>
     *   <li>统一设置 HTTP 连接的最大存活时间（30 秒），确保连接池中的空闲连接在被
     *       网络中间设备（防火墙/NAT）静默掐掉之前就由客户端主动淘汰，避免复用死连接
     *       触发 Connection reset</li>
     * </ul>
     *
     * <p>注意：ES 7.x Java 客户端底层用 Apache HttpAsyncClient（NIO 异步），
     * 而非同步的 HttpClient，所以 callback 里拿到的是 {@link HttpAsyncClientBuilder}，
     * 它没有 evictExpiredConnections() / evictIdleConnections() 这类同步方法，
     * 取而代之的是 setConnectionTimeToLive，让每条连接达到 TTL 后由连接管理器自动丢弃。</p>
     *
     * <p>关于 setHttpClientConfigCallback 的覆盖式语义：
     * Spring Boot 自动配置的 DefaultRestClientBuilderCustomizer 会在 builder 上设置
     * 一个只注入 Basic Auth 的 callback。这里显式再设置一次，等于在自己的 callback 里
     * 同时处理 SSL + 连接 TTL + Basic Auth，功能完全覆盖 Spring Boot 默认 callback。</p>
     */
    @Bean
    public RestClientBuilderCustomizer elasticsearchRestClientCustomizer() {
        boolean trustAll = isTrustAll();
        String username = esUsername;
        String password = esPassword;
        return builder -> {
            builder.setHttpClientConfigCallback(httpClientBuilder -> {
                if (trustAll) {
                    try {
                        SSLContext sslContext = SSLContextBuilder.create()
                                .loadTrustMaterial(null, (chain, authType) -> true)
                                .build();
                        httpClientBuilder
                                .setSSLContext(sslContext)
                                .setSSLHostnameVerifier(NoopHostnameVerifier.INSTANCE);
                    } catch (Exception e) {
                        throw new IllegalStateException("创建 ES 跳过证书校验的 SSLContext 失败", e);
                    }
                }
                httpClientBuilder.setConnectionTimeToLive(30, TimeUnit.SECONDS);
                if (StringUtils.hasText(username)) {
                    CredentialsProvider credentialsProvider = new BasicCredentialsProvider();
                    credentialsProvider.setCredentials(AuthScope.ANY,
                            new UsernamePasswordCredentials(username, password));
                    httpClientBuilder.setDefaultCredentialsProvider(credentialsProvider);
                }
                return httpClientBuilder;
            });
        };
    }
}