package com.example.ht.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * 退款审核DTO
 *
 * @author system
 * @date 2026-02-09
 */
@Data
public class RefundAuditDTO {

    /**
     * 退款单号
     */
    @NotBlank(message = "退款单号不能为空")
    private String refundNo;

    /**
     * 审核结果: true-通过, false-拒绝
     */
    @NotNull(message = "审核结果不能为空")
    private Boolean approved;

    /**
     * 审核备注
     */
    private String auditRemark;

    /**
     * 操作人ID
     */
    private Long operatorId;

    /**
     * 实际退款金额（可选，为空时使用原申请金额；部分退款时由管理员指定）
     */
    private BigDecimal refundAmount;
}
