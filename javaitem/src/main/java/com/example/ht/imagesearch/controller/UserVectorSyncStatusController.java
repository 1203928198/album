package com.example.ht.imagesearch.controller;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.imagesearch.dto.VectorSyncProductDetail;
import com.example.ht.imagesearch.dto.VectorSyncProductItem;
import com.example.ht.imagesearch.dto.VectorSyncSummary;
import com.example.ht.imagesearch.service.ImageSearchSyncStatsService;
import com.example.ht.imagesearch.service.UserVectorSyncStatusService;
import com.example.ht.security.SecurityUserUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 小程序端「搜图 wor 同步状态 · 本人(卖家)商品」接口（需求 10.1 后端部分）。
 *
 * <p>挂在 /user 用户侧路径下（与现有小程序用户接口一致），鉴权由统一 JWT 过滤链
 * 保证，业务上仅返回当前登录用户（卖家）自己名下的商品，不越权查他人数据。</p>
 */
@Slf4j
@RestController
@RequestMapping("/user/vector-sync")
@RequiredArgsConstructor
@Tag(name = "搜图wor向量同步状态", description = "小程序端当前用户(卖家)自己商品的搜图wor向量同步状态查询")
public class UserVectorSyncStatusController {

    /**
     * 统计源不可用时的业务错误码。刻意不用 500：小程序端要能区分
     * "统计服务暂时不可用，请稍后重试"和真正的服务端错误，并且**不再**把失败
     * 显示成全 0（旧实现 catch 后按空统计降级，甲方看到的就是那个假象）。
     */
    public static final int STATS_UNAVAILABLE_CODE = 503;
    public static final String STATS_UNAVAILABLE_TEXT = "统计服务暂不可用，请稍后重试";

    private final UserVectorSyncStatusService vectorSyncStatusService;

    /**
     * 搜图同步统计代理（Worker 统计）。复用管理端同一份实现与口径，
     * 只为小程序端提供只读转发，不新增任何统计口径。
     */
    private final ImageSearchSyncStatsService syncStatsService;

