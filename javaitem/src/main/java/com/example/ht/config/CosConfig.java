package com.example.ht.config;

import com.qcloud.cos.COSClient;
import com.qcloud.cos.ClientConfig;
import com.qcloud.cos.auth.BasicCOSCredentials;
import com.qcloud.cos.auth.COSCredentials;
import com.qcloud.cos.region.Region;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 阿里云COS配置类
 */
@Configuration
public class CosConfig {

    @Value("${cos.secret-id}")
    private String secretId;

    @Value("${cos.secret-key}")
    private String secretKey;

    @Value("${cos.region}")
    private String region;

    @Value("${cos.bucket-name}")
    private String bucketName;

    @Bean
    public COSClient cosClient() {
        // 创建COS凭证
        COSCredentials credentials = new BasicCOSCredentials(secretId, secretKey);
        
        // 设置bucket的区域
        ClientConfig clientConfig = new ClientConfig(new Region(region));
        
        // 创建COS客户端
        return new COSClient(credentials, clientConfig);
    }

    public String getBucketName() {
        return bucketName;
    }

    public String getRegion() {
        return region;
    }
}
