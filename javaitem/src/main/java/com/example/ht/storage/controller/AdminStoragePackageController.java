package com.example.ht.storage.controller;

import com.example.ht.common.Result;
import com.example.ht.storage.dto.StoragePackageCreateDTO;
import com.example.ht.storage.dto.StoragePackageDTO;
import com.example.ht.storage.service.StoragePackageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 存储套餐管理控制器（管理后台）
 */
@RestController
@RequestMapping("/admin/storage-package")
@RequiredArgsConstructor
@Tag(name = "管理后台-存储套餐管理")
public class AdminStoragePackageController {

    private final StoragePackageService storagePackageService;

    @GetMapping("/list")
    @Operation(summary = "获取所有存储套餐列表")
    public Result<List<StoragePackageDTO>> list() {
        return Result.success(storagePackageService.getAllPackages());
    }

    @PostMapping
    @Operation(summary = "创建存储套餐")
    public Result<Void> create(@RequestBody StoragePackageCreateDTO dto) {
        storagePackageService.createPackage(dto);
        return Result.success(null);
    }

    @PutMapping
    @Operation(summary = "编辑存储套餐")
    public Result<Void> update(@RequestBody StoragePackageCreateDTO dto) {
        storagePackageService.updatePackage(dto);
        return Result.success(null);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除存储套餐")
    public Result<Void> delete(@PathVariable Long id) {
        storagePackageService.deletePackage(id);
        return Result.success(null);
    }
}