    /**
     * 本人商品向量同步状态分页列表。
     *
     * @param page      页码，默认 1
     * @param size      每页条数，默认 10（最大 100）
     * @param keyword   商品名模糊搜索
     * @param status    同步状态筛选：NOT_SYNCED/PENDING/SYNCING/SUCCESS/FAILED 或 未同步/待同步/同步中/成功/失败
     * @param startDate 起始日期（含当天0点，口径=商品创建时间 create_time）
     * @param endDate   结束日期（含当天23:59:59，口径=商品创建时间 create_time）
     * @param sortType  排序：lastSyncTimeDesc(默认)/createTimeDesc/createTimeAsc
     */
    @GetMapping("/products")
    @Operation(summary = "本人商品向量同步状态列表", description = "分页返回当前用户商品及其向量同步状态，支持名称搜索/同步状态筛选/时间筛选/排序")
    public Result<PageResult<VectorSyncProductItem>> pageProducts(
            @RequestParam(value = "page", defaultValue = "1") Integer page,
            @RequestParam(value = "size", defaultValue = "10") Integer size,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "startDate", required = false) String startDate,
            @RequestParam(value = "endDate", required = false) String endDate,
            @RequestParam(value = "sortType", required = false, defaultValue = "lastSyncTimeDesc") String sortType) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        try {
            return Result.success(vectorSyncStatusService.pageProducts(
                    userId, page, size, keyword, status, startDate, endDate, sortType));
        } catch (IllegalArgumentException e) {
            return Result.error(400, e.getMessage());
        } catch (IllegalStateException e) {
            // 统计源（Elasticsearch / Python 统计服务 / 商品索引）不可用时**如实失败**：
            // 返回明确的状态码与文案，让前端提示"统计服务暂不可用"，
            // 而不是像旧实现那样静默降级成全 0（甲方看到的正是那个假象）。
            log.error("统计服务不可用，拒绝按空统计返回, userId={}", userId, e);
            return Result.error(STATS_UNAVAILABLE_CODE, STATS_UNAVAILABLE_TEXT);
        } catch (Exception e) {
            log.error("查询本人商品向量同步状态列表失败, userId={}", userId, e);
            return Result.error(500, "查询失败");
        }
    }

    /**
     * 单商品向量同步状态详情（图片数/已同步/失败/重试次数/最后同步时间/失败原因列表）。
     */
    @GetMapping("/products/{productId}")
    @Operation(summary = "单商品向量同步状态详情", description = "返回指定商品的向量同步计数与失败原因列表（仅限本人商品）")
    public Result<VectorSyncProductDetail> productDetail(@PathVariable Long productId) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        try {
            VectorSyncProductDetail detail = vectorSyncStatusService.productDetail(userId, productId);
            if (detail == null) {
                return Result.error(404, "商品不存在或不属于当前用户");
            }
            return Result.success(detail);
        } catch (IllegalArgumentException e) {
            return Result.error(400, e.getMessage());
        } catch (IllegalStateException e) {
            log.error("统计服务不可用，单商品详情拒绝按空统计返回, userId={}, productId={}",
                    userId, productId, e);
            return Result.error(STATS_UNAVAILABLE_CODE, STATS_UNAVAILABLE_TEXT);
        } catch (Exception e) {
            log.error("查询单商品向量同步状态失败, userId={}, productId={}", userId, productId, e);
            return Result.error(500, "查询失败");
        }
    }

    /**
     * 本人商品向量同步状态汇总（商品总数/未同步/待同步/同步中/成功/失败），用于列表头展示。
     */
    @GetMapping("/products/summary")
    @Operation(summary = "本人商品向量同步状态汇总", description = "统计当前用户商品总数及各向量同步状态数（支持与列表一致的名称/时间过滤）")
    public Result<VectorSyncSummary> summary(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "startDate", required = false) String startDate,
            @RequestParam(value = "endDate", required = false) String endDate) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        try {
            return Result.success(vectorSyncStatusService.summary(userId, keyword, startDate, endDate));
        } catch (IllegalArgumentException e) {
            return Result.error(400, e.getMessage());
        } catch (IllegalStateException e) {
            log.error("统计服务不可用，汇总拒绝按空统计返回, userId={}", userId, e);
            return Result.error(STATS_UNAVAILABLE_CODE, STATS_UNAVAILABLE_TEXT);
        } catch (Exception e) {
            log.error("查询本人商品向量同步状态汇总失败, userId={}", userId, e);
            return Result.error(500, "查询失败");
        }
    }

    /**
     * 当前登录卖家自己的搜图同步数量小时历史。
     *
     * <p>后端从认证上下文取得 userId，并把它作为 owner_user_id 强制传给统计服务；
     * 请求参数中没有 userId，因此小程序无法改参数查看其他店铺或全平台数据。
     * 全平台 Worker 小时文档不再进入本接口响应。</p>
     */
    @GetMapping("/sync-history")
    @Operation(summary = "本店铺搜图按小时同步数量",
            description = "仅返回当前登录卖家的图片同步历史，不返回全平台 Worker 汇总")
    public Result<Map<String, Object>> syncHistory(
            @RequestParam(value = "hours", defaultValue = "24") Integer hours) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        try {
            // serviceId 传 null = 使用默认搜图服务；owner 永远取当前认证用户。
            Map<String, Object> data = syncStatsService.ownerHistory(null, userId, hours);
            // 顺带给出「自己的按天同步数量」（今日/近7天/近30天）。
            // 口径复用管理端「搜图图片统计」同一套 window：search_stat 上
            // owner_user_id = 当前登录用户 + sync_time 落在 dateType 窗口内的图片行数，
            // 由既有的 imageItems(..., dateType) 计算，没有新造统计口径。
            data.put("mine", mineDailyCounts(userId));
            return Result.success(data);
        } catch (IllegalArgumentException e) {
            return Result.error(400, e.getMessage());
        } catch (IllegalStateException e) {
            log.error("查询搜图 Worker 小时历史失败, userId={}", userId, e);
            return Result.error(STATS_UNAVAILABLE_CODE, STATS_UNAVAILABLE_TEXT);
        } catch (Exception e) {
            log.error("查询搜图 Worker 小时历史异常, userId={}", userId, e);
            return Result.error(500, "查询失败");
        }
    }

    /** 「自己的按天同步数量」要给出的窗口：key 直接透传给 Python 的 dateType。 */
    private static final String[] MINE_DATE_TYPES = {"today", "7d", "30d"};

    /**
     * 本人图片在指定时间窗口内「进入同步」的数量。
     *
     * <p>取不到时<b>返回 null 而不是 0</b>：0 会被读成"真的没同步"，
     * 而这里只是统计源暂时拿不到数，前端会显示 ``--``（与本页其它指标一致）。</p>
     */
    private Map<String, Object> mineDailyCounts(Long userId) {
        Map<String, Object> mine = new LinkedHashMap<>();
        for (String dateType : MINE_DATE_TYPES) {
            try {
                Map<String, Object> page = syncStatsService.imageItems(
                        null, 1, 1, userId, null, null, null, null, dateType, null, null);
                Object total = page == null ? null : page.get("total");
                if (total instanceof Number) {
                    mine.put(dateType, ((Number) total).longValue());
                } else {
                    mine.put(dateType, null);
                }
            } catch (Exception e) {
                log.warn("统计本人 {} 窗口同步图片数失败，该格留空, userId={}", dateType, userId, e);
                mine.put(dateType, null);
            }
        }
        return mine;
    }
}
