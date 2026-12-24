package com.example.ht.canal;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.distribution.ValueAtPercentile;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Canal → ES 同步链路监控指标（Prometheus 指标 + 告警读取）。
 *
 * <p>暴露指标（前缀 canal_es_*，经 /actuator/prometheus 由 Prometheus 采集）：
 * <ul>
 *     <li>canal_es_sync_success_total / canal_es_sync_failure_total：同步成功/失败累计，
 *         失败率可由 Prometheus 侧 rate(failure) / rate(total) 计算</li>
 *     <li>canal_es_sync_duration_seconds：单事件从提交到同步完成的端到端延迟
 *         （含队列等待、重试与死信等待，Timer 含 50/95/99 百分位）</li>
 *     <li>canal_es_dead_letter_size：死信队列积压量（Redis List 长度，由监控任务刷新）</li>
 *     <li>canal_es_executor_queue_size：Canal-ES 异步线程池等待队列积压量</li>
 *     <li>canal_es_dead_letter_discarded_total：死信重试超限被丢弃累计（数据丢失风险）</li>
 * </ul>
 *
 * <p>{@link CanalEsMonitorTask} 每 60s 刷新 gauge 并从本类读取计数计算窗口增量，超阈值触发告警。
 */
@Slf4j
@Component
public class CanalEsSyncMetrics {

    private final MeterRegistry meterRegistry;
    private final ThreadPoolTaskExecutor canalEsExecutor;

    public CanalEsSyncMetrics(MeterRegistry meterRegistry,
                              @Qualifier("canalEsExecutor") @Lazy ThreadPoolTaskExecutor canalEsExecutor) {
        this.meterRegistry = meterRegistry;
        this.canalEsExecutor = canalEsExecutor;
    }

    /** 同步成功累计 */
    private final AtomicLong syncSuccessTotal = new AtomicLong();
    /** 同步失败累计（重试耗尽计入） */
    private final AtomicLong syncFailureTotal = new AtomicLong();
    /** 死信队列积压量（由监控任务刷新） */
    private final AtomicLong deadLetterSize = new AtomicLong();
    /** 死信重试超限丢弃累计 */
    private final AtomicLong deadLetterDiscardedTotal = new AtomicLong();
    /** Canal-ES 执行器拒绝累计 */
    private final AtomicLong executorRejectedTotal = new AtomicLong();
    /** 收到的 binlog 事件累计（Handler 层打点，用于判断"到底有没有在采集"） */
    private final AtomicLong eventsReceivedTotal = new AtomicLong();
    /** 批量缓冲队列当前积压量（由 CanalEsBatchBuffer 刷新） */
    private final AtomicLong batchBufferSize = new AtomicLong();

    /** 最近一次收到 binlog 事件的时间戳（ms），0 表示启动后从未收到 */
    private volatile long lastEventAt;
    /** 最近一次批量写入 ES 成功的时间戳（ms），0 表示启动后从未成功 */
    private volatile long lastFlushSuccessAt;
    /** 上一个 60s 巡检窗口内的同步成功增量 */
    private volatile long windowSuccessDelta;
    /** 上一个 60s 巡检窗口内的同步失败增量 */
    private volatile long windowFailureDelta;
    /** 最近一次批量同步失败的操作类型 */
    private volatile String lastBatchErrorOperation;
    /** 最近一次批量同步失败的原因 */
    private volatile String lastBatchError;
    /** 最近一次批量同步失败的时间戳（ms） */
    private volatile long lastBatchErrorAt;

    /** 单批最多采样多少条延迟（避免大批量时 Timer.record 开销过大） */
    private static final int MAX_LATENCY_SAMPLES = 20;

    /** 同步端到端延迟 Timer */
    private Timer syncDurationTimer;

