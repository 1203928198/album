package com.example.ht.productsync.controller;

import com.example.ht.common.Result;
import com.example.ht.productsync.entity.ProductSyncServiceConfig;
import com.example.ht.productsync.service.ProductSyncServiceConfigService;
import com.example.ht.security.PermissionService;
import com.example.ht.security.SecurityUserUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 产品同步服务配置管理（管理员）
 */
@RestController
@RequestMapping("/admin/product-sync-services")
@RequiredArgsConstructor
public class AdminProductSyncConfigController {

    private final ProductSyncServiceConfigService configService;
    private final PermissionService permissionService;

    private void requireAdmin() {
        permissionService.requireAdmin(SecurityUserUtil.currentUserIdOrNull());
    }

    /**
     * 服务配置列表
     */
    @GetMapping
    public Result<List<ProductSyncServiceConfig>> list() {
        requireAdmin();
        return Result.success(configService.listAll());
    }

    /**
     * 新增服务配置
     */
    @PostMapping
    public Result<ProductSyncServiceConfig> create(@RequestBody ProductSyncServiceConfig config) {
        requireAdmin();
        return Result.success(configService.createConfig(config));
    }

    /**
     * 更新服务配置
     */
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody ProductSyncServiceConfig config) {
        requireAdmin();
        configService.updateConfig(id, config);
        return Result.success();
    }

    /**
     * 删除服务配置
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        requireAdmin();
        configService.deleteConfig(id);
        return Result.success();
    }

    /**
     * 测试连接
     */
    @PostMapping("/{id}/test")
    public Result<Map<String, Object>> test(@PathVariable Long id) {
        requireAdmin();
        return Result.success(configService.testConnection(id));
    }
}
