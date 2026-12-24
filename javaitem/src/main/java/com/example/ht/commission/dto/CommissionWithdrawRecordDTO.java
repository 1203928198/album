package com.example.ht.commission.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 佣金提现记录DTO
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Data
@Schema(description = "佣金提现记录")
public class CommissionWithdrawRecordDTO {

    @Schema(description = "记录ID")
    private Long id;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "用户昵称")
    private String nickname;

    @Schema(description = "用户头像")
    private String avatarUrl;

    @Schema(description = "用户是否已删除")
    private Boolean userDeleted;

    @Schema(description = "手机号")
    private String phone;

    @Schema(description = "提现单号")
    private String withdrawNo;

    @Schema(description = "提现金额")
    private BigDecimal withdrawAmount;

    @Schema(description = "手续费")
    private BigDecimal feeAmount;

    @Schema(description = "实际到账金额")
    private BigDecimal actualAmount;

    @Schema(description = "提现方式")
    private String withdrawType;

    @Schema(description = "提现方式描述")
    private String withdrawTypeDesc;

    @Schema(description = "收款账号")
    private String accountNo;

    @Schema(description = "收款人姓名")
    private String accountName;

    @Schema(description = "状态：0-待审核，1-处理中，2-已完成，3-已拒绝，4-已取消")
    private Integer status;

    @Schema(description = "状态描述")
    private String statusDesc;

    @Schema(description = "拒绝原因")
    private String rejectReason;

    @Schema(description = "申请时间")
    private LocalDateTime createTime;

    @Schema(description = "完成时间")
    private LocalDateTime completeTime;

    @Schema(description = "审核时间")
    private LocalDateTime auditTime;

    @Schema(description = "是否需要确认收款（V3商家转账处理中）")
    private Boolean needConfirm;
}

