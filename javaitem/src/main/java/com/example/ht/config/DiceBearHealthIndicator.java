package com.example.ht.config;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * dicebear 图片素材服务健康检查
 * <p>
 * 探活结果会汇入 /actuator/health，用于监控/告警。
 *
 * @author yezhouyuan
 * @since 2026-08-05
 */
@Component
public class DiceBearHealthIndicator implements HealthIndicator {

    private final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(3, TimeUnit.SECONDS)
            .build();

    @Value("${dicebear.base-url:https://api.dicebear.com}")
    private String baseUrl;

    @Override
    public Health health() {
        // GET 一个小 SVG，不读 body，只判断状态码
        String checkUrl = baseUrl + "/10.x/bottts/svg?seed=health-check";
        try (Response response = client.newCall(new Request.Builder().url(checkUrl).build()).execute()) {
            if (response.isSuccessful()) {
                return Health.up()
                        .withDetail("url", checkUrl)
                        .withDetail("status", response.code())
                        .build();
            }
            return Health.down()
                    .withDetail("url", checkUrl)
                    .withDetail("status", response.code())
                    .build();
        } catch (Exception e) {
            return Health.down()
                    .withDetail("url", checkUrl)
                    .withDetail("error", e.getMessage())
                    .build();
        }
    }
}
