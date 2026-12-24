package com.example.ht.service.order.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.entity.OrderInfo;
import com.example.ht.enums.OrderStatus;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.push.service.PushNotificationService;
import com.example.ht.service.order.OrderStateMachine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单自动确认收货定时任务
 *
 * 业务规则：
 * - 发货超过10天，买家未确认收货的订单自动确认收货
 * - 状态从"待收货"(2) → "已完成"(3)
 * - 确认后7天内可申请售后
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderAutoConfirmTask {

    private final OrderInfoMapper orderInfoMapper;
    private final OrderStateMachine orderStateMachine;
    private final PushNotificationService pushNotificationService;
    private final com.example.ht.newdata.service.SystemConfigService systemConfigService;

    /** 自动确认收货天数（默认值，实际从系统配置读取） */
    private static final int DEFAULT_AUTO_CONFIRM_DAYS = 10;

    /**
     * 每小时检查一次需要自动确认收货的订单
     * cron表达式：每小时的第30分钟执行
     */
    @Scheduled(cron = "0 30 * * * ?")
    public void autoConfirmReceipt() {
        log.info("========== 开始执行订单自动确认收货任务 ==========");

        try {
            // 从系统配置读取自动确认天数
            int autoConfirmDays = DEFAULT_AUTO_CONFIRM_DAYS;
            try {
                String configValue = systemConfigService.getConfigValueByKey("order_auto_confirm_days");
                if (configValue != null && !configValue.isEmpty()) {
                    autoConfirmDays = Integer.parseInt(configValue);
                }
            } catch (Exception e) {
                log.warn("读取自动确认收货天数配置失败，使用默认值{}天", DEFAULT_AUTO_CONFIRM_DAYS, e);
            }
            final int finalAutoConfirmDays = autoConfirmDays;

            // 计算N天前的时间点
            LocalDateTime threshold = LocalDateTime.now().minusDays(autoConfirmDays);

            // 查询所有发货超过N天且状态为"待收货"的订单
            LambdaQueryWrapper<OrderInfo> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(OrderInfo::getOrderStatus, OrderStatus.PENDING_RECEIPT.getCode())
                   .le(OrderInfo::getShipTime, threshold)
                   .isNotNull(OrderInfo::getShipTime)
                   .orderByAsc(OrderInfo::getShipTime);

            List<OrderInfo> orders = orderInfoMapper.selectList(wrapper);

            if (orders.isEmpty()) {
                log.info("没有需要自动确认收货的订单");
                return;
            }

            log.info("发现 {} 条需要自动确认收货的订单", orders.size());

            int successCount = 0;
            int failCount = 0;

            for (OrderInfo order : orders) {
                try {
                    boolean success = orderStateMachine.transition(
                        order.getId(),
                        OrderStatus.COMPLETED,
                        0L, // 系统操作
                        3,  // 3-系统操作
                        "系统自动确认收货：发货超过" + finalAutoConfirmDays + "天"
                    );

                    if (success) {
                        successCount++;
                        log.info("自动确认收货成功 orderNo={}, shipTime={}",
                                order.getOrderNo(), order.getShipTime());

                        // 通知买家
                        try {
                            pushNotificationService.sendOrderNotification(
                                order.getUserId(),
                                order.getOrderNo(),
                                OrderStatus.COMPLETED.getCode()
                            );
                        } catch (Exception e) {
                            log.warn("自动确认收货通知发送失败 orderNo={}", order.getOrderNo(), e);
                        }
                    } else {
                        failCount++;
                        log.warn("自动确认收货失败 orderNo={}", order.getOrderNo());
                    }

                } catch (Exception e) {
                    failCount++;
                    log.error("自动确认收货异常 orderNo={}", order.getOrderNo(), e);
                }
            }

            log.info("订单自动确认收货任务完成：成功 {} 条，失败 {} 条", successCount, failCount);

        } catch (Exception e) {
            log.error("订单自动确认收货任务执行失败", e);
        }

        log.info("========== 订单自动确认收货任务执行完毕 ==========");
    }
}
