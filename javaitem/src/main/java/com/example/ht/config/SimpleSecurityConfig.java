package com.example.ht.config;

import com.example.ht.security.JwtAuthenticationEntryPoint;
import com.example.ht.security.JwtAuthenticationFilter;
import com.example.ht.security.AdminOnlineSessionService;
import com.example.ht.security.TokenBlacklistService;
import com.example.ht.util.JwtUtil;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import javax.servlet.http.HttpServletResponse;
import java.util.Arrays;

/**
 * 简化安全配置类
 *
 * @author ht
 * @since 2024-01-01
 */
@Configuration
@EnableWebSecurity
public class SimpleSecurityConfig extends WebSecurityConfigurerAdapter {

    @Autowired
    private ObjectProvider<JwtAuthenticationFilter> jwtAuthenticationFilterProvider;

    @Autowired
    private ObjectProvider<JwtAuthenticationEntryPoint> jwtAuthenticationEntryPointProvider;

    @Override
    protected void configure(HttpSecurity http) throws Exception {
        // 尝试从上下文获取，若没有则使用兜底实例，保证精简测试上下文可启动
        JwtAuthenticationEntryPoint entryPoint = jwtAuthenticationEntryPointProvider != null
                ? jwtAuthenticationEntryPointProvider.getIfAvailable() : null;
        if (entryPoint == null) {
            entryPoint = new JwtAuthenticationEntryPoint();
        }
        JwtAuthenticationFilter filter = jwtAuthenticationFilterProvider != null
                ? jwtAuthenticationFilterProvider.getIfAvailable() : null;
        if (filter == null) {
            filter = new JwtAuthenticationFilter();
        }

        http
            .cors().and()
            .csrf().disable()
            .authorizeRequests()
                .antMatchers("/auth/**", "/test/**", "/error", "/file/health","/user/auth/**", "/commAuth/**", "/comm/**").permitAll()
                .antMatchers("/health/check").permitAll() //健康检查
                // Actuator 安全加固：仅 health/prometheus 公开；其余端点只允许本机/内网访问
                .antMatchers("/actuator/health/**", "/api/actuator/health/**", "/actuator/prometheus/**", "/api/actuator/prometheus/**").permitAll()
                .antMatchers("/actuator/**", "/api/actuator/**").access("hasIpAddress('127.0.0.1') or hasIpAddress('0:0:0:0:0:0:0:1') or hasIpAddress('10.0.0.0/8') or hasIpAddress('172.16.0.0/12') or hasIpAddress('192.168.0.0/16')")
                .antMatchers("/file/upload/**").permitAll() // 允许文件上传接口
                .antMatchers("/uploads/**").permitAll() // 允许uploads文件夹访问
                .antMatchers("/static/**").permitAll() // 允许静态资源访问
                .antMatchers("/h5shop/**").permitAll() // H5店铺静态资源
                .antMatchers("/s/**").permitAll() // H5店铺路由
                .antMatchers("/shop/**").permitAll() // 店铺公开API
                // 公开店铺浏览接口（H5 短链匿名访问，新增于 2026-05-28）
                .antMatchers("/public/**").permitAll()
                .antMatchers("/api/public/**").permitAll()
                .antMatchers("/internal/domain-deploy/**").permitAll()
                // 服务间请求由专用令牌校验；公众号回调由微信签名校验。
                .antMatchers("/internal/move-mini-notification", "/internal/official-account/template-message", "/wechat/official/callback").permitAll()
                .antMatchers("/config/subscribe-templates").permitAll() // 小程序获取模板ID
                // 店铺商品列表风格4每页条数配置：C 端含匿名访客需读取，管理端写入仍走 /admin/**
                .antMatchers("/config/shop-list-page-size", "/api/config/shop-list-page-size").permitAll()
                // 收款码 H5 / 小程序：读取公众号 AppId + 支付域名（勿走 /admin/**，普通用户会被管理员鉴权拒绝）
                .antMatchers(HttpMethod.GET,
                        "/system-config/payment-code", "/api/system-config/payment-code",
                        "/system-config/mini-program-launch", "/api/system-config/mini-program-launch").permitAll()
                // 展示偏好可公开读取，写入仍需登录并使用当前卖家的身份。
                .antMatchers(HttpMethod.GET, "/user/settings/inventory-display", "/api/user/settings/inventory-display").permitAll()
                .antMatchers("/files/cert/**").denyAll() // 证书及私钥只能由部署器内部接口读取
                .antMatchers("/files/**").permitAll() // 允许自定义文件访问路径
                // 钱包回调接口（无需鉴权）
                .antMatchers("/api/wallet/douhong/callback", "/api/wallet/wechat/withdraw/callback").permitAll()
                .antMatchers("/wallet/douhong/callback", "/wallet/wechat/withdraw/callback").permitAll()
                // 支付回调接口（无需鉴权）
                .antMatchers("/payment/notify/**").permitAll()
                .antMatchers("/api/payment/notify/**").permitAll()
                // 平台支付回调接口（无需鉴权）
                .antMatchers("/platform-pay/notify/**").permitAll()
                .antMatchers("/api/platform-pay/notify/**").permitAll()
                // 所有回调接口（无需鉴权）
                .antMatchers("/callback/**").permitAll()
                // V3商家转账回调（无需鉴权）
                .antMatchers("/commission/withdraw/v3notify", "/api/commission/withdraw/v3notify").permitAll()
                .antMatchers("/wechat/security/**", "/api/wechat/security/**").permitAll()
                // 微信小程序消息接口（无需鉴权）
                .antMatchers("/wechat/miniapp/msg/**").permitAll()
                .antMatchers("/api/wechat/miniapp/msg/**").permitAll()
                // WebSocket 相关端点开放
                .antMatchers("/ws/**", "/api/ws/**", "/ws/chat-miniapp/**", "/topic/**", "/api/topic/**", "/app/**", "/api/app/**").permitAll()
                // Swagger 开放
                .antMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                // 微信开放平台扫码登录（无需鉴权）
                .antMatchers("/wx/**").permitAll()
                .antMatchers("/api/wx/**").permitAll()
                // 收款码 H5 历史接口：登录用户可读 group=12（公众号 AppId 等）。
                // 46b1acd5 起 /api/admin/** 全部要求管理员后，扫码用户调此接口会被拒；
                // 前端 axios 遇 401 会清 token，随后 /checkout/payment 无登录态 →「支付请求失败」。
                // 必须写在下方 isAdmin 规则之前（先匹配先生效）。写操作仍走管理员鉴权。
                .antMatchers(HttpMethod.GET,
                        "/admin/system-config/by-group/12",
                        "/api/admin/system-config/by-group/12").authenticated()
                // 所有管理后台接口统一由后端校验：必须是管理员 token，且 admin_user
                // 账号当前仍处于启用状态。不能只信任 JWT 中的角色声明，否则账号被禁用
                // 后旧 token 仍可继续访问后台。
                // 2026-10-20 补齐：/api_* 变体、/api/move/admin（搬家后台）、
                // /ocr/stats 与 /ocr/transfer-stats（管理端 OCR 统计页的数据源，
                // 原先没有 /admin 前缀，落到 anyRequest().authenticated()，
                // 任意登录用户都能读到全平台统计）。
                .antMatchers("/admin/**", "/api/admin/**",
                        "/administrator/**", "/api/administrator/**",
                        "/move/admin/**", "/api/move/admin/**", "/api_move/move/admin/**",
                        "/ocr/stats/**", "/api/ocr/stats/**",
                        "/ocr/transfer-stats/**", "/api/ocr/transfer-stats/**")
                    .access("@permissionService.isAdmin(authentication)")
                .anyRequest().authenticated()
            .and()
            .exceptionHandling()
                .authenticationEntryPoint(entryPoint)
                // 已登录但无管理员权限 → 403（勿当 401，否则 H5 会 clearStorage 清掉用户 token）
                .accessDeniedHandler((request, response, accessDeniedException) -> {
                    response.setContentType("application/json;charset=UTF-8");
                    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    response.getWriter().write(
                            "{\"success\":false,\"code\":403,\"message\":\"无权限访问\"}");
                })
            .and()
            .sessionManagement()
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            .and()
            .addFilterBefore(filter, UsernamePasswordAuthenticationFilter.class);
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(Arrays.asList("*"));
        configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(Arrays.asList("*"));
        configuration.setAllowCredentials(true);
        // 预检结果缓存 1 小时：跨域访问时浏览器会把 OPTIONS 预检缓存下来，不再每个接口、
        // 每次请求都先打一次 OPTIONS。H5 本地调试（localhost 页面 → 跨域后端）请求数几乎减半。
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    // 在缺省情况下提供安全组件，确保 WebMvcTest 等精简上下文可用
    @Bean
    @ConditionalOnMissingBean(JwtAuthenticationEntryPoint.class)
    public JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint() {
        return new JwtAuthenticationEntryPoint();
    }

    @Bean
    @ConditionalOnMissingBean(JwtAuthenticationFilter.class)
    public JwtAuthenticationFilter jwtAuthenticationFilter(ObjectProvider<JwtUtil> jwtUtilProvider,
                                                           ObjectProvider<TokenBlacklistService> blacklistProvider,
                                                           ObjectProvider<AdminOnlineSessionService> onlineSessionProvider) {
        return new JwtAuthenticationFilter(jwtUtilProvider, blacklistProvider, onlineSessionProvider);
    }
}
