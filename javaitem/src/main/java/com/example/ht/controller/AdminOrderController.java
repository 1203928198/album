package com.example.ht.controller;

import com.example.ht.annotation.AuditLog;
import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.dto.AdminOrderDTO;
import com.example.ht.dto.AdminOrderQueryDTO;
import com.example.ht.dto.BatchOrderOperationDTO;
import com.example.ht.dto.BatchOperationResultDTO;
import com.example.ht.security.PermissionService;
import com.example.ht.service.AdminOrderService;
import com.example.ht.util.AdminPermissionUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.Map;

/**
 * 管理后台订单管理Controller
 * 
 * @author ht
 * @since 2024-01-01
 */
@RestController
@RequestMapping("/admin/order")
@Tag(name = "管理后台-订单管理", description = "管理后台订单管理相关接口")
@Slf4j
public class AdminOrderController {

    @Autowired
    private AdminOrderService adminOrderService;

    @Autowired
    private AdminPermissionUtil adminPermissionUtil;

    /**
     * 分页查询订单列表
     */
    @GetMapping("/list")
    @Operation(summary = "分页查询订单列表", description = "管理员查询订单列表，支持关键词搜索和多条件筛选")
    public Result<PageResult<AdminOrderDTO>> getOrderList(AdminOrderQueryDTO queryDTO) {
//        adminPermissionUtil.checkAdminPermission("订单列表查询");
        log.info("管理后台查询订单列表: {}", queryDTO);
        
        PageResult<AdminOrderDTO> result = adminOrderService.getOrderList(queryDTO);
        
        return Result.success(result);
    }

    /**
     * 查询订单详情
     */
    @GetMapping("/{orderId}")
    @Operation(summary = "查询订单详情", description = "根据订单ID查询订单详细信息")
    public Result<AdminOrderDTO> getOrderDetail(
            @Parameter(description = "订单ID") @PathVariable Long orderId) {
//        adminPermissionUtil.checkAdminPermission("订单详情查询");
        log.info("管理后台查询订单详情: orderId={}", orderId);

        AdminOrderDTO result = adminOrderService.getOrderDetail(orderId);

        return Result.success(result);
    }

    /**
     * 根据订单号查询订单详情
     */
    @GetMapping("/by-no/{orderNo}")
    @Operation(summary = "根据订单号查询订单详情", description = "根据订单号查询订单详细信息")
    public Result<AdminOrderDTO> getOrderDetailByNo(
            @Parameter(description = "订单号") @PathVariable String orderNo) {
        log.info("管理后台根据订单号查询订单详情: orderNo={}", orderNo);

        AdminOrderDTO result = adminOrderService.getOrderDetailByNo(orderNo);

        return Result.success(result);
    }

    /**
     * 强制取消订单
     */
    @PutMapping("/{orderId}/cancel")
    @Operation(summary = "强制取消订单", description = "管理员强制取消订单")
    public Result<Boolean> forceCancelOrder(
            @Parameter(description = "订单ID") @PathVariable Long orderId,
            @Parameter(description = "取消原因") @RequestParam String reason) {
        adminPermissionUtil.checkAdminPermission("订单状态管理", PermissionService.PERM_ORDER_LIST);
        log.info("管理后台强制取消订单: orderId={}, reason={}", orderId, reason);
        
        boolean success = adminOrderService.forceCancelOrder(orderId, reason);
        
        return Result.success(success);
    }

    /**
     * 强制完成订单
     */
    @PutMapping("/{orderId}/complete")
    @Operation(summary = "强制完成订单", description = "管理员强制完成订单")
    public Result<Boolean> forceCompleteOrder(
            @Parameter(description = "订单ID") @PathVariable Long orderId,
            @Parameter(description = "操作原因") @RequestParam String reason) {
        adminPermissionUtil.checkAdminPermission("订单状态管理", PermissionService.PERM_ORDER_LIST);
        log.info("管理后台强制完成订单: orderId={}, reason={}", orderId, reason);
        
        boolean success = adminOrderService.forceCompleteOrder(orderId, reason);
        
        return Result.success(success);
    }

    /**
     * 获取订单统计信息
     */
    @GetMapping("/statistics")
    @Operation(summary = "获取订单统计信息", description = "获取订单总数、各状态订单数、完成率等统计信息")
    public Result<Map<String, Object>> getOrderStatistics() {
        adminPermissionUtil.checkAdminPermission("订单统计查询", PermissionService.PERM_ORDER_LIST);
        log.info("管理后台查询订单统计信息");
        
        Map<String, Object> result = adminOrderService.getOrderStatistics();
        
        return Result.success(result);
    }

    /**
     * 获取订单状态统计
     */
    @GetMapping("/status-statistics")
    @Operation(summary = "获取订单状态统计", description = "获取各状态订单数量统计")
    public Result<Map<String, Object>> getOrderStatusStatistics() {
        adminPermissionUtil.checkAdminPermission("订单状态统计", PermissionService.PERM_ORDER_LIST);
        log.info("管理后台查询订单状态统计");
        
        Map<String, Object> result = adminOrderService.getOrderStatusStatistics();
        
        return Result.success(result);
    }

