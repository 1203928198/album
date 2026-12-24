package com.example.ht.service.order.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.ht.dto.WaybillInfoDTO;
import com.example.ht.entity.OrderInfo;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.push.service.PushNotificationService;
import com.example.ht.service.WxLogisticsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.List;

/**
 * 物流状态同步定时任务
 *
 * 业务规则：
 * - 定期查询"待收货"状态订单的物流状态
 * - 物流状态变化时更新数据库
 * - 已签收时通知卖家
 *
 * @author Claude
 * @since 2026-02-10
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "logistics.sync.enabled", havingValue = "true", matchIfMissing = true)
public class LogisticsStatusSyncTask {

    private final OrderInfoMapper orderInfoMapper;
    private final WxLogisticsService wxLogisticsService;
    private final PushNotificationService pushNotificationService;

    /**
     * 每30分钟同步一次物流状态
     * 只同步"待收货"状态(orderStatus=2)且有waybill_token的订单
     * cron表达式：每小时的第20和50分钟执行
     */
    @Scheduled(cron = "0 20,50 * * * ?")
    public void syncLogisticsStatus() {
        log.info("========== 开始执行物流状态同步任务 ==========");

        try {
            // 查询所有待收货及售后中且有waybill_token的订单
            // 售后状态下物流可能仍在运输，需要继续同步
            List<Integer> syncStatuses = Arrays.asList(
                2,  // 待收货
                5,  // 退款申请中
                6,  // 退款中
                8,  // 退货申请中
                9,  // 退货中
                10  // 退货退款中
            );
            LambdaQueryWrapper<OrderInfo> wrapper = new LambdaQueryWrapper<>();
            wrapper.in(OrderInfo::getOrderStatus, syncStatuses)
                   .isNotNull(OrderInfo::getWaybillToken)
                   .ne(OrderInfo::getWaybillToken, "")
                   .eq(OrderInfo::getDeleted, 0);

            List<OrderInfo> pendingOrders = orderInfoMapper.selectList(wrapper);

            if (pendingOrders.isEmpty()) {
                log.info("没有需要同步物流状态的订单");
                log.info("========== 物流状态同步任务执行完毕 ==========");
                return;
            }

            log.info("发现 {} 条待收货订单，开始同步物流状态", pendingOrders.size());

            int syncCount = 0;
            int updateCount = 0;
            int deliveredCount = 0;
            int failCount = 0;

            for (OrderInfo order : pendingOrders) {
                try {
                    if (!StringUtils.hasText(order.getWaybillToken())) {
                        continue;
                    }

                    // 调用微信API查询物流状态
                    WaybillInfoDTO info = wxLogisticsService.queryTrace(order.getWaybillToken());

                    if (info != null && info.getStatus() != null) {
                        syncCount++;
                        int oldStatus = order.getLogisticsStatus() != null ? order.getLogisticsStatus() : 0;
                        int newStatus = info.getStatus();

                        // 状态有变化时更新
                        if (oldStatus != newStatus) {
                            LambdaUpdateWrapper<OrderInfo> updateWrapper = new LambdaUpdateWrapper<>();
                            updateWrapper.eq(OrderInfo::getOrderNo, order.getOrderNo())
                                        .set(OrderInfo::getLogisticsStatus, newStatus);
                            orderInfoMapper.update(null, updateWrapper);

                            updateCount++;
                            log.info("物流状态更新 orderNo={}, {} -> {}", order.getOrderNo(), oldStatus, newStatus);

                            // 如果已签收(4)或代签收(6)，通知卖家
                            if (newStatus == 4 || newStatus == 6) {
                                notifySellerDelivered(order);
                                deliveredCount++;
                            }
                        }
                    }
                } catch (Exception e) {
                    failCount++;
                    log.error("同步物流状态失败 orderNo={}", order.getOrderNo(), e);
                }
            }

            log.info("物流状态同步任务完成：同步 {} 条，更新 {} 条，签收通知 {} 条，失败 {} 条",
                syncCount, updateCount, deliveredCount, failCount);

        } catch (Exception e) {
            log.error("物流状态同步任务执行失败", e);
        }

        log.info("========== 物流状态同步任务执行完毕 ==========");
    }

    /**
     * 通知卖家：商品已签收
     */
    private void notifySellerDelivered(OrderInfo order) {
        try {
            // 发送系统通知给卖家
            String title = "物流签收通知";
            String content = String.format("订单 %s 的商品已被签收，请关注买家确认收货。", order.getOrderNo());
            pushNotificationService.sendSystemNotification(order.getSellerId(), title, content);
            log.info("已通知卖家商品签收 orderNo={}, sellerId={}", order.getOrderNo(), order.getSellerId());
        } catch (Exception e) {
            log.error("通知卖家签收失败 orderNo={}", order.getOrderNo(), e);
        }
    }
}
