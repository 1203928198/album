package com.example.ht.commission.task;

import com.example.ht.commission.service.CommissionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 佣金结算定时任务
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "commission.auto-settle", havingValue = "true", matchIfMissing = true)
public class CommissionSettleTask {

    private final CommissionService commissionService;

    /**
     * 每小时结算一次待结算佣金
     * cron表达式：每小时的第5分钟执行
     */
    @Scheduled(cron = "0 5 * * * ?")
    public void settlePendingCommissions() {
        log.info("========== 开始执行佣金自动结算任务 ==========");
        
        try {
            // 使用批量处理优化版本
            commissionService.batchSettlePendingCommissions(null, 1000);
            log.info("佣金自动结算任务执行成功");
        } catch (Exception e) {
            log.error("佣金自动结算任务执行失败", e);
        }
        
        log.info("========== 佣金自动结算任务执行完毕 ==========");
    }

    /**
     * 每天凌晨1点统计昨日佣金数据
     */
    @Scheduled(cron = "0 0 1 * * ?")
    public void dailyCommissionStats() {
        log.info("========== 开始执行每日佣金统计任务 ==========");
        
        try {
            // 统计昨天的数据
            java.time.LocalDate yesterday = java.time.LocalDate.now().minusDays(1);
            commissionService.generateDailyStats(yesterday);
            log.info("每日佣金统计任务执行成功，统计日期: {}", yesterday);
        } catch (Exception e) {
            log.error("每日佣金统计任务执行失败", e);
        }
        
        log.info("========== 每日佣金统计任务执行完毕 ==========");
    }
}

