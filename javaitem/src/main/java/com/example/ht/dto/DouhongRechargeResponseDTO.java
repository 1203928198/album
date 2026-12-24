package com.example.ht.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 斗洪支付充值响应DTO
 *
 * @author ht
 * @since 2025-12-02
 */
@Data
public class DouhongRechargeResponseDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 充值订单号
     */
    private String rechargeNo;

    /**
     * 斗洪订单号
     */
    private String douhongOrderNo;

    /**
     * 充值金额
     */
    private BigDecimal amount;

    /**
     * 支付方式：1-微信，2-支付宝
     */
    private Integer payMethod;

    /**
     * 支付参数（JSON字符串，用于调起支付）
     */
    private String payParams;

    /**
     * 二维码URL（扫码支付）
     */
    private String qrCodeUrl;

    /**
     * H5支付链接
     */
    private String h5PayUrl;

    /**
     * 订单状态：1-待支付，2-支付中，3-成功，4-失败，5-已取消
     */
    private Integer status;

    /**
     * 状态描述
     */
    private String statusDesc;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 支付时间
     */
    private LocalDateTime payTime;
}
