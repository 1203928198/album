package com.example.ht.commission.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class CommissionDetailVO {
    private Long id;
    private String sourceDescription;      // "会员升级返现 - 用户昵称" / "商品交易佣金 - 用户昵称"
    private BigDecimal commissionAmount;   // 佣金金额
    private Integer status;                // 0-待结算 1-已结算 2-已扣除
    private String statusText;             // 状态文本
    private Integer settleType;            // 结算类型
    private String settleTypeText;         // "会员返现T+2" / "交易佣金T+10"
    private Integer commissionLevel;       // 1-一级 2-二级
    private String expectedSettleTime;     // 预计结算时间
    private String settleTime;             // 实际结算时间
    private String createTime;             // 创建时间
    private String remark;                 // 备注（扣除原因等）

    // 管理端额外字段
    private Long userId;                   // 获佣用户ID
    private String userNickname;           // 获佣用户昵称
    private Boolean userDeleted;           // 用户是否已删除
    private String userAvatar;             // 获佣用户头像
    private BigDecimal availableBalance;   // 用户已结算佣金余额
    private BigDecimal pendingAmount;      // 用户待结算佣金
    private BigDecimal totalBalance;       // 用户佣金总金额（已结算+待结算）
    private String orderNo;                // 关联订单号
    private BigDecimal baseAmount;         // 基础金额
    private BigDecimal commissionRate;     // 佣金比例
    private Integer sourceType;            // 佣金来源类型
    private BigDecimal balanceBefore;      // 变动前佣金余额
    private BigDecimal balanceAfter;       // 变动后佣金余额
}
