package com.example.ht.chat.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.ht.chat.entity.ChatMessage;
import com.example.ht.chat.mapper.ChatMessageMapper;
import com.example.ht.chat.service.ChatHistoryPagingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;
import java.util.Collections;
import java.util.concurrent.TimeUnit;

/**
 * 聊天历史分页策略服务实现类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@org.springframework.context.annotation.Primary
@Service
@RequiredArgsConstructor
public class ChatHistoryPagingServiceImpl implements ChatHistoryPagingService {
    
    private final ChatMessageMapper messageMapper;
    private final RedisTemplate<String, Object> redisTemplate;
    
    // Redis键前缀
    private static final String SESSION_COUNT_KEY = "chat:session:count:";
    private static final String SESSION_LAST_ACCESS_KEY = "chat:session:access:";
    
    // 分页算法选择阈值
    private static final int SMALL_SESSION_THRESHOLD = 100;   // 小会话阈值
    private static final int MEDIUM_SESSION_THRESHOLD = 1000; // 中等会话阈值
    private static final int LARGE_SESSION_THRESHOLD = 10000; // 大会话阈值
    
    @Override
    public HistoryPageResponse getHistoryPage(HistoryPageRequest request) {
        long startTime = System.currentTimeMillis();
        
        // 参数验证和默认值设置
        if (request.getSessionId() == null || request.getSessionId().trim().isEmpty()) {
            throw new IllegalArgumentException("会话ID不能为空");
        }
        
        int pageSize = request.getPageSize() == null ? 20 : Math.min(request.getPageSize(), 100);
        PagingStrategy strategy = request.getStrategy();
        
        // 自动选择策略
        if (strategy == null) {
            int messageCount = getSessionMessageCount(request.getSessionId());
            strategy = recommendStrategy(request.getSessionId(), request.getUserId(), messageCount);
        }
        
        HistoryPageResponse response;
        
        // 根据策略执行不同的分页算法
        switch (strategy) {
            case CURSOR_TIME:
                response = getHistoryByCursorTime(request, pageSize);
                break;
            case MIXED_INDEX:
                response = getHistoryByMixedIndex(request, pageSize);
                break;
            case OFFSET_OPTIMIZED:
                response = getHistoryByOptimizedOffset(request, pageSize);
                break;
            case CURSOR_ID:
            default:
                response = getHistoryByCursorId(request, pageSize);
                break;
        }
        
        long queryTime = System.currentTimeMillis() - startTime;
        response.setStrategy(strategy.getCode());
        response.setQueryTime(queryTime);
        
        // 记录访问时间（用于策略优化）
        recordSessionAccess(request.getSessionId());
        
        log.debug("分页查询完成: sessionId={}, strategy={}, pageSize={}, queryTime={}ms", 
            request.getSessionId(), strategy.getCode(), pageSize, queryTime);
        
        return response;
    }
    
    /**
     * 基于ID的游标分页（默认策略）
     * 适用于小型会话，性能最优
     */
    private HistoryPageResponse getHistoryByCursorId(HistoryPageRequest request, int pageSize) {
        LambdaQueryWrapper<ChatMessage> qw = Wrappers.<ChatMessage>lambdaQuery()
                .eq(ChatMessage::getSessionId, request.getSessionId())
                .orderByDesc(ChatMessage::getId)
                .last("limit " + (pageSize + 1)); // 多查一条判断是否还有更多
        
        if (request.getLastId() != null) {
            qw.lt(ChatMessage::getId, request.getLastId());
        }
        
        List<ChatMessage> messages = messageMapper.selectList(qw);
        
        boolean hasMore = messages.size() > pageSize;
        if (hasMore) {
            messages = messages.subList(0, pageSize);
        }
        
        Long nextCursorId = messages.isEmpty() ? null : messages.get(messages.size() - 1).getId();
        Date nextCursorTime = messages.isEmpty() ? null : messages.get(messages.size() - 1).getCreateTime();
        
        return new HistoryPageResponse(messages, nextCursorId, nextCursorTime, hasMore);
    }
    
    /**
     * 基于时间的游标分页
     * 适用于按时间范围查询的场景
     */
    private HistoryPageResponse getHistoryByCursorTime(HistoryPageRequest request, int pageSize) {
        LambdaQueryWrapper<ChatMessage> qw = Wrappers.<ChatMessage>lambdaQuery()
                .eq(ChatMessage::getSessionId, request.getSessionId())
                .orderByDesc(ChatMessage::getCreateTime)
                .orderByDesc(ChatMessage::getId) // 时间相同时按ID排序
                .last("limit " + (pageSize + 1));
        
        if (request.getLastTime() != null) {
            // 时间游标分页，需要处理时间相等的情况
            if (request.getLastId() != null) {
                qw.and(wrapper -> wrapper
                    .lt(ChatMessage::getCreateTime, request.getLastTime())
                    .or(subWrapper -> subWrapper
                        .eq(ChatMessage::getCreateTime, request.getLastTime())
                        .lt(ChatMessage::getId, request.getLastId())
                    )
                );
            } else {
                qw.lt(ChatMessage::getCreateTime, request.getLastTime());
            }
        }
        
        List<ChatMessage> messages = messageMapper.selectList(qw);
        
        boolean hasMore = messages.size() > pageSize;
        if (hasMore) {
            messages = messages.subList(0, pageSize);
        }
        
        Long nextCursorId = messages.isEmpty() ? null : messages.get(messages.size() - 1).getId();
        Date nextCursorTime = messages.isEmpty() ? null : messages.get(messages.size() - 1).getCreateTime();
        
        return new HistoryPageResponse(messages, nextCursorId, nextCursorTime, hasMore);
    }
    
    /**
     * 混合索引分页
     * 结合session_id + create_time + id的复合索引
     * 适用于中等规模会话
     */
    private HistoryPageResponse getHistoryByMixedIndex(HistoryPageRequest request, int pageSize) {
        // 使用复合索引 (session_id, create_time, id)
        LambdaQueryWrapper<ChatMessage> qw = Wrappers.<ChatMessage>lambdaQuery()
                .eq(ChatMessage::getSessionId, request.getSessionId());
        
        // 优化：如果有时间游标，优先使用时间范围查询
        if (request.getLastTime() != null) {
            qw.le(ChatMessage::getCreateTime, request.getLastTime());
            if (request.getLastId() != null) {
                qw.and(wrapper -> wrapper
                    .lt(ChatMessage::getCreateTime, request.getLastTime())
                    .or(subWrapper -> subWrapper
                        .eq(ChatMessage::getCreateTime, request.getLastTime())
                        .lt(ChatMessage::getId, request.getLastId())
                    )
                );
            }
        } else if (request.getLastId() != null) {
            qw.lt(ChatMessage::getId, request.getLastId());
        }
        
        qw.orderByDesc(ChatMessage::getCreateTime)
          .orderByDesc(ChatMessage::getId)
          .last("limit " + (pageSize + 1));
        
        List<ChatMessage> messages = messageMapper.selectList(qw);
        
        boolean hasMore = messages.size() > pageSize;
        if (hasMore) {
            messages = messages.subList(0, pageSize);
        }
        
        Long nextCursorId = messages.isEmpty() ? null : messages.get(messages.size() - 1).getId();
        Date nextCursorTime = messages.isEmpty() ? null : messages.get(messages.size() - 1).getCreateTime();
        
        return new HistoryPageResponse(messages, nextCursorId, nextCursorTime, hasMore);
    }
    
    /**
     * 优化的偏移分页
     * 适用于大型会话的跳跃式查询（如搜索特定时间段）
     */
    private HistoryPageResponse getHistoryByOptimizedOffset(HistoryPageRequest request, int pageSize) {
        // 使用子查询优化偏移查询性能
        // 先通过索引获取ID范围，再获取完整数据
        
        // 第一步：获取ID边界
        Long startId = null;
        if (request.getLastId() != null) {
            startId = request.getLastId();
        } else {
            // 获取会话中最新的消息ID作为起始点
            ChatMessage latest = messageMapper.selectOne(
                Wrappers.<ChatMessage>lambdaQuery()
                    .eq(ChatMessage::getSessionId, request.getSessionId())
                    .orderByDesc(ChatMessage::getId)
                    .last("limit 1")
            );
            if (latest != null) {
                startId = latest.getId();
            }
        }
        
        if (startId == null) {
            return new HistoryPageResponse(Collections.emptyList(), null, null, false);
        }
        
        // 第二步：基于ID范围查询
        LambdaQueryWrapper<ChatMessage> qw = Wrappers.<ChatMessage>lambdaQuery()
                .eq(ChatMessage::getSessionId, request.getSessionId())
                .lt(ChatMessage::getId, startId)
                .orderByDesc(ChatMessage::getId)
                .last("limit " + (pageSize + 1));
        
        List<ChatMessage> messages = messageMapper.selectList(qw);
        
        boolean hasMore = messages.size() > pageSize;
        if (hasMore) {
            messages = messages.subList(0, pageSize);
        }
        
        Long nextCursorId = messages.isEmpty() ? null : messages.get(messages.size() - 1).getId();
        Date nextCursorTime = messages.isEmpty() ? null : messages.get(messages.size() - 1).getCreateTime();
        
        return new HistoryPageResponse(messages, nextCursorId, nextCursorTime, hasMore);
    }
    
    @Override
    public PagingStrategy recommendStrategy(String sessionId, Long userId, Integer estimatedMsgCount) {
        int msgCount = estimatedMsgCount != null ? estimatedMsgCount : getSessionMessageCount(sessionId);
        
        // 根据消息数量选择策略
        if (msgCount <= SMALL_SESSION_THRESHOLD) {
            // 小会话：使用简单的ID游标分页
            return PagingStrategy.CURSOR_ID;
        } else if (msgCount <= MEDIUM_SESSION_THRESHOLD) {
            // 中等会话：使用混合索引分页
            return PagingStrategy.MIXED_INDEX;
        } else if (msgCount <= LARGE_SESSION_THRESHOLD) {
            // 大会话：使用时间游标分页
            return PagingStrategy.CURSOR_TIME;
        } else {
            // 超大会话：使用优化的偏移分页
            return PagingStrategy.OFFSET_OPTIMIZED;
        }
    }
    
    @Override
    public int getSessionMessageCount(String sessionId) {
        try {
            // 先从Redis缓存获取
            String cacheKey = SESSION_COUNT_KEY + sessionId;
            Object cachedCount = redisTemplate.opsForValue().get(cacheKey);
            if (cachedCount instanceof Number) {
                return ((Number) cachedCount).intValue();
            }
            
            // 缓存未命中，查询数据库
            Long count = messageMapper.selectCount(
                Wrappers.<ChatMessage>lambdaQuery()
                    .eq(ChatMessage::getSessionId, sessionId)
            );
            
            int messageCount = count.intValue();
            
            // 缓存结果（缓存30分钟）
            redisTemplate.opsForValue().set(cacheKey, messageCount, 30, TimeUnit.MINUTES);
            
            return messageCount;
        } catch (Exception e) {
            log.error("获取会话消息数量失败: sessionId={}", sessionId, e);
            // 降级：直接查询数据库
            return messageMapper.selectCount(
                Wrappers.<ChatMessage>lambdaQuery()
                    .eq(ChatMessage::getSessionId, sessionId)
            ).intValue();
        }
    }
    
    @Override
    public void warmupIndexes(String sessionId) {
        try {
            // 预热操作：触发索引缓存
            // 1. 查询最新消息（触发 session_id + id 索引）
            messageMapper.selectOne(
                Wrappers.<ChatMessage>lambdaQuery()
                    .eq(ChatMessage::getSessionId, sessionId)
                    .orderByDesc(ChatMessage::getId)
                    .last("limit 1")
            );
            
            // 2. 查询最新时间消息（触发 session_id + create_time 索引）
            messageMapper.selectOne(
                Wrappers.<ChatMessage>lambdaQuery()
                    .eq(ChatMessage::getSessionId, sessionId)
                    .orderByDesc(ChatMessage::getCreateTime)
                    .last("limit 1")
            );
            
            // 3. 更新消息数量缓存
            getSessionMessageCount(sessionId);
            
            log.debug("索引预热完成: sessionId={}", sessionId);
            
        } catch (Exception e) {
            log.warn("索引预热失败: sessionId={}", sessionId, e);
        }
    }
    
    /**
     * 记录会话访问时间
     */
    private void recordSessionAccess(String sessionId) {
        try {
            String accessKey = SESSION_LAST_ACCESS_KEY + sessionId;
            redisTemplate.opsForValue().set(accessKey, System.currentTimeMillis(), 1, TimeUnit.HOURS);
        } catch (Exception e) {
            log.warn("记录会话访问时间失败: sessionId={}", sessionId, e);
        }
    }
}