package com.example.ht.websocket;

import com.example.ht.util.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import java.security.Principal;

/**
 * STOMP认证通道拦截器
 * 功能：
 * - 在CONNECT和SEND命令时进行Token认证
 * - 支持多种Token传递方式（Authorization头、X-Token头、token参数）
 * - 设置认证用户信息到STOMP会话中
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuthChannelInterceptor implements ChannelInterceptor {

    private final JwtUtil jwtUtil;
    private final java.util.Map<String, String> sessionTokens = new java.util.concurrent.ConcurrentHashMap<>();

    @org.springframework.context.event.EventListener
    public void disconnected(org.springframework.web.socket.messaging.SessionDisconnectEvent event) {
        sessionTokens.remove(event.getSessionId());
    }

    public Message<?> validateOutbound(Message<?> message, MessageChannel channel) {
        String sessionId = org.springframework.messaging.simp.SimpMessageHeaderAccessor.getSessionId(message.getHeaders());
        String token = sessionId == null ? null : sessionTokens.get(sessionId);
        return token != null && !jwtUtil.validateToken(token) ? null : message;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (accessor != null && (accessor.getCommand() == StompCommand.SEND || accessor.getCommand() == StompCommand.SUBSCRIBE)) {
            String savedToken = accessor.getSessionId() == null ? null : sessionTokens.get(accessor.getSessionId());
            if (savedToken == null || !jwtUtil.validateToken(savedToken)) return null;
            return message;
        }

        if (accessor != null && (accessor.getCommand() == StompCommand.CONNECT || accessor.getCommand() == StompCommand.SEND)) {
            // 尝试从多种方式获取Token
            String token = extractTokenFromHeaders(accessor);

            if (token != null) {
                try {
                    String jwt = token.startsWith("Bearer ") ? token.substring(7) : token;
                    String userIdStr = jwtUtil.getUserIdFromToken(jwt);

                    if (userIdStr != null) {
                        Long userId = Long.parseLong(userIdStr);
                        String clientType = determineClientTypeFromHeaders(accessor);
                        Principal principal = new UserHandshakeHandler.StompPrincipal(userIdStr, userId, clientType);

                        accessor.setUser(principal);
                        if (accessor.getSessionId() != null) sessionTokens.put(accessor.getSessionId(), jwt);
                        log.debug("STOMP认证成功: userId={}", userId);
                    }
                } catch (Exception e) {
                    log.warn("STOMP认证失败: {}", e.getMessage());
                    // 拒绝未认证的连接请求
                    if (accessor.getCommand() == StompCommand.CONNECT) {
                        return null;
                    }
                }
            } else if (accessor.getCommand() == StompCommand.CONNECT) {
                log.warn("CONNECT请求未提供认证Token");
                return null; // 拒绝没有Token的连接请求
            }
        }
        return message;
    }

    /**
     * 从STOMP头中提取Token（支持多种方式）
     */
    private String extractTokenFromHeaders(StompHeaderAccessor accessor) {
        // 1. 标准Authorization头
        String token = accessor.getFirstNativeHeader("Authorization");

        // 2. 自定义X-Token头（小程序兼容）
        if (token == null) {
            token = accessor.getFirstNativeHeader("X-Token");
        }

        // 3. 从STOMP帧的headers中获取（小程序可能这样传递）
        if (token == null && accessor.getNativeHeader("token") != null) {
            token = accessor.getNativeHeader("token").get(0);
        }

        return token;
    }

    /**
     * 从请求头中确定客户端类型
     */
    private String determineClientTypeFromHeaders(StompHeaderAccessor accessor) {
        String userAgent = accessor.getFirstNativeHeader("User-Agent");
        if (userAgent == null) {
            return "unknown";
        }

        userAgent = userAgent.toLowerCase();
        if (userAgent.contains("miniprogram") || userAgent.contains("micromessenger")) {
            return "miniapp";
        } else if (userAgent.contains("mobile")) {
            if (userAgent.contains("iphone") || userAgent.contains("ipad")) {
                return "ios";
            } else {
                return "android";
            }
        } else {
            return "web";
        }
    }
}
