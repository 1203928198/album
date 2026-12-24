package com.example.ht.payment.service;

import com.example.ht.payment.dto.PaymentResponseDTO;
import com.example.ht.payment.dto.PlatformPaymentRequest;

/**
 * 平台收款支付服务接口
 * 用于会员购买、代理商资格购买、代理商批发购买等平台收款场景
 * 与商家收款服务（PayService）相互独立，使用系统配置中的平台支付配置
 *
 * @author BlackJack
 * @date 2026-01-14
 */
public interface PlatformPaymentService {
    
    /**
     * 创建平台支付订单
     * 从缓存读取平台支付配置，调用微信支付统一下单，创建payment_order记录
     *
     * @param request 平台支付请求参数
     * @return 支付响应（包含调起微信支付所需参数）
     * @author BlackJack
     * @date 2026-01-14
     */
    PaymentResponseDTO createPlatformPayment(PlatformPaymentRequest request);
}
