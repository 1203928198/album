package com.example.ht.canal;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Canal → ES 同步链路监控巡检任务。
 *
 * <p>每 60s 刷新指标（死信积压 gauge）、输出水位日志，并检查以下告警项：
 * <ul>
 *     <li>死信队列积压超阈值（同步持续失败）</li>
 *     <li>巡检窗口内同步失败增量超阈值（ES 链路异常）</li>
 *     <li>平均同步延迟超阈值（事件积压/同步过慢）</li>
 *     <li>异步执行器队列积压超阈值（消费速度远超处理速度）</li>
 *     <li>死信重试超限丢弃新增（数据丢失风险）</li>
 * </ul>
 *
 * <p>告警由 {@link CanalEsAlertService} 冷却节流后打 ERROR 日志；指标经
 * {@link CanalEsSyncMetrics} 暴露到 Prometheus（Grafana 面板 + AlertManager 规则可另配）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CanalEsMonitorTask {

    /** 死信队列积压告警阈值（条） */
    private static final long DLQ_BACKLOG_THRESHOLD = 100;
    /** 巡检窗口（60s）内同步失败增量告警阈值（条） */
    private static final long FAIL_DELTA_THRESHOLD = 20;
    /** 平均同步延迟告警阈值（秒） */
    private static final double LATENCY_THRESHOLD_SECONDS = 60d;
    /** 执行器队列积压告警阈值（条，队列容量 500） */
    private static final int EXECUTOR_QUEUE_THRESHOLD = 400;
    /** 死信丢弃窗口增量告警阈值（条） */
    private static final long DISCARDED_DELTA_THRESHOLD = 1;

    private final CanalEsSyncMetrics metrics;
    private final CanalEsDeadLetterQueue deadLetterQueue;
    private final CanalEsAlertService alertService;

    /** 上一轮巡检时的成功累计（用于计算窗口增量） */
    private long lastSuccessTotal;
    /** 上一轮巡检时的失败累计（用于计算窗口增量） */
    private long lastFailTotal;
    /** 上一轮巡检时的丢弃累计（用于计算窗口增量） */
    private long lastDiscardedTotal;

    @Scheduled(fixedDelay = 60000)
    public void monitor() {
        long dlqSize = 0;
        try {
            Long size = deadLetterQueue.size();
            dlqSize = size == null ? 0 : size;
        } catch (Exception e) {
            log.warn("[Canal] 读取死信队列大小失败，按 0 处理", e);
        }
        metrics.refreshDeadLetterSize(dlqSize);

        long successTotal = metrics.getSyncSuccessTotal();
        long failTotal = metrics.getSyncFailureTotal();
        long successDelta = successTotal - lastSuccessTotal;
        long failDelta = failTotal - lastFailTotal;
        lastSuccessTotal = successTotal;
        lastFailTotal = failTotal;
        // 供健康面板展示「近 60s 增量」——比累计值更能反映当前是否正在出问题
        metrics.updateWindowDeltas(Math.max(0L, successDelta), Math.max(0L, failDelta));
        long discardedTotal = metrics.getDeadLetterDiscardedTotal();
        long discardedDelta = discardedTotal - lastDiscardedTotal;
        lastDiscardedTotal = discardedTotal;
        double avgLatency = metrics.getAvgSyncLatencySeconds();
        int executorQueue = metrics.getExecutorQueueSize();

        log.info("Canal-ES 同步水位: 累计成功={}, 累计失败={}, 窗口成功增量={}, 窗口失败增量={}, 收到事件={}, 平均延迟={}s, 死信积压={}, 批量缓冲={}, 执行器队列={}, 死信丢弃累计={}",
                successTotal, failTotal, successDelta, failDelta, metrics.getEventsReceivedTotal(),
                String.format("%.2f", avgLatency), dlqSize, metrics.getBatchBufferSize(),
                executorQueue, discardedTotal);

        if (dlqSize > DLQ_BACKLOG_THRESHOLD) {
            alertService.rateLimited("backlog",
                    "死信队列积压={}条（阈值{}），ES 同步持续失败，请检查 ES 集群/索引/网络",
                    dlqSize, DLQ_BACKLOG_THRESHOLD);
        }
        if (failDelta > FAIL_DELTA_THRESHOLD) {
            alertService.rateLimited("failure",
                    "同步失败增量={}条（阈值{}），ES 链路异常",
                    failDelta, FAIL_DELTA_THRESHOLD);
        }
        if (avgLatency > LATENCY_THRESHOLD_SECONDS) {
            alertService.rateLimited("latency",
                    "平均同步延迟={}s（阈值{}s），事件积压/同步过慢",
                    String.format("%.2f", avgLatency), LATENCY_THRESHOLD_SECONDS);
        }
        if (executorQueue > EXECUTOR_QUEUE_THRESHOLD) {
            alertService.rateLimited("executor-queue",
                    "异步执行器队列积压={}条（阈值{}），消费速度远超处理速度",
                    executorQueue, EXECUTOR_QUEUE_THRESHOLD);
        }
        if (discardedDelta >= DISCARDED_DELTA_THRESHOLD) {
            alertService.rateLimited("discarded",
                    "死信重试超限丢弃新增={}条，存在数据丢失风险，请检查并借助全量同步接口修复",
                    discardedDelta);
        }
    }
}
