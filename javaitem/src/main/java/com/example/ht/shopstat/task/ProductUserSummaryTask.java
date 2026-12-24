package com.example.ht.shopstat.task;

import com.example.ht.shopstat.summary.ProductUserSummaryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * 从库聚合小表 {@code product_user_summary} 维护任务（每日兜底全量对账的基准准备）。
 *
 * <p>03:25 在从库重建聚合小表，与 03:30 的每日对账错开 5 分钟，保证对账拿到的基准
 * 是最近一次聚合结果。未配置从库时整体跳过（从库能力降级）。启动后异步跑一次用于
 * 首次建表/预热，避免部署首日基准为空。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProductUserSummaryTask {

    private final ProductUserSummaryService summaryService;
    private final RedissonClient redissonClient;

    /** 应用启动完成后异步重建一次聚合小表（首次建表/预热，幂等）。 */
    @Async("taskExecutor")
    @EventListener(ApplicationReadyEvent.class)
    public void warmUpAfterStartup() {
        runWithLock("lock:product-summary-startup", 0, new Runnable() {
            @Override
            public void run() {
                summaryService.rebuildSummary();
            }
        });
    }

    /** 每日 03:25 在从库重建聚合小表，供 03:30 每日全量对账比较。 */
    @Scheduled(cron = "0 25 3 * * ?")
    public void rebuildDaily() {
        runWithLock("lock:product-summary-daily", 0, new Runnable() {
            @Override
            public void run() {
                summaryService.rebuildSummary();
            }
        });
    }

    private void runWithLock(String lockName, int waitSeconds, Runnable task) {
        if (!summaryService.isAvailable()) {
            log.info("从库未配置（spring.datasource-slave.enabled=false），跳过聚合小表任务，lock={}", lockName);
            return;
        }
        RLock lock = redissonClient.getLock(lockName);
        boolean locked = false;
        try {
            locked = lock.tryLock(waitSeconds, 30, TimeUnit.MINUTES);
            if (locked) {
                task.run();
            }
        } catch (Exception e) {
            log.error("聚合小表任务执行失败，lock={}", lockName, e);
        } finally {
            if (locked && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }
}
