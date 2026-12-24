package com.example.ht.membership.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 赠送卡密结果VO
 */
@Data
public class TransferResultVO {

    /** 赠送订单号 */
    private String orderNo;

    /** 卡密数量 */
    private Integer cardCount;

    /** 支付方式描述 */
    private String paymentMethodText;

    /** 需要支付的总金额（微信支付时使用） */
    private BigDecimal totalAmount;

    /** 是否需要支付（微信支付方式时为true） */
    private Boolean needPay;

    /** 支付参数（微信支付时返回） */
    private Object paymentParams;
}
