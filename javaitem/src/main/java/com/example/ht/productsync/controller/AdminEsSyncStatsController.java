package com.example.ht.productsync.controller;

import com.example.ht.common.Result;
import com.example.ht.productsync.service.EsSyncStatsService;
import com.example.ht.security.PermissionService;
import com.example.ht.util.AdminPermissionUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * ES 同步统计（管理端「ES同步统计」页面，只读）。
 *
 * <p>统计商品 ES 全量/增量同步情况：平台聚合指标、按用户维度、按商品维度。
 * 所有接口只读，不触发任何同步动作。</p>
 */
@Slf4j
@RestController
@RequestMapping("/admin/es-sync-stats")
@RequiredArgsConstructor
@Tag(name = "管理后台-ES同步统计", description = "商品 ES（全量/增量）同步统计查询，只读")
public class AdminEsSyncStatsController {

    private final EsSyncStatsService statsService;
    private final com.example.ht.ocres.OcrSyncStatsService ocrSyncStatsService;
    private final AdminPermissionUtil adminPermissionUtil;

    @GetMapping("/ocr/overview")
    public Result<Map<String,Object>> ocrOverview(){requireAdmin("查看 OCR 同步统计");return Result.success(ocrSyncStatsService.overview());}
    @PostMapping("/ocr/snapshot/refresh")
    public Result<Map<String,Object>> ocrRefresh(){requireAdmin("刷新 OCR 同步统计");return Result.success(ocrSyncStatsService.refreshSnapshot());}
    @GetMapping("/ocr/tasks")
    public Result<Map<String,Object>> ocrTasks(@RequestParam(required=false) String type,@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int size){requireAdmin("查看 OCR 同步统计");return Result.success(ocrSyncStatsService.tasks(type,page,size));}

