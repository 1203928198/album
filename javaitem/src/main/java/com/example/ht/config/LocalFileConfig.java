package com.example.ht.config;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 本地文件上传配置类
 * @author Truman
 */
@Getter
@Configuration
public class LocalFileConfig implements WebMvcConfigurer {

    @Value("${file.upload.path:./uploads}")
    private String uploadPath;

    @Value("${file.upload.url-prefix:/files}")
    private String urlPrefix;

    @Value("${file.upload.max-size:524288000}")
    private long maxFileSize;

    @Value("${file.upload.allowed-types:jpg,jpeg,png,gif,bmp,webp,pdf,doc,docx,xls,xlsx,ppt,pptx,txt,md,json,xml,mp4,avi,mov,wmv,flv,mp3,wav,flac,aac,zip,rar,7z,tar,gz}")
    private String allowedTypes;

    @Value("${server.address:localhost}")
    private String serverAddress;

    @Value("${server.port:9999}")
    private String serverPort;

    @Value("${server.servlet.context-path:/api}")
    private String contextPath;

    /**
     * 配置静态资源映射，使上传的文件可以通过URL直接访问
     * 注意：建议使用 /secure-files/** 接口进行安全文件访问
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 传统文件访问映射（保留兼容性，但建议使用安全接口）
        registry.addResourceHandler(urlPrefix + "/**")
                .addResourceLocations("file:" + uploadPath + "/")
                .setCachePeriod(3600); // 1小时缓存
        
        // 添加更多资源映射
        registry.addResourceHandler("/static/**")
                .addResourceLocations("classpath:/static/");
                
        // 注意：/secure-files/** 的请求将由 SecureFileController 处理
        // 这提供了更安全的文件访问控制，包括：
        // - Content-Type 安全校验
        // - Content-Disposition 控制
        // - XSS 防护
        // - Referer 校验
        // - 路径遍历攻击防护
    }

}
