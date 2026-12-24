package com.example.ht.websocket;

import com.example.ht.service.MessageInfoService;
import com.example.ht.user.service.UserOnlineStatusService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import javax.annotation.PreDestroy;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;

@Slf4j
@Component
@RequiredArgsConstructor
public class NativeWebSocketHandler extends TextWebSocketHandler {

    // 会话存储映射
    private static final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();
    private static final Map<Long, WebSocketSession> userSessions = new ConcurrentHashMap<>();
    private static final Map<String, LocalDateTime> heartbeats = new ConcurrentHashMap<>(); // 改为 LocalDateTime
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private ScheduledFuture<?> heartbeatTask;
    private final MessageInfoService messageInfoService;
    private final UserOnlineStatusService userOnlineStatusService;
    @org.springframework.beans.factory.annotation.Autowired
    private com.example.ht.user.service.UserSessionVersionService sessionVersions;

    private boolean validSession(WebSocketSession session) {
        Object userId = session.getAttributes().get("userId");
        if (userId == null) return true;
        Object version = session.getAttributes().get("authVersion");
        try {
            if (sessionVersions.currentVersion(userId.toString()) == (version == null ? 0L : ((Number) version).longValue())) return true;
        } catch (RuntimeException ignored) { }
        try { session.close(org.springframework.web.socket.CloseStatus.POLICY_VIOLATION); }
        catch (IOException ignored) { }
        return false;
    }

    @Value("${websocket.session.timeout:70}")
    private int sessionTimeoutSeconds;  // 会话超时时间（秒）

    @Value("${websocket.heartbeat.interval:30}")
    private int heartbeatIntervalSeconds;  // 心跳检测间隔（秒）

    /**
     * 初始化心跳检测
     */
    public void initHeartbeatCheck(TaskScheduler taskScheduler) {
        // 使用配置的心跳间隔
        heartbeatTask = taskScheduler.scheduleAtFixedRate(this::checkHeartbeats,
                Instant.now().plusSeconds(heartbeatIntervalSeconds),
                java.time.Duration.ofSeconds(heartbeatIntervalSeconds));
        log.info("WebSocket心跳检测已初始化，检测间隔：{}秒，超时时间：{}秒",
                heartbeatIntervalSeconds, sessionTimeoutSeconds);
    }

    /**
     * 连接建立处理
     */
    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        // 获取握手时设置的sessionId（带前缀的）
        String sessionId = (String) session.getAttributes().get("sessionId");
        if (sessionId == null) {
            // 如果没有设置，使用原生sessionId（确保有前缀）
            sessionId = "ws_" + session.getId();
            session.getAttributes().put("sessionId", sessionId);
        }

        sessions.put(sessionId, session);
        heartbeats.put(sessionId, LocalDateTime.now()); // 使用 LocalDateTime

        // 获取用户信息
        Long userId = (Long) session.getAttributes().get("userId");
        String clientType = (String) session.getAttributes().get("clientType");

        if (userId != null) {
            // 清理同一用户的旧连接
            WebSocketSession oldSession = userSessions.get(userId);
            if (oldSession != null && oldSession.isOpen()) {
                try {
                    String oldSessionId = (String) oldSession.getAttributes().get("sessionId");
                    oldSession.close();
                    log.info("关闭旧连接: userId={}, sessionId={}", userId, maskSessionId(oldSessionId));
                } catch (IOException e) {
                    log.warn("关闭旧连接失败: userId={}", userId, e);
                }
            }

            // 原子创建/更新当前会话并清理旧会话，避免并发握手产生死锁。
            userOnlineStatusService.replaceUserSession(userId, sessionId, clientType);

            userSessions.put(userId, session);
            log.info("原生WebSocket连接建立: userId={}, sessionId={}, client={}",
                    userId, maskSessionId(sessionId), clientType);
        }

