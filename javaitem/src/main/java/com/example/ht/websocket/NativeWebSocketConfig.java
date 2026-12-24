package com.example.ht.websocket;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.support.HttpSessionHandshakeInterceptor;

/**
 * 原生WebSocket配置类
 * 功能：
 * - 注册原生WebSocket处理器
 * - 为小程序提供纯WebSocket支持
 */
@Configuration
@EnableWebSocket
@Slf4j
@RequiredArgsConstructor
public class NativeWebSocketConfig implements WebSocketConfigurer {

    private final UserHandshakeHandler userHandshakeHandler;
    private final NativeWebSocketHandler nativeWebSocketHandler;
    private final MoveWebSocketHandler moveWebSocketHandler;
    private final TaskScheduler taskScheduler; // 使用统一的TaskScheduler

    @Value("${websocket.allowed-origins:*}")
    private String[] allowedOrigins;

    /**
     * 注册原生WebSocket处理器
     * 使用同一个端点 /ws/chat-miniapp 提供原生WebSocket支持
     */
    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        log.info("开始注册原生WebSocket处理器...");

        // 为同一个端点注册原生WebSocket处理器
        registry.addHandler(nativeWebSocketHandler, "/ws/chat-miniapp")
                .setHandshakeHandler(userHandshakeHandler)
                .setAllowedOriginPatterns(allowedOrigins)
                .addInterceptors(new HttpSessionHandshakeInterceptor());
        // 搬家进度 WebSocket
        registry.addHandler(moveWebSocketHandler, "/ws/move")
                .setAllowedOriginPatterns(allowedOrigins);
        // 初始化心跳检测
        nativeWebSocketHandler.initHeartbeatCheck(taskScheduler);

        log.info("原生WebSocket处理器注册完成: /ws/chat-miniapp");
        log.info("处理器类型: {}", nativeWebSocketHandler.getClass().getSimpleName());
        log.info("允许的源: {}", String.join(", ", allowedOrigins));
    }
}