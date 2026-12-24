package com.example.ht.productsync.controller;

import com.example.ht.common.Result;
import com.example.ht.productsync.service.EsSyncStatsService;
import com.example.ht.security.SecurityUserUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** 小程序端「本人商品 ES 同步统计」接口（只读）。口径与管理端 /admin/es-sync-stats 一致
 *  （一共 = 已同步 + 未同步 + 同步失败，大分类含其下小分类）。
 *  不接受前端传入 userId，一律取当前登录用户；不依赖全平台统计缓存，只走 create_user_id 索引 / ES 用户过滤。 */
@Slf4j
@RestController
@RequestMapping("/user/es-sync-stats")
@RequiredArgsConstructor
@Tag(name = "搜图ES同步统计", description = "小程序端当前用户(卖家)自己商品的 ES 同步统计查询，只读")
public class UserEsSyncStatsController {

    /** 单页最大条数，避免小程序端一次拉取过多数据 */
    private static final int MAX_PAGE_SIZE = 100;

    private final EsSyncStatsService statsService;

    /**
     * 本人商品 ES 同步统计概览（卡片区）。
     */
    @GetMapping("/overview")
    @Operation(summary = "本人商品 ES 同步统计概览",
            description = "商品总数/已同步/未同步/同步失败 + 大分类数/小分类数（本人视角，无 userId 入参）")
    public Result<Map<String, Object>> overview() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        try {
            return Result.success(statsService.userOverview(userId));
        } catch (Exception e) {
            log.error("查询本人商品 ES 同步统计概览失败, userId={}", userId, e);
            return Result.error(500, "查询失败");
        }
    }

    /**
     * 本人商品维度的同步情况（商品列表 Tab）。
     */
    @GetMapping("/products")
    @Operation(summary = "本人商品 ES 同步列表",
            description = "分页返回本人商品及其 ES 同步状态，支持商品名/商品ID 搜索与同步状态筛选")
    public Result<Map<String, Object>> products(
            @RequestParam(value = "page", defaultValue = "1") Integer page,
            @RequestParam(value = "size", defaultValue = "10") Integer size,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "syncStatus", required = false) String syncStatus) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        try {
            return Result.success(statsService.userProducts(
                    userId, normalizePage(page), normalizeSize(size), keyword, syncStatus));
        } catch (Exception e) {
            log.error("查询本人商品 ES 同步列表失败, userId={}", userId, e);
            return Result.error(500, "查询失败");
        }
    }

    /**
     * 本人分类维度的同步情况（分类列表 Tab）。
     */
    @GetMapping("/categories")
    @Operation(summary = "本人分类 ES 同步列表",
            description = "大分类/小分类：商品数、已同步、未同步、失败数；大分类的数字含其下小分类")
    public Result<Map<String, Object>> categories(
            @RequestParam(value = "page", defaultValue = "1") Integer page,
            @RequestParam(value = "size", defaultValue = "10") Integer size,
            @RequestParam(value = "level", required = false) Integer level,
            @RequestParam(value = "keyword", required = false) String keyword) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        try {
            return Result.success(statsService.userCategories(
                    userId, normalizePage(page), normalizeSize(size), level, keyword));
        } catch (Exception e) {
            log.error("查询本人分类 ES 同步列表失败, userId={}", userId, e);
            return Result.error(500, "查询失败");
        }
    }

    private int normalizePage(Integer page) {
        return page == null || page < 1 ? 1 : page;
    }

    private int normalizeSize(Integer size) {
        if (size == null || size < 1) {
            return 10;
        }
        return Math.min(size, MAX_PAGE_SIZE);
    }
}
