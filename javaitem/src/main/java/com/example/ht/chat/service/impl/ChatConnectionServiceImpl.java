package com.example.ht.chat.service.impl;

import com.example.ht.chat.entity.ChatMessage;
import com.example.ht.chat.entity.ChatSession;
import com.example.ht.chat.mapper.ChatMessageMapper;
import com.example.ht.chat.mapper.ChatSessionMapper;
import com.example.ht.chat.service.ChatConnectionService;
import com.example.ht.chat.service.ChatService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 聊天连接管理服务实现类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@org.springframework.context.annotation.Primary
@Service
@RequiredArgsConstructor
public class ChatConnectionServiceImpl implements ChatConnectionService {
    
    private final RedisTemplate<String, Object> redisTemplate;
    private final ChatService chatService;
    private final ChatMessageMapper messageMapper;
    private final ChatSessionMapper sessionMapper;
    
    // Redis键前缀
    private static final String USER_ONLINE_KEY = "chat:online:";
    private static final String USER_SESSIONS_KEY = "chat:sessions:";
    private static final String ACK_PENDING_KEY = "chat:ack:pending:";
    private static final String MESSAGE_LOCK_KEY = "chat:lock:";
    private static final String HEARTBEAT_KEY = "chat:heartbeat:";
    
    // 超时时间（秒）
    private static final long ONLINE_TIMEOUT = 300; // 5分钟
    private static final long ACK_TIMEOUT = 600; // 10分钟
    private static final long MESSAGE_LOCK_TIMEOUT = 30; // 30秒
    private static final long HEARTBEAT_TIMEOUT = 90; // 90秒心跳超时
    
    @Override
    public void onUserConnect(Long userId, String sessionId, Long lastActiveTime) {
        try {
            // 1. 记录用户在线状态
            String onlineKey = USER_ONLINE_KEY + userId;
            redisTemplate.opsForValue().set(onlineKey, sessionId, ONLINE_TIMEOUT, TimeUnit.SECONDS);
            
            // 2. 添加到用户活跃会话列表
            String sessionsKey = USER_SESSIONS_KEY + userId;
            redisTemplate.opsForSet().add(sessionsKey, sessionId);
            redisTemplate.expire(sessionsKey, ONLINE_TIMEOUT, TimeUnit.SECONDS);
            
            // 3. 记录心跳时间
            String heartbeatKey = HEARTBEAT_KEY + userId + ":" + sessionId;
            redisTemplate.opsForValue().set(heartbeatKey, System.currentTimeMillis(), 
                HEARTBEAT_TIMEOUT, TimeUnit.SECONDS);
            
            log.info("用户连接成功: userId={}, sessionId={}, lastActiveTime={}", 
                userId, sessionId, lastActiveTime);
            
        } catch (Exception e) {
            log.error("处理用户连接失败: userId={}, sessionId={}", userId, sessionId, e);
        }
    }
    
    @Override
    public void onUserDisconnect(Long userId, String sessionId) {
        try {
            // 1. 从活跃会话列表中移除
            String sessionsKey = USER_SESSIONS_KEY + userId;
            redisTemplate.opsForSet().remove(sessionsKey, sessionId);
            
            // 2. 检查是否还有其他活跃会话
            Set<Object> remainingSessions = redisTemplate.opsForSet().members(sessionsKey);
            if (remainingSessions == null || remainingSessions.isEmpty()) {
                // 所有会话都断开，设置用户离线
                String onlineKey = USER_ONLINE_KEY + userId;
                redisTemplate.delete(onlineKey);
            }
            
            // 3. 清理心跳记录
            String heartbeatKey = HEARTBEAT_KEY + userId + ":" + sessionId;
            redisTemplate.delete(heartbeatKey);
            
            log.info("用户断开连接: userId={}, sessionId={}", userId, sessionId);
            
        } catch (Exception e) {
            log.error("处理用户断开连接失败: userId={}, sessionId={}", userId, sessionId, e);
        }
    }
    
    @Override
    public boolean isUserOnline(Long userId) {
        try {
            String onlineKey = USER_ONLINE_KEY + userId;
            return Boolean.TRUE.equals(redisTemplate.hasKey(onlineKey));
        } catch (Exception e) {
            log.error("检查用户在线状态失败: userId={}", userId, e);
            return false;
        }
    }
    
    @Override
    public List<String> getUserActiveSessions(Long userId) {
        try {
            String sessionsKey = USER_SESSIONS_KEY + userId;
            Set<Object> sessions = redisTemplate.opsForSet().members(sessionsKey);
            if (sessions == null || sessions.isEmpty()) {
                return Collections.emptyList();
            }
            return sessions.stream()
                .map(Object::toString)
                .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("获取用户活跃会话失败: userId={}", userId, e);
            return Collections.emptyList();
        }
    }
    
