package com.example.ht.feed.search;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/** 全天消费动态 ES 增量队列。 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DynamicElasticsearchSyncTask {

    private final DynamicFeedSearchProperties properties;
    private final DynamicElasticsearchSyncService syncService;
    private final RedissonClient redissonClient;

    @Scheduled(fixedDelayString = "${dynamic-feed.poll-delay-ms:5000}")
    public void syncPending() {
        if (!properties.isEsSyncEnabled()) {
            return;
        }
        RLock lock = redissonClient.getLock("lock:dynamic:es:incremental");
        boolean locked = false;
        try {
            locked = lock.tryLock(0, 10, TimeUnit.MINUTES);
            if (locked) {
                int count = syncService.syncPending();
                if (count > 0) {
                    log.debug("动态 ES 增量同步完成，数量={}", count);
                }
            }
        } catch (Exception e) {
            log.error("动态 ES 增量同步任务失败", e);
        } finally {
            if (locked && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }
}
