package com.example.ht.product.controller;//package com.example.ht.product.controller;
//
//import com.example.ht.common.Result;
//import com.example.ht.test.CartConcurrencyPerformanceTest;
//import io.swagger.v3.oas.annotations.Operation;
//import io.swagger.v3.oas.annotations.Parameter;
//import io.swagger.v3.oas.annotations.tags.Tag;
//import lombok.RequiredArgsConstructor;
//import lombok.extern.slf4j.Slf4j;
//import org.springframework.web.bind.annotation.PostMapping;
//import org.springframework.web.bind.annotation.RequestMapping;
//import org.springframework.web.bind.annotation.RequestParam;
//import org.springframework.web.bind.annotation.RestController;
//
///**
// * 购物车并发策略性能测试控制器
// *
// * @author ht
// * @since 2024-01-01
// */
//@Tag(name = "购物车性能测试", description = "购物车并发策略性能测试接口")
//@RestController
//@RequestMapping("/api/cart/performance")
//@RequiredArgsConstructor
//@Slf4j
//public class CartPerformanceTestController {
//
//    private final CartConcurrencyPerformanceTest performanceTest;
//
//    /**
//     * 悲观锁策略性能测试
//     */
//    @Operation(summary = "悲观锁策略性能测试", description = "测试悲观锁策略在不同并发级别下的性能表现")
//    @PostMapping("/pessimistic/test")
//    public Result<CartConcurrencyPerformanceTest.PerformanceResult> testPessimisticLockPerformance(
//            @Parameter(description = "并发级别", example = "10")
//            @RequestParam(defaultValue = "10") int concurrencyLevel,
//            @Parameter(description = "每线程请求数", example = "50")
//            @RequestParam(defaultValue = "50") int requestsPerThread,
//            @Parameter(description = "测试商品ID", example = "1")
//            @RequestParam(defaultValue = "1") Long productId) {
//
//        log.info("开始悲观锁策略性能测试：并发级别={}, 每线程请求数={}, 商品ID={}",
//            concurrencyLevel, requestsPerThread, productId);
//
//        try {
//            CartConcurrencyPerformanceTest.PerformanceResult result =
//                performanceTest.testPessimisticLockPerformance(concurrencyLevel, requestsPerThread, productId);
//
//            log.info("悲观锁策略性能测试完成：成功率={}%, 吞吐量={}/s",
//                result.getSuccessRate(), String.format("%.2f", result.getThroughputPerSecond()));
//
//            return Result.success(result);
//        } catch (Exception e) {
//            log.error("悲观锁策略性能测试失败", e);
//            return Result.error(500, "性能测试失败: " + e.getMessage());
//        }
//    }
//
//    /**
//     * 乐观锁策略性能测试
//     */
//    @Operation(summary = "乐观锁策略性能测试", description = "测试乐观锁策略在不同并发级别下的性能表现")
//    @PostMapping("/optimistic/test")
//    public Result<CartConcurrencyPerformanceTest.PerformanceResult> testOptimisticLockPerformance(
//            @Parameter(description = "并发级别", example = "10")
//            @RequestParam(defaultValue = "10") int concurrencyLevel,
//            @Parameter(description = "每线程请求数", example = "50")
//            @RequestParam(defaultValue = "50") int requestsPerThread,
//            @Parameter(description = "测试商品ID", example = "2")
//            @RequestParam(defaultValue = "2") Long productId) {
//
//        log.info("开始乐观锁策略性能测试：并发级别={}, 每线程请求数={}, 商品ID={}",
//            concurrencyLevel, requestsPerThread, productId);
//
//        try {
//            CartConcurrencyPerformanceTest.PerformanceResult result =
//                performanceTest.testOptimisticLockPerformance(concurrencyLevel, requestsPerThread, productId);
//
//            log.info("乐观锁策略性能测试完成：成功率={}%, 吞吐量={}/s",
//                result.getSuccessRate(), String.format("%.2f", result.getThroughputPerSecond()));
//
//            return Result.success(result);
//        } catch (Exception e) {
//            log.error("乐观锁策略性能测试失败", e);
//            return Result.error(500, "性能测试失败: " + e.getMessage());
//        }
//    }
//
//    /**
//     * 对比测试两种策略的性能
//     */
//    @Operation(summary = "策略性能对比测试", description = "同时测试悲观锁和乐观锁策略，生成对比报告")
//    @PostMapping("/compare")
//    public Result<String> compareStrategies(
//            @Parameter(description = "并发级别", example = "10")
//            @RequestParam(defaultValue = "10") int concurrencyLevel,
//            @Parameter(description = "每线程请求数", example = "50")
//            @RequestParam(defaultValue = "50") int requestsPerThread,
//            @Parameter(description = "测试商品ID（悲观锁）", example = "1")
//            @RequestParam(defaultValue = "1") Long productId) {
//
//        log.info("开始策略性能对比测试：并发级别={}, 每线程请求数={}, 商品ID={}",
//            concurrencyLevel, requestsPerThread, productId);
//
//        try {
//            CartConcurrencyPerformanceTest.ComparisonResult comparisonResult =
//                performanceTest.compareStrategies(concurrencyLevel, requestsPerThread, productId);
//
//            String report = comparisonResult.getComparisonReport();
//            log.info("策略性能对比测试完成，生成对比报告");
//
//            return Result.success(report);
//        } catch (Exception e) {
//            log.error("策略性能对比测试失败", e);
//            return Result.error(500, "对比测试失败: " + e.getMessage());
//        }
//    }
//
//    /**
//     * 压力测试
//     */
//    @Operation(summary = "高并发压力测试", description = "执行高并发压力测试，评估系统在极限条件下的表现")
//    @PostMapping("/stress")
//    public Result<String> stressTest(
//            @Parameter(description = "最大并发级别", example = "100")
//            @RequestParam(defaultValue = "100") int maxConcurrency,
//            @Parameter(description = "每线程请求数", example = "10")
//            @RequestParam(defaultValue = "10") int requestsPerThread,
//            @Parameter(description = "测试商品ID", example = "10")
//            @RequestParam(defaultValue = "10") Long productId) {
//
//        log.info("开始高并发压力测试：最大并发级别={}, 每线程请求数={}, 商品ID={}",
//            maxConcurrency, requestsPerThread, productId);
//
//        try {
//            StringBuilder report = new StringBuilder();
//            report.append("================== 高并发压力测试报告 ==================\n\n");
//
//            // 逐步增加并发级别进行测试
//            int[] concurrencyLevels = {10, 25, 50, maxConcurrency};
//
//            for (int concurrency : concurrencyLevels) {
//                if (concurrency > maxConcurrency) continue;
//
//                log.info("执行并发级别 {} 的压力测试", concurrency);
//                report.append(String.format("并发级别: %d\n", concurrency));
//                report.append("----------------------------------------\n");
//
//                try {
//                    // 悲观锁测试
//                    CartConcurrencyPerformanceTest.PerformanceResult pessimisticResult =
//                        performanceTest.testPessimisticLockPerformance(concurrency, requestsPerThread, productId);
//
//                    report.append("悲观锁策略：\n");
//                    report.append(String.format("  成功率: %.2f%%\n", pessimisticResult.getSuccessRate()));
//                    report.append(String.format("  吞吐量: %.2f 请求/秒\n", pessimisticResult.getThroughputPerSecond()));
//                    report.append(String.format("  平均响应时间: %.2f ms\n", pessimisticResult.getAverageTimeMs()));
//
//                    // 等待一段时间避免数据污染
//                    Thread.sleep(2000);
//
//                    // 乐观锁测试
//                    CartConcurrencyPerformanceTest.PerformanceResult optimisticResult =
//                        performanceTest.testOptimisticLockPerformance(concurrency, requestsPerThread, productId + 100);
//
//                    report.append("乐观锁策略：\n");
//                    report.append(String.format("  成功率: %.2f%%\n", optimisticResult.getSuccessRate()));
//                    report.append(String.format("  吞吐量: %.2f 请求/秒\n", optimisticResult.getThroughputPerSecond()));
//                    report.append(String.format("  平均响应时间: %.2f ms\n", optimisticResult.getAverageTimeMs()));
//
//                } catch (Exception e) {
//                    report.append("测试异常: ").append(e.getMessage()).append("\n");
//                    log.warn("并发级别 {} 测试失败: {}", concurrency, e.getMessage());
//                }
//
//                report.append("\n");
//            }
//
//            report.append("=========================================================");
//            log.info("高并发压力测试完成");
//
//            return Result.success(report.toString());
//        } catch (Exception e) {
//            log.error("高并发压力测试失败", e);
//            return Result.error(500, "压力测试失败: " + e.getMessage());
//        }
//    }
//}