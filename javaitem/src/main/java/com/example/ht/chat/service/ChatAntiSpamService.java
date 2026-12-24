package com.example.ht.chat.service;

import java.util.Map;

/**
 * 聊天防刷与频控服务接口
 * 提供多维度的频率控制以防止恶意刷屏和过度请求
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface ChatAntiSpamService {
    
    /**
     * 频控类型枚举
     */
    enum RateLimitType {
        MESSAGE_SEND("message_send", "消息发送频控"),
        WEBSOCKET_CONNECT("ws_connect", "WebSocket连接频控"),
        HISTORY_FETCH("history_fetch", "历史消息拉取频控"),
        HEARTBEAT("heartbeat", "心跳频控"),
        RECONNECT("reconnect", "重连频控"),
        SESSION_CREATE("session_create", "会话创建频控");
        
        private final String code;
        private final String description;
        
        RateLimitType(String code, String description) {
            this.code = code;
            this.description = description;
        }
        
        public String getCode() { return code; }
        public String getDescription() { return description; }
    }
    
    /**
     * 频控结果
     */
    class RateLimitResult {
        private boolean allowed;
        private String reason;
        private long remainingQuota;
        private long resetTime;
        private int retryAfterSeconds;
        
        public static RateLimitResult allowed(long remainingQuota, long resetTime) {
            RateLimitResult result = new RateLimitResult();
            result.allowed = true;
            result.remainingQuota = remainingQuota;
            result.resetTime = resetTime;
            return result;
        }
        
        public static RateLimitResult rejected(String reason, int retryAfterSeconds) {
            RateLimitResult result = new RateLimitResult();
            result.allowed = false;
            result.reason = reason;
            result.retryAfterSeconds = retryAfterSeconds;
            return result;
        }
        
        // Getters and Setters
        public boolean isAllowed() { return allowed; }
        public void setAllowed(boolean allowed) { this.allowed = allowed; }
        
        public String getReason() { return reason; }
        public void setReason(String reason) { this.reason = reason; }
        
        public long getRemainingQuota() { return remainingQuota; }
        public void setRemainingQuota(long remainingQuota) { this.remainingQuota = remainingQuota; }
        
        public long getResetTime() { return resetTime; }
        public void setResetTime(long resetTime) { this.resetTime = resetTime; }
        
        public int getRetryAfterSeconds() { return retryAfterSeconds; }
        public void setRetryAfterSeconds(int retryAfterSeconds) { this.retryAfterSeconds = retryAfterSeconds; }
    }
    
    /**
     * 检查是否允许执行操作
     * 
     * @param userId 用户ID
     * @param type 频控类型
     * @param additionalParams 附加参数（如sessionId、IP等）
     * @return 频控结果
     */
    RateLimitResult checkRateLimit(Long userId, RateLimitType type, Map<String, Object> additionalParams);
    
    /**
     * 记录操作执行（用于统计和频控）
     * 
     * @param userId 用户ID
     * @param type 操作类型
     * @param additionalParams 附加参数
     */
    void recordOperation(Long userId, RateLimitType type, Map<String, Object> additionalParams);
    
    /**
     * 检查内容是否包含敏感词或垃圾信息
     * 
     * @param content 消息内容
     * @param userId 用户ID
     * @return 是否通过检查
     */
    boolean checkContentSpam(String content, Long userId);
    
    /**
     * 检查是否为重复内容
     * 
     * @param content 消息内容
     * @param userId 用户ID
     * @param sessionId 会话ID
     * @return 是否为重复内容
     */
    boolean checkDuplicateContent(String content, Long userId, String sessionId);
    
    /**
     * 获取用户的频控状态信息
     * 
     * @param userId 用户ID
     * @return 频控状态信息
     */
    Map<String, Object> getUserRateLimitStatus(Long userId);
    
    /**
     * 重置用户的频控计数（管理员功能）
     * 
     * @param userId 用户ID
     * @param type 要重置的频控类型，null表示重置所有
     */
    void resetUserRateLimit(Long userId, RateLimitType type);
    
    /**
     * 将用户加入黑名单（临时封禁）
     * 
     * @param userId 用户ID
     * @param durationMinutes 封禁时长（分钟）
     * @param reason 封禁原因
     */
    void blacklistUser(Long userId, int durationMinutes, String reason);
    
    /**
     * 检查用户是否被黑名单
     * 
     * @param userId 用户ID
     * @return 是否被封禁
     */
    boolean isUserBlacklisted(Long userId);
    
    /**
     * 获取频控配置信息
     * 
     * @param type 频控类型
     * @return 配置信息
     */
    Map<String, Object> getRateLimitConfig(RateLimitType type);
}