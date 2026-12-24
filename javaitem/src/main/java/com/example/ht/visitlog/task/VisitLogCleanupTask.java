package com.example.ht.visitlog.task;

import com.example.ht.mapper.UserVisitLogMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.concurrent.TimeUnit;

/**
 * 访问日志超期清理任务（3.2 热表瘦身）。
 *
 * <p>明细大表设置保留周期，每日错峰分批删除超期记录，防止大表持续膨胀打满磁盘。
 * 人气值由 shop_stat 小表独立维护（单调不减），清理明细不影响对外展示的统计数字。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VisitLogCleanupTask {

    private final UserVisitLogMapper userVisitLogMapper;
    private final RedissonClient redissonClient;

    /** 保留天数：visit_date 早于「今天 - N 天」的明细将被清理，默认 180 天。 */
    @Value("${visit-log.retention-days:180}")
    private int retentionDays;

    /** 每批删除条数上限，控制单条 DELETE 的影响行数，默认 500。 */
    @Value("${visit-log.cleanup-batch-size:500}")
    private int batchSize;

    /**
     * 每日凌晨 2:40 错峰执行：按保留周期分批删除，直到一批不足 batchSize 为止。
     *
     * <p>全程持有 Redisson 锁，避免多实例并发清理同一批数据产生死锁/重复扫描；
     * 语句级超时由 mybatis-plus 全局 {@code default-statement-timeout} 兜底。</p>
     */
    @Scheduled(cron = "0 40 2 * * ?")
    public void cleanupExpired() {
        RLock lock = redissonClient.getLock("lock:visit-log:cleanup");
        boolean locked = false;
        try {
            locked = lock.tryLock(0, 30, TimeUnit.MINUTES);
            if (!locked) {
                return;
            }
            LocalDate cutoff = LocalDate.now().minusDays(Math.max(1, retentionDays));
            int total = 0;
            int batch;
            do {
                batch = userVisitLogMapper.deleteExpired(cutoff, batchSize);
                total += batch;
            } while (batch == batchSize);
            log.info("访问日志超期清理完成，cutoff={}，batchSize={}，共删除={} 条", cutoff, batchSize, total);
        } catch (Exception e) {
            log.error("访问日志超期清理失败", e);
        } finally {
            if (locked && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }
}