    /**
     * 平台聚合统计卡片 + 水位信息 + 一致性校验。
     *
     * @param mode {@code all}（默认，ES 全量快照 + Canal 增量块）/ {@code full} / {@code incremental}，
     *             用于「增量与全量分别统计、分别测试」
     */
    @GetMapping("/overview")
    @Operation(summary = "ES 同步统计概览",
            description = "一共/已同步/未同步/同步失败（商品+大分类+小分类）+ 商品类型/分类维度 + 增量口径 + 一致性校验")
    public Result<Map<String, Object>> overview(
            @RequestParam(required = false) String dateType,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false, defaultValue = "all") String mode) {
        requireAdmin("查看 ES 同步统计");
        try {
            return Result.success(statsService.overview(dateType, startDate, endDate, mode));
        } catch (Exception e) {
            log.warn("查询 ES 同步统计概览失败", e);
            return Result.error("查询统计失败: " + e.getMessage());
        }
    }

    /**
     * 提交一次统计快照重算（异步）：只返回回执，调用方轮询 {@code GET /overview} 直到
     * {@code snapshotSeq >= pendingTargetSeq}；已有任务在飞时返回同一个序号（幂等）。
     * HTTP 仍为 200，业务 code 用 202 表示「已受理」。
     */
    @PostMapping("/snapshot/refresh")
    @Operation(summary = "提交全量统计快照重算（异步，返回回执）",
            description = "返回 {accepted, pendingTargetSeq, snapshotSeq, computing, snapshotAt}；"
                    + "前端轮询 /overview 至 snapshotSeq >= pendingTargetSeq")
    public Result<Map<String, Object>> refreshSnapshot(
            @RequestParam(required = false) String dateType,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        requireAdmin("生成 ES 同步统计快照");
        try {
            return Result.success(202, "全量重算已提交",
                    statsService.refreshSnapshot(dateType, startDate, endDate));
        } catch (Exception e) {
            log.warn("提交 ES 同步统计快照重算失败", e);
            return Result.error("提交快照重算失败: " + e.getMessage());
        }
    }

    /**
     * 用户维度的同步情况（分页）。
     */
    @GetMapping("/users")
    @Operation(summary = "用户同步情况列表")
    public Result<Map<String, Object>> users(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String dateType,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        requireAdmin("查看 ES 同步用户统计");
        try {
            return Result.success(statsService.users(page, size, keyword, status, dateType, startDate, endDate));
        } catch (Exception e) {
            log.warn("查询 ES 同步用户统计失败", e);
            return Result.error("查询用户统计失败: " + e.getMessage());
        }
    }

    /**
     * 用户经营总览（分页）：用户标识 + 今日上新 / 一共 / 我的关注 / 我的粉丝 / 人气统计 + ES 情况。
     *
     * <p>参数与 {@code /users} 完全一致，便于两个 Tab 对照；差异只在于额外返回经营指标。</p>
     */
    @GetMapping("/users/overview")
    @Operation(summary = "用户经营总览列表",
            description = "今日上新 / 一共 / 我的关注 / 我的粉丝 / 人气统计 / ES情况"
                    + "（经营指标仅按当前页批量补齐，不支持按其排序）")
    public Result<Map<String, Object>> usersOverview(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String dateType,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        requireAdmin("查看 ES 同步用户经营总览");
        try {
            return Result.success(statsService.usersOverview(page, size, keyword, status,
                    dateType, startDate, endDate));
        } catch (Exception e) {
            log.warn("查询 ES 同步用户经营总览失败", e);
            return Result.error("查询用户经营总览失败: " + e.getMessage());
        }
    }

    /**
     * 商品维度的同步情况（分页）。
     */
    @GetMapping("/products")
    @Operation(summary = "商品同步情况列表")
    public Result<Map<String, Object>> products(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) String syncStatus,
            @RequestParam(required = false) String sourceType,
            // 排序：updated（默认，按最近变更时间倒序，编辑/下架/删除/改分类过的商品置顶）/ id（按商品ID倒序）
            @RequestParam(required = false, defaultValue = "updated") String sortType,
            @RequestParam(required = false) String dateType,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        requireAdmin("查看 ES 同步商品统计");
        try {
            return Result.success(statsService.products(page, size, keyword, userId,
                    syncStatus, sourceType, sortType, dateType, startDate, endDate));
        } catch (Exception e) {
            log.warn("查询 ES 同步商品统计失败", e);
            return Result.error("查询商品统计失败: " + e.getMessage());
        }
    }

    /**
     * 分类<b>自身</b>的 ES 同步情况（分页）——客户反馈第 8 条「少个分类统计列表」。
     *
     * <p>只反映「分类本身有没有写进 {@code product_category} 索引」，不统计分类下的商品。</p>
     */
    @GetMapping("/categories")
    @Operation(summary = "分类自身同步情况列表",
            description = "大分类/小分类本体字段 + 该分类是否已写入分类索引（categorySynced/categorySyncStatus）；不含分类下商品统计")
    public Result<Map<String, Object>> categories(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer level,
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) String keyword) {
        requireAdmin("查看 ES 同步分类统计");
        try {
            return Result.success(statsService.categories(page, size, level, userId, keyword));
        } catch (Exception e) {
            log.warn("查询 ES 同步分类统计失败", e);
            return Result.error("查询分类统计失败: " + e.getMessage());
        }
    }

    /**
     * 未归类商品的双口径（ES 存量 / 数据库），供「ES采集配置 → 同步轮次」页展示。
     *
     * <p>ES 侧是裸存量（含数据库已删除的残留文档），与 {@code /overview} 返回的
     * {@code categoryStats.uncategorizedSynced}（被数据库数钳过的口径）<b>不是同一个指标</b>，
     * 两者不相等属预期。</p>
     */
    @GetMapping("/uncategorized")
    @Operation(summary = "未归类商品双口径（ES / 数据库）",
            description = "ES = products 索引 deleted=0 且无有效 categoryId 的文档（含残留）；"
                    + "数据库 = sys_product deleted=0 且 category_id 为空/0。两边定义与数据源均不同")
    public Result<Map<String, Object>> uncategorized() {
        requireAdmin("查看未归类商品统计");
        try {
            return Result.success(statsService.uncategorizedSnapshot());
        } catch (Exception e) {
            log.warn("查询未归类商品统计失败", e);
            return Result.error("查询未归类商品统计失败: " + e.getMessage());
        }
    }

    /**
     * 权限校验放在 try 之外：未登录(401)/无权限(403)需按原语义抛出，
     * 不能被业务异常的兜底 catch 改写为 400。
     */
    private void requireAdmin(String operation) {
        adminPermissionUtil.checkAdminPermission(operation, PermissionService.PERM_ES_STATS);
    }
}
