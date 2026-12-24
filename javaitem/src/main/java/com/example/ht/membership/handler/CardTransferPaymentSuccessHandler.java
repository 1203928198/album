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
 * 卡密赠送支付成功处理器
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CardTransferPaymentSuccessHandler implements PaymentSuccessHandler {

    private final CardTransferService cardTransferService;
    private final PushNotificationService pushNotificationService;
    private final OrderInfoMapper orderInfoMapper;

    @Override
    public OrderType supportedOrderType() {
        return OrderType.CARD_TRANSFER;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handlePaymentSuccess(OrderInfo orderInfo, PaymentOrder paymentOrder) {
        log.info("卡密赠送支付成功，订单号: {}", orderInfo.getOrderNo());
        cardTransferService.completeTransferAfterPayment(orderInfo.getOrderNo());

        // 虚拟发货上报微信
        try {
            pushNotificationService.sendBenefitNotification(
                    orderInfo.getUserId(),
                    paymentOrder.getChannelTradeNo(),
                    "卡密赠送",
                    "卡密赠送",
                    "",
                    "微信支付");
        } catch (Exception e) {
            log.warn("卡密赠送虚拟发货通知失败，不影响主流程", e);
        }

        // 虚拟商品，标记订单为已完成
        orderInfo.setOrderStatus(OrderStatus.COMPLETED.getCode());
        orderInfo.setUpdateTime(LocalDateTime.now());
        orderInfoMapper.updateById(orderInfo);
        log.info("卡密赠送订单 {} 已标记为已完成", orderInfo.getOrderNo());
    }
}
