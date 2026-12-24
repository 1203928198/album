package com.example.ht.websocket;

import com.example.ht.service.MessageInfoService;
import com.example.ht.user.service.UserOnlineStatusService;
import com.example.ht.util.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.support.DefaultHandshakeHandler;

import java.security.Principal;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WebSocket握手处理器
 * 功能流程：
 * 1. 提取并验证JWT token
 * 2. 识别客户端类型
 * 3. 生成唯一会话ID
 * 4. 清理旧会话并记录新连接
 * 5. 返回认证主体
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UserHandshakeHandler extends DefaultHandshakeHandler {

    private final JwtUtil jwtUtil;
    private final UserOnlineStatusService userOnlineStatusService;
    private final MessageInfoService messageInfoService;

    // 存储临时的session token用于重连（token -> userId）
    private final Map<String, Long> sessionTokenCache = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();

    /**
     * 确定用户身份 - 核心握手方法
     * 步骤：
     * 1. 提取认证token
     * 2. 验证用户身份
     * 3. 生成会话ID
     * 4. 清理旧会话
     * 5. 记录连接状态
     */
    @Override
    protected Principal determineUser(org.springframework.http.server.ServerHttpRequest request,
                                      WebSocketHandler wsHandler,
                                      Map<String, Object> attributes) {
        StompPrincipal principal = null;
        String clientType = "unknown";
        String sessionToken = null;

        try {
            if (request instanceof ServletServerHttpRequest) {
                ServletServerHttpRequest servletRequest = (ServletServerHttpRequest) request;

                // 步骤1: 识别客户端类型
                clientType = determineClientType(servletRequest);

                // 步骤2: 提取认证token
                String authHeader = servletRequest.getServletRequest().getHeader("Authorization");
                String authParam = servletRequest.getServletRequest().getParameter("token");
                sessionToken = servletRequest.getServletRequest().getParameter("sessionToken");

                String token = extractToken(authHeader, authParam);

                // 步骤3: 验证token并获取用户ID
                if (token != null) {
                    String userIdStr = jwtUtil.getUserIdFromToken(token);
                    if (userIdStr != null) {
                        Long userId = Long.parseLong(userIdStr);
                        log.debug("WebSocket握手成功: userId={}, client={}", userId, clientType);
                        principal = new StompPrincipal(userIdStr, userId, clientType);
                        attributes.put("authVersion", jwtUtil.getUserSessionVersion(token));
                    }
                }
            }
        } catch (Exception e) {
            log.warn("WebSocket握手失败: {}", e.getMessage());
        }

        // 步骤4: 处理匿名用户
        if (principal == null) {
            log.warn("WebSocket握手失败 - 创建匿名连接");
            principal = new StompPrincipal("anonymous", null, clientType);
        }

        // 步骤5: 记录认证用户的连接状态
        if (principal.getUserId() != null) {
            try {
                String sessionId = generateSessionId(principal.getUserId(), principal.getClientType(), sessionToken);

                // 原子创建/更新当前会话并清理旧会话，避免并发握手产生死锁。
                boolean connected = userOnlineStatusService.replaceUserSession(
                        principal.getUserId(), sessionId, principal.getClientType());

                if (connected) {
                    log.info("WebSocket连接建立: userId={}, sessionId={}, client={}",
                            principal.getUserId(), maskSessionId(sessionId), principal.getClientType());

                    // 存储会话信息供后续使用
                    attributes.put("sessionId", sessionId);
                    attributes.put("userId", principal.getUserId());
                    attributes.put("clientType", principal.getClientType());
                    principal.setSessionId(sessionId);
                }
            } catch (Exception e) {
                log.error("记录用户连接状态异常: userId={}", principal.getUserId(), e);
            }
        }

        return principal;
    }

    /**
     * 生成唯一会话ID
     * 格式: {前缀}{userId}-{timestamp}-{随机数}
     * 重连时使用提供的sessionToken
     */
    private String generateSessionId(Long userId, String clientType, String providedToken) {
        // 优先使用重连token
        if (providedToken != null && sessionTokenCache.containsKey(providedToken)) {
            Long cachedUserId = sessionTokenCache.get(providedToken);
            if (cachedUserId.equals(userId)) {
                sessionTokenCache.remove(providedToken);
                return "reconnect-" + providedToken;
            }
        }

        // 生成新会话ID
        byte[] randomBytes = new byte[16];
        random.nextBytes(randomBytes);
        String randomPart = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);

        long timestamp = System.currentTimeMillis();
        String prefix = getSessionPrefix(clientType);

        return String.format("%s%d-%s-%s", prefix, userId, timestamp, randomPart);
    }

    /**
     * 根据客户端类型获取会话前缀
     */
    private String getSessionPrefix(String clientType) {
        switch (clientType.toLowerCase()) {
            case "miniapp": return "ma-";
            case "web": return "web-";
            case "ios": return "ios-";
            case "android": return "and-";
            default: return "unk-";
        }
    }

    /**
     * 识别客户端类型基于User-Agent
     */
    private String determineClientType(ServletServerHttpRequest request) {
        String userAgent = request.getServletRequest().getHeader("User-Agent");
        if (userAgent == null) return "unknown";

        userAgent = userAgent.toLowerCase();
        if (userAgent.contains("miniprogram") || userAgent.contains("micromessenger")) {
            return "miniapp";
        } else if (userAgent.contains("mobile")) {
            return userAgent.contains("iphone") || userAgent.contains("ipad") ? "ios" : "android";
        } else {
            return "web";
        }
    }

    /**
     * 从请求中提取token
     */
    private String extractToken(String authHeader, String authParam) {
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        } else if (authParam != null && authParam.startsWith("Bearer ")) {
            return authParam.substring(7);
        } else if (authParam != null) {
            return authParam;
        }
        return null;
    }

    /**
     * 生成用于重连的sessionToken（有效期10分钟）
     */
    public String generateSessionToken(Long userId) {
        String token = UUID.randomUUID().toString().replace("-", "");
        sessionTokenCache.put(token, userId);

        // 设置过期清理
        new java.util.Timer().schedule(
                new java.util.TimerTask() {
                    @Override
                    public void run() {
                        sessionTokenCache.remove(token);
                    }
                },
                10 * 60 * 1000
        );
        return token;
    }

    /**
     * 隐藏部分sessionId用于安全日志
     */
    private String maskSessionId(String sessionId) {
        if (sessionId == null || sessionId.length() <= 8) return "***";
        return sessionId.substring(0, 4) + "***" + sessionId.substring(sessionId.length() - 4);
    }

    /**
     * WebSocket认证主体实现
     */
    public static class StompPrincipal implements Principal {
        private final String name;
        private final Long userId;
        private final String clientType;
        private String sessionId;

        public StompPrincipal(String name, Long userId, String clientType) {
            this.name = name;
            this.userId = userId;
            this.clientType = clientType;
        }

        @Override
        public String getName() { return name; }
        public Long getUserId() { return userId; }
        public String getClientType() { return clientType; }
        public String getSessionId() { return sessionId; }
        public void setSessionId(String sessionId) { this.sessionId = sessionId; }
        public boolean isAuthenticated() { return userId != null; }

        @Override
        public String toString() {
            return "StompPrincipal{" +
                    "name='" + name + '\'' +
                    ", userId=" + userId +
                    ", clientType='" + clientType + '\'' +
                    ", sessionId='" + maskSessionId(sessionId) + '\'' +
                    ", authenticated=" + isAuthenticated() +
                    '}';
        }

        private String maskSessionId(String sessionId) {
            if (sessionId == null || sessionId.length() <= 8) return "***";
            return sessionId.substring(0, 4) + "***" + sessionId.substring(sessionId.length() - 4);
        }
    }
}
