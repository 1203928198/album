package com.example.ht.newdata.controller;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.newdata.entity.AdminComplaintOrder;
import com.example.ht.newdata.service.AdminComplaintOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.constraints.NotNull;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/admin/complaint-order")
@RequiredArgsConstructor
@Tag(name = "AdminComplaintOrder", description = "投诉订单管理接口")
@Validated
public class AdminComplaintOrderController {

    private final AdminComplaintOrderService complaintOrderService;

    @GetMapping("/list")
    @Operation(summary = "分页查询投诉订单列表")
    public Result<PageResult<AdminComplaintOrder>> getComplaintOrderList(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String handleStatus) {
        log.info("查询投诉订单列表，页码：{}，每页数量：{}，处理状态：{}", page, pageSize, handleStatus);
        PageResult<AdminComplaintOrder> result = complaintOrderService.getComplaintOrderList(page, pageSize, handleStatus);
        return Result.success(result);
    }

    @GetMapping("/detail/{id}")
    @Operation(summary = "根据ID查询投诉订单详情")
    public Result<AdminComplaintOrder> getComplaintOrderDetail(@PathVariable @NotNull Long id) {
        log.info("查询投诉订单详情，ID：{}", id);
        AdminComplaintOrder complaintOrder = complaintOrderService.getById(id);
        if (complaintOrder == null || complaintOrder.getDeleted() == 1) {
            return Result.error(404, "投诉订单不存在或已删除");
        }
        return Result.success(complaintOrder);
    }

    @GetMapping("/by-order-no/{orderNo}")
    @Operation(summary = "根据原订单号查询投诉订单")
    public Result<AdminComplaintOrder> getComplaintOrderByOrderNo(@PathVariable @NotNull String orderNo) {
        log.info("根据原订单号查询投诉订单，订单号：{}", orderNo);
        AdminComplaintOrder complaintOrder = complaintOrderService.getComplaintOrderByOrderNo(orderNo);
        if (complaintOrder == null) {
            return Result.error(404, "未找到相关投诉订单");
        }
        return Result.success(complaintOrder);
    }

    @GetMapping("/by-complaint-no/{complaintOrderNo}")
    @Operation(summary = "根据投诉订单号查询投诉订单")
    public Result<AdminComplaintOrder> getComplaintOrderByComplaintNo(@PathVariable @NotNull String complaintOrderNo) {
        log.info("根据投诉订单号查询投诉订单，投诉订单号：{}", complaintOrderNo);
        AdminComplaintOrder complaintOrder = complaintOrderService.getComplaintOrderByComplaintNo(complaintOrderNo);
        if (complaintOrder == null) {
            return Result.error(404, "未找到相关投诉订单");
        }
        return Result.success(complaintOrder);
    }

    @PostMapping("/add")
    @Operation(summary = "添加投诉订单")
    public Result<Boolean> addComplaintOrder(@RequestBody @NotNull AdminComplaintOrder complaintOrder) {
        log.info("添加投诉订单：{}", complaintOrder);
        boolean result = complaintOrderService.addComplaintOrder(complaintOrder);
        if (!result) {
            return Result.error(500, "添加失败");
        }
        return Result.success(true);
    }

    @PostMapping("/update-status")
    @Operation(summary = "更新投诉订单处理状态")
    public Result<Boolean> updateComplaintOrderStatus(
            @RequestParam @NotNull Long id,
            @RequestParam @NotNull String handleStatus,
            @RequestParam(required = false) Double judgmentAmount,
            @RequestParam(required = false) String judgmentReason,
            @RequestParam(required = false) String platformNotice,
            @RequestParam @NotNull String orderStatus) {
        log.info("更新投诉订单处理状态，ID：{}，处理状态：{}", id, handleStatus);
        boolean result = complaintOrderService.updateComplaintOrderStatus(id, handleStatus, judgmentAmount, judgmentReason, platformNotice, orderStatus);
        if (!result) {
            return Result.error(500, "更新失败");
        }
        return Result.success(true);
    }

    @PostMapping("/batch-detail")
    @Operation(summary = "批量获取投诉订单详情")
    public Result<List<AdminComplaintOrder>> getComplaintOrdersByIds(@RequestBody List<Long> ids) {
        log.info("批量获取投诉订单详情，IDs：{}", ids);
        List<AdminComplaintOrder> complaintOrders = complaintOrderService.getComplaintOrdersByIds(ids);
        return Result.success(complaintOrders);
    }
}