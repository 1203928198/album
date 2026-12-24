package com.example.ht.controller.admin;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.dto.OperationLogDTO;
import com.example.ht.dto.OperationLogQueryDTO;
import com.example.ht.service.OperationLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;

/**
 * 操作日志管理控制器
 *
 * @author ht
 * @since 2025-01-01
 */
@Slf4j
@RestController
@RequestMapping("/admin/logs")
@RequiredArgsConstructor
@Tag(name = "Admin Operation Log Management", description = "管理后台操作日志管理接口")
public class AdminOperationLogController {

    private final OperationLogService operationLogService;

    /**
     * 获取操作日志列表（分页）
     */
    @GetMapping("/list")
    @Operation(summary = "获取操作日志列表", description = "分页查询操作日志列表")
    public Result<PageResult<OperationLogDTO>> getLogList(@Valid OperationLogQueryDTO query) {
        log.info("管理员请求获取操作日志列表: {}", query);

        try {
            PageResult<OperationLogDTO> result = operationLogService.getLogList(query);
            return Result.success(200, "查询成功", result);
        } catch (Exception e) {
            log.error("获取操作日志列表失败", e);
            return Result.error(500, "获取操作日志列表失败：" + e.getMessage());
        }
    }

    /**
     * 获取日志详情
     */
    @GetMapping("/{id}")
    @Operation(summary = "获取日志详情", description = "根据ID获取日志详情")
    public Result<OperationLogDTO> getLogDetail(
            @Parameter(description = "日志ID") @PathVariable Long id) {

        log.info("管理员请求获取日志详情: id={}", id);

        try {
            OperationLogDTO result = operationLogService.getLogDetail(id);
            if (result == null) {
                return Result.error(404, "日志不存在");
            }
            return Result.success(200, "查询成功", result);
        } catch (Exception e) {
            log.error("获取日志详情失败: id={}", id, e);
            return Result.error(500, "获取日志详情失败：" + e.getMessage());
        }
    }

    /**
     * 删除日志
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除日志", description = "根据ID删除日志")
    public Result<Boolean> deleteLog(
            @Parameter(description = "日志ID") @PathVariable Long id) {

        log.info("管理员请求删除日志: id={}", id);

        try {
            boolean success = operationLogService.deleteLog(id);
            return Result.success(200, "删除成功", success);
        } catch (Exception e) {
            log.error("删除日志失败: id={}", id, e);
            return Result.error(500, "删除失败：" + e.getMessage());
        }
    }

    /**
     * 清理过期日志
     */
    @PostMapping("/clear-expired")
    @Operation(summary = "清理过期日志", description = "清理指定类型的过期日志")
    public Result<Integer> clearExpiredLogs(
            @Parameter(description = "日志类型") @RequestParam String logType,
            @Parameter(description = "保留天数") @RequestParam Integer days) {

        log.info("管理员请求清理过期日志: logType={}, days={}", logType, days);

        try {
            int count = operationLogService.clearExpiredLogs(logType, days);
            return Result.success(200, "清理成功", count);
        } catch (Exception e) {
            log.error("清理过期日志失败: logType={}, days={}", logType, days, e);
            return Result.error(500, "清理失败：" + e.getMessage());
        }
    }

    /**
     * 清理指定类型的所有日志
     */
    @PostMapping("/clear-by-type")
    @Operation(summary = "清理指定类型日志", description = "清理指定类型的所有日志")
    public Result<Integer> clearLogsByType(
            @Parameter(description = "日志类型") @RequestParam String logType) {

        log.info("管理员请求清理日志: logType={}", logType);

        try {
            int count = operationLogService.clearLogsByType(logType);
            return Result.success(200, "清理成功", count);
        } catch (Exception e) {
            log.error("清理日志失败: logType={}", logType, e);
            return Result.error(500, "清理失败：" + e.getMessage());
        }
    }
}
