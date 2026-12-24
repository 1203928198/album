package com.example.ht.imagesearch.service;

import com.example.ht.config.ImageSearchClientConfig;
import com.example.ht.product.entity.Product;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.service.ProductDocIndexService;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 商品文档索引重建任务的出站发布/认领（与 Python worker 共用同一张 durable 队列表）。
 *
 * <p>表名一律用 {@link ImageSearchClientConfig#syncTaskTableName()}：
 * worker 侧按 {@code IMAGE_SEARCH_TABLE_SUFFIX} 给同表加后缀，Java 侧必须一致，
 * 否则任务写进 worker 不读的表（P0）。默认空后缀时表名与改动前完全一致。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImageSearchProductRebuildTaskService {

    private final JdbcTemplate jdbcTemplate;
    private final ImageSearchClientConfig config;
    private final ProductMapper productMapper;
    private final ProductDocIndexService productDocIndexService;
    private final ScheduledExecutorService leaseHeartbeat = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "image-search-product-rebuild-lease");
        thread.setDaemon(true);
        return thread;
    });

    /** 商品文档索引重建并发数（同一批认领任务并行处理，环境变量默认 4，DB 热更可覆盖） */
    @org.springframework.beans.factory.annotation.Value("${image-search.product-rebuild-concurrency:4}")
    private int concurrency;

    /** 商品文档索引重建工作池：并发数按热更配置动态伸缩（见 {@link #ensureRebuildWorkers}） */
    private volatile ThreadPoolExecutor rebuildWorkers;

    /** 心跳节流：下一轮实际轮询允许的最早时间戳（热更轮询间隔改库即时生效） */
    private volatile long nextPollAtMillis;

    /**
     * 搜图同步/统计参数热更配置（需求 9-1）。测试直接 new 本类时为 null，
     * 相关取值自动回退到 {@code ImageSearchClientConfig}/env 默认，语义不变。
     */
    @Autowired
    private SyncHotConfigService syncHotConfigService;

    private final ThreadFactory rebuildWorkerThreadFactory = runnable -> {
        Thread thread = new Thread(runnable, "image-search-rebuild-worker");
        thread.setDaemon(true);
        return thread;
    };

    @PostConstruct
    public void initRebuildWorkers() {
        int size = Math.max(1, concurrency);
        rebuildWorkers = createRebuildPool(size);
    }

    private ThreadPoolExecutor createRebuildPool(int size) {
        return (ThreadPoolExecutor) Executors.newFixedThreadPool(
                Math.max(1, size), rebuildWorkerThreadFactory);
    }

    /**
     * 按热更并发数调整工作池：并发数变化或池缺失时重建。
     * 仅在轮询开始（池内上一轮任务均已 {@code future.get()} 等待完成）时调用，
     * 因此 {@code shutdownNow} 不会中断任何正在执行的任务。
     */
    private void ensureRebuildWorkers(int desiredSize) {
        ThreadPoolExecutor current = rebuildWorkers;
        if (current == null) {
            rebuildWorkers = createRebuildPool(desiredSize);
            return;
        }
        if (current.getCorePoolSize() != desiredSize) {
            current.shutdownNow();
            rebuildWorkers = createRebuildPool(desiredSize);
        }
    }

    @Transactional
    public void enqueue(Long productId) {
        if (!Boolean.TRUE.equals(config.getProductRebuildTaskEnabled()) || productId == null) {
            return;
        }
        String taskKey = "product_rebuild:" + productId;
        jdbcTemplate.update(
                "INSERT INTO " + config.syncTaskTableName() + "(" +
                        "task_key, task_type, product_id, status, next_retry_time) " +
                        "VALUES (?, 'product_rebuild', ?, 0, NOW()) " +
                        "ON DUPLICATE KEY UPDATE product_id=VALUES(product_id), event_version=event_version+1, " +
                        "claimed_version=CASE WHEN status=1 AND lease_until IS NOT NULL AND lease_until>=NOW() " +
                        "THEN claimed_version ELSE NULL END, " +
                        "lease_token=CASE WHEN status=1 AND lease_until IS NOT NULL AND lease_until>=NOW() " +
                        "THEN lease_token ELSE NULL END, " +
                        "lease_until=CASE WHEN status=1 AND lease_until IS NOT NULL AND lease_until>=NOW() " +
                        "THEN lease_until ELSE NULL END, " +
                        "retry_count=CASE WHEN status=1 AND lease_until IS NOT NULL AND lease_until>=NOW() " +
                        "THEN retry_count ELSE 0 END, " +
                        "next_retry_time=CASE WHEN status=1 AND lease_until IS NOT NULL AND lease_until>=NOW() " +
                        "THEN next_retry_time ELSE NOW() END, " +
                        "last_error=CASE WHEN status=1 AND lease_until IS NOT NULL AND lease_until>=NOW() " +
                        "THEN last_error ELSE NULL END, " +
                        "status=CASE WHEN status=1 AND lease_until IS NOT NULL AND lease_until>=NOW() " +
                        "THEN 1 ELSE 0 END, update_time=NOW()",
                taskKey,
                productId
        );
    }

    /**
     * 心跳调度（固定 1s）：实际轮询按热更间隔 {@code sync_product_rebuild_poll_delay_ms}
     * 节流执行（缺省回退 env image-search.product-rebuild-poll-delay-ms=5000），
     * 从而实现"轮询间隔改库即时生效、无需重启"。
     */
    @Scheduled(fixedDelay = 1000)
    public void scheduledPollTick() {
        if (!Boolean.TRUE.equals(config.getProductRebuildTaskEnabled())
                || !Boolean.TRUE.equals(config.getProductRebuildWorkerEnabled())) {
            return;
        }
        long pollDelayMs = resolvePollDelayMs();
        long now = System.currentTimeMillis();
        if (now < nextPollAtMillis) {
            return;
        }
        try {
            processPendingTasks();
        } finally {
            nextPollAtMillis = System.currentTimeMillis() + pollDelayMs;
        }
    }

    /**
     * 单轮轮询：每次轮询读取热更批大小/并发数（需求 9-1），
     * 由 {@link #scheduledPollTick} 节流调用，也可手动触发（如测试直接调用）。
     */
    public void processPendingTasks() {
        if (!Boolean.TRUE.equals(config.getProductRebuildTaskEnabled())
                || !Boolean.TRUE.equals(config.getProductRebuildWorkerEnabled())) {
            return;
        }
        ensureRebuildWorkers(resolveConcurrency());
        int batchSize = resolveBatchSize();
        String token = UUID.randomUUID().toString().replace("-", "");
        int leaseSeconds = Math.max(60, config.getProductRebuildLeaseSeconds());
        jdbcTemplate.update(
                "UPDATE " + config.syncTaskTableName() + " SET status=1, claimed_version=event_version, lease_token=?, " +
                        "lease_until=DATE_ADD(NOW(), INTERVAL ? SECOND), update_time=NOW() " +
                        "WHERE task_type='product_rebuild' AND (" +
                        "(status IN (0,3) AND (next_retry_time IS NULL OR next_retry_time<=NOW()) " +
                        "AND (lease_until IS NULL OR lease_until<NOW())) " +
                        "OR (status=1 AND lease_until<NOW())) ORDER BY id LIMIT ?",
                token,
                leaseSeconds,
                batchSize
        );
        List<RebuildTask> tasks = jdbcTemplate.query(
                "SELECT id, task_key, product_id, retry_count FROM " + config.syncTaskTableName() + " " +
                        "WHERE task_type='product_rebuild' AND status=1 AND lease_token=? ORDER BY id",
                (rs, rowNum) -> new RebuildTask(
                        rs.getLong("id"),
                        rs.getString("task_key"),
                        rs.getLong("product_id"),
                        rs.getInt("retry_count")
                ),
                token
        );
        // 并行处理认领到的任务，提高副本商品大批量重建吞吐（各任务相互独立，仅操作自身 product_id）
        if (!tasks.isEmpty()) {
            List<Future<?>> futures = new ArrayList<>(tasks.size());
            for (RebuildTask task : tasks) {
                futures.add(rebuildWorkers.submit(() -> processClaimedTask(task, token)));
            }
            for (Future<?> future : futures) {
                try {
                    future.get();
                } catch (Exception e) {
                    log.warn("商品文档索引重建任务执行异常(已由任务内部记录): {}", e.getMessage());
                }
            }
        }
    }

    public void processClaimedTask(RebuildTask task, String leaseToken) {
        int leaseSeconds = Math.max(60, config.getProductRebuildLeaseSeconds());
        int heartbeatSeconds = Math.max(10, Math.min(60, leaseSeconds / 3));
        AtomicBoolean leaseLost = new AtomicBoolean(false);
        if (!renewLease(task, leaseToken, leaseSeconds)) {
            return;
        }
        ScheduledFuture<?> heartbeat = leaseHeartbeat.scheduleAtFixedRate(
                () -> {
                    try {
                        if (!renewLease(task, leaseToken, leaseSeconds)) {
                            leaseLost.set(true);
                        }
                    } catch (Exception e) {
                        log.warn("商品文档索引任务续租失败: productId={}", task.getProductId(), e);
                    }
                },
                heartbeatSeconds,
                heartbeatSeconds,
                TimeUnit.SECONDS
        );
        try {
            Product product = productMapper.selectById(task.getProductId());
            if (product == null) {
                productDocIndexService.batchUpdateStatusByProductIds(
                        Collections.singletonList(task.getProductId()),
                        2,
                        java.time.LocalDateTime.now()
                );
            } else if (Integer.valueOf(2).equals(product.getStatus())) {
                productDocIndexService.updateStatusByProductId(product.getId(), 2);
            } else {
                productDocIndexService.rebuildByProduct(product);
            }
            if (leaseLost.get() || !renewLease(task, leaseToken, leaseSeconds)) {
                throw new IllegalStateException("product rebuild task lease lost before completion");
            }
            int completed = jdbcTemplate.update(
                    "UPDATE " + config.syncTaskTableName() + " SET " +
                            "status=CASE WHEN claimed_version=event_version THEN 2 ELSE 0 END, " +
                            "next_retry_time=CASE WHEN claimed_version=event_version THEN next_retry_time ELSE NOW() END, " +
                            "retry_count=CASE WHEN claimed_version=event_version THEN retry_count ELSE 0 END, " +
                            "lease_token=NULL, lease_until=NULL, claimed_version=NULL, last_error=NULL, update_time=NOW() " +
                            "WHERE id=? AND task_key=? AND status=1 AND lease_token=?",
                    task.getId(),
                    task.getTaskKey(),
                    leaseToken
            );
            if (completed != 1) {
                throw new IllegalStateException("product rebuild task completion lease check failed");
            }
        } catch (Exception e) {
            int retryCount = task.getRetryCount() + 1;
            int maxRetries = resolveMaxRetries();
            int retryAfterSeconds = Math.min(3600, 30 * (1 << Math.min(task.getRetryCount(), 7)));
            jdbcTemplate.update(
                    "UPDATE " + config.syncTaskTableName() + " SET " +
                            "status=CASE WHEN claimed_version<>event_version THEN 0 ELSE ? END, " +
                            "retry_count=CASE WHEN claimed_version<>event_version THEN 0 ELSE ? END, " +
                            "next_retry_time=CASE WHEN claimed_version<>event_version THEN NOW() " +
                            "ELSE DATE_ADD(NOW(), INTERVAL ? SECOND) END, lease_token=NULL, lease_until=NULL, " +
                            "last_error=CASE WHEN claimed_version<>event_version THEN NULL ELSE ? END, " +
                            "claimed_version=NULL, update_time=NOW() " +
                            "WHERE id=? AND task_key=? AND status=1 AND lease_token=?",
                    retryCount >= maxRetries ? 4 : 3,
                    retryCount,
                    retryAfterSeconds,
                    abbreviateError(e),
                    task.getId(),
                    task.getTaskKey(),
                    leaseToken
            );
            log.error("商品文档索引持久任务执行失败: productId={}, retry={}", task.getProductId(), retryCount, e);
        } finally {
            heartbeat.cancel(false);
        }
    }

    private boolean renewLease(RebuildTask task, String leaseToken, int leaseSeconds) {
        return jdbcTemplate.update(
                "UPDATE " + config.syncTaskTableName() + " SET lease_until=DATE_ADD(NOW(), INTERVAL ? SECOND), " +
                        "update_time=NOW() WHERE id=? AND task_key=? AND status=1 AND lease_token=?",
                leaseSeconds,
                task.getId(),
                task.getTaskKey(),
                leaseToken
        ) == 1;
    }

    @PreDestroy
    public void shutdownLeaseHeartbeat() {
        leaseHeartbeat.shutdownNow();
        if (rebuildWorkers != null) {
            rebuildWorkers.shutdownNow();
            rebuildWorkers = null;
        }
    }

    private String abbreviateError(Exception e) {
        String value = e.getClass().getSimpleName() + ": " + String.valueOf(e.getMessage());
        return value.length() <= 500 ? value : value.substring(0, 500);
    }

    // ==================== 热更配置读取（需求 9-1：每次轮询/失败处理直查 DB，未配置回退 env/config） ====================

    private SyncHotConfigService hotConfig() {
        return syncHotConfigService;
    }

    /** 批大小：DB 热更 > env/config 默认（50），范围 [1,500] */
    private int resolveBatchSize() {
        return hotConfig() == null
                ? Math.max(1, Math.min(config.getProductRebuildBatchSize(), 500))
                : hotConfig().getProductRebuildBatchSize();
    }

    /** 并发数：DB 热更 > env 默认（4），范围 [1,32] */
    private int resolveConcurrency() {
        return hotConfig() == null
                ? Math.max(1, concurrency)
                : hotConfig().getProductRebuildConcurrency();
    }

    /** 最大重试次数：DB 热更 > env/config 默认（8），范围 [1,100] */
    private int resolveMaxRetries() {
        return hotConfig() == null
                ? Math.max(1, config.getProductRebuildMaxRetries())
                : hotConfig().getProductRebuildMaxRetries();
    }

    /** 轮询间隔(ms)：DB 热更 > env 默认（5000），范围 [1000,3600000] */
    private long resolvePollDelayMs() {
        return hotConfig() == null ? 5000L : hotConfig().getProductRebuildPollDelayMs();
    }

    @Value
    public static class RebuildTask {
        long id;
        String taskKey;
        long productId;
        int retryCount;
    }
}
