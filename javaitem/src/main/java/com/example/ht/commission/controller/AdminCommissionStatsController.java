package com.example.ht.commission.controller;

import com.example.ht.commission.dto.DailyCommissionStatsDTO;
import com.example.ht.commission.service.CommissionService;
import com.example.ht.common.Result;
import com.example.ht.security.PermissionService;
import com.example.ht.util.AdminPermissionUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * 管理后台佣金统计控制器
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Slf4j
@RestController
@RequestMapping("/admin/commission/stats")
@RequiredArgsConstructor
@Tag(name = "Admin Commission Stats", description = "管理后台佣金统计接口")
public class AdminCommissionStatsController {

    private final CommissionService commissionService;
    private final AdminPermissionUtil adminPermissionUtil;

    @Operation(summary = "获取每日佣金统计", description = "获取指定日期的佣金统计数据")
    @GetMapping("/daily/{statDate}")
    public Result<DailyCommissionStatsDTO> getDailyStats(
            @Parameter(description = "统计日期") @PathVariable LocalDate statDate,
            Authentication authentication) {

        adminPermissionUtil.checkAdminPermission("佣金统计查看", PermissionService.PERM_FINANCE_COMMISSION);
        log.info("管理后台获取每日佣金统计，日期: {}", statDate);

        DailyCommissionStatsDTO stats = commissionService.getDailyStats(statDate);
        return Result.success(stats);
    }

    @Operation(summary = "获取最近N天佣金统计", description = "获取最近N天的佣金统计数据")
    @GetMapping("/recent")
    public Result<List<DailyCommissionStatsDTO>> getRecentStats(
            @Parameter(description = "天数") @RequestParam(defaultValue = "7") Integer days,
            Authentication authentication) {

        adminPermissionUtil.checkAdminPermission("佣金统计查看", PermissionService.PERM_FINANCE_COMMISSION);
        log.info("管理后台获取最近{}天佣金统计", days);

        List<DailyCommissionStatsDTO> statsList = commissionService.getRecentStats(days);
        return Result.success(statsList);
    }

    @Operation(summary = "手动生成每日统计", description = "管理员手动触发生成指定日期的佣金统计")
    @PostMapping("/generate/{statDate}")
    public Result<Void> generateDailyStats(
            @Parameter(description = "统计日期") @PathVariable LocalDate statDate,
            Authentication authentication) {

        adminPermissionUtil.checkAdminPermission("佣金统计管理", PermissionService.PERM_FINANCE_COMMISSION);
        log.info("管理后台手动生成每日佣金统计，日期: {}", statDate);

        commissionService.generateDailyStats(statDate);
        return Result.success();
    }
}
