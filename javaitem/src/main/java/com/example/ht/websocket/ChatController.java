package com.example.ht.websocket;

import com.example.ht.chat.dto.ChatSendDTO;
import com.example.ht.chat.service.ChatService;
import com.example.ht.chat.service.ChatConnectionService;
import com.example.ht.chat.service.ChatAntiSpamService;
import com.example.ht.push.service.ChatRealtimePushService;
import com.example.ht.common.ErrorCode;
import com.example.ht.exception.BusinessException;
import com.example.ht.push.service.ChatRealtimePushService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

import java.util.Date;
import java.util.Map;
import java.util.HashMap;
import java.util.List;

/**
 *
 * ✅ 实时消息发送 (/chat/send) - 通过WebSocket推送消息
 *
 * ✅ 心跳检测 (/chat/heartbeat) - 维持连接活跃，30秒间隔
 *
 * ✅ 重连处理 (/chat/reconnect) - 断线重连时的消息补偿
 *
 * ✅ 实时已读标记 (/chat/mark-read) - 实时更新已读状态
 *
 * ✅ ACK确认机制 - 消息送达确认
 */
@Slf4j
@Controller
public class ChatController {

    private final SimpMessagingTemplate messagingTemplate;
    private final ChatService chatService;
    private final ChatConnectionService connectionService;
    private final ChatAntiSpamService antiSpamService;
    private final WebSocketService webSocketService;
    private final ChatRealtimePushService chatRealtimePushService;

    public ChatController(SimpMessagingTemplate messagingTemplate, 
                         ChatService chatService,
                         ChatConnectionService connectionService,
                         ChatAntiSpamService antiSpamService,
                         WebSocketService webSocketService,
                         ChatRealtimePushService chatRealtimePushService) {
        this.messagingTemplate = messagingTemplate;
        this.chatService = chatService;
        this.connectionService = connectionService;
        this.antiSpamService = antiSpamService;
        this.webSocketService = webSocketService;
        this.chatRealtimePushService = chatRealtimePushService;
    }

    @MessageMapping("/chat/send")
    public void send(@Payload Map<String, Object> payload, SimpMessageHeaderAccessor headerAccessor) {
        Long fromUserId = null;
        String clientMsgId = (String) payload.get("clientMsgId");
        
        try {
            // 从 STOMP 连接的 Principal 取当前用户ID
            fromUserId = toLong(headerAccessor.getUser() == null ? null : headerAccessor.getUser().getName());
            Long toUserId = toLong(payload.get("toUserId"));
            
            if (fromUserId == null || toUserId == null) {
                log.warn("WS send missing userId/toUserId, payload={}", payload);
                sendErrorAck(fromUserId, clientMsgId, ErrorCode.BAD_REQUEST.code(), "未认证或参数缺失");
                return;
            }
            
            // 防止并发重复发送
            if (!connectionService.tryLockMessage(fromUserId, clientMsgId)) {
                log.warn("消息发送被锁定，可能重复: userId={}, clientMsgId={}", fromUserId, clientMsgId);
                sendErrorAck(fromUserId, clientMsgId, ErrorCode.CHAT_MESSAGE_DUPLICATE.code(), "消息正在处理中，请勿重复发送");
                return;
            }
            
            try {
                ChatSendDTO dto = new ChatSendDTO();
                dto.setToUserId(toUserId);
                dto.setClientMsgId(clientMsgId);
                Object mt = payload.getOrDefault("messageType", 1);
                dto.setMessageType(mt instanceof Number ? ((Number) mt).intValue() : 1);
                dto.setContent((String) payload.get("content"));
                dto.setMediaUrl((String) payload.get("mediaUrl"));
                dto.setDuration(payload.get("duration") instanceof Number ? ((Number) payload.get("duration")).intValue() : null);
                dto.setSessionId((String) payload.get("sessionId"));
                
                String serverMsgId = chatService.send(fromUserId, dto);
                payload.put("serverMsgId", serverMsgId);
                payload.put("timestamp", System.currentTimeMillis());
                
                // 发送成功ACK给发送方
                Map<String, Object> ack = new HashMap<>();
                ack.put("ack", "SUCCESS");
                ack.put("clientMsgId", clientMsgId);
                ack.put("serverMsgId", serverMsgId);
                ack.put("timestamp", System.currentTimeMillis());
                messagingTemplate.convertAndSendToUser(String.valueOf(fromUserId), "/queue/acks", ack);
                
                // 记录ACK状态
                connectionService.recordAckStatus(fromUserId, clientMsgId, serverMsgId, "SUCCESS");
                
                // 推送给接收方（如果在线）
                boolean recipientOnline = connectionService.isUserOnline(toUserId);
                if (recipientOnline) {
                    webSocketService.sendToUser(toUserId, "/queue/messages", payload);
                    
                    // 同时推送未读数更新
                    int unreadCount = chatService.getSessionUnreadCount(toUserId, dto.getSessionId());
                    Map<String, Object> unreadUpdate = new HashMap<>();
                    unreadUpdate.put("type", "UNREAD_UPDATE");
                    unreadUpdate.put("sessionId", dto.getSessionId());
                    unreadUpdate.put("unreadCount", unreadCount);
                    unreadUpdate.put("totalUnreadCount", chatService.getTotalUnreadCount(toUserId));
                    webSocketService.sendToUser(toUserId, "/queue/unread", unreadUpdate);
                }
                String preview = dto.getContent();
                if (preview == null || preview.isEmpty()) {
                    preview = dto.getMessageType() != null && dto.getMessageType() == 2 ? "[图片]" : "您收到一条新消息";
                }
                chatRealtimePushService.notifyOfflineIfEnabled(toUserId, recipientOnline, preview, dto.getSessionId());
                
            } finally {
                // 释放消息锁
                connectionService.unlockMessage(fromUserId, clientMsgId);
            }
            
        } catch (BusinessException e) {
            log.error("WS /chat/send 业务异常: {}", e.getMessage(), e);
            sendErrorAck(fromUserId, clientMsgId, e.getCode(), e.getMessage());
            
            // 记录失败的ACK状态
            if (fromUserId != null && clientMsgId != null) {
                connectionService.recordAckStatus(fromUserId, clientMsgId, null, "ERROR");
            }
        } catch (Exception e) {
            log.error("WS /chat/send 系统异常: {}", e.getMessage(), e);
            sendErrorAck(fromUserId, clientMsgId, ErrorCode.ERROR.code(), "系统错误");
            
            // 记录失败的ACK状态
            if (fromUserId != null && clientMsgId != null) {
                connectionService.recordAckStatus(fromUserId, clientMsgId, null, "ERROR");
            }
        }
    }

