package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 费率配置实体
 *
 * @author ht
 * @since 2026-02-02
 */
@Data
@TableName("fee_rate_config")
public class FeeRateConfig {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 商户类型: PERSONAL=个人, ENTERPRISE=企业/个体户
     */
    private String merchantType;

    /**
     * 费率类型: SETTLE=结算, CASH=取现
     */
    private String feeType;

    /**
     * 周期类型: T1/D1/D0/DM/TS
     */
    private String cycleType;

    /**
     * 费率(百分比，如0.05表示0.05%)
     */
    private BigDecimal feeRate;

    /**
     * 固定金额
     */
    private BigDecimal fixedAmt;

    /**
     * 状态: 1=启用, 0=禁用
     */
    private Integer status;

    /**
     * 备注
     */
    private String remark;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    // ========== 常量定义 ==========
    public static final String MERCHANT_TYPE_PERSONAL = "PERSONAL";
    public static final String MERCHANT_TYPE_ENTERPRISE = "ENTERPRISE";

    public static final String FEE_TYPE_SETTLE = "SETTLE";
    public static final String FEE_TYPE_CASH = "CASH";
}
