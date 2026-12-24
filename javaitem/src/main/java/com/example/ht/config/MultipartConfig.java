package com.example.ht.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.web.multipart.MultipartResolver;

@Configuration
public class MultipartConfig {

    @Bean
    @Primary  // 确保这个bean优先使用
    public MultipartResolver multipartResolver() {
        return new SilentMultipartResolver();
    }
}