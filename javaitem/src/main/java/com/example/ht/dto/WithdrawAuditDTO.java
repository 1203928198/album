package com.example.ht.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * 管理员提现审核DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class WithdrawAuditDTO {

    /**
     * 提现记录ID
     */
    @NotNull(message = "提现记录ID不能为空")
    private Long id;

    /**
     * 审核结果：2-通过，3-拒绝
     */
    @NotNull(message = "审核结果不能为空")
    private Integer auditResult;

    /**
     * 审核备注
     */
    @NotBlank(message = "审核备注不能为空")
    private String auditRemark;

    /**
     * 审核人ID
     */
    private Long auditorId;
}

/**
 * 提现打款DTO
 */
@Data
class WithdrawTransferDTO {

    /**
     * 提现记录ID
     */
    @NotNull(message = "提现记录ID不能为空")
    private Long id;

    /**
     * 打款备注
     */
    private String transferRemark;

    /**
     * 操作人ID
     */
    private Long operatorId;
}