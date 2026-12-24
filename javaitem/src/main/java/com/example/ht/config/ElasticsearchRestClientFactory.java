package com.example.ht.config;

import org.springframework.http.HttpHeaders;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.OkHttp3ClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.time.Duration;
import java.util.Base64;

/**
 * Elasticsearch RestTemplate 工厂：标准 HTTPS 证书校验 + Basic Auth。
 *
 * <p><b>安全策略（Nginx 反代方案）</b>：ES 不再直接对外暴露（仅监听 127.0.0.1），
 * 外部访问统一走 Nginx 反向代理 + <b>域名正规 SSL 证书</b>（如 Let's Encrypt），
 * 因此业务代码<b>移除自签名证书指纹固定（pinning）</b>，恢复 JVM 标准证书链校验
 * （信任库 cacerts 中认可的 CA 签发证书正常握手，伪造/自签名证书握手失败）。
 * 安全由「ES 账号密码鉴权 + Nginx 限流 + 完整访问日志」三层兜底。</p>
 *
 * <p>配置了 {@code image-search.elasticsearch-username} /
 * {@code image-search.elasticsearch-password} 时自动附加 Basic Auth 头。
 * 仅作用于 ES 客户端（此工厂创建的 RestTemplate），不影响项目其他 HTTPS 调用。</p>
 */
public final class ElasticsearchRestClientFactory {

    private ElasticsearchRestClientFactory() {
    }

    /**
     * 创建 ES 专用 RestTemplate（标准 HTTPS 校验 + 连接池）。
     *
     * @param config ES 连接配置（超时、认证）
     * @return 已附加认证与标准证书校验的 RestTemplate
     */
    public static RestTemplate create(ImageSearchClientConfig config) {
        // 使用 OkHttp 工厂（自带连接池 + HTTPS 连接复用）：避免 SimpleClientHttpRequestFactory
        // 每次请求新建 HTTPS 连接 + TLS 握手（到 es.100xc.top 实测每次 200-370ms）。
        // OkHttp 依据其连接池与 keep-alive 策略复用连接，同一 ES 的连续查询显著提速。
        okhttp3.Dispatcher dispatcher = new okhttp3.Dispatcher();
        dispatcher.setMaxRequests(bounded(config.getElasticsearchMaxRequests(), 64, 1, 256));
        dispatcher.setMaxRequestsPerHost(bounded(config.getElasticsearchMaxRequestsPerHost(), 16, 1, 64));

        okhttp3.OkHttpClient.Builder clientBuilder = new okhttp3.OkHttpClient.Builder()
                .dispatcher(dispatcher)
                .connectTimeout(Duration.ofMillis(bounded(config.getElasticsearchConnectTimeoutMs(), 500, 100, 10000)))
                .readTimeout(Duration.ofMillis(bounded(config.getElasticsearchReadTimeoutMs(), 1500, 100, 30000)))
                .connectionPool(new okhttp3.ConnectionPool(
                        bounded(config.getElasticsearchConnectionPoolSize(), 16, 1, 128),
                        bounded(config.getElasticsearchKeepAliveSeconds(), 60, 1, 3600),
                        java.util.concurrent.TimeUnit.SECONDS));
        configureCustomCa(clientBuilder, config.getElasticsearchCaCertificatePath());
        okhttp3.OkHttpClient okHttpClient = clientBuilder.build();

        RestTemplate restTemplate = new RestTemplate(new OkHttp3ClientHttpRequestFactory(okHttpClient));
        String username = config.getElasticsearchUsername();
        String password = config.getElasticsearchPassword();
        if (username != null && !username.isEmpty() && password != null) {
            String token = Base64.getEncoder().encodeToString(
                    (username + ":" + password).getBytes(StandardCharsets.UTF_8));
            ClientHttpRequestInterceptor authInterceptor = (request, body, execution) -> {
                request.getHeaders().set(HttpHeaders.AUTHORIZATION, "Basic " + token);
                return execution.execute(request, body);
            };
            restTemplate.setInterceptors(java.util.Collections.singletonList(authInterceptor));
        }
        return restTemplate;
    }

    private static void configureCustomCa(okhttp3.OkHttpClient.Builder builder, String caCertificatePath) {
        String path = trimToNull(caCertificatePath);
        if (path == null) {
            return;
        }
        try (InputStream input = Files.newInputStream(Paths.get(path))) {
            CertificateFactory certificateFactory = CertificateFactory.getInstance("X.509");
            Certificate certificate = certificateFactory.generateCertificate(input);
            KeyStore trustStore = KeyStore.getInstance(KeyStore.getDefaultType());
            trustStore.load(null, null);
            trustStore.setCertificateEntry("image-search-elasticsearch-ca", certificate);

            TrustManagerFactory trustManagerFactory = TrustManagerFactory.getInstance(
                    TrustManagerFactory.getDefaultAlgorithm()
            );
            trustManagerFactory.init(trustStore);
            X509TrustManager trustManager = null;
            for (javax.net.ssl.TrustManager candidate : trustManagerFactory.getTrustManagers()) {
                if (candidate instanceof X509TrustManager) {
                    trustManager = (X509TrustManager) candidate;
                    break;
                }
            }
            if (trustManager == null) {
                throw new IllegalStateException("no X509 trust manager available");
            }
            SSLContext sslContext = SSLContext.getInstance("TLS");
            sslContext.init(null, new javax.net.ssl.TrustManager[]{trustManager}, new SecureRandom());
            builder.sslSocketFactory(sslContext.getSocketFactory(), trustManager);
        } catch (Exception e) {
            throw new IllegalStateException("load Elasticsearch CA certificate failed: " + path, e);
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static int bounded(Integer value, int fallback, int minimum, int maximum) {
        int resolved = value == null ? fallback : value;
        return Math.max(minimum, Math.min(maximum, resolved));
    }
}
