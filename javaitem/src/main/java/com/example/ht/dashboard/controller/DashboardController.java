package com.example.ht.dashboard.controller;

import com.example.ht.common.Result;
import com.example.ht.dashboard.dto.DashboardStatsDTO;
import com.example.ht.dashboard.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 数据看板控制器
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Slf4j
@RestController
@RequestMapping("/dashboard")
@RequiredArgsConstructor
@Tag(name = "Dashboard", description = "数据看板接口")
public class DashboardController {

    private final DashboardService dashboardService;

    @Operation(summary = "获取用户数据概览", description = "获取当前用户的数据统计概览")
    @GetMapping("/overview")
    public Result<DashboardStatsDTO> getOverview(Authentication authentication) {
        Long userId = Long.valueOf(authentication.getName());
        log.info("获取用户 {} 的数据概览", userId);
        
        DashboardStatsDTO stats = dashboardService.getUserOverview(userId);
        return Result.success(stats);
    }

    @Operation(summary = "获取销售趋势数据", description = "获取用户指定天数的销售趋势")
    @GetMapping("/sales-trend")
    public Result<List<Map<String, Object>>> getSalesTrend(
            @Parameter(description = "天数") @RequestParam(defaultValue = "7") Integer days,
            Authentication authentication) {
        
        Long userId = Long.valueOf(authentication.getName());
        log.info("获取用户 {} 的销售趋势，天数: {}", userId, days);
        
        List<Map<String, Object>> trend = dashboardService.getSalesTrend(userId, days);
        return Result.success(trend);
    }

    @Operation(summary = "获取商品销售排行", description = "获取用户商品销售TOP榜单")
    @GetMapping("/top-products")
    public Result<List<Map<String, Object>>> getTopProducts(
            @Parameter(description = "返回数量") @RequestParam(defaultValue = "10") Integer topN,
            Authentication authentication) {
        
        Long userId = Long.valueOf(authentication.getName());
        log.info("获取用户 {} 的商品销售排行，TOP: {}", userId, topN);
        
        List<Map<String, Object>> topProducts = dashboardService.getTopProducts(userId, topN);
        return Result.success(topProducts);
    }

    @Operation(summary = "获取实时数据", description = "获取实时统计数据（今日/本周/本月）")
    @GetMapping("/realtime")
    public Result<Map<String, Object>> getRealtimeStats(Authentication authentication) {
        Long userId = Long.valueOf(authentication.getName());
        log.info("获取用户 {} 的实时数据", userId);
        
        Map<String, Object> stats = dashboardService.getRealtimeStats(userId);
        return Result.success(stats);
    }
}

