package com.example.ht.membership.task;

import com.example.ht.membership.service.CardTransferService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 卡密锁定过期释放定时任务（修正21）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CardLockExpireTask {

    private final CardTransferService cardTransferService;

    /**
     * 每5分钟检查一次过期锁定的卡密
     */
    @Scheduled(fixedRate = 5 * 60 * 1000)
    public void releaseExpiredLocks() {
        try {
            cardTransferService.cancelExpiredTransfers();
        } catch (Exception e) {
            log.error("释放过期锁定卡密失败", e);
        }
    }
}
