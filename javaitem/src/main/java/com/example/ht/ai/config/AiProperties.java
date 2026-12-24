package com.example.ht.ai.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * AI服务配置
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Data
@Component
@ConfigurationProperties(prefix = "ai")
public class AiProperties {

    /**
     * 是否启用AI图像识别
     */
    private Boolean enabled = false;

    /**
     * AI服务提供商：baidu, aliyun, tencent
     */
    private String provider = "baidu";

    /**
     * API Key
     */
    private String apiKey;

    /**
     * Secret Key
     */
    private String secretKey;

    /**
     * App ID（百度AI需要）
     */
    private String appId;

    /**
     * Access Key ID（阿里云需要）
     */
    private String accessKeyId;

    /**
     * Access Key Secret（阿里云需要）
     */
    private String accessKeySecret;

    /**
     * 识别置信度阈值（0-1）
     */
    private Double confidenceThreshold = 0.8;

    /**
     * 最大返回结果数
     */
    private Integer maxResults = 10;

    /**
     * 图片最大尺寸（KB）
     */
    private Integer maxImageSize = 4096;
}

