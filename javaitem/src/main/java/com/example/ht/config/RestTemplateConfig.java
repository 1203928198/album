package com.example.ht.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;

/**
 * RestTemplate配置类
 * 用于HTTP客户端调用（微信支付、斗洪支付等第三方API）
 *
 * @author ht
 * @since 2025-12-02
 */
@Configuration
public class RestTemplateConfig {

    /**
     * 配置RestTemplate Bean
     */
    @Bean
    @Primary
    public RestTemplate restTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();

        // 连接超时时间（毫秒）
        factory.setConnectTimeout(10000); // 10秒

        // 读取超时时间（毫秒）
        factory.setReadTimeout(30000); // 30秒

        RestTemplate restTemplate = new RestTemplate(factory);

        // 设置UTF-8编码，解决中文乱码问题
        restTemplate.getMessageConverters().stream()
            .filter(converter -> converter instanceof StringHttpMessageConverter)
            .forEach(converter -> ((StringHttpMessageConverter) converter).setDefaultCharset(StandardCharsets.UTF_8));

        return restTemplate;
    }
}
