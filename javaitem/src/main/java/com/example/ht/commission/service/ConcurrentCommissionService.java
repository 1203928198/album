package com.example.ht.commission.service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * 并发佣金处理服务
 * 
 * @author Sky
 * @since 2025-10-17
 */
public interface ConcurrentCommissionService {

    /**
     * 并发批量结算佣金
     * 
     * @param userId 用户ID（可选）
     * @param batchSize 批次大小
     * @param maxConcurrency 最大并发数
     * @return 处理结果
     */
    CompletableFuture<Map<String, Object>> concurrentBatchSettle(Long userId, Integer batchSize, Integer maxConcurrency);

    /**
     * 按用户分组并发处理佣金
     * 
     * @param userGroups 用户分组数据
     * @return 处理结果
     */
    CompletableFuture<Map<String, Object>> processUserGroupsConcurrently(Map<Long, List<com.example.ht.commission.entity.CommissionRecord>> userGroups);

    /**
     * 并发生成每日统计
     * 
     * @param statDates 统计日期列表
     * @return 处理结果
     */
    CompletableFuture<Map<String, Object>> concurrentGenerateDailyStats(List<java.time.LocalDate> statDates);
}