    @PostConstruct
    public void init() {
        Gauge.builder("canal_es_sync_success_total", syncSuccessTotal, AtomicLong::doubleValue)
                .description("Canal 同步到 ES 成功累计")
                .register(meterRegistry);
        Gauge.builder("canal_es_sync_failure_total", syncFailureTotal, AtomicLong::doubleValue)
                .description("Canal 同步到 ES 失败累计（重试耗尽计入）")
                .register(meterRegistry);
        Gauge.builder("canal_es_dead_letter_size", deadLetterSize, AtomicLong::doubleValue)
                .description("Canal 死信队列积压量")
                .register(meterRegistry);
        Gauge.builder("canal_es_dead_letter_discarded_total", deadLetterDiscardedTotal, AtomicLong::doubleValue)
                .description("Canal 死信重试超限丢弃累计")
                .register(meterRegistry);
        Gauge.builder("canal_es_executor_rejected_total", executorRejectedTotal, AtomicLong::doubleValue)
                .description("Canal-ES 执行器拒绝累计")
                .register(meterRegistry);
        Gauge.builder("canal_es_executor_queue_size", canalEsExecutor,
                        e -> e.getThreadPoolExecutor().getQueue().size())
                .description("Canal-ES 异步线程池等待队列积压量")
                .register(meterRegistry);
        Gauge.builder("canal_es_events_received_total", eventsReceivedTotal, AtomicLong::doubleValue)
                .description("Canal Handler 收到的 binlog 事件累计")
                .register(meterRegistry);
        Gauge.builder("canal_es_batch_buffer_size", batchBufferSize, AtomicLong::doubleValue)
                .description("Canal 事件批量缓冲队列积压量")
                .register(meterRegistry);
        syncDurationTimer = Timer.builder("canal_es_sync_duration_seconds")
                .description("Canal 事件提交到 ES 同步完成的端到端延迟（含队列等待、重试与死信等待）")
                .publishPercentiles(0.5, 0.95, 0.99)
                .register(meterRegistry);
    }

    public void registerBatchLane(String lane, java.util.function.Supplier<Number> size) {
        Gauge.builder("canal_es_lane_queue_size",size,s -> s.get().doubleValue())
                .strongReference(true).tag("lane",lane).register(meterRegistry);
    }
    public void recordLaneBatch(String lane, boolean success, int count, long latencyMs, long processingNs) {
        meterRegistry.counter("canal_es_lane_events", "lane",lane,"result",success?"success":"failure").increment(count);
        meterRegistry.timer("canal_es_lane_processing", "lane",lane).record(processingNs,TimeUnit.NANOSECONDS);
        meterRegistry.timer("canal_es_lane_latency", "lane",lane).record(Math.max(0,latencyMs),TimeUnit.MILLISECONDS);
    }

    /**
     * 记录一次同步结果。
     *
     * @param success   是否成功（重试耗尽最终失败时传 false）
     * @param latencyMs 提交到完成的端到端延迟（毫秒），失败时忽略
     */
    public void recordSync(boolean success, long latencyMs) {
        if (success) {
            syncSuccessTotal.incrementAndGet();
            syncDurationTimer.record(latencyMs, TimeUnit.MILLISECONDS);
        } else {
            syncFailureTotal.incrementAndGet();
        }
    }

    /**
     * 记录 Handler 收到一条 binlog 事件。
     *
     * <p>这是判断「Canal 到底有没有在采集」的关键打点：只要业务表有变更，
     * 该计数与 {@link #lastEventAt} 就会推进；长期不变说明链路停摆。
     */
    public void recordEventReceived() {
        eventsReceivedTotal.incrementAndGet();
        lastEventAt = System.currentTimeMillis();
    }

    /**
     * 记录一次批量写入 ES 成功。
     *
     * @param count     本批事件条数
     * @param oldestAgeMs 本批中最早提交事件的等待时长（毫秒，即最坏延迟）
     */
    public void recordBatchSuccess(int count, long oldestAgeMs) {
        if (count <= 0) {
            return;
        }
        syncSuccessTotal.addAndGet(count);
        // 大批量时只采样前若干条，避免 Timer.record 成为热点
        int samples = Math.min(count, MAX_LATENCY_SAMPLES);
        for (int i = 0; i < samples; i++) {
            syncDurationTimer.record(Math.max(0L, oldestAgeMs), TimeUnit.MILLISECONDS);
        }
        lastFlushSuccessAt = System.currentTimeMillis();
    }

