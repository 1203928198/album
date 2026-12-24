package com.example.ht.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 管理端支付信息详情-关联退款记录行（需求6）
 *
 * <p>来源：refund_order（refund_order.pay_order_no = payment_order.pay_order_no）。
 * 金额 refundAmount 单位：元（decimal(15,2)），直接展示、不换算。
 */
@Data
@Schema(description = "支付信息详情-关联退款记录（需求6）")
public class AdminPaymentInfoRefundDTO {

    @Schema(description = "退款单主键ID（refund_order.id）", example = "11")
    private Long refundId;

    @Schema(description = "退款单号（refund_no）", example = "R20251001001")
    private String refundNo;

    @Schema(description = "退款类型：1-仅退款 2-退货退款", example = "1")
    private Integer refundType;

    @Schema(description = "退款状态：1-申请中 2-退款中 3-退款成功 4-退款失败 5-已关闭", example = "3")
    private Integer refundStatus;

    @Schema(description = "退款状态文本", example = "退款成功")
    private String refundStatusLabel;

    @Schema(description = "退款金额（元）", example = "38.00")
    private BigDecimal refundAmount;

    @Schema(description = "退款原因", example = "不想要了")
    private String refundReason;

    @Schema(description = "退款说明（description）", example = "七天无理由")
    private String description;

    @Schema(description = "第三方退款流水号（third_refund_no），可为空", example = "HFREF20251001xxx")
    private String thirdRefundNo;

    @Schema(description = "退款完成时间（refund_time），未完成退款时为null", example = "2025-10-02T10:00:00")
    private LocalDateTime refundTime;

    @Schema(description = "操作人ID（管理员审核，operator_id）", example = "1")
    private Long operatorId;

    @Schema(description = "审核备注（audit_remark）", example = "同意退款")
    private String auditRemark;

    @Schema(description = "退款单创建时间", example = "2025-10-01T18:00:00")
    private LocalDateTime createTime;
}
