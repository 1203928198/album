package com.example.ht.config.controller;

import com.example.ht.common.Result;
import com.example.ht.config.entity.CustomerServiceConfig;
import com.example.ht.config.service.CustomerServiceConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 客服配置控制器
 *
 * @author ht
 * @since 2024-12-02
 */
@Tag(name = "客服配置管理")
@RestController
@RequestMapping("/customer-service")
@RequiredArgsConstructor
public class CustomerServiceController {

    private final CustomerServiceConfigService customerServiceConfigService;

    @GetMapping("/list")
    @Operation(summary = "获取所有启用的客服配置（小程序端使用）")
    public Result<List<CustomerServiceConfig>> getEnabledList() {
        List<CustomerServiceConfig> list = customerServiceConfigService.getEnabledList();
        return Result.success(list);
    }

    @GetMapping("/admin/all")
    @Operation(summary = "管理端获取所有客服配置")
    public Result<List<CustomerServiceConfig>> getAllList() {
        List<CustomerServiceConfig> list = customerServiceConfigService.getAllList();
        return Result.success(list);
    }

    @GetMapping("/admin/{id}")
    @Operation(summary = "管理端根据ID获取客服配置")
    public Result<CustomerServiceConfig> getById(@PathVariable Long id) {
        try {
            CustomerServiceConfig config = customerServiceConfigService.getById(id);
            if (config == null) {
                return Result.error(404, "配置不存在");
            }
            return Result.success(config);
        } catch (IllegalArgumentException e) {
            return Result.error(400, e.getMessage());
        }
    }

    @PostMapping("/admin/add")
    @Operation(summary = "管理端新增客服配置")
    public Result<Long> addConfig(@RequestBody CustomerServiceConfig config) {
        try {
            Long id = customerServiceConfigService.addConfig(config);
            return Result.success(id);
        } catch (IllegalArgumentException e) {
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            return Result.error(500, "新增失败: " + e.getMessage());
        }
    }

    @PutMapping("/admin/update")
    @Operation(summary = "管理端更新客服配置")
    public Result<Boolean> updateConfig(@RequestBody CustomerServiceConfig config) {
        try {
            boolean success = customerServiceConfigService.updateConfig(config);
            return success ? Result.success(true) : Result.error(500, "更新失败");
        } catch (IllegalArgumentException e) {
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            return Result.error(500, "更新失败: " + e.getMessage());
        }
    }

    @DeleteMapping("/admin/{id}")
    @Operation(summary = "管理端删除客服配置")
    public Result<Boolean> deleteConfig(@PathVariable Long id) {
        try {
            boolean success = customerServiceConfigService.deleteConfig(id);
            return success ? Result.success(true) : Result.error(404, "配置不存在");
        } catch (IllegalArgumentException e) {
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            return Result.error(500, "删除失败: " + e.getMessage());
        }
    }
}
