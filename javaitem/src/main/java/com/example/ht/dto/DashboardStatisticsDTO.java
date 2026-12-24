package com.example.ht.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 首页统计数据DTO
 * 用于展示后台管理系统首页的核心业务指标
 *
 * @author ht
 * @since 2025-01-01
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "首页统计数据")
public class DashboardStatisticsDTO {

    @Schema(description = "总销售额（元）")
    private BigDecimal totalSales;

    @Schema(description = "总订单数量")
    private Long totalOrders;

    @Schema(description = "总用户数量")
    private Long totalUsers;

    @Schema(description = "今日销售额（元）")
    private BigDecimal todaySales;

    @Schema(description = "成交新用户数量（首次下单的用户）")
    private Long newTransactedUsers;

    @Schema(description = "访问人数（去重用户数）")
    private Long visitUsers;

    @Schema(description = "访问次数（总访问量）")
    private Long visitCount;

    @Schema(description = "朋友圈分享次数")
    private Long shareCount;

    @Schema(description = "客单价平均值（元）")
    private BigDecimal avgOrderValue;

    @Schema(description = "自营提现金额（元）")
    private BigDecimal selfWithdrawAmount;

    @Schema(description = "自营已结算金额（元）")
    private BigDecimal selfSettledAmount;

    @Schema(description = "佣金提现金额（元）")
    private BigDecimal commissionWithdrawAmount;

    @Schema(description = "佣金已结算金额（元）")
    private BigDecimal commissionSettledAmount;

    @Schema(description = "订单投诉数量")
    private Long complaintCount;

    @Schema(description = "判决订单数量（投诉已处理）")
    private Long judgedComplaintCount;
}
