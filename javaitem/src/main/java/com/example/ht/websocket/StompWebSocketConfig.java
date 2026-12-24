package com.example.ht.websocket;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * STOMP WebSocket配置类
 * 功能：
 * - 配置STOMP消息代理
 * - 注册STOMP端点
 * - 配置认证拦截器和线程池
 */
@Configuration
@EnableWebSocketMessageBroker
@Slf4j
@RequiredArgsConstructor
public class StompWebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final UserHandshakeHandler userHandshakeHandler;
    private final AuthChannelInterceptor authChannelInterceptor;

    @Value("${websocket.allowed-origins:*}")
    private String[] allowedOrigins;

    /**
     * 配置消息代理
     */
    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        // 启用简单内存消息代理
        config.enableSimpleBroker("/topic", "/queue", "/user");
        // 客户端发送消息的前缀
        config.setApplicationDestinationPrefixes("/app");
        // 用户目的地前缀（用于私聊）
        config.setUserDestinationPrefix("/user");

        log.info("STOMP消息代理配置完成: 代理前缀=/topic,/queue,/user, 应用前缀=/app, 用户前缀=/user");
    }

    /**
     * 注册STOMP端点
     * - /ws/chat: 浏览器端点（支持SockJS）
     * - /ws/chat-miniapp: 小程序端点（纯WebSocket + STOMP）
     */
    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // 浏览器端点（支持SockJS降级）
        registry.addEndpoint("/ws/chat")
                .setHandshakeHandler(userHandshakeHandler)
                .setAllowedOriginPatterns(allowedOrigins)
                .withSockJS();

        log.info("STOMP端点注册完成: /ws/chat (浏览器+SockJS), /ws/chat-miniapp (小程序+纯WebSocket)");
    }

    /**
     * 配置入站通道拦截器
     */
    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(authChannelInterceptor)
                .taskExecutor()
                .corePoolSize(5)
                .maxPoolSize(10)
                .queueCapacity(500);

        log.info("STOMP入站通道配置完成，使用拦截器: {}", authChannelInterceptor.getClass().getSimpleName());
    }

    /**
     * 配置出站通道
     */
    @Override
    public void configureClientOutboundChannel(ChannelRegistration registration) {
        registration.interceptors(new org.springframework.messaging.support.ChannelInterceptor() {
            @Override
            public org.springframework.messaging.Message<?> preSend(org.springframework.messaging.Message<?> message,
                    org.springframework.messaging.MessageChannel channel) {
                return authChannelInterceptor.validateOutbound(message, channel);
            }
        });
        registration.taskExecutor()
                .corePoolSize(5)
                .maxPoolSize(10)
                .queueCapacity(500);

        log.info("STOMP出站通道配置完成");
    }
}
