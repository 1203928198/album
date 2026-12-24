//package com.example.ht.test;
//
//import com.example.ht.product.dto.CartAddDTO;
//import com.example.ht.product.service.CartConcurrencyService;
//import lombok.RequiredArgsConstructor;
//import lombok.extern.slf4j.Slf4j;
//import org.springframework.stereotype.Component;
//
//import java.util.ArrayList;
//import java.util.List;
//import java.util.concurrent.*;
//import java.util.concurrent.atomic.AtomicInteger;
//import java.util.concurrent.atomic.AtomicLong;
//
///**
// * 购物车并发策略性能对比测试
// *
// * @author ht
// * @since 2024-01-01
// */
//@Slf4j
//@Component
//@RequiredArgsConstructor
//public class CartConcurrencyPerformanceTest {
//
//    private final CartConcurrencyService cartConcurrencyService;
//
//    /**
//     * 性能测试结果
//     */
//    public static class PerformanceResult {
//        private final String strategy;
//        private final int totalRequests;
//        private final int successCount;
//        private final int failureCount;
//        private final long totalTimeMs;
//        private final double averageTimeMs;
//        private final double successRate;
//        private final double throughputPerSecond;
//
//        public PerformanceResult(String strategy, int totalRequests, int successCount,
//                               int failureCount, long totalTimeMs) {
//            this.strategy = strategy;
//            this.totalRequests = totalRequests;
//            this.successCount = successCount;
//            this.failureCount = failureCount;
//            this.totalTimeMs = totalTimeMs;
//            this.averageTimeMs = totalRequests > 0 ? (double) totalTimeMs / totalRequests : 0;
//            this.successRate = totalRequests > 0 ? (double) successCount / totalRequests * 100 : 0;
//            this.throughputPerSecond = totalTimeMs > 0 ? (double) totalRequests / totalTimeMs * 1000 : 0;
//        }
//
//        @Override
//        public String toString() {
//            return String.format(
//                "策略: %s\n" +
//                "  总请求数: %d\n" +
//                "  成功数: %d\n" +
//                "  失败数: %d\n" +
//                "  总耗时: %d ms\n" +
//                "  平均耗时: %.2f ms\n" +
//                "  成功率: %.2f%%\n" +
//                "  吞吐量: %.2f 请求/秒\n",
//                strategy, totalRequests, successCount, failureCount,
//                totalTimeMs, averageTimeMs, successRate, throughputPerSecond
//            );
//        }
//
//        // Getters
//        public String getStrategy() { return strategy; }
//        public int getTotalRequests() { return totalRequests; }
//        public int getSuccessCount() { return successCount; }
//        public int getFailureCount() { return failureCount; }
//        public long getTotalTimeMs() { return totalTimeMs; }
//        public double getAverageTimeMs() { return averageTimeMs; }
//        public double getSuccessRate() { return successRate; }
//        public double getThroughputPerSecond() { return throughputPerSecond; }
//    }
//
//    /**
//     * 执行悲观锁策略性能测试
//     *
//     * @param concurrencyLevel 并发级别
//     * @param requestsPerThread 每线程请求数
//     * @param productId 测试商品ID
//     * @return 性能测试结果
//     */
//    public PerformanceResult testPessimisticLockPerformance(int concurrencyLevel,
//                                                          int requestsPerThread,
//                                                          Long productId) {
//        log.info("开始悲观锁策略性能测试：并发级别={}, 每线程请求数={}, 商品ID={}",
//            concurrencyLevel, requestsPerThread, productId);
//
//        return executePerformanceTest("悲观锁", concurrencyLevel, requestsPerThread, productId,
//            (userId, dto) -> cartConcurrencyService.addToCartWithPessimisticLock(userId, dto));
//    }
//
//    /**
//     * 执行乐观锁策略性能测试
//     *
//     * @param concurrencyLevel 并发级别
//     * @param requestsPerThread 每线程请求数
//     * @param productId 测试商品ID
//     * @return 性能测试结果
//     */
//    public PerformanceResult testOptimisticLockPerformance(int concurrencyLevel,
//                                                         int requestsPerThread,
//                                                         Long productId) {
//        log.info("开始乐观锁策略性能测试：并发级别={}, 每线程请求数={}, 商品ID={}",
//            concurrencyLevel, requestsPerThread, productId);
//
//        return executePerformanceTest("乐观锁", concurrencyLevel, requestsPerThread, productId,
//            (userId, dto) -> cartConcurrencyService.addToCartWithOptimisticLock(userId, dto));
//    }
//
//    /**
//     * 执行性能测试
//     */
//    private PerformanceResult executePerformanceTest(String strategy,
//                                                   int concurrencyLevel,
//                                                   int requestsPerThread,
//                                                   Long productId,
//                                                   CartOperation operation) {
//
//        ExecutorService executor = Executors.newFixedThreadPool(concurrencyLevel);
//        CountDownLatch startLatch = new CountDownLatch(1);
//        CountDownLatch endLatch = new CountDownLatch(concurrencyLevel);
//
//        AtomicInteger successCount = new AtomicInteger(0);
//        AtomicInteger failureCount = new AtomicInteger(0);
//        AtomicLong totalRequestTime = new AtomicLong(0);
//
//        // 创建测试任务
//        List<Future<Void>> futures = new ArrayList<>();
//        for (int i = 0; i < concurrencyLevel; i++) {
//            final int threadIndex = i;
//            Future<Void> future = executor.submit(() -> {
//                try {
//                    // 等待所有线程就绪
//                    startLatch.await();
//
//                    // 每个线程的用户ID
//                    Long userId = 1000L + threadIndex;
//
//                    for (int j = 0; j < requestsPerThread; j++) {
//                        long startTime = System.currentTimeMillis();
//                        try {
//                            CartAddDTO dto = new CartAddDTO();
//                            dto.setProductId(productId);
//                            dto.setQuantity(1);
//                            dto.setProductSpec("规格" + j);
//
//                            boolean success = operation.execute(userId, dto);
//                            if (success) {
//                                successCount.incrementAndGet();
//                            } else {
//                                failureCount.incrementAndGet();
//                            }
//                        } catch (Exception e) {
//                            log.debug("{}策略第{}线程第{}次请求失败：{}", strategy, threadIndex, j, e.getMessage());
//                            failureCount.incrementAndGet();
//                        }
//                        long endTime = System.currentTimeMillis();
//                        totalRequestTime.addAndGet(endTime - startTime);
//                    }
//                } catch (InterruptedException e) {
//                    Thread.currentThread().interrupt();
//                    log.error("测试线程被中断", e);
//                } finally {
//                    endLatch.countDown();
//                }
//                return null;
//            });
//            futures.add(future);
//        }
//
//        // 开始测试
//        long testStartTime = System.currentTimeMillis();
//        startLatch.countDown();
//
//        try {
//            // 等待所有线程完成
//            endLatch.await();
//        } catch (InterruptedException e) {
//            Thread.currentThread().interrupt();
//            log.error("等待测试完成被中断", e);
//        }
//
//        long testEndTime = System.currentTimeMillis();
//        long totalTestTime = testEndTime - testStartTime;
//
//        // 关闭线程池
//        executor.shutdown();
//        try {
//            if (!executor.awaitTermination(60, TimeUnit.SECONDS)) {
//                executor.shutdownNow();
//            }
//        } catch (InterruptedException e) {
//            executor.shutdownNow();
//            Thread.currentThread().interrupt();
//        }
//
//        int totalRequests = concurrencyLevel * requestsPerThread;
//        PerformanceResult result = new PerformanceResult(
//            strategy, totalRequests, successCount.get(), failureCount.get(), totalTestTime);
//
//        log.info("{}策略性能测试完成：\n{}", strategy, result);
//        return result;
//    }
//
//    /**
//     * 对比测试两种策略的性能
//     *
//     * @param concurrencyLevel 并发级别
//     * @param requestsPerThread 每线程请求数
//     * @param productId 测试商品ID
//     * @return 对比结果
//     */
//    public ComparisonResult compareStrategies(int concurrencyLevel, int requestsPerThread, Long productId) {
//        log.info("开始对比测试：并发级别={}, 每线程请求数={}, 商品ID={}",
//            concurrencyLevel, requestsPerThread, productId);
//
//        // 测试悲观锁策略
//        PerformanceResult pessimisticResult = testPessimisticLockPerformance(
//            concurrencyLevel, requestsPerThread, productId);
//
//        // 等待一段时间，避免数据污染
//        try {
//            Thread.sleep(1000);
//        } catch (InterruptedException e) {
//            Thread.currentThread().interrupt();
//        }
//
//        // 测试乐观锁策略
//        PerformanceResult optimisticResult = testOptimisticLockPerformance(
//            concurrencyLevel, requestsPerThread, productId + 1);
//
//        return new ComparisonResult(pessimisticResult, optimisticResult);
//    }
//
//    /**
//     * 对比测试结果
//     */
//    public static class ComparisonResult {
//        private final PerformanceResult pessimisticResult;
//        private final PerformanceResult optimisticResult;
//
//        public ComparisonResult(PerformanceResult pessimisticResult, PerformanceResult optimisticResult) {
//            this.pessimisticResult = pessimisticResult;
//            this.optimisticResult = optimisticResult;
//        }
//
//        public String getComparisonReport() {
//            StringBuilder report = new StringBuilder();
//            report.append("================== 并发策略性能对比报告 ==================\n\n");
//
//            report.append("悲观锁策略结果：\n");
//            report.append(pessimisticResult.toString()).append("\n");
//
//            report.append("乐观锁策略结果：\n");
//            report.append(optimisticResult.toString()).append("\n");
//
//            report.append("对比分析：\n");
//
//            // 成功率对比
//            if (pessimisticResult.getSuccessRate() > optimisticResult.getSuccessRate()) {
//                report.append("✅ 悲观锁成功率更高 (").append(String.format("%.2f%% vs %.2f%%",
//                    pessimisticResult.getSuccessRate(), optimisticResult.getSuccessRate())).append(")\n");
//            } else {
//                report.append("✅ 乐观锁成功率更高 (").append(String.format("%.2f%% vs %.2f%%",
//                    optimisticResult.getSuccessRate(), pessimisticResult.getSuccessRate())).append(")\n");
//            }
//
//            // 吞吐量对比
//            if (pessimisticResult.getThroughputPerSecond() > optimisticResult.getThroughputPerSecond()) {
//                report.append("🚀 悲观锁吞吐量更高 (").append(String.format("%.2f vs %.2f 请求/秒",
//                    pessimisticResult.getThroughputPerSecond(), optimisticResult.getThroughputPerSecond())).append(")\n");
//            } else {
//                report.append("🚀 乐观锁吞吐量更高 (").append(String.format("%.2f vs %.2f 请求/秒",
//                    optimisticResult.getThroughputPerSecond(), pessimisticResult.getThroughputPerSecond())).append(")\n");
//            }
//
//            // 平均响应时间对比
//            if (pessimisticResult.getAverageTimeMs() < optimisticResult.getAverageTimeMs()) {
//                report.append("⚡ 悲观锁平均响应时间更短 (").append(String.format("%.2f ms vs %.2f ms",
//                    pessimisticResult.getAverageTimeMs(), optimisticResult.getAverageTimeMs())).append(")\n");
//            } else {
//                report.append("⚡ 乐观锁平均响应时间更短 (").append(String.format("%.2f ms vs %.2f ms",
//                    optimisticResult.getAverageTimeMs(), pessimisticResult.getAverageTimeMs())).append(")\n");
//            }
//
//            report.append("\n建议：\n");
//            if (pessimisticResult.getSuccessRate() > 95 && pessimisticResult.getThroughputPerSecond() > optimisticResult.getThroughputPerSecond()) {
//                report.append("🎯 推荐使用悲观锁策略：数据一致性好，性能表现更优\n");
//            } else if (optimisticResult.getThroughputPerSecond() > pessimisticResult.getThroughputPerSecond() && optimisticResult.getSuccessRate() > 90) {
//                report.append("🎯 推荐使用乐观锁策略：吞吐量更高，适合高并发场景\n");
//            } else {
//                report.append("🎯 建议根据具体场景选择：高一致性要求用悲观锁，高并发场景用乐观锁\n");
//            }
//
//            report.append("=========================================================");
//            return report.toString();
//        }
//
//        public PerformanceResult getPessimisticResult() { return pessimisticResult; }
//        public PerformanceResult getOptimisticResult() { return optimisticResult; }
//    }
//
//    /**
//     * 购物车操作函数式接口
//     */
//    @FunctionalInterface
//    private interface CartOperation {
//        boolean execute(Long userId, CartAddDTO dto) throws Exception;
//    }
//}