package com.example.ht.dashboard.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 数据看板统计DTO
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Data
@Schema(description = "数据看板统计")
public class DashboardStatsDTO {

    @Schema(description = "用户ID")
    private Long userId;

    // ===== 商品统计 =====
    @Schema(description = "商品总数")
    private Integer totalProducts;

    @Schema(description = "上架商品数")
    private Integer onlineProducts;

    @Schema(description = "今日上新")
    private Integer todayNewProducts;

    // ===== 订单统计 =====
    @Schema(description = "订单总数")
    private Integer totalOrders;

    @Schema(description = "待发货订单")
    private Integer pendingOrders;

    @Schema(description = "已完成订单")
    private Integer completedOrders;

    @Schema(description = "今日订单")
    private Integer todayOrders;

    // ===== 销售额统计 =====
    @Schema(description = "总销售额")
    private BigDecimal totalSales;

    @Schema(description = "今日销售额")
    private BigDecimal todaySales;

    @Schema(description = "本月销售额")
    private BigDecimal monthSales;

    // ===== 用户统计 =====
    @Schema(description = "粉丝数")
    private Integer fansCount;

    @Schema(description = "关注数")
    private Integer followingCount;

    @Schema(description = "浏览量")
    private Integer viewCount;

    @Schema(description = "点赞数")
    private Integer likeCount;

    // ===== 钱包统计 =====
    @Schema(description = "钱包余额")
    private BigDecimal walletBalance;

    @Schema(description = "佣金余额")
    private BigDecimal commissionBalance;

    // ===== 会员统计 =====
    @Schema(description = "是否VIP")
    private Boolean isVip;

    @Schema(description = "VIP到期时间")
    private String vipExpireTime;

    @Schema(description = "剩余天数")
    private Integer vipRemainingDays;
}