    /**
     * 获取订单趋势数据
     */
    @GetMapping("/trend")
    @Operation(summary = "获取订单趋势数据", description = "获取指定天数内的订单数量趋势")
    public Result<Map<String, Object>> getOrderTrend(
            @Parameter(description = "天数，默认7天") @RequestParam(defaultValue = "7") int days) {
        adminPermissionUtil.checkAdminPermission("订单趋势分析", PermissionService.PERM_ORDER_LIST);
        log.info("管理后台查询订单趋势: days={}", days);
        
        if (days < 1 || days > 90) {
            return Result.error("天数范围应在1-90之间");
        }
        
        Map<String, Object> result = adminOrderService.getOrderTrend(days);
        
        return Result.success(result);
    }

    /**
     * 批量发货
     */
    @PostMapping("/batch/ship")
    @Operation(summary = "批量发货", description = "批量为订单设置发货信息")
    @AuditLog(operationType = "BATCH_SHIP", operationModule = "ORDER", description = "批量发货订单", sensitive = true, riskLevel = "MEDIUM")
    public Result<BatchOperationResultDTO> batchShipOrders(@Valid @RequestBody BatchOrderOperationDTO operationDTO) {
        adminPermissionUtil.checkAdminPermission("批量订单管理", PermissionService.PERM_ORDER_LIST);
        log.info("管理后台批量发货: orderIds={}", operationDTO.getOrderIds());
        
        operationDTO.setOperationType(1);
        BatchOperationResultDTO result = adminOrderService.batchShipOrders(operationDTO);
        
        return Result.success(result);
    }

    /**
     * 批量取消订单
     */
    @PostMapping("/batch/cancel")
    @Operation(summary = "批量取消订单", description = "批量取消订单")
    @AuditLog(operationType = "BATCH_CANCEL", operationModule = "ORDER", description = "批量取消订单", sensitive = true, riskLevel = "HIGH")
    public Result<BatchOperationResultDTO> batchCancelOrders(@Valid @RequestBody BatchOrderOperationDTO operationDTO) {
        adminPermissionUtil.checkAdminPermission("批量订单管理", PermissionService.PERM_ORDER_LIST);
        log.info("管理后台批量取消订单: orderIds={}", operationDTO.getOrderIds());
        
        operationDTO.setOperationType(2);
        BatchOperationResultDTO result = adminOrderService.batchCancelOrders(operationDTO);
        
        return Result.success(result);
    }

    /**
     * 批量完成订单
     */
    @PostMapping("/batch/complete")
    @Operation(summary = "批量完成订单", description = "批量将订单设置为已完成")
    @AuditLog(operationType = "BATCH_COMPLETE", operationModule = "ORDER", description = "批量完成订单", sensitive = true, riskLevel = "MEDIUM")
    public Result<BatchOperationResultDTO> batchCompleteOrders(@Valid @RequestBody BatchOrderOperationDTO operationDTO) {
        adminPermissionUtil.checkAdminPermission("批量订单管理", PermissionService.PERM_ORDER_LIST);
        log.info("管理后台批量完成订单: orderIds={}", operationDTO.getOrderIds());
        
        operationDTO.setOperationType(3);
        BatchOperationResultDTO result = adminOrderService.batchCompleteOrders(operationDTO);
        
        return Result.success(result);
    }

    /**
     * 批量退款
     */
    @PostMapping("/batch/refund")
    @Operation(summary = "批量退款", description = "批量为订单申请退款")
    @AuditLog(operationType = "BATCH_REFUND", operationModule = "ORDER", description = "批量订单退款", sensitive = true, riskLevel = "HIGH")
    public Result<BatchOperationResultDTO> batchRefundOrders(@Valid @RequestBody BatchOrderOperationDTO operationDTO) {
        adminPermissionUtil.checkAdminPermission("批量订单退款", PermissionService.PERM_ORDER_LIST);
        log.info("管理后台批量退款: orderIds={}", operationDTO.getOrderIds());
        
        operationDTO.setOperationType(4);
        BatchOperationResultDTO result = adminOrderService.batchRefundOrders(operationDTO);
        
        return Result.success(result);
    }

    /**
     * 批量修改订单状态
     */
    @PostMapping("/batch/status")
    @Operation(summary = "批量修改订单状态", description = "批量修改订单状态")
    @AuditLog(operationType = "BATCH_STATUS_UPDATE", operationModule = "ORDER", description = "批量修改订单状态", sensitive = true, riskLevel = "HIGH")
    public Result<BatchOperationResultDTO> batchUpdateOrderStatus(@Valid @RequestBody BatchOrderOperationDTO operationDTO) {
        adminPermissionUtil.checkAdminPermission("批量订单管理", PermissionService.PERM_ORDER_LIST);
        log.info("管理后台批量修改订单状态: orderIds={}, targetStatus={}", operationDTO.getOrderIds(), operationDTO.getTargetStatus());
        
        operationDTO.setOperationType(5);
        BatchOperationResultDTO result = adminOrderService.batchUpdateOrderStatus(operationDTO);
        
        return Result.success(result);
    }

    /**
     * 查询批量操作结果
     */
    @GetMapping("/batch/result/{idempotentKey}")
    @Operation(summary = "查询批量操作结果", description = "根据幂等性键查询批量操作的执行结果")
    public Result<BatchOperationResultDTO> getBatchOperationResult(
            @Parameter(description = "幂等性键") @PathVariable String idempotentKey) {
        adminPermissionUtil.checkAdminPermission("批量订单管理", PermissionService.PERM_ORDER_LIST);
        log.info("查询批量操作结果: idempotentKey={}", idempotentKey);
        
        BatchOperationResultDTO result = adminOrderService.getBatchOperationResult(idempotentKey);
        if (result == null) {
            return Result.error(404, "操作结果不存在或已过期");
        }
        
        return Result.success(result);
    }
}