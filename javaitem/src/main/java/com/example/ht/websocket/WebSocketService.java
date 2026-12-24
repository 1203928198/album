package com.example.ht.websocket;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.stereotype.Service;

/**
 * WebSocket消息发送服务
 * 功能：
 * - 向特定用户发送消息（同时支持STOMP和原生WebSocket）
 * - 广播消息到所有订阅者
 * - 统一的消息发送入口
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WebSocketService {

    private final SimpMessageSendingOperations messagingTemplate;
    private final NativeWebSocketHandler nativeWebSocketHandler;
    private final ObjectMapper objectMapper;

    /**
     * 向特定用户发送消息（双协议支持）
     */
    public void sendToUser(Long userId, String destination, Object payload) {
        try {
            // 1. 发送STOMP消息（浏览器端）
            messagingTemplate.convertAndSendToUser(
                    userId.toString(),
                    destination,
                    payload
            );

            // 2. 发送原生WebSocket消息（小程序端）
            String nativeMessage = convertToNativeMessage(destination, payload);
            nativeWebSocketHandler.sendToUserNative(userId, nativeMessage);

            log.debug("发送消息成功: userId={}, destination={}", userId, destination);
        } catch (Exception e) {
            log.warn("发送消息失败: userId={}, destination={}, error={}",
                    userId, destination, e.getMessage());
        }
    }

    /**
     * 广播消息到所有订阅者（双协议支持）
     */
    public void broadcast(String destination, Object payload) {
        try {
            // STOMP广播
            messagingTemplate.convertAndSend(destination, payload);

            // 原生WebSocket广播
            String nativeMessage = convertToNativeMessage(destination, payload);
            nativeWebSocketHandler.broadcastNative(nativeMessage);

            log.debug("广播消息成功: destination={}", destination);
        } catch (Exception e) {
            log.warn("广播消息失败: destination={}, error={}", destination, e.getMessage());
        }
    }

    /**
     * 仅发送STOMP消息（用于避免循环依赖的场景）
     */
    public void sendStompOnly(Long userId, String destination, Object payload) {
        try {
            messagingTemplate.convertAndSendToUser(
                    userId.toString(),
                    destination,
                    payload
            );
            log.debug("发送STOMP消息成功: userId={}, destination={}", userId, destination);
        } catch (Exception e) {
            log.warn("发送STOMP消息失败: userId={}, destination={}, error={}",
                    userId, destination, e.getMessage());
        }
    }

    /**
     * 仅广播STOMP消息（用于避免循环依赖的场景）
     */
    public void broadcastStompOnly(String destination, Object payload) {
        try {
            messagingTemplate.convertAndSend(destination, payload);
            log.debug("广播STOMP消息成功: destination={}", destination);
        } catch (Exception e) {
            log.warn("广播STOMP消息失败: destination={}, error={}", destination, e.getMessage());
        }
    }

    /**
     * 将STOMP消息转换为原生WebSocket消息格式
     */
    private String convertToNativeMessage(String destination, Object payload) {
        try {
            // 使用JSON格式，小程序可以轻松解析
            NativeWebSocketMessage message = new NativeWebSocketMessage(destination, payload);
            return objectMapper.writeValueAsString(message);
        } catch (JsonProcessingException e) {
            log.warn("消息转换失败: destination={}", destination, e);
            // 降级处理
            return String.format("{\"destination\":\"%s\",\"payload\":%s}",
                    destination, payload.toString());
        }
    }

    /**
     * 原生WebSocket消息格式
     */
    @lombok.Data
    @lombok.AllArgsConstructor
    private static class NativeWebSocketMessage {
        private String destination;
        private Object payload;
    }
}