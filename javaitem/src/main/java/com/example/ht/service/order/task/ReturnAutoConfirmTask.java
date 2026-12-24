package com.example.ht.service.order.task;

import com.example.ht.entity.RefundOrder;
import com.example.ht.mapper.RefundOrderMapper;
import com.example.ht.service.order.OrderRefundService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 退货超时自动确认收货+退款 定时任务
 *
 * 业务规则：
 * - 买家寄出退货超过N天（默认10天），卖家未确认收货，系统自动确认并触发退款
 * - 查询条件：refund_order 表中 refund_type=2, refund_status=2,
 *   return_ship_time IS NOT NULL, return_ship_time <= 阈值时间,
 *   return_express_no IS NOT NULL
 * - 调用 OrderRefundService.confirmReturn(refundNo, sellerId) 完成确认收货+退款
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReturnAutoConfirmTask {

    private final RefundOrderMapper refundOrderMapper;
    private final OrderRefundService orderRefundService;
    private final com.example.ht.newdata.service.SystemConfigService systemConfigService;

    /** 退货自动确认天数（默认10天） */
    private static final int DEFAULT_RETURN_AUTO_CONFIRM_DAYS = 10;

    /**
     * 每小时检查一次退货超时的退款单
     * cron表达式：每小时的第50分钟执行（避开 :10 RefundAutoApproveTask 和 :30 OrderAutoConfirmTask）
     */
    @Scheduled(cron = "0 50 * * * ?")
    public void autoConfirmReturn() {
        log.info("========== 开始执行退货超时自动确认收货任务 ==========");

        try {
            // 从系统配置读取退货自动确认天数
            int autoConfirmDays = DEFAULT_RETURN_AUTO_CONFIRM_DAYS;
            try {
                String configValue = systemConfigService.getConfigValueByKey("order_auto_confirm_days");
                if (configValue != null && !configValue.isEmpty()) {
                    autoConfirmDays = Integer.parseInt(configValue);
                }
            } catch (Exception e) {
                log.warn("读取退货自动确认天数配置失败，使用默认值{}天", DEFAULT_RETURN_AUTO_CONFIRM_DAYS, e);
            }

            // 如果配置为0，表示不自动确认，直接返回
            if (autoConfirmDays <= 0) {
                log.info("退货自动确认功能已关闭（配置值为0），跳过执行");
                return;
            }
            final int finalAutoConfirmDays = autoConfirmDays;

            // 计算N天前的时间点
            LocalDateTime threshold = LocalDateTime.now().minusDays(autoConfirmDays);

            // 查询所有退货超时的退款单
            List<RefundOrder> timeoutReturns = refundOrderMapper.selectReturnTimeout(threshold);

            if (timeoutReturns.isEmpty()) {
                log.info("没有退货超时需要自动确认的退款单");
                return;
            }

            log.info("发现 {} 条退货超时的退款单，开始自动处理", timeoutReturns.size());

            int successCount = 0;
            int failCount = 0;

            for (RefundOrder refund : timeoutReturns) {
                try {
                    // 调用确认收货+退款方法（以卖家身份）
                    boolean success = orderRefundService.confirmReturn(
                        refund.getRefundNo(),
                        refund.getSellerId()
                    );

                    if (success) {
                        successCount++;
                        log.info("退货超时自动确认成功 refundNo={}, returnShipTime={}, 超过{}天",
                                refund.getRefundNo(), refund.getReturnShipTime(), finalAutoConfirmDays);
                    } else {
                        failCount++;
                        log.warn("退货超时自动确认失败 refundNo={}", refund.getRefundNo());
                    }

                } catch (Exception e) {
                    failCount++;
                    log.error("退货超时自动确认异常 refundNo={}", refund.getRefundNo(), e);
                }
            }

            log.info("退货超时自动确认任务完成：成功 {} 条，失败 {} 条", successCount, failCount);

        } catch (Exception e) {
            log.error("退货超时自动确认任务执行失败", e);
        }

        log.info("========== 退货超时自动确认任务执行完毕 ==========");
    }
}
