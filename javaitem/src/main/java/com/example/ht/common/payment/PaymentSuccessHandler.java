package com.example.ht.common.payment;

import com.example.ht.entity.OrderInfo;
import com.example.ht.enums.OrderType;
import com.example.ht.payment.entity.PaymentOrder;

/**
 * 支付成功处理器接口
 * 各业务模块实现此接口处理支付成功后的业务逻辑
 *
 * @author BlackJack
 * @date 2026-01-13
 */
public interface PaymentSuccessHandler {

    /**
     * 获取支持的订单类型
     *
     * @return 订单类型
     * @author BlackJack
     * @date 2026-01-13
     */
    OrderType supportedOrderType();

    /**
     * 处理支付成功回调
     *
     * @param orderInfo 业务订单信息
     * @param paymentOrder 支付订单信息
     * @author BlackJack
     * @date 2026-01-13
     */
    void handlePaymentSuccess(OrderInfo orderInfo, PaymentOrder paymentOrder);
}
