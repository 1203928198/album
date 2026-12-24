package com.example.ht.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 退款响应DTO
 *
 * @author ht
 * @since 2024-01-01
 */
@Data
@Schema(name = "RefundResponseDTO", description = "退款订单响应")
public class RefundResponseDTO {

    /**
     * 退款单号
     */
    @Schema(description = "退款单号")
    private String refundNo;

    /**
     * 支付订单号
     */
    @Schema(description = "支付订单号")
    private String payOrderNo;

    /**
     * 业务订单号
     */
    @Schema(description = "业务订单号")
    private String orderNo;

    /**
     * 退款金额
     */
    @Schema(description = "退款金额，单位：元，字符串格式")
    private String refundAmount;

    /**
     * 退款状态
     */
    @Schema(description = "退款状态")
    private String refundStatus;

    /**
     * 退款状态描述
     */
    @Schema(description = "退款状态描述")
    private String refundStatusDesc;

    /**
     * 退款原因
     */
    @Schema(description = "退款原因")
    private String refundReason;

    /**
     * 第三方退款流水号
     */
    @Schema(description = "第三方退款流水号")
    private String thirdRefundNo;

    /**
     * 创建时间
     */
    @Schema(description = "创建时间，字符串格式")
    private String createTime;

    /**
     * 退款完成时间
     */
    @Schema(description = "退款完成时间，字符串格式")
    private String refundTime;
}