    @MessageMapping("/chat/heartbeat")
    public void heartbeat(@Payload Map<String, Object> payload, SimpMessageHeaderAccessor headerAccessor) {
        Long userId = toLong(headerAccessor.getUser() == null ? null : headerAccessor.getUser().getName());
        if (userId != null) {
            try {
                // 防刷检查
                Map<String, Object> antiSpamParams = new HashMap<>();
                antiSpamParams.put("sessionId", headerAccessor.getSessionId());
                
                ChatAntiSpamService.RateLimitResult rateLimitResult = 
                    antiSpamService.checkRateLimit(userId, ChatAntiSpamService.RateLimitType.HEARTBEAT, antiSpamParams);
                
                if (!rateLimitResult.isAllowed()) {
                    log.warn("心跳频率过快: userId={}, reason={}", userId, rateLimitResult.getReason());
                    return; // 忽略过快的心跳
                }
                
                String sessionId = headerAccessor.getSessionId();
                
                // 更新心跳时间
                if (connectionService instanceof com.example.ht.chat.service.impl.ChatConnectionServiceImpl) {
                    ((com.example.ht.chat.service.impl.ChatConnectionServiceImpl) connectionService)
                        .updateHeartbeat(userId, sessionId);
                }
                
                // 记录操作
                antiSpamService.recordOperation(userId, ChatAntiSpamService.RateLimitType.HEARTBEAT, antiSpamParams);
                
                // 发送心跳响应
                Map<String, Object> response = new HashMap<>();
                response.put("type", "HEARTBEAT_ACK");
                response.put("timestamp", System.currentTimeMillis());
                response.put("totalUnreadCount", chatService.getTotalUnreadCount(userId));
                response.put("online", connectionService.isUserOnline(userId));
                messagingTemplate.convertAndSendToUser(String.valueOf(userId), "/queue/heartbeat", response);
            } catch (Exception e) {
                log.error("处理心跳异常: userId={}", userId, e);
            }
        }
    }

