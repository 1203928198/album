package com.example.ht.storage.controller;

import com.example.ht.common.Result;
import com.example.ht.common.PageResult;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.storage.dto.AutoCleanupConfigDTO;
import com.example.ht.storage.dto.CleanupCategoryDTO;
import com.example.ht.storage.dto.CleanupImageDTO;
import com.example.ht.storage.dto.CleanupResultDTO;
import com.example.ht.storage.dto.CleanupProductPageDTO;
import com.example.ht.storage.service.StorageCleanupProductService;
import com.example.ht.storage.dto.RecycleBinItemDTO;
import com.example.ht.storage.dto.StorageOverviewDTO;
import com.example.ht.storage.dto.StorageUsageDTO;
import com.example.ht.storage.service.UserStorageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 用户云空间管理控制器
 */
@Slf4j
@RestController
@RequestMapping("/storage")
@RequiredArgsConstructor
@Tag(name = "用户云空间管理")
public class StorageController {

    private final UserStorageService userStorageService;
    private final StorageCleanupProductService storageCleanupProductService;

    @GetMapping("/overview")
    @Operation(summary = "获取存储空间概览")
    public Result<StorageOverviewDTO> getStorageOverview() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        StorageOverviewDTO overview = userStorageService.getStorageOverview(userId);
        if (overview == null) {
            return Result.error("用户不存在");
        }
        return Result.success(overview);
    }

    @GetMapping("/usage")
    @Operation(summary = "获取云空间用量（轻量，毫秒级，供首页高频调用）")
    public Result<StorageUsageDTO> getStorageUsage() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        StorageUsageDTO usage = userStorageService.getStorageUsage(userId);
        if (usage == null) {
            return Result.error("用户不存在");
        }
        return Result.success(usage);
    }

    @GetMapping("/cleanup/categories")
    @Operation(summary = "获取清理分类列表")
    public Result<List<CleanupCategoryDTO>> getCleanupCategories() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        List<CleanupCategoryDTO> categories = userStorageService.getCleanupCategories(userId);
        return Result.success(categories);
    }

    @GetMapping("/cleanup/images")
    @Operation(summary = "获取某分类的可清理图片列表")
    public Result<PageResult<CleanupImageDTO>> getCleanupImages(
            @RequestParam String categoryType,
            @RequestParam(required = false) Integer months,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        PageResult<CleanupImageDTO> images = userStorageService.getCleanupImages(userId, categoryType, months, page, size);
        return Result.success(images);
    }

    /** 商品维度清理分类按商品分页，归属只取鉴权用户，不接收客户端 userId。 */
    @GetMapping("/cleanup/products")
    @Operation(summary = "获取商品维度清理的店铺列表视图")
    public Result<CleanupProductPageDTO> getCleanupProducts(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "updated") String sortType,
            @RequestParam(defaultValue = "user_delisted") String categoryType) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        return Result.success(storageCleanupProductService.getCleanupProducts(userId, page, size, sortType, categoryType));
    }

    @GetMapping("/cleanup/images/count")
    @Operation(summary = "获取某分类的图片总数")
    public Result<Integer> getCleanupImagesCount(
            @RequestParam String categoryType,
            @RequestParam(required = false) Integer months) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        int count = userStorageService.getCleanupImagesCount(userId, categoryType, months);
        return Result.success(count);
    }

    @PostMapping("/cleanup/execute")
    @Operation(summary = "批量清理图片")
    public Result<CleanupResultDTO> cleanupImages(@RequestBody List<Long> docIds) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        if (docIds == null || docIds.isEmpty()) {
            return Result.error("请选择要清理的图片");
        }

        if (docIds.size() > 100) {
            return Result.error("单次最多清理100张图片");
        }

        CleanupResultDTO result = userStorageService.cleanupImages(userId, docIds);
        return Result.success(result);
    }

    @GetMapping("/quota/check")
    @Operation(summary = "检查存储空间是否充足")
    public Result<Boolean> checkStorageQuota(@RequestParam long requiredBytes) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        boolean sufficient = userStorageService.checkStorageQuota(userId, requiredBytes);
        return Result.success(sufficient);
    }

    @PostMapping("/sync")
    @Operation(summary = "同步用户已用存储空间")
    public Result<Void> syncUsedStorage() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        userStorageService.syncUsedStorage(userId);
        return Result.success(null);
    }

    @GetMapping("/auto-cleanup/config")
    @Operation(summary = "获取自动清理配置")
    public Result<AutoCleanupConfigDTO> getAutoCleanupConfig() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        return Result.success(userStorageService.getAutoCleanupConfig(userId));
    }

    @PostMapping("/auto-cleanup/config")
    @Operation(summary = "保存自动清理配置")
    public Result<Void> saveAutoCleanupConfig(@RequestBody AutoCleanupConfigDTO config) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        userStorageService.saveAutoCleanupConfig(userId, config);
        return Result.success(null);
    }

    @PostMapping("/cleanup/one-click")
    @Operation(summary = "一键清理")
    public Result<CleanupResultDTO> oneClickCleanup(@RequestBody AutoCleanupConfigDTO params) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        int retainMonths = params.getRetainMonths() != null ? params.getRetainMonths() : 6;
        return Result.success(
                userStorageService.oneClickCleanup(userId, retainMonths, params.getExcludeProductIds())
        );
    }

    @PostMapping("/cleanup/by-categories")
    @Operation(summary = "按类别一键清理（孤立/重复/含视频/上游已下架/近N月无浏览，不含图文）")
    public Result<CleanupResultDTO> cleanupByCategories(@RequestBody AutoCleanupConfigDTO params) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        if (params.getCleanupCategories() == null || params.getCleanupCategories().isEmpty()) {
            return Result.error(400, "请至少选择一个清理类别");
        }
        int noViewMonths = params.getNoViewMonths() != null ? params.getNoViewMonths() : 6;
        return Result.success(userStorageService.oneClickCleanupByCategories(
                userId, params.getCleanupCategories(), noViewMonths, params.getExcludeProductIds()));
    }

    @GetMapping("/recycle-bin/list")
    @Operation(summary = "获取回收站列表")
    public Result<List<RecycleBinItemDTO>> getRecycleBinList(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        return Result.success(userStorageService.getRecycleBinList(userId, page, size));
    }

    @GetMapping("/recycle-bin/count")
    @Operation(summary = "获取回收站项目数量")
    public Result<Integer> getRecycleBinCount() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        return Result.success(userStorageService.getRecycleBinCount(userId));
    }

    @PostMapping("/recycle-bin/restore")
    @Operation(summary = "从回收站恢复图片")
    public Result<Void> restoreFromRecycleBin(@RequestBody List<Long> recycleBinIds) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        userStorageService.restoreFromRecycleBin(userId, recycleBinIds);
        return Result.success(null);
    }

    @PostMapping("/recycle-bin/delete")
    @Operation(summary = "从回收站永久删除")
    public Result<CleanupResultDTO> permanentDelete(@RequestBody List<Long> recycleBinIds) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        return Result.success(userStorageService.permanentDelete(userId, recycleBinIds));
    }

    @PostMapping("/recycle-bin/empty")
    @Operation(summary = "清空回收站")
    public Result<CleanupResultDTO> emptyRecycleBin() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        return Result.success(userStorageService.emptyRecycleBin(userId));
    }
}
