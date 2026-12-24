package com.example.ht.common.payment;

import com.example.ht.entity.OrderInfo;
import com.example.ht.payment.entity.PaymentOrder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 支付成功回调分发器
 * 根据订单类型分发到对应的业务处理器
 *
 * @author BlackJack
 * @date 2026-01-13
 * @update BlackJack 2026-01-15 增加详细日志便于调试
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentSuccessDispatcher {

    private final PaymentSuccessHandlerRegistry registry;

    /**
     * 分发支付成功回调到对应的业务处理器
     *
     * @param orderInfo 业务订单信息
     * @param paymentOrder 支付订单信息
     * @author BlackJack
     * @date 2026-01-13
     * @update BlackJack 2026-01-15 增加详细日志便于调试
     */
    public void dispatch(OrderInfo orderInfo, PaymentOrder paymentOrder) {
        log.info("【分发器】开始分发支付成功回调: orderNo={}, orderType={}", 
            orderInfo.getOrderNo(), orderInfo.getOrderType());
        
        PaymentSuccessHandler handler = registry.getHandler(orderInfo.getOrderType());
        if (handler != null) {
            log.info("【分发器】找到处理器: orderNo={}, orderType={}, handler={}", 
                orderInfo.getOrderNo(), orderInfo.getOrderType(), handler.getClass().getSimpleName());
            try {
                handler.handlePaymentSuccess(orderInfo, paymentOrder);
                log.info("【分发器】支付成功回调处理完成: orderNo={}", orderInfo.getOrderNo());
            } catch (Exception e) {
                log.error("【分发器】处理器执行异常: orderNo={}, handler={}, error={}", 
                    orderInfo.getOrderNo(), handler.getClass().getSimpleName(), e.getMessage(), e);
                throw e;
            }
        } else {
            log.warn("【分发器】未找到订单类型 {} 的支付成功处理器，跳过业务处理, orderNo={}", 
                orderInfo.getOrderType(), orderInfo.getOrderNo());
        }
    }
}
