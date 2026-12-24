package com.example.ht.commission.monitor;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

/**
 * 佣金性能监控组件
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Slf4j
@Component
public class CommissionPerformanceMonitor {

    // 性能指标
    private final AtomicLong totalProcessed = new AtomicLong(0);
    private final AtomicLong totalSuccess = new AtomicLong(0);
    private final AtomicLong totalFailed = new AtomicLong(0);
    private final LongAdder totalProcessingTime = new LongAdder();
    private final AtomicLong maxProcessingTime = new AtomicLong(0);
    private final AtomicLong minProcessingTime = new AtomicLong(Long.MAX_VALUE);

    // 实时统计
    private final ConcurrentHashMap<String, LongAdder> methodCallCounts = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, LongAdder> methodTotalTime = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, AtomicLong> methodMaxTime = new ConcurrentHashMap<>();

    /**
     * 记录处理结果
     */
    public void recordProcessResult(int processed, int success, int failed, long processingTime) {
        totalProcessed.addAndGet(processed);
        totalSuccess.addAndGet(success);
        totalFailed.addAndGet(failed);
        totalProcessingTime.add(processingTime);
        
        // 更新最大最小处理时间
        updateMinMaxTime(processingTime);
        
        log.debug("记录处理结果: 处理={}, 成功={}, 失败={}, 耗时={}ms", 
            processed, success, failed, processingTime);
    }

    /**
     * 记录方法调用
     */
    public void recordMethodCall(String methodName, long executionTime) {
        methodCallCounts.computeIfAbsent(methodName, k -> new LongAdder()).increment();
        methodTotalTime.computeIfAbsent(methodName, k -> new LongAdder()).add(executionTime);
        methodMaxTime.computeIfAbsent(methodName, k -> new AtomicLong(0))
            .updateAndGet(current -> Math.max(current, executionTime));
    }

    /**
     * 获取性能统计
     */
    public PerformanceStats getPerformanceStats() {
        PerformanceStats stats = new PerformanceStats();
        
        long processed = totalProcessed.get();
        long success = totalSuccess.get();
        long failed = totalFailed.get();
        long totalTime = totalProcessingTime.sum();
        
        stats.setTotalProcessed(processed);
        stats.setTotalSuccess(success);
        stats.setTotalFailed(failed);
        stats.setTotalProcessingTime(totalTime);
        stats.setMaxProcessingTime(maxProcessingTime.get());
        stats.setMinProcessingTime(minProcessingTime.get() == Long.MAX_VALUE ? 0 : minProcessingTime.get());
        stats.setAverageProcessingTime(processed > 0 ? (double) totalTime / processed : 0.0);
        stats.setSuccessRate(processed > 0 ? (double) success / processed : 0.0);
        
        // 方法统计
        stats.setMethodStats(new ConcurrentHashMap<>());
        methodCallCounts.forEach((method, count) -> {
            MethodStats methodStats = new MethodStats();
            methodStats.setCallCount(count.sum());
            methodStats.setTotalTime(methodTotalTime.get(method).sum());
            methodStats.setMaxTime(methodMaxTime.get(method).get());
            methodStats.setAverageTime(methodStats.getCallCount() > 0 ? 
                (double) methodStats.getTotalTime() / methodStats.getCallCount() : 0.0);
            stats.getMethodStats().put(method, methodStats);
        });
        
        return stats;
    }

    /**
     * 重置统计
     */
    public void resetStats() {
        totalProcessed.set(0);
        totalSuccess.set(0);
        totalFailed.set(0);
        totalProcessingTime.reset();
        maxProcessingTime.set(0);
        minProcessingTime.set(Long.MAX_VALUE);
        methodCallCounts.clear();
        methodTotalTime.clear();
        methodMaxTime.clear();
        
        log.info("性能统计已重置");
    }

    /**
     * 更新最大最小时间
     */
    private void updateMinMaxTime(long time) {
        maxProcessingTime.updateAndGet(current -> Math.max(current, time));
        minProcessingTime.updateAndGet(current -> Math.min(current, time));
    }

    /**
     * 性能统计DTO
     */
    public static class PerformanceStats {
        private long totalProcessed;
        private long totalSuccess;
        private long totalFailed;
        private long totalProcessingTime;
        private long maxProcessingTime;
        private long minProcessingTime;
        private double averageProcessingTime;
        private double successRate;
        private ConcurrentHashMap<String, MethodStats> methodStats;

        // Getters and Setters
        public long getTotalProcessed() { return totalProcessed; }
        public void setTotalProcessed(long totalProcessed) { this.totalProcessed = totalProcessed; }
        
        public long getTotalSuccess() { return totalSuccess; }
        public void setTotalSuccess(long totalSuccess) { this.totalSuccess = totalSuccess; }
        
        public long getTotalFailed() { return totalFailed; }
        public void setTotalFailed(long totalFailed) { this.totalFailed = totalFailed; }
        
        public long getTotalProcessingTime() { return totalProcessingTime; }
        public void setTotalProcessingTime(long totalProcessingTime) { this.totalProcessingTime = totalProcessingTime; }
        
        public long getMaxProcessingTime() { return maxProcessingTime; }
        public void setMaxProcessingTime(long maxProcessingTime) { this.maxProcessingTime = maxProcessingTime; }
        
        public long getMinProcessingTime() { return minProcessingTime; }
        public void setMinProcessingTime(long minProcessingTime) { this.minProcessingTime = minProcessingTime; }
        
        public double getAverageProcessingTime() { return averageProcessingTime; }
        public void setAverageProcessingTime(double averageProcessingTime) { this.averageProcessingTime = averageProcessingTime; }
        
        public double getSuccessRate() { return successRate; }
        public void setSuccessRate(double successRate) { this.successRate = successRate; }
        
        public ConcurrentHashMap<String, MethodStats> getMethodStats() { return methodStats; }
        public void setMethodStats(ConcurrentHashMap<String, MethodStats> methodStats) { this.methodStats = methodStats; }
    }

    /**
     * 方法统计DTO
     */
    public static class MethodStats {
        private long callCount;
        private long totalTime;
        private long maxTime;
        private double averageTime;

        // Getters and Setters
        public long getCallCount() { return callCount; }
        public void setCallCount(long callCount) { this.callCount = callCount; }
        
        public long getTotalTime() { return totalTime; }
        public void setTotalTime(long totalTime) { this.totalTime = totalTime; }
        
        public long getMaxTime() { return maxTime; }
        public void setMaxTime(long maxTime) { this.maxTime = maxTime; }
        
        public double getAverageTime() { return averageTime; }
        public void setAverageTime(double averageTime) { this.averageTime = averageTime; }
    }
}
