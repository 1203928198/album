package com.example.ht.chat.service;

import java.util.List;
import java.util.Map;

/**
 * 聊天连接管理服务接口
 * 处理WebSocket连接状态、断线重连、消息补偿等
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface ChatConnectionService {
    
    /**
     * 用户连接时的处理
     * 
     * @param userId 用户ID
     * @param sessionId WebSocket会话ID
     * @param lastActiveTime 用户最后活跃时间（可能为null表示新连接）
     */
    void onUserConnect(Long userId, String sessionId, Long lastActiveTime);
    
    /**
     * 用户断开连接时的处理
     * 
     * @param userId 用户ID
     * @param sessionId WebSocket会话ID
     */
    void onUserDisconnect(Long userId, String sessionId);
    
    /**
     * 检查用户是否在线
     * 
     * @param userId 用户ID
     * @return 是否在线
     */
    boolean isUserOnline(Long userId);
    
    /**
     * 获取用户当前WebSocket会话ID列表（支持多端登录）
     * 
     * @param userId 用户ID
     * @return WebSocket会话ID列表
     */
    List<String> getUserActiveSessions(Long userId);
    
    /**
     * 处理重连时的消息补偿
     * 
     * @param userId 用户ID
     * @param lastActiveTime 最后活跃时间
     * @return 需要补偿的消息列表
     */
    List<Map<String, Object>> getCompensationMessages(Long userId, Long lastActiveTime);
    
    /**
     * 记录ACK确认状态
     * 
     * @param userId 用户ID
     * @param clientMsgId 客户端消息ID
     * @param serverMsgId 服务端消息ID
     * @param status 确认状态 SUCCESS/ERROR
     */
    void recordAckStatus(Long userId, String clientMsgId, String serverMsgId, String status);
    
    /**
     * 获取待确认的消息列表（用于重连时重新发送ACK）
     * 
     * @param userId 用户ID
     * @param sessionId WebSocket会话ID
     * @return 待确认的消息列表
     */
    List<Map<String, Object>> getPendingAckMessages(Long userId, String sessionId);
    
    /**
     * 清理过期的ACK记录
     */
    void cleanupExpiredAckRecords();
    
    /**
     * 获取用户未读数摘要（包含各会话未读数）
     * 
     * @param userId 用户ID
     * @return 未读数摘要
     */
    Map<String, Object> getUnreadSummary(Long userId);
    
    /**
     * 处理并发消息发送（防止重复发送）
     * 
     * @param userId 用户ID
     * @param clientMsgId 客户端消息ID
     * @return 是否允许发送（true=允许，false=重复）
     */
    boolean tryLockMessage(Long userId, String clientMsgId);
    
    /**
     * 释放消息发送锁
     * 
     * @param userId 用户ID
     * @param clientMsgId 客户端消息ID
     */
    void unlockMessage(Long userId, String clientMsgId);
    
    /**
     * 处理心跳超时检测
     */
    void processHeartbeatTimeout();
}