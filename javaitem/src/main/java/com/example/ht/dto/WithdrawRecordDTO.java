package com.example.ht.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 提现记录列表DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class WithdrawRecordDTO {

    /**
     * 提现记录ID
     */
    private Long id;

    /**
     * 提现单号
     */
    private String withdrawNo;

    /**
     * 账户类型描述
     */
    private String accountTypeText;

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
     * 银行卡信息
     */
    private String bankCardInfo;

    /**
     * 状态
     */
    private Integer status;

    /**
     * 状态文本
     */
    private String statusText;

    /**
     * 状态颜色
     */
    private String statusColor;

    /**
     * 审核备注
     */
    private String auditRemark;

    /**
     * 申请时间
     */
    private String createTime;

    /**
     * 审核时间
     */
    private String auditTime;

    /**
     * 打款时间
     */
    private String transferTime;

    /**
     * 完成时间（打款成功时间）
     */
    private String completeTime;

    /**
     * 是否可以取消
     */
    private Boolean canCancel;
}