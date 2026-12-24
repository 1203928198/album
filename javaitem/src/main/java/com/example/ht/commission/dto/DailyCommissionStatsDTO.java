package com.example.ht.commission.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 每日佣金统计DTO
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Data
public class DailyCommissionStatsDTO {

    /**
     * 统计日期
     */
    private LocalDate statDate;

    /**
     * 新增推荐人数
     */
    private Integer newReferralCount;

    /**
     * 新增直推人数
     */
    private Integer newDirectReferralCount;

    /**
     * 新增间推人数
     */
    private Integer newIndirectReferralCount;

    /**
     * 当日佣金总额
     */
    private BigDecimal totalCommissionAmount;

    /**
     * 当日直推佣金
     */
    private BigDecimal directCommissionAmount;

    /**
     * 当日间推佣金
     */
    private BigDecimal indirectCommissionAmount;

    /**
     * 当日结算佣金笔数
     */
    private Integer settledCommissionCount;

    /**
     * 当日提现申请笔数
     */
    private Integer withdrawApplicationCount;

    /**
     * 当日提现申请金额
     */
    private BigDecimal withdrawApplicationAmount;

    /**
     * 当日提现完成笔数
     */
    private Integer withdrawCompletedCount;

    /**
     * 当日提现完成金额
     */
    private BigDecimal withdrawCompletedAmount;

    /**
     * 活跃推荐人数（有佣金产生的推荐人）
     */
    private Integer activeReferrerCount;

    /**
     * 平均每笔佣金金额
     */
    private BigDecimal avgCommissionAmount;

    /**
     * 佣金转化率（有佣金的推荐人 / 总推荐人）
     */
    private BigDecimal commissionConversionRate;
}