        super.afterConnectionEstablished(session);
    }

    /**
     * 处理文本消息
     */
    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        if (!validSession(session)) return;
        String payload = message.getPayload();
        Long userId = (Long) session.getAttributes().get("userId");
        String sessionId = (String) session.getAttributes().get("sessionId");

        log.debug("收到原生消息: userId={}, payload={}", userId, payload);

        // 处理JSON格式的心跳消息
        if (payload != null && payload.trim().startsWith("{")) {
            try {
                JsonNode jsonNode = OBJECT_MAPPER.readTree(payload);

                // 检查是否是心跳消息
                if (jsonNode.has("destination") && "heartbeat".equals(jsonNode.get("destination").asText())) {
                    JsonNode payloadNode = jsonNode.get("payload");
                    if (payloadNode != null && "ping".equals(payloadNode.asText())) {
                        handleHeartbeat(sessionId);
                        if (userId != null) {
                            userOnlineStatusService.userHeartbeat(userId, sessionId);
                        }
                        session.sendMessage(new TextMessage("{\"type\":\"pong\",\"timestamp\":" + System.currentTimeMillis() + "}"));
                        return;
                    }
                }
            } catch (Exception e) {
                log.warn("解析JSON消息失败: {}", payload, e);
            }
        }

        // 处理纯文本心跳消息
        if ("ping".equals(payload) || "heartbeat".equals(payload)) {
            handleHeartbeat(sessionId);
            if (userId != null) {
                userOnlineStatusService.userHeartbeat(userId, sessionId);
            }
            session.sendMessage(new TextMessage("pong"));
            return;
        }

        // 处理其他业务消息
        super.handleTextMessage(session, message);
    }

    /**
     * 连接关闭处理
     */
    @Override
    public void afterConnectionClosed(WebSocketSession session, org.springframework.web.socket.CloseStatus status) throws Exception {
        String sessionId = (String) session.getAttributes().get("sessionId");
        sessions.remove(sessionId);
        heartbeats.remove(sessionId);

        Long userId = (Long) session.getAttributes().get("userId");
        if (userId != null) {
            // 只移除当前会话
            WebSocketSession currentSession = userSessions.get(userId);
            if (currentSession != null) {
                String currentSessionId = (String) currentSession.getAttributes().get("sessionId");
                if (currentSessionId != null && currentSessionId.equals(sessionId)) {
                    userSessions.remove(userId);
                    // 更新用户离线状态
                    userOnlineStatusService.userDisconnected(userId, sessionId);
                }
            }
            log.info("原生WebSocket连接关闭: userId={}, sessionId={}", userId, maskSessionId(sessionId));
        }

        super.afterConnectionClosed(session, status);
    }

    /**
     * 更新心跳时间
     */
    private void handleHeartbeat(String sessionId) {
        heartbeats.put(sessionId, LocalDateTime.now()); // 使用 LocalDateTime
        log.trace("心跳更新: sessionId={}", maskSessionId(sessionId));
    }

    /**
     * 检查心跳，关闭超时会话
     */
    private void checkHeartbeats() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime timeoutThreshold = now.minusSeconds(sessionTimeoutSeconds);

        log.trace("心跳检测开始: 当前时间={}, 超时阈值={}", now, timeoutThreshold);

        heartbeats.entrySet().removeIf(entry -> {
            String sessionId = entry.getKey();
            LocalDateTime lastHeartbeat = entry.getValue();

            log.trace("检查会话: sessionId={}, 最后心跳={}", maskSessionId(sessionId), lastHeartbeat);

            if (lastHeartbeat.isBefore(timeoutThreshold)) {
                WebSocketSession session = sessions.get(sessionId);
                if (session != null && session.isOpen()) {
                    try {
                        Long userId = (Long) session.getAttributes().get("userId");
                        log.warn("心跳超时关闭连接: userId={}, sessionId={}, 最后心跳时间={}, 超时阈值={}",
                                userId, maskSessionId(sessionId), lastHeartbeat, timeoutThreshold);

                        if (userId != null) {
                            userOnlineStatusService.userDisconnected(userId, sessionId);
                        }
                        session.close();
                    } catch (IOException e) {
                        log.warn("关闭超时连接失败: sessionId={}", maskSessionId(sessionId), e);
                    }
                }
                sessions.remove(sessionId);
                return true;
            }
            return false;
        });
    }
    /**
     * 向指定用户发送消息
     */
    public void sendToUserNative(Long userId, String message) {
        WebSocketSession session = userSessions.get(userId);
        if (session != null && session.isOpen() && validSession(session)) {
            try {
                String sessionId = (String) session.getAttributes().get("sessionId");
                session.sendMessage(new TextMessage(message));
                log.debug("发送原生消息成功: userId={}, sessionId={}", userId, maskSessionId(sessionId));
            } catch (IOException e) {
                log.warn("发送原生消息失败: userId={}", userId);
                userSessions.remove(userId);
                // 更新用户离线状态前，确保 session 仍然可用
                if (session != null && session.getAttributes() != null) {
                    String sessionId = (String) session.getAttributes().get("sessionId");
                    if (sessionId != null) {
                        userOnlineStatusService.userDisconnected(userId, sessionId);
                    }
                }
            }
        }
    }

    /**
     * 广播消息
     */
    public void broadcastNative(String message) {
        sessions.forEach((sessionId, session) -> {
            if (session.isOpen() && validSession(session)) {
                try {
                    session.sendMessage(new TextMessage(message));
                } catch (IOException e) {
                    log.warn("广播消息失败: sessionId={}", maskSessionId(sessionId));
                    Long userId = (Long) session.getAttributes().get("userId");
                    if (userId != null) {
                        // 更新用户离线状态
                        userOnlineStatusService.userDisconnected(userId, sessionId);
                    }
                }
            }
        });
    }

    /**
     * 隐藏sessionId用于安全日志
     */
    private String maskSessionId(String sessionId) {
        if (sessionId == null || sessionId.length() <= 8) return "***";
        return sessionId.substring(0, 4) + "***" + sessionId.substring(sessionId.length() - 4);
    }

    /**
     * 清理资源
     */
    @PreDestroy
    public void destroy() {
        if (heartbeatTask != null) {
            heartbeatTask.cancel(true);
        }

        // 关闭所有会话并更新在线状态
        sessions.forEach((sessionId, session) -> {
            try {
                Long userId = (Long) session.getAttributes().get("userId");
                if (userId != null) {
                    userOnlineStatusService.userDisconnected(userId, sessionId);
                }
                if (session.isOpen()) {
                    session.close();
                }
            } catch (IOException e) {
                log.warn("关闭会话失败: sessionId={}", maskSessionId(sessionId), e);
            }
        });

        sessions.clear();
        userSessions.clear();
        heartbeats.clear();
    }
}
