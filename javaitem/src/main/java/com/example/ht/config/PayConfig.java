package com.example.ht.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "pay")
public class PayConfig {
    private String mchNo = "MCH12345678";
    private String apiKey = "test_api_key"; // 模拟签名密钥（示例）
}

