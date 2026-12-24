package com.example.ht.commission.task;

import com.example.ht.commission.service.CommissionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 佣金提现状态定时同步（V3商家转账查询）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CommissionWithdrawStatusSyncTask {

    private final CommissionService commissionService;

    /**
     * 每小时执行一次
     */
    @Scheduled(cron = "0 0 * * * ?")
    public void syncWithdrawStatus() {
        try {
            commissionService.syncProcessingWithdrawStatus();
        } catch (Exception e) {
            log.error("[V3查询] 定时同步异常", e);
        }
    }
}
