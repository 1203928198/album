package com.example.ht.config;

import com.baidu.aip.imagesearch.AipImageSearch;
import com.baidu.aip.ocr.AipOcr;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 百度api识别配置
 * 只在配置了baidu_aip.search_image.app_id时才启用
 * @author 程思
 */
@Configuration
@ConditionalOnProperty(prefix = "baidu_aip.search_image", name = "app_id")
public class BaiDuAipConfig {

    @Value("${baidu_aip.search_image.app_id}")
    private String searchImageAppId;

    @Value("${baidu_aip.search_image.api_key}")
    private String searchImageApiKey;

    @Value("${baidu_aip.search_image.secret_key}")
    private String searchImageSecretKey;

    @Value("${baidu_aip.ocr.app_id}")
    private String ocrAppId;

    @Value("${baidu_aip.ocr.api_key}")
    private String ocrApiKey;

    @Value("${baidu_aip.ocr.secret_key}")
    private String ocrSecretKey;

    @Bean
    public AipImageSearch aipImageSearch() {
        AipImageSearch client = new AipImageSearch(searchImageAppId, searchImageApiKey, searchImageSecretKey);
        client.setConnectionTimeoutInMillis(2000);
        client.setSocketTimeoutInMillis(60000);
        return client;
    }

    @Bean
    public AipOcr aipOcr() {
        AipOcr aipOcr = new AipOcr(ocrAppId, ocrApiKey, ocrSecretKey);
        aipOcr.setConnectionTimeoutInMillis(2000);
        aipOcr.setSocketTimeoutInMillis(60000);
        return aipOcr;
    }
}
