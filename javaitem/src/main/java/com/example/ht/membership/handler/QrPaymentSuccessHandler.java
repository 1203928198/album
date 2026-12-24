package com.example.ht.membership.handler;

import com.example.ht.common.payment.PaymentSuccessHandler;
import com.example.ht.entity.OrderInfo;
import com.example.ht.enums.OrderType;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.push.service.AppTradePushService;
import com.example.ht.websocket.WebSocketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 收款码订单支付成功：向商家推送 APP 极光 + 交易喇叭
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class QrPaymentSuccessHandler implements PaymentSuccessHandler {

    private final AppTradePushService appTradePushService;
    private final WebSocketService webSocketService;

    @Override
    public OrderType supportedOrderType() {
        return OrderType.QR_PAYMENT;
    }

    @Override
    public void handlePaymentSuccess(OrderInfo orderInfo, PaymentOrder paymentOrder) {
        Long sellerId = orderInfo == null ? null : orderInfo.getSellerId();
        if (sellerId == null || sellerId <= 0) {
            log.info("[收款码] 无有效商家, 跳过推送: orderNo={}",
                    orderInfo == null ? null : orderInfo.getOrderNo());
            return;
        }
        try {
            if (paymentOrder != null) {
                appTradePushService.notifyPaymentCodeIncome(
                        sellerId, paymentOrder.getPaymentAmount(), orderInfo.getOrderNo());
            }
            Map<String, Object> event = new HashMap<>();
            event.put("type", "TRADE_BEEP");
            event.put("subType", "payment_code");
            event.put("sellerId", sellerId);
            event.put("orderNo", orderInfo.getOrderNo());
            event.put("amount", paymentOrder == null ? null : paymentOrder.getPaymentAmount());
            event.put("ts", System.currentTimeMillis());
            webSocketService.sendToUser(sellerId, "/queue/trade-beep", event);
        } catch (Exception e) {
            log.warn("[收款码] 推送失败不影响主流程: orderNo={}", orderInfo.getOrderNo(), e);
        }
    }
}
