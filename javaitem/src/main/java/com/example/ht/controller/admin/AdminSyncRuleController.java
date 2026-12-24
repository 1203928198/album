package com.example.ht.controller.admin;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.dto.AdminSyncRuleQueryDTO;
import com.example.ht.dto.AdminSyncRuleStatsVO;
import com.example.ht.dto.AdminSyncRuleVO;
import com.example.ht.service.AdminSyncRuleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理后台 - 同步规则管理控制器
 *
 * @author ht
 */
@Slf4j
@RestController
@RequestMapping("/admin/sync-rules")
@RequiredArgsConstructor
@Tag(name = "Admin Sync Rules", description = "管理后台同步规则管理接口")
public class AdminSyncRuleController {
    private final AdminSyncRuleService adminSyncRuleService;

    @GetMapping("/overview")
    @Operation(summary = "自动转存规则全局统计")
    public Result<AdminSyncRuleStatsVO> getOverview() {
        return Result.success(200, "查询成功", adminSyncRuleService.getGlobalStats());
    }

    @GetMapping
    @Operation(summary = "分页查询同步规则列表", description = "支持按同步状态筛选、关键词搜索，关联用户昵称")
    public Result<PageResult<AdminSyncRuleVO>> getSyncRuleList(AdminSyncRuleQueryDTO queryDTO) {
        log.info("管理员请求查询同步规则列表: {}", queryDTO);

        try {
            PageResult<AdminSyncRuleVO> result = adminSyncRuleService.getSyncRuleList(queryDTO);
            return Result.success(200, "查询成功", result);
        } catch (Exception e) {
            log.error("查询同步规则列表失败", e);
            return Result.error(500, "查询同步规则列表失败：" + e.getMessage());
        }
    }

    @GetMapping("/{id}/detail")
    @Operation(summary = "查询同步规则详情", description = "根据规则ID查询同步规则详细信息，包含用户昵称")
    public Result<AdminSyncRuleVO> getSyncRuleDetail(
            @PathVariable @Parameter(description = "规则ID") Long id) {
        log.info("管理员请求查询同步规则详情: id={}", id);

        try {
            AdminSyncRuleVO detail = adminSyncRuleService.getSyncRuleDetail(id);
            if (detail == null) {
                return Result.error(404, "同步规则不存在");
            }
            return Result.success(200, "查询成功", detail);
        } catch (Exception e) {
            log.error("查询同步规则详情失败: id={}", id, e);
            return Result.error(500, "查询同步规则详情失败：" + e.getMessage());
        }
    }

    @GetMapping("/{id}/stats")
    @Operation(summary = "查询同步规则统计", description = "根据规则ID查询待同步、成功、失败的商品数量统计")
    public Result<AdminSyncRuleStatsVO> getSyncRuleStats(
            @PathVariable @Parameter(description = "规则ID") Long id) {
        log.info("管理员请求查询同步规则统计: id={}", id);

        try {
            AdminSyncRuleStatsVO stats = adminSyncRuleService.getSyncRuleStats(id);
            if (stats == null) {
                return Result.error(404, "同步规则不存在");
            }
            return Result.success(200, "查询成功", stats);
        } catch (Exception e) {
            log.error("查询同步规则统计失败: id={}", id, e);
            return Result.error(500, "查询同步规则统计失败：" + e.getMessage());
        }
    }
}
