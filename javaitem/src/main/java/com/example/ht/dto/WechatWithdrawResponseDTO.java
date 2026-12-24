package com.example.ht.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 微信零钱提现响应DTO
 *
 * @author ht
 * @since 2025-12-02
 */
@Data
public class WechatWithdrawResponseDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 提现单号
     */
    private String withdrawNo;

    /**
     * 提现记录ID
     */
    private Long withdrawId;

    /**
     * 微信付款单号
     */
    private String wechatPaymentNo;

    /**
     * 提现金额
     */
    private BigDecimal amount;

    /**
     * 手续费
     */
    private BigDecimal fee;

    /**
     * 实际到账金额
     */
    private BigDecimal actualAmount;

    /**
     * 提现状态：1-处理中，2-成功，3-失败
     */
    private Integer status;

    /**
     * 状态描述
     */
    private String statusDesc;

    /**
     * 失败原因
     */
    private String failReason;

    /**
     * 申请时间
     */
    private LocalDateTime applyTime;

    /**
     * 完成时间
     */
    private LocalDateTime completeTime;

    /**
     * V3商家转账的packageInfo
     * 前端需要用此字段调起 WeixinJSBridge.invoke('requestMerchantTransfer') 让用户确认收款
     * 仅V3模式下返回，V2模式下为null
     */
    private String packageInfo;

    /**
     * 微信支付商户号
     * V3模式下返回，前端调 requestMerchantTransfer 时需要传入 mchId
     */
    private String mchId;

    /**
     * 微信小程序AppID
     * V3模式下返回，前端调 wx.requestMerchantTransfer 时需要传入 appId
     */
    private String appId;
}
