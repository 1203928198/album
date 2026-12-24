package com.example.ht.membership.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 批发价格计算结果VO
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class WholesalePriceVO {

    /**
     * 会员套餐原价（单价）
     */
    private BigDecimal unitPrice;

    /**
     * 批发折扣率（如0.85表示8.5折）
     */
    private BigDecimal discountRate;

    /**
     * 折后单价
     */
    private BigDecimal discountedUnitPrice;

    /**
     * 购买数量
     */
    private Integer quantity;

    /**
     * 总金额（折后单价 × 数量）
     */
    private BigDecimal totalPrice;

    /**
     * 节省金额
     */
    private BigDecimal savedAmount;
}
