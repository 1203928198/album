package com.example.ht.dashboard.service;

import com.example.ht.dashboard.dto.DashboardStatsDTO;

import java.util.List;
import java.util.Map;

/**
 * 数据看板服务接口
 * 
 * @author Sky
 * @since 2025-10-17
 */
public interface DashboardService {

    /**
     * 获取用户数据概览
     * 
     * @param userId 用户ID
     * @return 数据概览
     */
    DashboardStatsDTO getUserOverview(Long userId);

    /**
     * 获取销售趋势
     * 
     * @param userId 用户ID
     * @param days 天数
     * @return 销售趋势数据
     */
    List<Map<String, Object>> getSalesTrend(Long userId, Integer days);

    /**
     * 获取商品销售排行
     * 
     * @param userId 用户ID
     * @param topN 返回数量
     * @return TOP商品列表
     */
    List<Map<String, Object>> getTopProducts(Long userId, Integer topN);

    /**
     * 获取实时统计数据
     * 
     * @param userId 用户ID
     * @return 实时数据
     */
    Map<String, Object> getRealtimeStats(Long userId);
}

