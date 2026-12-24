package com.example.ht.feed.search;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.ht.feed.entity.UserDynamic;
import com.example.ht.feed.mapper.UserDynamicMapper;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronizationAdapter;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/** 动态 ES 增量队列和首次手动全量灌入。 */
@Slf4j
@Service
public class DynamicElasticsearchSyncService {

    private static final String UPSERT_DIRTY_KEY = "dynamic:es:dirty:upsert";
    private static final String DELETE_DIRTY_KEY = "dynamic:es:dirty:delete";
    private static final String FULL_SYNC_LOCK = "lock:dynamic:es:full-sync";

    private final DynamicFeedSearchProperties properties;
    private final DynamicElasticsearchService elasticsearchService;
    private final UserDynamicMapper userDynamicMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final RedissonClient redissonClient;
    private final Executor taskExecutor;

    private final AtomicBoolean fullSyncRunning = new AtomicBoolean(false);
    private final AtomicLong fullSyncProcessed = new AtomicLong(0L);
    private volatile String fullSyncState = "IDLE";
    private volatile String fullSyncError;

    public DynamicElasticsearchSyncService(DynamicFeedSearchProperties properties,
                                           DynamicElasticsearchService elasticsearchService,
                                           UserDynamicMapper userDynamicMapper,
                                           StringRedisTemplate stringRedisTemplate,
                                           RedissonClient redissonClient,
                                           @Qualifier("taskExecutor") Executor taskExecutor) {
        this.properties = properties;
        this.elasticsearchService = elasticsearchService;
        this.userDynamicMapper = userDynamicMapper;
        this.stringRedisTemplate = stringRedisTemplate;
        this.redissonClient = redissonClient;
        this.taskExecutor = taskExecutor;
    }

    public void queueUpsert(final Long dynamicId) {
        if (dynamicId == null || !properties.isEsSyncEnabled()) {
            return;
        }
        runAfterCommit(new Runnable() {
            @Override
            public void run() {
                addDirty(UPSERT_DIRTY_KEY, dynamicId);
            }
        });
    }

    public void queueDelete(final Long dynamicId) {
        if (dynamicId == null || !properties.isEsSyncEnabled()) {
            return;
        }
        runAfterCommit(new Runnable() {
            @Override
            public void run() {
                addDirty(DELETE_DIRTY_KEY, dynamicId);
            }
        });
    }

    /** 消费一批增量，失败的 ID 放回集合，下轮自动重试。 */
    public int syncPending() {
        if (!properties.isEsSyncEnabled()) {
            return 0;
        }
        int batchSize = Math.max(1, Math.min(properties.getSyncBatchSize(), 5000));
        List<Long> upsertIds = popIds(UPSERT_DIRTY_KEY, batchSize);
        List<Long> deleteIds = popIds(DELETE_DIRTY_KEY, batchSize);
        if (upsertIds.isEmpty() && deleteIds.isEmpty()) {
            return 0;
        }

        List<UserDynamic> dynamics = upsertIds.isEmpty()
                ? new ArrayList<UserDynamic>() : userDynamicMapper.selectBatchIds(upsertIds);
        List<Long> missingIds = new ArrayList<>();
        java.util.Set<Long> existingIds = new java.util.HashSet<>();
        for (UserDynamic dynamic : dynamics) {
            if (dynamic != null && dynamic.getId() != null) {
                existingIds.add(dynamic.getId());
            }
        }
        for (Long id : upsertIds) {
            if (!existingIds.contains(id)) {
                missingIds.add(id);
            }
        }

        boolean success = elasticsearchService.bulkUpsert(dynamics);
        if (success) {
            for (Long id : missingIds) {
                success = elasticsearchService.delete(id);
                if (!success) {
                    break;
                }
            }
        }
        if (success) {
            for (Long id : deleteIds) {
                success = elasticsearchService.delete(id);
                if (!success) {
                    break;
                }
            }
        }
        if (!success) {
            requeue(UPSERT_DIRTY_KEY, upsertIds);
            requeue(DELETE_DIRTY_KEY, deleteIds);
            return 0;
        }
        return upsertIds.size() + deleteIds.size();
    }

    public synchronized boolean tryStartFullSync() {
        if (fullSyncRunning.get()) {
            return false;
        }
        fullSyncRunning.set(true);
        fullSyncProcessed.set(0L);
        fullSyncError = null;
        fullSyncState = "QUEUED";
        taskExecutor.execute(new Runnable() {
            @Override
            public void run() {
                runFullSync();
            }
        });
        return true;
    }

    public Map<String, Object> fullSyncStatus() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("state", fullSyncState);
        result.put("processed", fullSyncProcessed.get());
        result.put("error", fullSyncError);
        return result;
    }

    private void runFullSync() {
        RLock lock = redissonClient.getLock(FULL_SYNC_LOCK);
        boolean locked = false;
        try {
            locked = lock.tryLock(0, 6, TimeUnit.HOURS);
            if (!locked) {
                fullSyncState = "SKIPPED_LOCKED";
                return;
            }
            fullSyncState = "RUNNING";
            if (!elasticsearchService.ensureIndex()) {
                throw new IllegalStateException("动态 ES 索引不可用");
            }
            long lastId = 0L;
            int batchSize = Math.max(1, Math.min(properties.getBackfillBatchSize(), 5000));
            while (true) {
                List<UserDynamic> batch = userDynamicMapper.selectList(
                        new QueryWrapper<UserDynamic>()
                                .gt("id", lastId)
                                .orderByAsc("id")
                                .last("LIMIT " + batchSize));
                if (batch == null || batch.isEmpty()) {
                    break;
                }
                if (!elasticsearchService.bulkUpsert(batch)) {
                    throw new IllegalStateException("动态 ES bulk 灌入失败，lastId=" + lastId);
                }
                lastId = batch.get(batch.size() - 1).getId();
                fullSyncProcessed.addAndGet(batch.size());
            }
            elasticsearchService.refresh();
            fullSyncState = "SUCCESS";
            log.info("动态 ES 全量同步完成，数量={}", fullSyncProcessed.get());
        } catch (Exception e) {
            fullSyncError = e.getMessage();
            fullSyncState = "FAILED";
            log.error("动态 ES 全量同步失败，已处理={}", fullSyncProcessed.get(), e);
        } finally {
            fullSyncRunning.set(false);
            if (locked && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    private void runAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isActualTransactionActive()
                && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronizationAdapter() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

    private void addDirty(String key, Long id) {
        try {
            stringRedisTemplate.opsForSet().add(key, String.valueOf(id));
        } catch (Exception e) {
            log.warn("写入动态 ES dirty set 失败，key={}, id={}", key, id, e);
        }
    }

    private List<Long> popIds(String key, int max) {
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < max; i++) {
            String value;
            try {
                value = stringRedisTemplate.opsForSet().pop(key);
            } catch (Exception e) {
                log.warn("读取动态 ES dirty set 失败，key={}", key, e);
                break;
            }
            if (value == null) {
                break;
            }
            try {
                ids.add(Long.valueOf(value));
            } catch (NumberFormatException e) {
                log.warn("忽略非法动态 ES dirty ID: {}", value);
            }
        }
        return ids;
    }

    private void requeue(String key, List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        try {
            for (Long id : ids) {
                if (id != null) {
                    stringRedisTemplate.opsForSet().add(key, String.valueOf(id));
                }
            }
        } catch (Exception e) {
            log.error("动态 ES dirty ID 回队失败，key={}, count={}", key, ids.size(), e);
        }
    }
}
