package com.example.ht.imagesearch.controller;

import com.example.ht.common.Result;
import com.example.ht.exception.DbErrorMessages;
import com.example.ht.imagesearch.dto.SyncBoostGrantResult;
import com.example.ht.imagesearch.entity.SyncBoostGrant;
import com.example.ht.imagesearch.entity.SyncBoostPackage;
import com.example.ht.imagesearch.service.SyncBoostPackageService;
import com.example.ht.security.PermissionService;
import com.example.ht.security.SecurityUserUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 同步加速套餐管理（需求10.1 管理端加速套餐/自定义）
 */
@Slf4j
@RestController
@RequestMapping("/admin/sync-boost")
@RequiredArgsConstructor
public class AdminSyncBoostController {

    private final SyncBoostPackageService boostService;
    private final PermissionService permissionService;

    /** 与 AdminImageSearchServiceConfigController 保持一致的显式管理员校验 */
    private void requireAdmin() {
        permissionService.requireAdmin(SecurityUserUtil.currentUserIdOrNull());
    }

    @GetMapping("/packages")
    public Result<List<SyncBoostPackage>> listPackages() {
        requireAdmin();
        return Result.success(boostService.listPackages());
    }

    @PostMapping("/packages")
    public Result<SyncBoostPackage> createPackage(@RequestBody SyncBoostPackage pkg) {
        try {
            requireAdmin();
            return Result.success(boostService.createPackage(pkg));
        } catch (Exception e) {
            log.warn("新增加速套餐失败", e);
            return Result.error(DbErrorMessages.describe(e));
        }
    }

    @PutMapping("/packages/{id}")
    public Result<SyncBoostPackage> updatePackage(@PathVariable Long id,
                                                  @RequestBody SyncBoostPackage pkg) {
        try {
            requireAdmin();
            return Result.success(boostService.updatePackage(id, pkg));
        } catch (Exception e) {
            log.warn("更新加速套餐失败: id={}", id, e);
            return Result.error(DbErrorMessages.describe(e));
        }
    }

    @DeleteMapping("/packages/{id}")
    public Result<Void> deletePackage(@PathVariable Long id) {
        try {
            requireAdmin();
            boostService.deletePackage(id);
            return Result.success();
        } catch (Exception e) {
            log.warn("删除加速套餐失败: id={}", id, e);
            return Result.error(DbErrorMessages.describe(e));
        }
    }

    /** 给商家开通/续期加速（expire 覆盖原到期时间按套餐天数累加） */
    @PostMapping("/grants")
    public Result<SyncBoostGrant> grant(@RequestParam Long userId,
                                        @RequestParam(required = false) Long packageId,
                                        @RequestParam(required = false) Integer days) {
        try {
            requireAdmin();
            SyncBoostGrantResult outcome = boostService.grantWithPrioritySyncResult(userId, packageId, days);
            String pushError = outcome.getPrioritySyncError();
            if (pushError != null) {
                // 本地开通已成功（grant 已入库），但加速没进 Python 优先队列。
                // 如实返回 200 + message，而不是让前端以为一切正常（原实现只记 WARN）。
                log.error("开通加速成功但优先队列同步失败: userId={} reason={}", userId, pushError);
                return Result.success(200,
                        "开通成功，但加速优先队列同步失败（可能未生效）：" + pushError,
                        outcome.getGrant());
            }
            return Result.success(outcome.getGrant());
        } catch (Exception e) {
            log.warn("开通加速失败: userId={}", userId, e);
            return Result.error(e.getMessage());
        }
    }

    /** 取消商家加速 */
    @DeleteMapping("/grants/{userId}")
    public Result<Void> revoke(@PathVariable Long userId) {
        try {
            requireAdmin();
            String pushError = boostService.revokeWithPrioritySyncResult(userId);
            if (pushError != null) {
                log.error("取消加速成功但优先队列同步失败: userId={} reason={}", userId, pushError);
                return Result.success(200,
                        "已取消本地加速，但优先队列同步失败（可能仍在优先）：" + pushError,
                        null);
            }
            return Result.success();
        } catch (Exception e) {
            log.warn("取消加速失败: userId={}", userId, e);
            return Result.error(e.getMessage());
        }
    }

    /** 开通记录列表（可按用户筛） */
    @GetMapping("/grants")
    public Result<List<SyncBoostGrant>> listGrants(@RequestParam(required = false) Long userId) {
        requireAdmin();
        return Result.success(boostService.listGrants(userId));
    }
}
