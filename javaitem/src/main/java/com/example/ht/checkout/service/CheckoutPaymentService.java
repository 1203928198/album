package com.example.ht.checkout.service;

import com.example.ht.checkout.dto.PaymentRequest;
import com.example.ht.payment.dto.PaymentResponseDTO;

/**
 * 收银台服务接口
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface CheckoutPaymentService {
    
    /**
     * 创建收银台付款订单
     * 
     * @param userId 当前用户ID
     * @param request 付款请求参数
     * @return 支付响应（包含调起微信支付所需参数）
     */
    PaymentResponseDTO createPayment(Long userId, PaymentRequest request);
}
