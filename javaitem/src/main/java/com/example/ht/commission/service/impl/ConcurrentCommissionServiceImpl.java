package com.example.ht.commission.service.impl;

import com.example.ht.commission.entity.CommissionRecord;
import com.example.ht.commission.service.CommissionService;
import com.example.ht.commission.service.ConcurrentCommissionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.Semaphore;
import java.util.stream.Collectors;

/**
 * 并发佣金处理服务实现
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ConcurrentCommissionServiceImpl implements ConcurrentCommissionService {

    private final CommissionService commissionService;

    @Qualifier("commissionSettleExecutor")
    private final Executor commissionSettleExecutor;

    @Qualifier("commissionStatsExecutor")
    private final Executor commissionStatsExecutor;

    @Override
    @Async("commissionSettleExecutor")
    public CompletableFuture<Map<String, Object>> concurrentBatchSettle(Long userId, Integer batchSize, Integer maxConcurrency) {
        log.info("开始并发批量结算佣金，用户: {}, 批次大小: {}, 最大并发: {}", userId, batchSize, maxConcurrency);
        
        long startTime = System.currentTimeMillis();
        Map<String, Object> result = new HashMap<>();
        
        try {
            // 使用信号量控制并发数
            Semaphore semaphore = new Semaphore(maxConcurrency != null ? maxConcurrency : 5);
            
            // 分页处理
            int offset = 0;
            int totalProcessed = 0;
            int totalSuccess = 0;
            
            while (true) {
                // 获取批次数据
                List<CommissionRecord> batch = commissionService.getPendingCommissionsPage(offset, batchSize);
                if (batch.isEmpty()) {
                    break;
                }
                
                // 按用户分组
                Map<Long, List<CommissionRecord>> userGroups = batch.stream()
                    .collect(Collectors.groupingBy(CommissionRecord::getUserId));
                
                // 过滤指定用户
                if (userId != null) {
                    userGroups = userGroups.entrySet().stream()
                        .filter(entry -> entry.getKey().equals(userId))
                        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
                }
                
                // 并发处理用户组
                List<CompletableFuture<Map<String, Object>>> futures = userGroups.entrySet().stream()
                    .map(entry -> processUserGroupAsync(entry.getKey(), entry.getValue(), semaphore))
                    .collect(Collectors.toList());
                
                // 等待所有任务完成
                CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
                
                // 统计结果
                for (CompletableFuture<Map<String, Object>> future : futures) {
                    Map<String, Object> userResult = future.get();
                    totalProcessed += (Integer) userResult.getOrDefault("processed", 0);
                    totalSuccess += (Integer) userResult.getOrDefault("success", 0);
                }
                
                offset += batchSize;
            }
            
            long endTime = System.currentTimeMillis();
            
            result.put("totalProcessed", totalProcessed);
            result.put("totalSuccess", totalSuccess);
            result.put("totalFailed", totalProcessed - totalSuccess);
            result.put("processingTime", endTime - startTime);
            result.put("successRate", totalProcessed > 0 ? (double) totalSuccess / totalProcessed : 0.0);
            
            log.info("并发批量结算完成: 总处理 {}, 成功 {}, 耗时 {}ms", 
                totalProcessed, totalSuccess, (endTime - startTime));
            
        } catch (Exception e) {
            log.error("并发批量结算失败", e);
            result.put("error", e.getMessage());
        }
        
        return CompletableFuture.completedFuture(result);
    }

    @Override
    @Async("commissionSettleExecutor")
    public CompletableFuture<Map<String, Object>> processUserGroupsConcurrently(Map<Long, List<CommissionRecord>> userGroups) {
        log.info("开始并发处理用户组，用户数: {}", userGroups.size());
        
        long startTime = System.currentTimeMillis();
        Map<String, Object> result = new HashMap<>();
        
        try {
            // 并发处理每个用户组
            List<CompletableFuture<Map<String, Object>>> futures = userGroups.entrySet().stream()
                .map(entry -> processUserGroupAsync(entry.getKey(), entry.getValue(), null))
                .collect(Collectors.toList());
            
            // 等待所有任务完成
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
            
            // 统计结果
            int totalProcessed = 0;
            int totalSuccess = 0;
            for (CompletableFuture<Map<String, Object>> future : futures) {
                Map<String, Object> userResult = future.get();
                totalProcessed += (Integer) userResult.getOrDefault("processed", 0);
                totalSuccess += (Integer) userResult.getOrDefault("success", 0);
            }
            
            long endTime = System.currentTimeMillis();
            
            result.put("totalProcessed", totalProcessed);
            result.put("totalSuccess", totalSuccess);
            result.put("totalFailed", totalProcessed - totalSuccess);
            result.put("processingTime", endTime - startTime);
            result.put("successRate", totalProcessed > 0 ? (double) totalSuccess / totalProcessed : 0.0);
            
            log.info("并发处理用户组完成: 总处理 {}, 成功 {}, 耗时 {}ms", 
                totalProcessed, totalSuccess, (endTime - startTime));
            
        } catch (Exception e) {
            log.error("并发处理用户组失败", e);
            result.put("error", e.getMessage());
        }
        
        return CompletableFuture.completedFuture(result);
    }

    @Override
    @Async("commissionStatsExecutor")
    public CompletableFuture<Map<String, Object>> concurrentGenerateDailyStats(List<LocalDate> statDates) {
        log.info("开始并发生成每日统计，日期数: {}", statDates.size());
        
        long startTime = System.currentTimeMillis();
        Map<String, Object> result = new HashMap<>();
        
        try {
            // 并发处理每个日期的统计
            List<CompletableFuture<Void>> futures = statDates.stream()
                .map(date -> generateDailyStatsAsync(date))
                .collect(Collectors.toList());
            
            // 等待所有任务完成
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
            
            long endTime = System.currentTimeMillis();
            
            result.put("processedDates", statDates.size());
            result.put("processingTime", endTime - startTime);
            result.put("success", true);
            
            log.info("并发生成每日统计完成: 处理日期 {}, 耗时 {}ms", 
                statDates.size(), (endTime - startTime));
            
        } catch (Exception e) {
            log.error("并发生成每日统计失败", e);
            result.put("error", e.getMessage());
            result.put("success", false);
        }
        
        return CompletableFuture.completedFuture(result);
    }

    /**
     * 异步处理用户组
     */
    @Async("commissionSettleExecutor")
    private CompletableFuture<Map<String, Object>> processUserGroupAsync(Long userId, List<CommissionRecord> records, Semaphore semaphore) {
        Map<String, Object> result = new HashMap<>();
        
        try {
            if (semaphore != null) {
                semaphore.acquire();
            }
            
            // 处理用户佣金
            int successCount = commissionService.processUserCommissionBatch(userId, records);
            
            result.put("userId", userId);
            result.put("processed", records.size());
            result.put("success", successCount);
            result.put("failed", records.size() - successCount);
            
        } catch (Exception e) {
            log.error("处理用户 {} 佣金失败", userId, e);
            result.put("userId", userId);
            result.put("processed", records.size());
            result.put("success", 0);
            result.put("failed", records.size());
            result.put("error", e.getMessage());
        } finally {
            if (semaphore != null) {
                semaphore.release();
            }
        }
        
        return CompletableFuture.completedFuture(result);
    }

    /**
     * 异步生成每日统计
     */
    @Async("commissionStatsExecutor")
    private CompletableFuture<Void> generateDailyStatsAsync(LocalDate statDate) {
        try {
            commissionService.generateDailyStats(statDate);
            log.debug("日期 {} 统计生成完成", statDate);
        } catch (Exception e) {
            log.error("日期 {} 统计生成失败", statDate, e);
        }
        return CompletableFuture.completedFuture(null);
    }
}
