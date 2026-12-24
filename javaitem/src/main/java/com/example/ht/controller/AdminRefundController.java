package com.example.ht.controller;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.dto.*;
import com.example.ht.service.AdminRefundService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;

/**
 * 管理后台退款控制器
 *
 * @author system
 * @date 2026-02-09
 */
@Slf4j
@RestController
@RequestMapping("/admin/refund")
@RequiredArgsConstructor
@Tag(name = "AdminRefund", description = "管理后台退款管理接口")
@Validated
public class AdminRefundController {

    private final AdminRefundService adminRefundService;

    /**
     * 分页查询退款列表
     */
    @GetMapping("/list")
    @Operation(summary = "分页查询退款列表")
    public Result<PageResult<RefundOrderDTO>> getRefundList(RefundQueryDTO queryDTO) {
        log.info("【管理后台】查询退款列表: {}", queryDTO);
        PageResult<RefundOrderDTO> result = adminRefundService.getRefundList(queryDTO);
        return Result.success(result);
    }

    /**
     * 获取退款详情
     */
    @GetMapping("/{refundNo}")
    @Operation(summary = "获取退款详情")
    public Result<RefundOrderDTO> getRefundDetail(@PathVariable String refundNo) {
        log.info("【管理后台】查询退款详情: refundNo={}", refundNo);
        RefundOrderDTO detail = adminRefundService.getRefundDetail(refundNo);
        if (detail == null) {
            return Result.error(404, "退款单不存在");
        }
        return Result.success(detail);
    }

    /**
     * 审核退款申请
     */
    @PostMapping("/audit")
    @Operation(summary = "审核退款申请")
    public Result<Boolean> auditRefund(@Valid @RequestBody RefundAuditDTO auditDTO) {
        log.info("【管理后台】审核退款: {}", auditDTO);
        try {
            boolean success = adminRefundService.auditRefund(auditDTO);
            return Result.success(success);
        } catch (Exception e) {
            log.error("【管理后台】审核退款失败", e);
            return Result.error(500, e.getMessage());
        }
    }

    /**
     * 强制执行退款
     */
    @PostMapping("/execute")
    @Operation(summary = "强制执行退款")
    public Result<Boolean> executeRefund(@Valid @RequestBody RefundExecuteDTO executeDTO) {
        log.info("【管理后台】强制执行退款: {}", executeDTO);
        try {
            boolean success = adminRefundService.executeRefund(executeDTO);
            return Result.success(success);
        } catch (Exception e) {
            log.error("【管理后台】强制执行退款失败", e);
            return Result.error(500, e.getMessage());
        }
    }

    /**
     * 批量执行退款
     */
    @PostMapping("/batch")
    @Operation(summary = "批量执行退款")
    public Result<Integer> batchRefund(@RequestBody List<String> refundNos,
                                       @RequestParam(required = false) Long operatorId) {
        log.info("【管理后台】批量执行退款: refundNos={}, operatorId={}", refundNos, operatorId);
        try {
            int successCount = adminRefundService.batchExecuteRefund(refundNos, operatorId);
            return Result.success(successCount);
        } catch (Exception e) {
            log.error("【管理后台】批量执行退款失败", e);
            return Result.error(500, e.getMessage());
        }
    }

    /**
     * 获取退款统计数据
     */
    @GetMapping("/statistics")
    @Operation(summary = "获取退款统计数据")
    public Result<RefundStatisticsDTO> getRefundStatistics() {
        log.info("【管理后台】查询退款统计");
        RefundStatisticsDTO statistics = adminRefundService.getRefundStatistics();
        return Result.success(statistics);
    }
}
