package com.example.ht.chat.service;

import com.example.ht.chat.entity.ChatMessage;
import com.example.ht.common.PageList;

import java.util.Date;
import java.util.List;

/**
 * 聊天历史分页策略服务接口
 * 提供多种分页算法以适应不同场景的性能需求
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface ChatHistoryPagingService {
    
    /**
     * 分页策略类型
     */
    enum PagingStrategy {
        CURSOR_ID("cursor_id", "基于ID的游标分页"),
        CURSOR_TIME("cursor_time", "基于时间的游标分页"),
        MIXED_INDEX("mixed_index", "混合索引分页"),
        OFFSET_OPTIMIZED("offset_optimized", "优化的偏移分页");
        
        private final String code;
        private final String description;
        
        PagingStrategy(String code, String description) {
            this.code = code;
            this.description = description;
        }
        
        public String getCode() { return code; }
        public String getDescription() { return description; }
    }
    
    /**
     * 分页请求参数
     */
    class HistoryPageRequest {
        private String sessionId;
        private Long lastId;
        private Date lastTime;
        private Integer pageSize;
        private PagingStrategy strategy;
        private Long userId; // 用于权限检查和个性化优化
        
        // 构造函数和getter/setter
        public HistoryPageRequest() {}
        
        public HistoryPageRequest(String sessionId, Long lastId, Date lastTime, 
                                Integer pageSize, PagingStrategy strategy, Long userId) {
            this.sessionId = sessionId;
            this.lastId = lastId;
            this.lastTime = lastTime;
            this.pageSize = pageSize;
            this.strategy = strategy;
            this.userId = userId;
        }
        
        public String getSessionId() { return sessionId; }
        public void setSessionId(String sessionId) { this.sessionId = sessionId; }
        
        public Long getLastId() { return lastId; }
        public void setLastId(Long lastId) { this.lastId = lastId; }
        
        public Date getLastTime() { return lastTime; }
        public void setLastTime(Date lastTime) { this.lastTime = lastTime; }
        
        public Integer getPageSize() { return pageSize; }
        public void setPageSize(Integer pageSize) { this.pageSize = pageSize; }
        
        public PagingStrategy getStrategy() { return strategy; }
        public void setStrategy(PagingStrategy strategy) { this.strategy = strategy; }
        
        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }
    }
    
    /**
     * 分页响应结果
     */
    class HistoryPageResponse {
        private List<ChatMessage> messages;
        private Long nextCursorId;
        private Date nextCursorTime;
        private boolean hasMore;
        private int totalInSession; // 会话中总消息数（可选，用于进度显示）
        private String strategy; // 实际使用的策略
        private long queryTime; // 查询耗时（毫秒）
        
        public HistoryPageResponse() {}
        
        public HistoryPageResponse(List<ChatMessage> messages, Long nextCursorId, 
                                 Date nextCursorTime, boolean hasMore) {
            this.messages = messages;
            this.nextCursorId = nextCursorId;
            this.nextCursorTime = nextCursorTime;
            this.hasMore = hasMore;
        }
        
        public List<ChatMessage> getMessages() { return messages; }
        public void setMessages(List<ChatMessage> messages) { this.messages = messages; }
        
        public Long getNextCursorId() { return nextCursorId; }
        public void setNextCursorId(Long nextCursorId) { this.nextCursorId = nextCursorId; }
        
        public Date getNextCursorTime() { return nextCursorTime; }
        public void setNextCursorTime(Date nextCursorTime) { this.nextCursorTime = nextCursorTime; }
        
        public boolean isHasMore() { return hasMore; }
        public void setHasMore(boolean hasMore) { this.hasMore = hasMore; }
        
        public int getTotalInSession() { return totalInSession; }
        public void setTotalInSession(int totalInSession) { this.totalInSession = totalInSession; }
        
        public String getStrategy() { return strategy; }
        public void setStrategy(String strategy) { this.strategy = strategy; }
        
        public long getQueryTime() { return queryTime; }
        public void setQueryTime(long queryTime) { this.queryTime = queryTime; }
    }
    
    /**
     * 获取聊天历史分页数据
     * 
     * @param request 分页请求参数
     * @return 分页响应结果
     */
    HistoryPageResponse getHistoryPage(HistoryPageRequest request);
    
    /**
     * 自动选择最优分页策略
     * 
     * @param sessionId 会话ID
     * @param userId 用户ID
     * @param estimatedMsgCount 预估消息数量
     * @return 推荐的分页策略
     */
    PagingStrategy recommendStrategy(String sessionId, Long userId, Integer estimatedMsgCount);
    
    /**
     * 获取会话消息总数（用于策略选择）
     * 
     * @param sessionId 会话ID
     * @return 消息总数
     */
    int getSessionMessageCount(String sessionId);
    
    /**
     * 预热索引（在会话创建时调用）
     * 
     * @param sessionId 会话ID
     */
    void warmupIndexes(String sessionId);
}