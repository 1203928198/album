package com.example.ht.config.controller;

import com.example.ht.common.Result;
import com.example.ht.config.entity.CustomerServiceInfo;
import com.example.ht.config.service.CustomerServiceInfoService;
import com.example.ht.config.vo.CustomerServiceVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;

/**
 * 客服信息控制器
 */
@Tag(name = "客服信息管理")
@RestController
@RequestMapping("/customer-service-info")
@RequiredArgsConstructor
public class CustomerServiceInfoController {

    private final CustomerServiceInfoService customerServiceInfoService;

    @GetMapping("/list")
    @Operation(summary = "获取所有启用的客服信息（小程序端使用）")
    public Result<List<CustomerServiceVO>> getCustomerServiceList() {
        List<CustomerServiceVO> list = customerServiceInfoService.getCustomerServiceForDisplay();
        return Result.success(list);
    }

    @GetMapping("/admin/list")
    @Operation(summary = "管理端获取所有客服信息")
    public Result<List<CustomerServiceInfo>> getAllCustomerService() {
        List<CustomerServiceInfo> list = customerServiceInfoService.getAllList();
        return Result.success(list);
    }

    @GetMapping("/admin/{id}")
    @Operation(summary = "管理端根据ID获取客服信息")
    public Result<CustomerServiceInfo> getCustomerServiceById(
            @Parameter(description = "客服ID", required = true) @PathVariable Long id) {
        try {
            CustomerServiceInfo info = customerServiceInfoService.getById(id);
            if (info == null) {
                return Result.error(404, "客服信息不存在");
            }
            return Result.success(info);
        } catch (IllegalArgumentException e) {
            return Result.error(400, e.getMessage());
        }
    }

    @PostMapping("/admin/add")
    @Operation(summary = "管理端新增客服信息")
    public Result<Long> addCustomerService(
            @Valid @RequestBody CustomerServiceInfo customerServiceInfo) {
        try {
            Long id = customerServiceInfoService.addCustomerService(customerServiceInfo);
            return Result.success(id);
        } catch (IllegalArgumentException e) {
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            return Result.error(500, "新增失败: " + e.getMessage());
        }
    }

    @PostMapping("/admin/update")
    @Operation(summary = "管理端更新客服信息")
    public Result<Boolean> updateCustomerService(
            @Valid @RequestBody CustomerServiceInfo customerServiceInfo) {
        try {
            boolean success = customerServiceInfoService.updateCustomerService(customerServiceInfo);
            return success ? Result.success(true) : Result.error(500, "更新失败");
        } catch (IllegalArgumentException e) {
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            return Result.error(500, "更新失败: " + e.getMessage());
        }
    }

    @DeleteMapping("/admin/{id}")
    @Operation(summary = "管理端删除客服信息")
    public Result<Boolean> deleteCustomerService(
            @Parameter(description = "客服ID", required = true) @PathVariable Long id) {
        try {
            boolean success = customerServiceInfoService.deleteCustomerService(id);
            return success ? Result.success(true) : Result.error(404, "客服信息不存在");
        } catch (IllegalArgumentException e) {
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            return Result.error(500, "删除失败: " + e.getMessage());
        }
    }

    @PostMapping("/admin/{id}/toggle-status")
    @Operation(summary = "启用/禁用客服信息")
    public Result<Boolean> toggleCustomerServiceStatus(
            @Parameter(description = "客服ID", required = true) @PathVariable Long id,
            @Parameter(description = "是否启用", required = true) @RequestParam Boolean enabled) {
        try {
            boolean success = customerServiceInfoService.toggleStatus(id, enabled);
            return success ? Result.success(true) : Result.error(500, "操作失败");
        } catch (IllegalArgumentException e) {
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            return Result.error(500, "操作失败: " + e.getMessage());
        }
    }
}