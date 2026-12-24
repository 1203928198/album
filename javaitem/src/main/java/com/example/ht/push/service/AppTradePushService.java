package com.example.ht.push.service;

import java.math.BigDecimal;

/**
 * APP 交易类实时推送（受管理端 app_push_* 开关控制）
 * 文案示例：相册佣金收款（0.01元）、相册商品收款（0.01元）、相册收款码 收款（0.01元）
 */
public interface AppTradePushService {

    /** 相册商品收款 */
    void notifyProductIncome(Long sellerId, BigDecimal amount, String orderNo);

    /** 相册收款码收款 */
    void notifyPaymentCodeIncome(Long sellerId, BigDecimal amount, String orderNo);

    /** 相册佣金收款 */
    void notifyCommissionIncome(Long userId, BigDecimal amount, String orderNo);

    /** 提现结果（自营/佣金） */
    void notifyWithdraw(Long userId, BigDecimal amount, String withdrawNo, String scene);
}
