package com.example.ht.payment.task;

import com.example.ht.payment.config.PaymentRetryProperties;
import com.example.ht.payment.service.PaymentCallbackIdempotentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 回调记录每日清理任务（dead=1 或处理成功的过期记录）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentCallbackCleanupTask {

    private final PaymentCallbackIdempotentService idempotentService;
    private final PaymentRetryProperties retryProperties;

    /**
     * 每日凌晨2:30执行
     */
    @Scheduled(cron = "0 30 2 * * ?")
    public void cleanupExpired() {
        int days = retryProperties.getCleanupRetentionDays();
        int n = idempotentService.cleanupExpiredCallbacks(days);
        log.info("[Payment] 回调记录每日清理完成: days={}, count={}", days, n);
    }
}

