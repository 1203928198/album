package com.example.ht.canal;

import com.example.ht.productsync.service.ProductSyncRecordService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 死信队列轮询重试任务。
 *
 * <p>定期从 {@link CanalEsDeadLetterQueue} 捞取失败事件，重新投递到异步线程执行；
 * 重试次数超过上限的事件永久丢弃并记录 error 日志（可借助全量同步接口兜底）。
 * 每轮最多处理 {@link #MAX_POLL_BATCH} 条，避免单轮撑爆异步线程池。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CanalEsDeadLetterRetryTask {

    /** 死信队列内最大重试次数（超过后永久丢弃） */
    private static final int MAX_DLQ_RETRY = 5;

    /** 单轮轮询最多处理的事件条数 */
    private static final int MAX_POLL_BATCH = 100;

    private final CanalEsDeadLetterQueue deadLetterQueue;
    private final CanalEsSyncService syncService;
    private final CanalEsSyncMetrics metrics;
    /** 失败明细埋点：死信超限被永久丢弃时补写 failed 记录（原先只打日志，页面失败数恒为 0） */
    private final ProductSyncRecordService syncRecordService;

    /**
     * 轮询间隔可通过配置项 canal.es.dlq-poll-delay-ms 调整（默认 30 秒）。
     */
    @Scheduled(fixedDelayString = "${canal.es.dlq-poll-delay-ms:30000}")
    public void retryDeadLetters() {
        long start = System.currentTimeMillis();
        int processed = 0;
        for (int i = 0; i < MAX_POLL_BATCH; i++) {
            CanalEsDeadLetterRecord record = deadLetterQueue.poll();
            if (record == null) {
                break;
            }
            CanalEsDeadLetterMessage message = record.getMessage();
            processed++;
            if (message.getRetryCount() > MAX_DLQ_RETRY) {
                metrics.recordDeadLetterDiscarded();
                log.error("[Canal] 死信重试次数超限，永久丢弃: operation={}, id={}, retryCount={}, lastError={}",
                        message.getOperation(), message.getId(), message.getRetryCount(), message.getLastError());
                // 失败明细埋点：原先丢弃时只打日志，导致「同步失败」在明细表里没有对应行
                syncRecordService.recordProductSyncFailed(message.getOperation(), message.getId(),
                        "DLQ_DISCARDED", message.getLastError());
                continue;
            }
            log.info("[Canal] 死信事件重新投递: operation={}, id={}, retryCount={}",
                    message.getOperation(), message.getId(), message.getRetryCount());
            syncService.asyncRetryFromDeadLetter(message);
        }
        if (processed > 0) {
            log.info("[Canal] 死信队列本轮处理 {} 条，剩余 {} 条，耗时 {}ms",
                    processed, deadLetterQueue.size(), System.currentTimeMillis() - start);
        }
    }
}
