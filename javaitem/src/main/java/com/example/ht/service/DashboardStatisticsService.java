package com.example.ht.service;

import com.example.ht.dto.DashboardStatisticsDTO;

import java.time.LocalDate;

/**
 * 首页统计服务接口
 * 提供后台管理系统首页的各类业务指标统计功能
 *
 * @author ht
 * @since 2025-01-01
 */
public interface DashboardStatisticsService {

    /**
     * 获取首页统计数据
     * 聚合所有核心业务指标，包括：
     * - 销售相关：总销售额、今日销售额、总订单数、客单价
     * - 用户相关：总用户数、成交新用户、访问人数、访问次数
     * - 财务相关：自营/佣金的提现和结算金额
     * - 运营相关：分享次数、投诉数量、判决订单数
     *
     * @return 首页统计数据DTO
     */
    DashboardStatisticsDTO getDashboardStatistics();

    Long getVisitCountByType(Integer visitType, LocalDate statDate);
}
