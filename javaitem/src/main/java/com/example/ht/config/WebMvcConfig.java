package com.example.ht.config;

import com.example.ht.common.idempotency.IdempotentInterceptor;
import com.example.ht.common.ratelimit.RateLimitInterceptor;
import com.example.ht.membership.interceptor.BenefitInterceptor;
import com.example.ht.security.AdminPathPermissionInterceptor;
import com.example.ht.security.AdminOperationCodeInterceptor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.concurrent.TimeUnit;

/**
 * Web MVC 配置：按条件注册幂等/限流/权益拦截器（拦截器为可选Bean，避免未启用时报装配错误）
 * 
 * @update BlackJack 2026-01-12 增加权益拦截器配置
 */
@Slf4j
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {
    @Value("${file.upload.path:./uploads}")
    private String uploadPath;
    
    private final ObjectProvider<IdempotentInterceptor> idempotentInterceptorProvider;
    private final ObjectProvider<RateLimitInterceptor> rateLimitInterceptorProvider;
    private final ObjectProvider<BenefitInterceptor> benefitInterceptorProvider;
    private final ObjectProvider<AdminPathPermissionInterceptor> adminPathPermissionInterceptorProvider;
    private final ObjectProvider<AdminOperationCodeInterceptor> adminOperationCodeInterceptorProvider;

    public WebMvcConfig(ObjectProvider<IdempotentInterceptor> idempotentInterceptorProvider,
                        ObjectProvider<RateLimitInterceptor> rateLimitInterceptorProvider,
                        ObjectProvider<BenefitInterceptor> benefitInterceptorProvider,
                        ObjectProvider<AdminPathPermissionInterceptor> adminPathPermissionInterceptorProvider,
                        ObjectProvider<AdminOperationCodeInterceptor> adminOperationCodeInterceptorProvider) {
        this.idempotentInterceptorProvider = idempotentInterceptorProvider;
        this.rateLimitInterceptorProvider = rateLimitInterceptorProvider;
        this.benefitInterceptorProvider = benefitInterceptorProvider;
        this.adminPathPermissionInterceptorProvider = adminPathPermissionInterceptorProvider;
        this.adminOperationCodeInterceptorProvider = adminOperationCodeInterceptorProvider;
    }
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        log.info("配置静态资源映射 - uploadPath: {}", uploadPath);
        
        // 注意：这里使用 file.upload.path 配置，与 LocalFileConfig 保持一致
        String imagesLocation = "file:" + uploadPath + "/images/";
        String picturesLocation = "file:" + uploadPath + "/pictures/";
        String chatLocation = "file:" + uploadPath + "/chat/";
        
        log.info("映射: /api/files/images/** -> {}", imagesLocation);
        log.info("映射: /api/files/pictures/** -> {}", picturesLocation);
        log.info("映射: /api/files/chat/** -> {}", chatLocation);
        
        registry.addResourceHandler("/api/files/images/**")
                .addResourceLocations(imagesLocation)
                // 商品图、店铺招牌图均为上传后的独立文件名，可安全利用客户端缓存，
                // 避免每次进入店铺页都重新校验并阻塞首屏图片显示。
                .setCacheControl(CacheControl.maxAge(7, TimeUnit.DAYS).cachePublic());
        registry.addResourceHandler("/api/files/pictures/**")
                .addResourceLocations(picturesLocation);
        // 添加聊天媒体文件的资源映射
        registry.addResourceHandler("/api/files/chat/**")
                .addResourceLocations(chatLocation);
    }
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        AdminOperationCodeInterceptor operationCode = adminOperationCodeInterceptorProvider.getIfAvailable();
        if (operationCode != null) {
            // 后台管理员的所有写操作统一校验，不依赖页面按钮或具体 Controller 是否记得调用。
            registry.addInterceptor(operationCode).addPathPatterns("/**");
        }
        AdminPathPermissionInterceptor adminPermission = adminPathPermissionInterceptorProvider.getIfAvailable();
        if (adminPermission != null) {
            // 注册在 /** 上、由拦截器内部快速短路（非后台路径且无 @AdminRequired 直接放行）：
            // 这样"哪个路径算后台"只需在 AdminPermissionCatalog 里维护一份，
            // 不会再出现"后端拦了 /admin/**，但 /ocr/stats、/marketing-config 这类
            // 同样给管理端用、却没有 /admin 前缀的接口漏掉"的情况。
            registry.addInterceptor(adminPermission).addPathPatterns("/**");
        }
        IdempotentInterceptor idem = idempotentInterceptorProvider.getIfAvailable();
        if (idem != null) {
            registry.addInterceptor(idem).addPathPatterns("/payment/**", "/auth/**");
        }
        RateLimitInterceptor rate = rateLimitInterceptorProvider.getIfAvailable();
        if (rate != null) {
            registry.addInterceptor(rate)
                    .addPathPatterns("/payment/**", "/auth/**", "/shop-stat/**",
                            "/public/pickup-points/**", "/api/public/pickup-points/**");
        }
        
        // 注册权益拦截器
        // 拦截所有API请求，由拦截器内部判断是否需要权益校验
        BenefitInterceptor benefit = benefitInterceptorProvider.getIfAvailable();
        if (benefit != null) {
            log.info("注册权益拦截器");
            registry.addInterceptor(benefit)
                    .addPathPatterns("/api/**", "/**")
                    .excludePathPatterns(
                            "/auth/**",           // 认证相关
                            "/login/**",          // 登录相关
                            "/register/**",       // 注册相关
                            "/public/**",         // 公开接口
                            "/api/public/**",     // 公开接口（带/api上下文路径）
                            "/swagger-ui/**",     // Swagger文档
                            "/v3/api-docs/**",    // OpenAPI文档
                            "/api/files/**",      // 静态文件
                            "/wx/**",             // 微信开放平台（扫码登录、URL Scheme等公开接口）
                            "/api/wx/**",         // 微信开放平台（带/api前缀）
                            "/error"              // 错误页面
                    );
        }
    }
}

