package com.example.ht.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 极光推送配置（与认证共用 AppKey/MasterSecret 时可只配一组环境变量）
 */
@Data
@Component
@ConfigurationProperties(prefix = "jiguang.push")
public class JiguangPushProperties {

    private boolean enabled = false;

    private String appKey;

    private String masterSecret;

    private String apiUrl = "https://api.jpush.cn/v3/push";

    private int connectTimeout = 5000;

    private int readTimeout = 10000;
}
