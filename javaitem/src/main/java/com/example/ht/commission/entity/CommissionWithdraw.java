package com.example.ht.commission.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 佣金提现实体
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Data
@TableName("commission_withdraw")
public class CommissionWithdraw {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 提现单号
     */
    @TableField("withdraw_no")
    private String withdrawNo;

    /**
     * 用户ID
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 提现金额
     */
    @TableField("withdraw_amount")
    private BigDecimal withdrawAmount;

    /**
     * 手续费
     */
    @TableField("fee_amount")
    private BigDecimal feeAmount;

    /**
     * 实际到账金额
     */
    @TableField("actual_amount")
    private BigDecimal actualAmount;

    /**
     * 提现方式：固定为微信提现
     * @deprecated 系统只支持微信提现，此字段不再使用
     * @update BlackJack 2026-01-12 标记为非数据库字段，系统只支持微信提现
     */
   // @Deprecated
//    @TableField(exist = false)
    @TableField("withdraw_type")
    private String withdrawType; // 默认微信提现

    /**
     * 银行卡ID
     */
    @TableField("bank_card_id")
    private Long bankCardId;

    /**
     * 收款账号
     */
    @TableField("account_no")
    private String accountNo;

    /**
     * 收款人姓名
     */
    @TableField("account_name")
    private String accountName;

    /**
     * 状态：0-待审核，1-处理中，2-已完成，3-已拒绝，4-已取消
     */
    @TableField("status")
    private Integer status;

    /**
     * 审核时间
     */
    @TableField("audit_time")
    private LocalDateTime auditTime;

    /**
     * 审核人ID
     */
    @TableField("audit_user_id")
    private Long auditUserId;

    /**
     * 完成时间
     */
    @TableField("complete_time")
    private LocalDateTime completeTime;

    /**
     * 拒绝原因
     */
    @TableField("reject_reason")
    private String rejectReason;

    /**
     * 第三方订单号（微信转账单号）
     */
    @TableField("third_party_order_no")
    private String thirdPartyOrderNo;

    /**
     * V3商家转账packageInfo（用户需要凭此确认收款）
     */
    @TableField("package_info")
    private String packageInfo;

    /**
     * 用户是否已确认收款
     */
    @TableField("user_confirmed")
    private Boolean userConfirmed;

    /**
     * 用户确认时间
     */
    @TableField("confirm_time")
    private LocalDateTime confirmTime;

    /**
     * 备注
     */
    @TableField("remark")
    private String remark;

    /**
     * 创建时间
     */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    // 常量定义
    public static final Integer STATUS_PENDING = 0;
    public static final Integer STATUS_PROCESSING = 1;
    public static final Integer STATUS_COMPLETED = 2;
    public static final Integer STATUS_REJECTED = 3;
    public static final Integer STATUS_CANCELLED = 4;

    public static final String TYPE_BANK_CARD = "BANK_CARD";
   // public static final String TYPE_WECHAT = "WECHAT";
}
