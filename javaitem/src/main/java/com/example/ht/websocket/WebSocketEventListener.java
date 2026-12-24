package com.example.ht.websocket;

import com.example.ht.user.service.UserOnlineStatusService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEvent;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import org.springframework.web.socket.messaging.SessionSubscribeEvent;

import java.security.Principal;

/**
 * WebSocket事件监听器
 * 功能：
 * - 监听WebSocket连接事件
 * - 监听WebSocket断开连接事件
 * - 监听订阅事件
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WebSocketEventListener {

    private final UserOnlineStatusService userOnlineStatusService;
    private final NotificationService notificationService;


    @EventListener
    public void handleAllEvents(ApplicationEvent event) {
        if (event instanceof SessionConnectedEvent ||
                event instanceof SessionDisconnectEvent ||
                event instanceof SessionSubscribeEvent) {
            log.debug("收到WebSocket事件: {}", event.getClass().getSimpleName());
        }
    }

    /**
     * 处理WebSocket连接事件  注意:  小程序 发送不过来
     * 注意：在线状态已在UserHandshakeHandler中处理，这里只发送通知
     */
    @EventListener
    @Transactional(timeout = 10, rollbackFor = Exception.class)
    public void handleWebSocketConnectListener(SessionConnectedEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        Principal principal = headerAccessor.getUser();

        if (!(principal instanceof UserHandshakeHandler.StompPrincipal)) {
            log.debug("匿名连接，跳过状态更新");
            return;
        }

        UserHandshakeHandler.StompPrincipal stompPrincipal = (UserHandshakeHandler.StompPrincipal) principal;
        if (!stompPrincipal.isAuthenticated()) {
            log.debug("未认证连接，跳过状态更新");
            return;
        }

        Long userId = stompPrincipal.getUserId();
        String sessionId = stompPrincipal.getSessionId();
        String clientType = stompPrincipal.getClientType();

        try {
            log.info("STOMP连接建立: userId={}, sessionId={}, client={}",
                    userId, maskSessionId(sessionId), clientType);

            // 数据库状态已经在HandshakeHandler中更新了
            // 只需要发送通知
            notificationService.handleOnlineStatusNotification(userId, true, 1);

        } catch (Exception e) {
            log.error("处理连接事件失败: userId={}", userId, e);
        }
    }

    /**
     * 处理WebSocket断开连接事件
     * 步骤:
     * 1. 提取用户信息和sessionId
     * 2. 更新数据库状态为离线
     * 3. 发送离线状态通知
     */
    @EventListener
    @Transactional(timeout = 10, rollbackFor = Exception.class)
    public void handleWebSocketDisconnectListener(SessionDisconnectEvent event) {
        StompHeaderAccessor headers = StompHeaderAccessor.wrap(event.getMessage());
        Principal principal = headers.getUser();

        if (principal instanceof UserHandshakeHandler.StompPrincipal) {
            UserHandshakeHandler.StompPrincipal stompPrincipal = (UserHandshakeHandler.StompPrincipal) principal;

            if (stompPrincipal.isAuthenticated()) {
                Long userId = stompPrincipal.getUserId();
                String sessionId = stompPrincipal.getSessionId();
                String clientType = stompPrincipal.getClientType();

                try {
                    log.info("STOMP连接断开: userId={}, sessionId={}, client={}",
                            userId, maskSessionId(sessionId), clientType);



                    // 根据sessionId精确更新状态
                    userOnlineStatusService.userDisconnected(userId, sessionId);

                    // 发送离线通知
                    notificationService.handleOnlineStatusNotification(userId, false, 0);

                } catch (Exception e) {
                    log.error("处理断开事件失败: userId={}", userId, e);
                }
            }
        }
    }

    /**
     * 处理订阅事件
     */
    @EventListener
    public void handleSubscription(SessionSubscribeEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        String destination = headerAccessor.getDestination();
        Principal principal = headerAccessor.getUser();

        if (principal instanceof UserHandshakeHandler.StompPrincipal && destination != null) {
            UserHandshakeHandler.StompPrincipal stompPrincipal = (UserHandshakeHandler.StompPrincipal) principal;

            if (stompPrincipal.isAuthenticated()) {
                Long userId = stompPrincipal.getUserId();
                log.debug("用户订阅: userId={}, destination={}", userId, destination);
            }
        }
    }

    /**
     * 隐藏部分sessionId用于日志安全
     */
    private String maskSessionId(String sessionId) {
        if (sessionId == null || sessionId.length() <= 8) {
            return "***";
        }
        return sessionId.substring(0, 4) + "***" + sessionId.substring(sessionId.length() - 4);
    }
}