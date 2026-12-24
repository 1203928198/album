package com.example.ht.security;

import com.example.ht.util.JwtUtil;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Collection;
import java.util.Collections;

/**
 * JWT认证过滤器
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final ObjectProvider<JwtUtil> jwtUtilProvider;
    private final ObjectProvider<TokenBlacklistService> blacklistProvider;
    private final ObjectProvider<AdminOnlineSessionService> onlineSessionProvider;

    @Autowired
    public JwtAuthenticationFilter(ObjectProvider<JwtUtil> jwtUtilProvider,
                                   ObjectProvider<TokenBlacklistService> blacklistProvider,
                                   ObjectProvider<AdminOnlineSessionService> onlineSessionProvider) {
        this.jwtUtilProvider = jwtUtilProvider;
        this.blacklistProvider = blacklistProvider;
        this.onlineSessionProvider = onlineSessionProvider;
    }

    public JwtAuthenticationFilter(ObjectProvider<JwtUtil> jwtUtilProvider,
                                   ObjectProvider<TokenBlacklistService> blacklistProvider) {
        this(jwtUtilProvider, blacklistProvider, null);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String path = request.getRequestURI();

        // 排除静态资源路径
        if (path.startsWith("/api/files/")) {
            filterChain.doFilter(request, response);
            return;
        }
        if (path.startsWith("/api/uploads/") || path.startsWith("/uploads/")) {
            filterChain.doFilter(request, response);
            return;
        }
        if (shouldSkipAuthentication(request)) {
            if (path.startsWith("/public/") || path.startsWith("/api/public/")) {
                String optionalToken = extractTokenFromRequest(request);
                JwtUtil optionalJwt = jwtUtilProvider.getIfAvailable();
                if (optionalToken != null && optionalJwt != null) {
                    try {
                        if (optionalJwt.validateToken(optionalToken) && !isTokenBlacklisted(optionalToken)
                                && !optionalJwt.isAdminToken(optionalToken)) setAuthentication(request, optionalJwt, optionalToken);
                    } catch (RuntimeException ignored) { /* Invalid optional credentials remain anonymous. */ }
                }
            }
            filterChain.doFilter(request, response);
            return;
        }

        String token = extractTokenFromRequest(request);
        if (token == null) {
            sendErrorResponse(response, "缺少有效的Authorization头", "MISSING_AUTH_HEADER");
            return;
        }

        JwtUtil jwtUtil = jwtUtilProvider.getIfAvailable();
        if (jwtUtil == null) {
            sendErrorResponse(response, "服务器配置错误", "SERVER_ERROR");
            return;
        }

        try {
            // 使用详细验证方法
            JwtUtil.TokenValidationResult result = jwtUtil.validateTokenWithDetails(token);
            if (!result.isValid()) {
                sendErrorResponse(response, result.getMessage(), result.getErrorCode());
                return;
            }

            // 检查黑名单
            if (isTokenBlacklisted(token)) {
                sendErrorResponse(response, "Token已被注销", "TOKEN_BLACKLISTED");
                return;
            }

            AdminOnlineSessionService onlineSessions = onlineSessionProvider == null
                    ? null : onlineSessionProvider.getIfAvailable();
            if (jwtUtil.isAdminToken(token) && onlineSessions != null && onlineSessions.isRevoked(token)) {
                sendErrorResponse(response, "当前登录已被管理员强制下线", "ADMIN_SESSION_REVOKED");
                return;
            }

            // 设置认证信息
            setAuthentication(request, jwtUtil, token);
            if (jwtUtil.isAdminToken(token) && onlineSessions != null) {
                String userId = jwtUtil.getUserIdFromToken(token);
                onlineSessions.registerOrTouch(token, Long.parseLong(userId), request,
                        jwtUtil.getTokenIssuedAt(token).toInstant(),
                        jwtUtil.getExpirationDateFromToken(token).toInstant());
            }
            filterChain.doFilter(request, response);

        } catch (Exception e) {
            logger.error("JWT处理失败", e);
            sendErrorResponse(response, "Token验证异常", "TOKEN_VALIDATION_ERROR");
        }
    }

    /**
     * 从请求中提取token
     */
    private String extractTokenFromRequest(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        return null;
    }

    /**
     * 检查token是否在黑名单中
     */
    private boolean isTokenBlacklisted(String token) {
        TokenBlacklistService blacklist = blacklistProvider.getIfAvailable();
        return blacklist != null && blacklist.isBlacklisted(token);
    }

    /**
     * 设置认证信息
     */
    private void setAuthentication(HttpServletRequest request, JwtUtil jwtUtil, String token) {
        String userId = jwtUtil.getUserIdFromToken(token);
        Collection<? extends GrantedAuthority> authorities = jwtUtil.isAdminToken(token)
                ? Collections.singletonList(new SimpleGrantedAuthority(SecurityUserUtil.ROLE_BACKOFFICE_ADMIN))
                : Collections.emptyList();
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(userId, null, authorities);
        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    /**
     * 检查是否跳过认证
     * 
     * @update BlackJack 2026-01-15 添加平台支付回调路径，同时支持有/无/api前缀
     */
    private boolean shouldSkipAuthentication(HttpServletRequest request) {
        String path = request.getRequestURI();
        if ("GET".equalsIgnoreCase(request.getMethod()) &&
                ("/user/settings/inventory-display".equals(path) || "/api/user/settings/inventory-display".equals(path))) {
            return true;
        }
        return path.startsWith("/api/auth/") ||
                path.startsWith("/api/user/auth/") ||
                path.startsWith("/user/auth/") ||
                path.startsWith("/auth/") ||
                path.startsWith("/api/commAuth/") ||
                path.startsWith("/commAuth/") ||
                path.startsWith("/api/comm/") ||
                path.startsWith("/comm/") ||
                path.startsWith("/api/files/images/") ||
                path.startsWith("/api/files/pictures/") ||
                path.startsWith("/api/files/thumb/") ||
                path.startsWith("/shop/header/") ||
                path.startsWith("/api/shop/header/") ||
                // 链接店铺 H5 访客点「消息 / 电话微信」需要匿名解析店主 userId（2026-10-21 补齐）。
                // 缺口成因：ShopController 下的 /shop/**，SimpleSecurityConfig 早已 permitAll，
                // 但本过滤器比 Spring Security 的授权判断更早短路，这里只放行了 /shop/header/，
                // 漏掉同控制器的 /shop/contact-user-id → 匿名访客一律 401 MISSING_AUTH_HEADER，
                // 前端随即提示「暂时无法获取店铺联系方式，请在小程序内打开店铺链接查看」。
                // 安全性：该接口只返回店主 userId（数字），不含手机号/微信号；
                // 真实联系方式仍由 /user/profile 获取，H5 无 token 时会拦截并要求登录。
                path.startsWith("/shop/contact-user-id") ||
                path.startsWith("/api/shop/contact-user-id") ||
                path.startsWith("/api/swagger") ||  // 添加/api前缀
                path.startsWith("/api/v3/api-docs") ||  // 添加/api前缀
                path.startsWith("/api/webjars/") ||  // 添加/api前缀
                path.startsWith("/swagger") ||  // 保留无前缀的
                path.startsWith("/v3/api-docs") ||  // 保留无前缀的
                path.startsWith("/webjars/") ||
                path.startsWith("/api/payment/notify/") ||
                path.startsWith("/api/merchant/onboard/notify/basicdata") ||
                path.startsWith("/platform-pay/notify/") ||  // 平台支付回调（无前缀）
                path.startsWith("/api/platform-pay/notify/") ||  // 平台支付回调（有/api前缀）
                path.startsWith("/api/wechat/miniapp/msg/") ||  // 微信小程序消息接口（有/api前缀）
                path.startsWith("/api/callback/") ||  // 所有回调接口
                path.startsWith("/callback/") ||  // 所有回调接口（无前缀）
                path.startsWith("/api/commission/withdraw/v3notify") ||  // V3商家转账回调
                path.startsWith("/commission/withdraw/v3notify") ||  // V3商家转账回调（无前缀）
                // 公开店铺浏览接口（H5 短链匿名访问，新增于 2026-05-28）
                path.startsWith("/public/") ||
                path.startsWith("/api/public/") ||
                // WebSocket 握手走 HTTP Upgrade，请不要被 JWT 过滤器提前拦截
                path.startsWith("/ws/") ||
                path.startsWith("/api/ws/") ||
                path.startsWith("/topic/") ||
                path.startsWith("/api/topic/") ||
                path.startsWith("/app/") ||
                path.startsWith("/api/app/") ||
                // 微信开放平台扫码登录（有/api前缀）
                path.startsWith("/api/wx/") ||
                path.startsWith("/wx/") ||
                // 自有域名部署器内部接口：部署器只带 X-Deploy-Token 头，不带 Authorization，
                // 必须在此放行，否则会在进入 Controller 之前被拦成 401 MISSING_AUTH_HEADER。
                // 注意：SimpleSecurityConfig 里对 /internal/domain-deploy/** 的 permitAll 无效，
                // 因为本过滤器比 Spring Security 的授权判断更早短路（2026-09-16 修复）。
                // 安全性由 InternalDomainDeployController#requireToken 的 X-Deploy-Token 校验保证。
                path.startsWith("/internal/domain-deploy/") ||
                path.startsWith("/api/internal/domain-deploy/") ||
                path.equals("/internal/move-mini-notification") ||
                path.equals("/api/internal/move-mini-notification") ||
                path.equals("/internal/official-account/template-message") ||
                path.equals("/api/internal/official-account/template-message") ||
                path.equals("/wechat/official/callback") ||
                path.equals("/api/wechat/official/callback") ||
                // 以下路径在 SimpleSecurityConfig 里早已 permitAll，但本过滤器比 Spring Security 的授权判断
                // 更早短路 —— 配置写了 permitAll 却仍然匿名 401（2026-09-19 接口契约审计实测确认）。
                // 本过滤器只负责"放行到授权层"，是否真能访问仍由 SimpleSecurityConfig 的 antMatchers 决定，
                // 因此这里放行不会扩大暴露面（例如 /actuator/** 仍受 hasIpAddress 内网限制）。
                // 1) 健康检查/监控探针：探针不携带 Authorization
                path.startsWith("/health/check") ||
                path.startsWith("/file/health") ||
                path.startsWith("/api/actuator/health") ||
                path.startsWith("/actuator/health") ||
                path.startsWith("/api/actuator/prometheus") ||
                path.startsWith("/actuator/prometheus") ||
                path.startsWith("/api/actuator/") ||
                path.startsWith("/actuator/") ||
                // 2) C 端匿名访客需要读取的公开配置（小程序/ H5 首屏渲染依赖）
                path.startsWith("/api/config/shop-list-page-size") ||
                path.startsWith("/config/shop-list-page-size") ||
                path.startsWith("/api/config/subscribe-templates") ||
                path.startsWith("/config/subscribe-templates") ||
                // 收款码配置：H5/小程序读公众号 AppId + 支付域名（勿走 /admin/**）
                path.equals("/api/system-config/payment-code") ||
                path.equals("/system-config/payment-code") ||
                path.equals("/api/system-config/mini-program-launch") ||
                path.equals("/system-config/mini-program-launch") ||
                // 3) 微信内容安全回调：由微信服务器发起，不携带 Authorization
                path.startsWith("/api/wechat/security/") ||
                path.startsWith("/wechat/security/");
                // path.startsWith("/api/test/restart") ||
                // path.startsWith("/test/restart");
    }

    /**
     * 发送错误响应
     */
    private void sendErrorResponse(HttpServletResponse response, String message, String errorCode) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(String.format(
                "{\"code\":401,\"message\":\"%s\",\"errorCode\":\"%s\"}",
                message, errorCode
        ));
    }

    // 兼容默认构造
    public JwtAuthenticationFilter() {
        this.jwtUtilProvider = null;
        this.blacklistProvider = null;
        this.onlineSessionProvider = null;
    }
}
