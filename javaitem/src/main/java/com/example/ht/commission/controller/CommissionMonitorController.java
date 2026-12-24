package com.example.ht.commission.controller;

import com.example.ht.commission.monitor.CommissionPerformanceMonitor;
import com.example.ht.common.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 佣金监控控制器
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Slf4j
@RestController
@RequestMapping("/admin/commission/monitor")
@RequiredArgsConstructor
@Tag(name = "Commission Monitor", description = "佣金性能监控接口")
public class CommissionMonitorController {

    private final CommissionPerformanceMonitor performanceMonitor;

    @Operation(summary = "获取性能统计", description = "获取佣金处理的性能统计信息")
    @GetMapping("/performance")
    public Result<CommissionPerformanceMonitor.PerformanceStats> getPerformanceStats() {
        log.info("获取佣金性能统计");
        
        CommissionPerformanceMonitor.PerformanceStats stats = performanceMonitor.getPerformanceStats();
        return Result.success(stats);
    }

    @Operation(summary = "重置性能统计", description = "重置所有性能统计计数器")
    @PostMapping("/performance/reset")
    public Result<Void> resetPerformanceStats() {
        log.info("重置佣金性能统计");
        
        performanceMonitor.resetStats();
        return Result.success();
    }

    @Operation(summary = "获取系统健康状态", description = "获取佣金系统的健康状态")
    @GetMapping("/health")
    public Result<Map<String, Object>> getHealthStatus() {
        log.info("获取佣金系统健康状态");
        
        Map<String, Object> health = new HashMap<>();
        
        // 获取性能统计
        CommissionPerformanceMonitor.PerformanceStats stats = performanceMonitor.getPerformanceStats();
        
        // 计算健康指标
        double successRate = stats.getSuccessRate();
        double avgProcessingTime = stats.getAverageProcessingTime();
        
        // 健康状态判断
        String status = "HEALTHY";
        if (successRate < 0.95) {
            status = "WARNING";
        }
        if (successRate < 0.90 || avgProcessingTime > 5000) {
            status = "CRITICAL";
        }
        
        health.put("status", status);
        health.put("successRate", successRate);
        health.put("averageProcessingTime", avgProcessingTime);
        health.put("totalProcessed", stats.getTotalProcessed());
        health.put("totalSuccess", stats.getTotalSuccess());
        health.put("totalFailed", stats.getTotalFailed());
        health.put("timestamp", System.currentTimeMillis());
        
        return Result.success(health);
    }
}
