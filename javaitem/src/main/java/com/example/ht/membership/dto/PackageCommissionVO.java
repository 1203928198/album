package com.example.ht.membership.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 套餐返佣配置VO
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
public class PackageCommissionVO {

    /**
     * 配置ID
     */
    private Long id;

    /**
     * 套餐ID
     */
    private Long packageId;

    /**
     * 套餐名称
     */
    private String packageName;

    /**
     * 套餐价格
     */
    private BigDecimal packagePrice;

    /**
     * 返佣比例（百分比，如10.00表示10%）
     */
    private BigDecimal commissionRate;

    /**
     * 预计返佣金额（套餐价格 × 返佣比例%）
     */
    private BigDecimal estimatedRebate;

    /**
     * 状态：0-禁用，1-启用
     */
    private Integer status;
}
