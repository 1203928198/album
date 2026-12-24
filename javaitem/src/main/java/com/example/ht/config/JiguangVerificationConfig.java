package com.example.ht.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;

import javax.annotation.PostConstruct;
import javax.annotation.Resource;

/**
 * 极光认证配置类
 *
 * @author System
 * @date 2025-01-26
 */
@Slf4j
@Configuration
@ConditionalOnProperty(prefix = "jiguang.verification", name = "enabled", havingValue = "true")
public class JiguangVerificationConfig {

    @Resource
    private JiguangVerificationProperties properties;

    @PostConstruct
    public void init() {
        log.info("=== 极光认证配置初始化 ===");
        log.info("AppKey: {}", maskSensitiveInfo(properties.getAppKey()));
        log.info("API URL: {}", properties.getApiUrl());
        log.info("Connect Timeout: {}ms", properties.getConnectTimeout());
        log.info("Read Timeout: {}ms", properties.getReadTimeout());
        log.info("=== 极光认证配置初始化完成 ===");
    }

    /**
     * 脱敏敏感信息（只显示前4位和后4位）
     */
    private String maskSensitiveInfo(String info) {
        if (info == null || info.length() <= 8) {
            return "****";
        }
        return info.substring(0, 4) + "****" + info.substring(info.length() - 4);
    }
}