    @Override
    public List<Map<String, Object>> getCompensationMessages(Long userId, Long lastActiveTime) {
        List<Map<String, Object>> compensationMessages = new ArrayList<>();
        
        try {
            if (lastActiveTime == null) {
                // 新连接，无需补偿
                return compensationMessages;
            }
            
            Date lastActive = new Date(lastActiveTime);
            
            // 1. 获取未读消息
            List<ChatMessage> newMessages = chatService.getNewMessages(userId, lastActive);
            for (ChatMessage msg : newMessages) {
                Map<String, Object> msgData = new HashMap<>();
                msgData.put("type", "MESSAGE");
                msgData.put("fromUserId", msg.getFromUserId());
                msgData.put("toUserId", msg.getToUserId());
                msgData.put("sessionId", msg.getSessionId());
                msgData.put("serverMsgId", msg.getServerMsgId());
                msgData.put("messageType", msg.getMessageType());
                msgData.put("content", msg.getContent());
                msgData.put("mediaUrl", msg.getMediaUrl());
                msgData.put("duration", msg.getDuration());
                msgData.put("timestamp", msg.getCreateTime().getTime());
                compensationMessages.add(msgData);
            }
            
            // 2. 推送未读数更新
            Map<String, Object> unreadSummary = getUnreadSummary(userId);
            if (!unreadSummary.isEmpty()) {
                Map<String, Object> unreadUpdate = new HashMap<>();
                unreadUpdate.put("type", "UNREAD_UPDATE_BATCH");
                unreadUpdate.putAll(unreadSummary);
                compensationMessages.add(unreadUpdate);
            }
            
            log.info("生成补偿消息: userId={}, lastActiveTime={}, 消息数={}", 
                userId, lastActiveTime, compensationMessages.size());
            
        } catch (Exception e) {
            log.error("获取补偿消息失败: userId={}, lastActiveTime={}", userId, lastActiveTime, e);
        }
        
        return compensationMessages;
    }
    
    @Override
    public void recordAckStatus(Long userId, String clientMsgId, String serverMsgId, String status) {
        try {
            String ackKey = ACK_PENDING_KEY + userId + ":" + clientMsgId;
            Map<String, Object> ackData = new HashMap<>();
            ackData.put("clientMsgId", clientMsgId);
            ackData.put("serverMsgId", serverMsgId);
            ackData.put("status", status);
            ackData.put("timestamp", System.currentTimeMillis());
            
            if ("SUCCESS".equals(status)) {
                // 成功的ACK记录保留较短时间
                redisTemplate.opsForValue().set(ackKey, ackData, 60, TimeUnit.SECONDS);
            } else {
                // 失败的ACK记录保留较长时间，用于重试
                redisTemplate.opsForValue().set(ackKey, ackData, ACK_TIMEOUT, TimeUnit.SECONDS);
            }
            
        } catch (Exception e) {
            log.error("记录ACK状态失败: userId={}, clientMsgId={}, status={}", 
                userId, clientMsgId, status, e);
        }
    }
    
    @Override
    public List<Map<String, Object>> getPendingAckMessages(Long userId, String sessionId) {
        List<Map<String, Object>> pendingAcks = new ArrayList<>();
        
        try {
            // 查找该用户所有待确认的ACK记录
            String ackPattern = ACK_PENDING_KEY + userId + ":*";
            Set<String> ackKeys = redisTemplate.keys(ackPattern);
            
            if (ackKeys != null) {
                for (String key : ackKeys) {
                    Object ackData = redisTemplate.opsForValue().get(key);
                    if (ackData instanceof Map) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> ack = (Map<String, Object>) ackData;
                        String status = (String) ack.get("status");
                        
                        // 只返回失败的ACK，成功的不需要重发
                        if ("ERROR".equals(status)) {
                            pendingAcks.add(ack);
                        }
                    }
                }
            }
            
        } catch (Exception e) {
            log.error("获取待确认ACK消息失败: userId={}, sessionId={}", userId, sessionId, e);
        }
        
