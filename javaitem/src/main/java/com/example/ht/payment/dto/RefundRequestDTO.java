package com.example.ht.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * 退款请求DTO
 *
 * @author ht
 * @since 2024-01-01
 */
@Data
@Schema(name = "RefundRequestDTO", description = "退款申请请求参数")
public class RefundRequestDTO {

    /**
     * 业务订单号
     */
    @NotBlank(message = "订单号不能为空")
    @Schema(description = "业务订单号")
    private String orderNo;

    /**
     * 退款金额
     */
    @NotNull(message = "退款金额不能为空")
    @Schema(description = "退款金额，单位：元")
    private BigDecimal refundAmount;

    /**
     * 退款原因
     */
    @NotBlank(message = "退款原因不能为空")
    @Schema(description = "退款原因")
    private String refundReason;

    /**
     * 操作人ID（管理员）
     */
    @Schema(description = "操作人ID（管理员）")
    private Long operatorId;

    /**
     * 审核备注
     */
    @Schema(description = "审核备注")
    private String auditRemark;
}