    /** 记录一次批量写入 ES 失败（整批转入死信队列） */
    public void recordBatchFailure(String operation, int count, String error) {
        if (count > 0) {
            syncFailureTotal.addAndGet(count);
        }
        lastBatchErrorOperation = operation;
        lastBatchError = error;
        lastBatchErrorAt = System.currentTimeMillis();
    }

    /** 刷新批量缓冲队列积压量（由 CanalEsBatchBuffer 调用） */
    public void refreshBatchBufferSize(long size) {
        batchBufferSize.set(size);
    }

    /**
     * 记录 60s 巡检窗口内的成功/失败增量（仅由 {@link CanalEsMonitorTask} 调用）。
     *
     * <p>窗口基线由调用方维护，本类只负责存储结果供健康面板读取。
     * 本地把 {@code app.scheduling.enabled} 设为 false 时该任务不跑，增量保持 0，
     * 面板据此显示「未运行」—— 不在接口侧另行触发，避免改变生产行为。</p>
     */
    public void updateWindowDeltas(long successDelta, long failureDelta) {
        windowSuccessDelta = successDelta;
        windowFailureDelta = failureDelta;
    }

    /** 记录死信重试超限被永久丢弃（数据丢失风险） */
    public void recordDeadLetterDiscarded() {
        deadLetterDiscardedTotal.incrementAndGet();
    }

    /** 记录 Canal-ES 执行器拒绝事件 */
    public void recordRejected() {
        executorRejectedTotal.incrementAndGet();
    }

    /** 刷新死信队列积压 gauge（由监控任务调用） */
    public void refreshDeadLetterSize(long size) {
        deadLetterSize.set(size);
    }

    public long getSyncSuccessTotal() {
        return syncSuccessTotal.get();
    }

    public long getSyncFailureTotal() {
        return syncFailureTotal.get();
    }

    public long getDeadLetterSize() {
        return deadLetterSize.get();
    }

    public long getDeadLetterDiscardedTotal() {
        return deadLetterDiscardedTotal.get();
    }

    /** 平均端到端延迟（秒），无样本返回 0 */
    public double getAvgSyncLatencySeconds() {
        long count = syncDurationTimer.count();
        return count == 0 ? 0d : syncDurationTimer.mean(TimeUnit.SECONDS);
    }

    /** P95 端到端延迟（秒），无样本返回 null */
    public Double getP95SyncLatencySeconds() {
        if (syncDurationTimer.count() == 0) {
            return null;
        }
        try {
            for (ValueAtPercentile percentile : syncDurationTimer.takeSnapshot().percentileValues()) {
                if (Math.abs(percentile.percentile() - 0.95d) < 1e-6) {
                    return percentile.value(TimeUnit.SECONDS);
                }
            }
        } catch (Exception ignored) {
            // Prometheus 未启用百分位时取不到，返回 null 由调用方降级
        }
        return null;
    }

    public long getEventsReceivedTotal() {
        return eventsReceivedTotal.get();
    }

    /** 最近一次收到 binlog 事件的时间戳（ms），0 表示从未收到 */
    public long getLastEventAt() {
        return lastEventAt;
    }

    /** 最近一次批量写入成功的时间戳（ms），0 表示从未成功 */
    public long getLastFlushSuccessAt() {
        return lastFlushSuccessAt;
    }

    public long getBatchBufferSize() {
        return batchBufferSize.get();
    }

    public long getWindowSuccessDelta() {
        return windowSuccessDelta;
    }

    public long getWindowFailureDelta() {
        return windowFailureDelta;
    }

    public String getLastBatchErrorOperation() {
        return lastBatchErrorOperation;
    }

    public String getLastBatchError() {
        return lastBatchError;
    }

    public long getLastBatchErrorAt() {
        return lastBatchErrorAt;
    }

    /** 异步线程池等待队列当前积压 */
    public int getExecutorQueueSize() {
        return canalEsExecutor.getThreadPoolExecutor().getQueue().size();
    }
}
