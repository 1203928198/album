package com.example.ht.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 交易统计DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class TransactionStatisticsDTO {

    /**
     * 总收入
     */
    private BigDecimal totalIncome;

    /**
     * 总支出
     */
    private BigDecimal totalExpense;

    /**
     * 净收入
     */
    private BigDecimal netIncome;

    /**
     * 交易笔数
     */
    private Long transactionCount;

    /**
     * 今日收入
     */
    private BigDecimal todayIncome;

    /**
     * 今日支出
     */
    private BigDecimal todayExpense;

    /**
     * 本月收入
     */
    private BigDecimal monthIncome;

    /**
     * 本月支出
     */
    private BigDecimal monthExpense;

    /**
     * 按业务类型统计
     */
    private List<BusinessTypeStatistics> businessTypeStatistics;

    /**
     * 按月份统计趋势
     */
    private List<MonthlyTrendData> monthlyTrends;

    /**
     * 业务类型统计
     */
    @Data
    public static class BusinessTypeStatistics {
        /**
         * 业务类型
         */
        private Integer businessType;

        /**
         * 业务类型名称
         */
        private String businessTypeName;

        /**
         * 总金额
         */
        private BigDecimal totalAmount;

        /**
         * 交易笔数
         */
        private Long count;

        /**
         * 占比
         */
        private String percentage;
    }

    /**
     * 月度趋势数据
     */
    @Data
    public static class MonthlyTrendData {
        /**
         * 月份
         */
        private String month;

        /**
         * 收入
         */
        private BigDecimal income;

        /**
         * 支出
         */
        private BigDecimal expense;

        /**
         * 净收入
         */
        private BigDecimal netIncome;

        /**
         * 交易笔数
         */
        private Long count;
    }
}