        return pendingAcks;
    }
    
    @Override
    public void cleanupExpiredAckRecords() {
        try {
            // Redis的TTL机制会自动清理过期记录，这里主要用于主动清理
            String pattern = ACK_PENDING_KEY + "*";
            Set<String> keys = redisTemplate.keys(pattern);
            
            if (keys != null) {
                long now = System.currentTimeMillis();
                int cleanedCount = 0;
                
                for (String key : keys) {
                    Object data = redisTemplate.opsForValue().get(key);
                    if (data instanceof Map) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> ackData = (Map<String, Object>) data;
                        Object timestampObj = ackData.get("timestamp");
                        
                        if (timestampObj instanceof Number) {
                            long timestamp = ((Number) timestampObj).longValue();
                            // 超过10分钟的记录删除
                            if (now - timestamp > ACK_TIMEOUT * 1000) {
                                redisTemplate.delete(key);
                                cleanedCount++;
                            }
                        }
                    }
                }
                
                if (cleanedCount > 0) {
                    log.info("清理过期ACK记录: 数量={}", cleanedCount);
                }
            }
            
        } catch (Exception e) {
            log.error("清理过期ACK记录失败", e);
        }
    }
    
    @Override
    public Map<String, Object> getUnreadSummary(Long userId) {
        Map<String, Object> summary = new HashMap<>();
        
        try {
            // 获取总未读数
            int totalUnreadCount = chatService.getTotalUnreadCount(userId);
            summary.put("totalUnreadCount", totalUnreadCount);
            
            // 获取各会话未读数（排除自己那侧已隐藏的会话，避免"清空会话"后重连补偿又推回红点）
            List<ChatSession> sessions = sessionMapper.selectList(
                new LambdaQueryWrapper<ChatSession>()
                    .apply(ChatSessionMapper.VISIBLE_SESSION_PREDICATE, userId)
                    .orderByDesc(ChatSession::getUpdateTime)
            );
            
            Map<String, Integer> sessionUnreadMap = new HashMap<>();
            for (ChatSession session : sessions) {
                int unreadCount = chatService.getSessionUnreadCount(userId, session.getSessionId());
                if (unreadCount > 0) {
                    sessionUnreadMap.put(session.getSessionId(), unreadCount);
                }
            }
            
            summary.put("sessionUnreadMap", sessionUnreadMap);
            
        } catch (Exception e) {
            log.error("获取未读数摘要失败: userId={}", userId, e);
        }
        
        return summary;
    }
    
    @Override
    public boolean tryLockMessage(Long userId, String clientMsgId) {
        try {
            String lockKey = MESSAGE_LOCK_KEY + userId + ":" + clientMsgId;
            Boolean success = redisTemplate.opsForValue().setIfAbsent(
                lockKey, "locked", MESSAGE_LOCK_TIMEOUT, TimeUnit.SECONDS);
            return Boolean.TRUE.equals(success);
        } catch (Exception e) {
            log.error("尝试锁定消息失败: userId={}, clientMsgId={}", userId, clientMsgId, e);
            return false;
        }
    }
    
    @Override
    public void unlockMessage(Long userId, String clientMsgId) {
        try {
            String lockKey = MESSAGE_LOCK_KEY + userId + ":" + clientMsgId;
            redisTemplate.delete(lockKey);
        } catch (Exception e) {
            log.error("释放消息锁失败: userId={}, clientMsgId={}", userId, clientMsgId, e);
        }
    }
    
    @Override
    public void processHeartbeatTimeout() {
        try {
            String pattern = HEARTBEAT_KEY + "*";
            Set<String> heartbeatKeys = redisTemplate.keys(pattern);
            
            if (heartbeatKeys != null) {
                long now = System.currentTimeMillis();
                int timeoutCount = 0;
                
                for (String key : heartbeatKeys) {
                    Object timestampObj = redisTemplate.opsForValue().get(key);
                    if (timestampObj instanceof Number) {
                        long lastHeartbeat = ((Number) timestampObj).longValue();
                        if (now - lastHeartbeat > HEARTBEAT_TIMEOUT * 1000) {
                            // 心跳超时，强制断开连接
                            String[] parts = key.replace(HEARTBEAT_KEY, "").split(":");
                            if (parts.length == 2) {
                                Long userId = Long.valueOf(parts[0]);
                                String sessionId = parts[1];
                                onUserDisconnect(userId, sessionId);
                                timeoutCount++;
                            }
                        }
                    }
                }
                
                if (timeoutCount > 0) {
                    log.info("处理心跳超时断开: 数量={}", timeoutCount);
                }
            }
            
        } catch (Exception e) {
            log.error("处理心跳超时失败", e);
        }
    }
    
    /**
     * 更新用户心跳时间
     */
    public void updateHeartbeat(Long userId, String sessionId) {
        try {
            String heartbeatKey = HEARTBEAT_KEY + userId + ":" + sessionId;
            redisTemplate.opsForValue().set(heartbeatKey, System.currentTimeMillis(), 
                HEARTBEAT_TIMEOUT, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.error("更新心跳时间失败: userId={}, sessionId={}", userId, sessionId, e);
        }
    }
}