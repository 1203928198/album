package com.example.ht.controller.admin;

import com.example.ht.common.Result;
import com.example.ht.dto.DashboardStatisticsDTO;
import com.example.ht.service.DashboardStatisticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * 首页统计控制器
 * 提供后台管理系统首页的各类业务指标查询接口
 *
 * @author ht
 * @since 2025-01-01
 */
@Slf4j
@RestController
@RequestMapping("/admin/dashboard")
@RequiredArgsConstructor
@Tag(name = "Dashboard Statistics", description = "首页统计接口")
public class DashboardStatisticsController {

    private final DashboardStatisticsService dashboardStatisticsService;

    /**
     * 获取首页统计数据
     * 包含所有核心业务指标：销售、用户、财务、运营等数据
     *
     * @return 首页统计数据
     */
    @GetMapping("/statistics")
    @Operation(summary = "获取首页统计数据", description = "返回首页所有核心业务指标，包括销售额、订单数、用户数等")
    public Result<DashboardStatisticsDTO> getStatistics() {
        log.info("管理员请求获取首页统计数据");

        try {
            DashboardStatisticsDTO statistics = dashboardStatisticsService.getDashboardStatistics();
            log.info("首页统计数据获取成功");
            return Result.success(200, "获取成功", statistics);
        } catch (Exception e) {
            log.error("获取首页统计数据失败", e);
            return Result.error(500, "获取统计数据失败：" + e.getMessage());
        }
    }

    @GetMapping("/visit-count-by-type")
    @Operation(summary = "按访问类型获取访问次数", description = "根据 visit_type 获取访问次数，statDate 为空时统计全部时间")
    public Result<Long> getVisitCountByType(
            @Parameter(description = "访问类型：1=浏览商品，2=浏览店铺，3=浏览动态") @RequestParam Integer visitType,
            @Parameter(description = "统计日期（yyyy-MM-dd），不传表示全部时间") @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate statDate) {

        log.info("管理员请求按类型统计访问次数: visitType={}, statDate={}", visitType, statDate);

        if (visitType == null) {
            return Result.error(400, "visitType不能为空");
        }
        if (visitType < 1 || visitType > 3) {
            return Result.error(400, "visitType不合法");
        }

        try {
            Long count = dashboardStatisticsService.getVisitCountByType(visitType, statDate);
            return Result.success(200, "获取成功", count != null ? count : 0L);
        } catch (Exception e) {
            log.error("按类型统计访问次数失败: visitType={}, statDate={}", visitType, statDate, e);
            return Result.error(500, "获取失败：" + e.getMessage());
        }
    }
}
