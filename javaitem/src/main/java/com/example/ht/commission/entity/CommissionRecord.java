package com.example.ht.commission.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.example.ht.commission.enums.CommissionSourceType;
import com.example.ht.commission.enums.CommissionStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 佣金记录实体
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Data
@TableName("commission_record")
public class CommissionRecord {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 获得佣金的用户ID
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 产生佣金的用户ID（被推荐人）
     */
    @TableField("source_user_id")
    private Long sourceUserId;

    /**
     * 关联订单号
     */
    @TableField("order_no")
    private String orderNo;

    /**
     * 佣金来源：1-邮件注册，2-邮件购买，3-会员升级，4-商品交易，
     *         5-卡密销售，6-下级卡密分成，7-团队卡密奖励
     */
    @TableField("source_type")
    private Integer sourceType;

    /**
     * 来源ID (邮件ID、会员ID等)
     */
    @TableField("source_id")
    private Long sourceId;

    /**
     * 佣金类型：1-固定金额，2-百分比
     */
    @TableField("commission_type")
    private Integer commissionType;

    /**
     * 佣金层级：1-一级，2-二级，3-三级
     */
    @TableField("commission_level")
    private Integer commissionLevel;

    /**
     * 基础金额
     */
    @TableField("base_amount")
    private BigDecimal baseAmount;

    /**
     * 佣金比例（如0.1表示10%）
     */
    @TableField("commission_rate")
    private BigDecimal commissionRate;

    /**
     * 佣金金额
     */
    @TableField("commission_amount")
    private BigDecimal commissionAmount;

    /**
     * 状态：0-待结算，1-已结算，2-已提取
     */
    @TableField("status")
    private Integer status;

    /**
     * 结算时间
     */
    @TableField("settle_time")
    private LocalDateTime settleTime;

    /**
     * 预计结算时间（T+N后可结算的时间点）
     */
    @TableField("expected_settle_time")
    private LocalDateTime expectedSettleTime;

    /**
     * 结算类型：0-默认，1-会员返现T+2，2-交易订单T+10
     */
    @TableField("settle_type")
    private Integer settleType;

    /**
     * 变动前佣金余额（结算时快照）
     */
    @TableField("balance_before")
    private BigDecimal balanceBefore;

    /**
     * 变动后佣金余额（结算时快照）
     */
    @TableField("balance_after")
    private BigDecimal balanceAfter;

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

    // 便捷方法
    /**
     * 获取佣金来源枚举
     */
    public CommissionSourceType getSourceTypeEnum() {
        return CommissionSourceType.getByCode(this.sourceType);
    }

    /**
     * 获取佣金状态枚举
     */
    public CommissionStatus getStatusEnum() {
        return CommissionStatus.getByCode(this.status);
    }

    /**
     * 是否为代理商卡密相关收益
     */
    public boolean isAgentCardRelated() {
        return this.sourceType != null && 
               (this.sourceType.equals(CommissionSourceType.CARD_SALE.getCode()) ||
                this.sourceType.equals(CommissionSourceType.CARD_SUBORDINATE.getCode()) ||
                this.sourceType.equals(CommissionSourceType.CARD_TEAM_REWARD.getCode()));
    }
}

