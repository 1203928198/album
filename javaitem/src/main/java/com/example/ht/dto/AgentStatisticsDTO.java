package com.example.ht.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 代理商统计信息DTO
 *
 * @author ht
 * @since 2025-12-02
 */
@Data
public class AgentStatisticsDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 是否为代理商
     */
    private Boolean isAgent;

    /**
     * 代理商等级
     */
    private String agentLevel;

    /**
     * 累计收益
     */
    private BigDecimal totalEarnings;

    /**
     * 可提现余额
     */
    private BigDecimal availableBalance;

    /**
     * 卡密总数
     */
    private Integer totalCards;

    /**
     * 未使用卡密数
     */
    private Integer unusedCards;

    /**
     * 已使用卡密数
     */
    private Integer usedCards;

    /**
     * 已赠送卡密数
     */
    private Integer giftedCards;

    /**
     * 下级用户数
     */
    private Integer referralCount;

    /**
     * 累计订单数
     */
    private Integer totalOrders;

    /**
     * 累计交易金额
     */
    private BigDecimal totalOrderAmount;

    /**
     * 批发折扣
     */
    private Double wholesaleDiscount;
}
