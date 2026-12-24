package com.example.ht.membership.handler;

import com.example.ht.common.payment.PaymentSuccessHandler;
import com.example.ht.entity.OrderInfo;
import com.example.ht.enums.OrderStatus;
import com.example.ht.enums.OrderType;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.membership.service.CardTransferService;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.push.service.PushNotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 赠送购买支付成功处理器
 * 处理 OrderType=8(GIFT_PURCHASE) 的支付成功回调
 * 通过 OrderInfo.remark 区分会员卡密("1")和代理商卡密("2")
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GiftPurchasePaymentSuccessHandler implements PaymentSuccessHandler {

    private final CardTransferService cardTransferService;
    private final PushNotificationService pushNotificationService;
    private final OrderInfoMapper orderInfoMapper;

    @Override
    public OrderType supportedOrderType() {
        return OrderType.GIFT_PURCHASE;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handlePaymentSuccess(OrderInfo orderInfo, PaymentOrder paymentOrder) {
        log.info("赠送购买支付成功，订单号: {}, 卡密类型: {}", orderInfo.getOrderNo(), orderInfo.getRemark());
        cardTransferService.completeGiftPurchaseAfterPayment(orderInfo);

        // 虚拟发货上报微信
        try {
            pushNotificationService.sendBenefitNotification(
                    orderInfo.getUserId(),
                    paymentOrder.getChannelTradeNo(),
                    "赠送购买",
                    "赠送购买",
                    "",
                    "微信支付");
        } catch (Exception e) {
            log.warn("赠送购买虚拟发货通知失败，不影响主流程", e);
        }

        // 虚拟商品，标记订单为已完成
        orderInfo.setOrderStatus(OrderStatus.COMPLETED.getCode());
        orderInfo.setUpdateTime(LocalDateTime.now());
        orderInfoMapper.updateById(orderInfo);
        log.info("赠送购买订单 {} 已标记为已完成", orderInfo.getOrderNo());
    }
}
