package com.example.ht.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 极光认证配置属性
 *
 * @author System
 * @date 2025-01-26
 */
@Data
@Component
@ConfigurationProperties(prefix = "jiguang.verification")
public class JiguangVerificationProperties {

    /**
     * 极光AppKey（从极光开发者平台获取）
     */
    private String appKey;

    /**
     * 极光MasterSecret（从极光开发者平台获取）
     */
    private String masterSecret;

    /**
     * 极光认证API地址
     */
    private String apiUrl = "https://api.verification.jpush.cn";

    /**
     * 连接超时时间（毫秒）
     */
    private int connectTimeout = 5000;

    /**
     * 读取超时时间（毫秒）
     */
    private int readTimeout = 10000;

    /**
     * 是否启用极光认证（开关）
     */
    private boolean enabled = false;
}
