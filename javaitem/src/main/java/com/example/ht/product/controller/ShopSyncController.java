// ShopSyncController.java
package com.example.ht.product.controller;

import com.example.ht.common.Result;
import com.example.ht.product.dto.ShopSyncRuleDTO;
import com.example.ht.product.service.ShopSyncService;
import com.example.ht.security.SecurityUserUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/shopSync")
@RequiredArgsConstructor
@Tag(name = "ShopSync", description = "店铺自动同步接口")
public class ShopSyncController {
    @org.springframework.beans.factory.annotation.Autowired
    private com.example.ht.feature.FeatureEntryService featureEntries;

    private final ShopSyncService shopSyncService;


    /**
     * 获取用户的所有同步规则
     */
    @GetMapping("/rules")
    @Operation(summary = "获取用户的所有同步规则")
    public Result<List<ShopSyncRuleDTO>> getUserSyncRules() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            List<ShopSyncRuleDTO> rules = shopSyncService.getUserSyncRules(userId);
            return Result.success(rules);
        } catch (Exception e) {
            log.error("获取同步规则失败", e);
            return Result.error("获取失败: " + e.getMessage());
        }
    }

    /**
     * 获取特定店铺的同步规则
     */
    @GetMapping("/rule/{sourceShopId}")
    @Operation(summary = "获取特定店铺的同步规则")
    public Result<ShopSyncRuleDTO> getShopSyncRule(@PathVariable Long sourceShopId) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            ShopSyncRuleDTO rule = shopSyncService.getShopSyncRule(userId, sourceShopId);
            if (rule == null) {
                return Result.success(200, "未找到同步规则", null);
            }
            return Result.success(rule);
        } catch (Exception e) {
            log.error("获取店铺同步规则失败", e);
            return Result.error("获取失败: " + e.getMessage());
        }
    }

    /**
     * 保存或更新同步规则
     */
    @PostMapping("/rule/save")
    @Operation(summary = "保存或更新同步规则")
    public Result<Long> saveOrUpdateSyncRule(@RequestBody ShopSyncRuleDTO ruleDTO) {
        if (ruleDTO != null && !Integer.valueOf(0).equals(ruleDTO.getSyncStatus())) featureEntries.requireEnabled("autoTransfer");
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            Long ruleId = shopSyncService.saveOrUpdateSyncRule(userId, ruleDTO);
            return Result.success(200, "保存成功", ruleId);
        } catch (Exception e) {
            log.error("保存同步规则失败", e);
            return Result.error("保存失败: " + e.getMessage());
        }
    }

    /**
     * 删除同步规则
     */
    @DeleteMapping("/rule/{ruleId}")
    @Operation(summary = "删除同步规则")
    public Result<Boolean> deleteSyncRule(@PathVariable Long ruleId) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            boolean success = shopSyncService.deleteSyncRule(userId, ruleId);
            return Result.success(200, "删除成功", success);
        } catch (Exception e) {
            log.error("删除同步规则失败", e);
            return Result.error("删除失败: " + e.getMessage());
        }
    }

    /**
     * 启用/停用同步规则
     */
    @PostMapping("/rule/{ruleId}/toggle")
    @Operation(summary = "启用/停用同步规则")
    public Result<Boolean> toggleSyncRuleStatus(@PathVariable Long ruleId,
                                                @RequestBody Map<String, Boolean> request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        Boolean enabled = request.get("enabled");
        if (Boolean.TRUE.equals(enabled)) featureEntries.requireEnabled("autoTransfer");
        if (enabled == null) {
            return Result.error("参数错误");
        }

        try {
            boolean success = shopSyncService.toggleSyncRuleStatus(userId, ruleId, enabled);
            return Result.success(200, "操作成功", success);
        } catch (Exception e) {
            log.error("切换同步规则状态失败", e);
            return Result.error("操作失败: " + e.getMessage());
        }
    }

    /**
     * 获取同步日志
     */
    @GetMapping("/logs")
    @Operation(summary = "获取同步日志")
    public Result<Map<String, Object>> getSyncLogs(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(required = false) Integer syncType,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {

        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            Map<String, Object> logs = shopSyncService.getSyncLogs(
                    userId, page, size, syncType, status, startDate, endDate);
            return Result.success(logs);
        } catch (Exception e) {
            log.error("获取同步日志失败", e);
            return Result.error("获取失败: " + e.getMessage());
        }
    }

    /**
     * 确认同步操作
     */
    @PostMapping("/log/{logId}/confirm")
    @Operation(summary = "确认同步操作")
    public Result<Boolean> confirmSyncOperation(@PathVariable Long logId,
                                                @RequestBody Map<String, Boolean> request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        Boolean confirm = request.get("confirm");
        if (confirm == null) {
            return Result.error("参数错误");
        }

        try {
            boolean success = shopSyncService.confirmSyncOperation(userId, logId, confirm);
            return Result.success(200, "确认成功", success);
        } catch (Exception e) {
            log.error("确认同步操作失败", e);
            return Result.error("确认失败: " + e.getMessage());
        }
    }

    /**
     * 手动触发同步检查
     */
}
