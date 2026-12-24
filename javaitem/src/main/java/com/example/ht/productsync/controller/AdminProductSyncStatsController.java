package com.example.ht.productsync.controller;

import com.example.ht.common.Result;
import com.example.ht.productsync.service.ProductSyncStatsService;
import com.example.ht.security.PermissionService;
import com.example.ht.security.SecurityUserUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 产品同步统计查询（管理员）
 */
@RestController
@RequestMapping("/admin/product-sync-services/sync")
@RequiredArgsConstructor
public class AdminProductSyncStatsController {

    private final ProductSyncStatsService statsService;
    private final PermissionService permissionService;

    private void requireAdmin() {
        permissionService.requireAdmin(SecurityUserUtil.currentUserIdOrNull());
    }

    /**
     * 同步概览统计
     */
    @GetMapping("/overview")
    public Result<Map<String, Object>> overview(@RequestParam(required = false) Long serviceId,
                                                @RequestParam(required = false) String dateType,
                                                @RequestParam(required = false) String startDate,
                                                @RequestParam(required = false) String endDate) {
        requireAdmin();
        return Result.success(statsService.overview(serviceId, dateType, startDate, endDate));
    }

    /**
     * 同步明细分页
     */
    @GetMapping("/records")
    public Result<Map<String, Object>> records(@RequestParam(required = false) Long serviceId,
                                               @RequestParam(defaultValue = "1") int page,
                                               @RequestParam(defaultValue = "20") int size,
                                               @RequestParam(required = false) String keyword,
                                               @RequestParam(required = false) Long shopId,
                                               @RequestParam(required = false) String status,
                                               @RequestParam(required = false) String syncType,
                                               @RequestParam(required = false) String dateType,
                                               @RequestParam(required = false) String startDate,
                                               @RequestParam(required = false) String endDate) {
        requireAdmin();
        return Result.success(statsService.records(serviceId, page, size, keyword, shopId, status, syncType,
                dateType, startDate, endDate));
    }

    /**
     * 同步任务分页
     */
    @GetMapping("/tasks")
    public Result<Map<String, Object>> tasks(@RequestParam(required = false) Long serviceId,
                                             @RequestParam(defaultValue = "1") int page,
                                             @RequestParam(defaultValue = "20") int size,
                                             @RequestParam(required = false) String type,
                                             @RequestParam(required = false) String status,
                                             @RequestParam(required = false) String dateType,
                                             @RequestParam(required = false) String startDate,
                                             @RequestParam(required = false) String endDate) {
        requireAdmin();
        return Result.success(statsService.tasks(serviceId, page, size, type, status, dateType, startDate, endDate));
    }

    /**
     * 强制刷新统计
     */
    @PostMapping("/refresh")
    public Result<Map<String, Object>> refresh(@RequestParam(required = false) Long serviceId,
                                               @RequestParam(required = false) String dateType,
                                               @RequestParam(required = false) String startDate,
                                               @RequestParam(required = false) String endDate) {
        requireAdmin();
        return Result.success(statsService.refresh(serviceId, dateType, startDate, endDate));
    }
}
