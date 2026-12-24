package com.example.ht.service.order.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.entity.OrderInfo;
import com.example.ht.entity.RefundOrder;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.mapper.RefundOrderMapper;
import com.example.ht.service.order.OrderRefundService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 退款超时自动同意定时任务
 *
 * 业务规则：
 * - 退款申请状态为"申请中"(refund_status=1)超过48小时
 * - 卖家未处理的退款申请自动同意
 * - 仅限实物商品订单(orderType=1)，虚拟订单(会员、代理商等)不自动退款
 * - 触发执行退款流程
 *
 * @author Claude
 * @since 2026-02-09
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "refund.auto-approve.enabled", havingValue = "true", matchIfMissing = true)
public class RefundAutoApproveTask {

    private final RefundOrderMapper refundOrderMapper;
    private final OrderInfoMapper orderInfoMapper;
    private final OrderRefundService orderRefundService;
    private final com.example.ht.newdata.service.SystemConfigService systemConfigService;

    /**
     * 每小时检查一次超时的退款申请
     * cron表达式：每小时的第10分钟执行
     */
    @Scheduled(cron = "0 10 * * * ?")
    public void autoApproveTimeoutRefunds() {
        log.info("========== 开始执行退款超时自动同意任务 ==========");

        try {
            // 从系统配置读取退款自动同意时限
            int autoApproveHours = 48; // 默认48小时
            try {
                String configValue = systemConfigService.getConfigValueByKey("order_refund_auto_approve_hours");
                if (configValue != null && !configValue.isEmpty()) {
                    autoApproveHours = Integer.parseInt(configValue);
                }
            } catch (Exception e) {
                log.warn("读取退款自动同意时限配置失败，使用默认值48小时", e);
            }

            // 如果配置为0，表示不自动同意，直接返回
            if (autoApproveHours <= 0) {
                log.info("退款自动同意功能已关闭（配置值为0），跳过执行");
                return;
            }
            final int finalAutoApproveHours = autoApproveHours;

            // 计算N小时前的时间点
            LocalDateTime timeoutThreshold = LocalDateTime.now().minusHours(autoApproveHours);

            // 查询所有超时且状态为"申请中"的退款单
            LambdaQueryWrapper<RefundOrder> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(RefundOrder::getRefundStatus, 1) // 1-申请中
                   .lt(RefundOrder::getCreateTime, timeoutThreshold)
                   .orderByAsc(RefundOrder::getCreateTime);

            List<RefundOrder> timeoutRefunds = refundOrderMapper.selectList(wrapper);

            if (timeoutRefunds.isEmpty()) {
                log.info("没有超时未处理的退款申请");
                return;
            }

            log.info("发现 {} 条超时退款申请，开始自动处理", timeoutRefunds.size());

            int successCount = 0;
            int failCount = 0;

            for (RefundOrder refund : timeoutRefunds) {
                try {
                    // 查询关联订单，仅实物订单(orderType=1)才自动退款
                    OrderInfo orderInfo = orderInfoMapper.selectById(refund.getOrderId());
                    if (orderInfo == null || orderInfo.getOrderType() == null || orderInfo.getOrderType() != 1) {
                        log.info("跳过非实物订单的自动退款 refundNo={}, orderId={}, orderType={}",
                            refund.getRefundNo(), refund.getOrderId(),
                            orderInfo != null ? orderInfo.getOrderType() : null);
                        continue;
                    }

                    // 以卖家身份自动同意退款
                    boolean success = orderRefundService.handleRefund(
                        refund.getRefundNo(),
                        refund.getSellerId(),
                        true, // 同意
                        "系统自动处理：超过" + finalAutoApproveHours + "小时卖家未处理"
                    );

                    if (success) {
                        successCount++;
                        log.info("自动同意退款成功 refundNo={}", refund.getRefundNo());
                    } else {
                        failCount++;
                        log.warn("自动同意退款失败 refundNo={}", refund.getRefundNo());
                    }

                } catch (Exception e) {
                    failCount++;
                    log.error("自动同意退款异常 refundNo={}", refund.getRefundNo(), e);
                }
            }

            log.info("退款超时自动同意任务完成：成功 {} 条，失败 {} 条", successCount, failCount);

        } catch (Exception e) {
            log.error("退款超时自动同意任务执行失败", e);
        }

        log.info("========== 退款超时自动同意任务执行完毕 ==========");
    }

    /**
     * 每日凌晨统计超时退款数据（可选）
     * 用于监控和报警
     */
    @Scheduled(cron = "0 30 0 * * ?")
    public void dailyRefundTimeoutStats() {
        log.info("========== 开始执行退款超时统计任务 ==========");

        try {
            // 统计今天处理的超时退款数量
            LocalDateTime startOfDay = LocalDateTime.now().withHour(0).withMinute(0).withSecond(0);
            LocalDateTime endOfDay = startOfDay.plusDays(1);

            // 查询当天因超时被自动同意的退款单
            LambdaQueryWrapper<RefundOrder> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(RefundOrder::getRefundStatus, 3) // 3-退款成功
                   .ge(RefundOrder::getSellerResponseTime, startOfDay)
                   .lt(RefundOrder::getSellerResponseTime, endOfDay)
                   .like(RefundOrder::getSellerResponse, "系统自动处理");

            long count = refundOrderMapper.selectCount(wrapper);

            log.info("今日超时自动同意退款数量: {}", count);

            // TODO: 如果count超过阈值，可以发送报警通知

        } catch (Exception e) {
            log.error("退款超时统计任务执行失败", e);
        }

        log.info("========== 退款超时统计任务执行完毕 ==========");
    }
}
