package com.example.ht.controller;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.dto.AuditLogDTO;
import com.example.ht.dto.AuditLogQueryDTO;
import com.example.ht.entity.AuditLog;
import com.example.ht.security.PermissionService;
import com.example.ht.service.AuditLogService;
import com.example.ht.util.AdminPermissionUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 管理后台审计日志Controller
 * 
 * @author ht
 * @since 2024-01-01
 */
@RestController
@RequestMapping("/admin/audit-log")
@Tag(name = "管理后台-审计日志", description = "管理后台审计日志查询相关接口")
@Slf4j
public class AdminAuditLogController {

    @Autowired
    private AuditLogService auditLogService;

    @Autowired
    private AdminPermissionUtil adminPermissionUtil;

    /**
     * 分页查询审计日志
     */
    @GetMapping("/list")
    @Operation(summary = "分页查询审计日志", description = "管理员查询审计日志列表，支持多条件筛选")
    public Result<PageResult<AuditLog>> getAuditLogList(AuditLogQueryDTO queryDTO) {
        adminPermissionUtil.checkAdminPermission("审计日志查询", PermissionService.PERM_DATA_EXPORT);
        log.info("管理后台查询审计日志列表: {}", queryDTO);
        
        PageResult<AuditLog> result = auditLogService.getAuditLogList(queryDTO);
        
        return Result.success(result);
    }

    /**
     * 根据资源查询操作历史
     */
    @GetMapping("/resource-history")
    @Operation(summary = "查询资源操作历史", description = "根据资源类型和ID查询操作历史")
    public Result<PageResult<AuditLog>> getResourceHistory(
            @Parameter(description = "资源类型") @RequestParam String resourceType,
            @Parameter(description = "资源ID") @RequestParam Long resourceId,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int page,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "20") int size) {
        adminPermissionUtil.checkAdminPermission("审计日志查询", PermissionService.PERM_DATA_EXPORT);
        log.info("查询资源操作历史: resourceType={}, resourceId={}", resourceType, resourceId);
        
        PageResult<AuditLog> result = auditLogService.getResourceHistory(resourceType, resourceId, page, size);
        
        return Result.success(result);
    }

    /**
     * 获取审计统计信息
     */
    @GetMapping("/statistics")
    @Operation(summary = "获取审计统计信息", description = "获取指定时间范围内的审计统计数据")
    public Result<Map<String, Object>> getAuditStatistics(
            @Parameter(description = "开始时间") @RequestParam(required = false) LocalDateTime startTime,
            @Parameter(description = "结束时间") @RequestParam(required = false) LocalDateTime endTime) {
        adminPermissionUtil.checkAdminPermission("审计统计查询", PermissionService.PERM_DATA_EXPORT);
        log.info("查询审计统计信息: startTime={}, endTime={}", startTime, endTime);
        
        // 默认查询最近30天
        if (startTime == null) {
            startTime = LocalDateTime.now().minusDays(30);
        }
        if (endTime == null) {
            endTime = LocalDateTime.now();
        }
        
        Map<String, Object> result = auditLogService.getAuditStatistics(startTime, endTime);
        
        return Result.success(result);
    }

    /**
     * 清理过期日志
     */
    @PostMapping("/clean-expired")
    @Operation(summary = "清理过期日志", description = "清理指定天数之前的审计日志")
    public Result<Integer> cleanExpiredLogs(
            @Parameter(description = "保留天数，默认90天") @RequestParam(defaultValue = "90") int retentionDays) {
        adminPermissionUtil.checkAdminPermission("审计日志管理", PermissionService.PERM_OPERATION_LOG);
        log.info("清理过期审计日志: retentionDays={}", retentionDays);
        
        if (retentionDays < 30) {
            return Result.error("保留天数不能少于30天");
        }
        
        int cleanedCount = auditLogService.cleanExpiredLogs(retentionDays);
        
        return Result.success(cleanedCount);
    }

    /**
     * 导出审计日志
     */
    @GetMapping("/export")
    @Operation(summary = "导出审计日志", description = "根据查询条件导出审计日志")
    public Result<String> exportAuditLog(AuditLogQueryDTO queryDTO) {
        adminPermissionUtil.checkAdminPermission("审计日志导出", PermissionService.PERM_DATA_EXPORT);
        log.info("导出审计日志: {}", queryDTO);
        
        // TODO: 实现日志导出功能
        // 可以导出为Excel或CSV格式
        
        return Result.success("export-file-url");
    }

    /**
     * 获取操作类型列表
     */
    @GetMapping("/operation-types")
    @Operation(summary = "获取操作类型列表", description = "获取所有的操作类型，用于筛选条件")
    public Result<Map<String, Object>> getOperationTypes() {
        adminPermissionUtil.checkAdminPermission("审计日志查询", PermissionService.PERM_DATA_EXPORT);

        java.util.Map<String, String> modules = new java.util.LinkedHashMap<>();
        modules.put("PRODUCT", "商品模块");
        modules.put("ORDER", "订单模块");
        modules.put("USER", "用户模块");
        modules.put("MERCHANT", "商家模块");
        modules.put("PAYMENT", "支付模块");
        modules.put("WALLET", "钱包模块");

        java.util.Map<String, String> operations = new java.util.LinkedHashMap<>();
        operations.put("CREATE", "创建");
        operations.put("UPDATE", "更新");
        operations.put("DELETE", "删除");
        operations.put("BATCH_UPDATE", "批量更新");
        operations.put("BATCH_DELETE", "批量删除");
        operations.put("STATUS_CHANGE", "状态变更");
        operations.put("AUDIT", "审核");

        java.util.Map<String, String> results = new java.util.LinkedHashMap<>();
        results.put("SUCCESS", "成功");
        results.put("FAILURE", "失败");

        java.util.Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("modules", modules);
        result.put("operations", operations);
        result.put("results", results);

        return Result.success(result);
    }

    /**
     * 获取高风险操作日志
     */
    @GetMapping("/high-risk")
    @Operation(summary = "获取高风险操作日志", description = "获取最近的高风险操作日志")
    public Result<PageResult<AuditLog>> getHighRiskLogs(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int page,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") int size,
            @Parameter(description = "天数") @RequestParam(defaultValue = "7") int days) {
        adminPermissionUtil.checkAdminPermission("审计日志查询", PermissionService.PERM_DATA_EXPORT);
        log.info("查询高风险操作日志: page={}, size={}, days={}", page, size, days);
        
        AuditLogQueryDTO queryDTO = new AuditLogQueryDTO();
        queryDTO.setPage(page);
        queryDTO.setSize(size);
        queryDTO.setStartTime(LocalDateTime.now().minusDays(days));
        queryDTO.setEndTime(LocalDateTime.now());
        // 这里可以添加高风险操作的筛选条件
        
        PageResult<AuditLog> result = auditLogService.getAuditLogList(queryDTO);
        
        return Result.success(result);
    }
}