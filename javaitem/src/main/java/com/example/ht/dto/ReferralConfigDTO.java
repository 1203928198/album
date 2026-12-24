package com.example.ht.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 返佣配置DTO
 *
 * @author ht
 * @since 2025-12-02
 */
@Data
public class ReferralConfigDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 配置ID
     */
    private Long id;

    /**
     * 配置类型：1=会员返佣，2=交易手续费返佣
     */
    private Integer configType;

    /**
     * 配置类型文本
     */
    private String configTypeText;

    /**
     * 配置名称
     */
    private String configName;

    /**
     * 套餐ID（可选，针对特定套餐）
     */
    private Long packageId;

    /**
     * 套餐名称
     */
    private String packageName;

    /**
     * 返佣比例（0-100）
     */
    private BigDecimal commissionRate;

    /**
     * 最高返佣金额
     */
    private BigDecimal maxCommission;

    /**
     * 最低返佣金额
     */
    private BigDecimal minCommission;

    /**
     * 有效天数
     */
    private Integer validDays;

    /**
     * 结算方式：1=实时结算，2=延迟结算
     */
    private Integer settlementType;

    /**
     * 结算方式文本
     */
    private String settlementTypeText;

    /**
     * 结算天数（延迟结算）
     */
    private Integer settlementDays;

    /**
     * 状态：1=启用，0=禁用
     */
    private Integer status;

    /**
     * 备注
     */
    private String remark;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;
}