    @MessageMapping("/chat/reconnect")
    public void handleReconnect(@Payload Map<String, Object> payload, SimpMessageHeaderAccessor headerAccessor) {
        Long userId = toLong(headerAccessor.getUser() == null ? null : headerAccessor.getUser().getName());
        if (userId == null) {
            return;
        }
        
        try {
            // 防刷检查
            Map<String, Object> antiSpamParams = new HashMap<>();
            antiSpamParams.put("sessionId", headerAccessor.getSessionId());
            
            ChatAntiSpamService.RateLimitResult rateLimitResult = 
                antiSpamService.checkRateLimit(userId, ChatAntiSpamService.RateLimitType.RECONNECT, antiSpamParams);
            
            if (!rateLimitResult.isAllowed()) {
                log.warn("重连频率过快: userId={}, reason={}", userId, rateLimitResult.getReason());
                sendErrorAck(userId, "reconnect", ErrorCode.TOO_MANY_REQUESTS.code(), "重连频率过快，请稍后再试");
                return;
            }
            
            String sessionId = headerAccessor.getSessionId();
            Long lastActiveTime = toLong(payload.get("lastActiveTime"));
            
            // 记录操作
            antiSpamService.recordOperation(userId, ChatAntiSpamService.RateLimitType.RECONNECT, antiSpamParams);
            
            // 处理用户重连
            connectionService.onUserConnect(userId, sessionId, lastActiveTime);
            
            // 获取补偿消息
            List<Map<String, Object>> compensationMessages = 
                connectionService.getCompensationMessages(userId, lastActiveTime);
            
            // 获取待确认的ACK消息
            List<Map<String, Object>> pendingAcks = 
                connectionService.getPendingAckMessages(userId, sessionId);
            
            // 发送重连确认
            Map<String, Object> reconnectData = new HashMap<>();
            reconnectData.put("type", "RECONNECT_ACK");
            reconnectData.put("compensationCount", compensationMessages.size());
            reconnectData.put("pendingAckCount", pendingAcks.size());
            reconnectData.put("totalUnreadCount", chatService.getTotalUnreadCount(userId));
            reconnectData.put("timestamp", System.currentTimeMillis());
            messagingTemplate.convertAndSendToUser(String.valueOf(userId), "/queue/reconnect", reconnectData);
            
            // 推送补偿消息
            for (Map<String, Object> message : compensationMessages) {
                String messageType = (String) message.get("type");
                if ("MESSAGE".equals(messageType)) {
                    messagingTemplate.convertAndSendToUser(String.valueOf(userId), "/queue/messages", message);
                } else if ("UNREAD_UPDATE_BATCH".equals(messageType)) {
                    messagingTemplate.convertAndSendToUser(String.valueOf(userId), "/queue/unread", message);
                }
            }
            
            // 重发失败的ACK
            for (Map<String, Object> ack : pendingAcks) {
                messagingTemplate.convertAndSendToUser(String.valueOf(userId), "/queue/acks", ack);
            }
            
        } catch (BusinessException e) {
            log.error("WS /chat/reconnect 业务异常: {}", e.getMessage(), e);
            sendErrorAck(userId, "reconnect", e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("WS /chat/reconnect 系统异常: {}", e.getMessage(), e);
            sendErrorAck(userId, "reconnect", ErrorCode.ERROR.code(), "重连失败");
        }
    }

    @MessageMapping("/chat/mark-read")
    public void markAsRead(@Payload Map<String, Object> payload, SimpMessageHeaderAccessor headerAccessor) {
        Long userId = toLong(headerAccessor.getUser() == null ? null : headerAccessor.getUser().getName());
        if (userId == null) {
            return;
        }
        
        try {
            String sessionId = (String) payload.get("sessionId");
            if (sessionId != null) {
                // 标记会话为已读
                com.example.ht.chat.dto.ReadDTO readDTO = new com.example.ht.chat.dto.ReadDTO();
                readDTO.setSessionId(sessionId);
                chatService.read(userId, readDTO);
                
                // 发送已读确认
                Map<String, Object> readAck = new HashMap<>();
                readAck.put("type", "READ_ACK");
                readAck.put("sessionId", sessionId);
                readAck.put("totalUnreadCount", chatService.getTotalUnreadCount(userId));
                messagingTemplate.convertAndSendToUser(String.valueOf(userId), "/queue/read-ack", readAck);
            }
        } catch (BusinessException e) {
            log.error("WS /chat/mark-read 业务异常: {}", e.getMessage(), e);
            sendErrorAck(userId, "mark-read", e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("WS /chat/mark-read 系统异常: {}", e.getMessage(), e);
            sendErrorAck(userId, "mark-read", ErrorCode.ERROR.code(), "标记已读失败");
        }
    }

    private void sendErrorAck(Long userId, Object clientMsgId, int code, String message) {
        if (userId == null) {
            return;
        }
        Map<String, Object> ack = new HashMap<>();
        ack.put("ack", "ERROR");
        ack.put("code", code);
        ack.put("message", message);
        ack.put("clientMsgId", clientMsgId);
        ack.put("timestamp", System.currentTimeMillis());
        messagingTemplate.convertAndSendToUser(String.valueOf(userId), "/queue/acks", ack);
    }

    private Long toLong(Object v) {
        if (v == null) return null;
        if (v instanceof Number) return ((Number) v).longValue();
        try { return Long.parseLong(String.valueOf(v)); } catch (Exception e) { return null; }
    }
}
