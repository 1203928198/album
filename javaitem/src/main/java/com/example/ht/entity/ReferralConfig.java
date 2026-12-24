package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 返佣配置实体
 *
 * @author ht
 * @since 2025-12-01
 */
@Data
@TableName("referral_config")
public class ReferralConfig implements Serializable {
    private static final long serialVersionUID = 1L;

    // 配置类型常量
    public static final int TYPE_MEMBERSHIP_COMMISSION = 1;
    public static final int TYPE_TRANSACTION_COMMISSION = 2;

    // 结算类型常量
    public static final int SETTLEMENT_TYPE_REAL_TIME = 1;
    public static final int SETTLEMENT_TYPE_DELAYED = 2;

    // 状态常量
    public static final int STATUS_DISABLED = 0;
    public static final int STATUS_ENABLED = 1;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 配置类型：1=会员返佣，2=交易手续费返佣
     */
    @TableField("config_type")
    private Integer configType;

    /**
     * 配置名称
     */
    @TableField("config_name")
    private String configName;

    /**
     * 会员套餐ID（会员返佣用）
     */
    @TableField("package_id")
    private Long packageId;

    /**
     * 返佣比例（0-1之间，0.3表示30%）
     */
    @TableField("commission_rate")
    private BigDecimal commissionRate;

    /**
     * 单笔最高返佣金额
     */
    @TableField("max_commission")
    private BigDecimal maxCommission;

    /**
     * 单笔最低返佣金额
     */
    @TableField("min_commission")
    private BigDecimal minCommission;

    /**
     * 有效天数（下级注册后多少天内有效）
     */
    @TableField("valid_days")
    private Integer validDays;

    /**
     * 结算类型：1=实时结算，2=延迟结算
     */
    @TableField("settlement_type")
    private Integer settlementType;

    /**
     * 结算延迟天数
     */
    @TableField("settlement_days")
    private Integer settlementDays;

    /**
     * 状态：0=禁用，1=启用
     */
    @TableField("status")
    private Integer status;

    /**
     * 备注说明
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
}
