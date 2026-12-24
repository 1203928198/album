package com.example.ht.commission.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;

/**
 * 佣金提现审核DTO
 * 
 * @author Sky
 * @since 2025-01-20
 */
@Data
public class WithdrawAuditDTO {
    
    /**
     * 审核结果：2-已完成（审核通过），3-已拒绝
     */
    @NotNull(message = "审核结果不能为空")
    private Integer auditResult;
    
    /**
     * 拒绝原因（拒绝时必填）
     */
    private String rejectReason;
    
    /**
     * 审核人ID（系统自动填充）
     */
    private Long auditUserId;
}

