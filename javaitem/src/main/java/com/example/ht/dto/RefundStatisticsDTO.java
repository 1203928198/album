package com.example.ht.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 退款统计DTO
 *
 * @author system
 * @date 2026-02-09
 */
@Data
public class RefundStatisticsDTO {

    /**
     * 总退款笔数
     */
    private Integer totalCount;

    /**
     * 总退款金额
     */
    private BigDecimal totalAmount;

    /**
     * 申请中笔数
     */
    private Integer pendingCount;

    /**
     * 申请中金额
     */
    private BigDecimal pendingAmount;

    /**
     * 退款中笔数
     */
    private Integer processingCount;

    /**
     * 退款中金额
     */
    private BigDecimal processingAmount;

    /**
     * 退款成功笔数
     */
    private Integer successCount;

    /**
     * 退款成功金额
     */
    private BigDecimal successAmount;

    /**
     * 退款失败笔数
     */
    private Integer failedCount;

    /**
     * 退款失败金额
     */
    private BigDecimal failedAmount;

    /**
     * 已关闭笔数
     */
    private Integer closedCount;

    /**
     * 已关闭金额
     */
    private BigDecimal closedAmount;

    /**
     * 今日退款笔数
     */
    private Integer todayCount;

    /**
     * 今日退款金额
     */
    private BigDecimal todayAmount;
}
