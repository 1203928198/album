package com.example.ht.imagesearch.controller;

import com.example.ht.common.Result;
import com.example.ht.exception.BusinessException;
import com.example.ht.imagesearch.dto.AdminSyncProductDetail;
import com.example.ht.imagesearch.service.AdminImageSearchSyncProductService;
import com.example.ht.security.PermissionService;
import com.example.ht.util.AdminPermissionUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 管理端「搜图同步统计 · 商品维度」接口
 * （管理端页面 {@code src/views/image-search-product-stats/index.vue}，即"搜图同步统计"页）。
 *
 * <p>页面自上线起 404 的原因就是这两个接口此前<b>没有实现</b>（运行实例的 springdoc
 * 路由表里只有 {@code sync/overview|users|images|workers|retry-failed}）。
 * 本控制器把缺失的两个路由补出来：</p>
 * <ul>
 *   <li>{@code GET /admin/image-search-services/sync/products} —— 商品维度分页列表；</li>
 *   <li>{@code GET /admin/image-search-services/sync/products/{productId}} —— 单商品图片明细。</li>
 * </ul>
 *
 * <p>风格与 {@link AdminImageSearchServiceConfigController} / {@code AdminStatisticsController}
 * 一致：每个方法内先做 {@code checkAdminPermission(描述, PermissionService.PERM_IMAGE_SEARCH_STATS)}，
 * 返回统一 {@link Result}。权限不足/未登录抛出的 {@link BusinessException} 原样上抛，
 * 由全局异常处理转成 401/403，不被下面的兜底 catch 吞掉。</p>
 */
@Slf4j
@RestController
@RequestMapping("/admin/image-search-services")
@RequiredArgsConstructor
@Tag(name = "管理端-搜图商品同步统计", description = "搜图向量同步的商品维度统计（全部用户/指定卖家）与单商品图片明细")
public class AdminImageSearchSyncProductController {

    /**
     * 统计源不可用时的业务错误码。与 C 端 {@code UserVectorSyncStatusController}
     * 取同一个 503 语义：让前端能区分"统计暂时不可用"与真正的服务端错误。
     */
    public static final int STATS_UNAVAILABLE_CODE = 503;
    public static final String STATS_UNAVAILABLE_TEXT = "统计服务暂不可用，请稍后重试";

    private final AdminImageSearchSyncProductService adminImageSearchSyncProductService;
    private final AdminPermissionUtil adminPermissionUtil;

    /**
     * 搜图商品同步统计分页列表（不传 ownerUserId 即"全部用户"）。
     *
     * @param page        页码，默认 1
     * @param size        每页条数，默认 20（上限 100）
     * @param keyword     商品名模糊；纯数字按商品ID精确匹配
     * @param productId   商品ID精确匹配
     * @param status      商品状态：0-草稿，1-已发布，2-已下架
     * @param syncState   同步状态：no_image/pending/partial/failed/synced
     * @param sizeOptimized 图片大小优化过滤：optimized（已被大小优化缩略）/
     *                    original（原图直接向量化）；不传=全部
     * @param dateType    total(默认)/today/yesterday/recent7/recent30/custom（按商品创建时间）
     * @param startDate   dateType=custom 起始日 yyyy-MM-dd（含当天）
     * @param endDate     dateType=custom 结束日 yyyy-MM-dd（含当天）
     * @param ownerUserId 指定卖家ID（管理端可选条件，不传=全部用户）
     */
    @GetMapping("/sync/products")
    @Operation(summary = "搜图商品同步统计列表",
            description = "分页返回商品的搜图向量同步统计（候选图/向量/已同步/失败/待处理 + 商品级同步状态"
                    + "+ 图片大小优化计数），支持关键词/商品ID/上下架状态/同步状态/图片大小优化/创建时间窗过滤；"
                    + "不传 ownerUserId 表示全部用户")
    public Result<Map<String, Object>> syncProducts(
            @RequestParam(value = "page", required = false, defaultValue = "1") Integer page,
            @RequestParam(value = "size", required = false, defaultValue = "20") Integer size,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "productId", required = false) Long productId,
            @RequestParam(value = "status", required = false) Integer status,
            @RequestParam(value = "syncState", required = false) String syncState,
            @RequestParam(value = "sizeOptimized", required = false) String sizeOptimized,
            @RequestParam(value = "dateType", required = false, defaultValue = "total") String dateType,
            @RequestParam(value = "startDate", required = false) String startDate,
            @RequestParam(value = "endDate", required = false) String endDate,
            @RequestParam(value = "ownerUserId", required = false) Long ownerUserId) {
        try {
            adminPermissionUtil.checkAdminPermission("搜图商品同步统计查询", PermissionService.PERM_IMAGE_SEARCH_STATS);
            return Result.success(adminImageSearchSyncProductService.pageProducts(
                    page == null ? 1 : page,
                    size == null ? 20 : size,
                    keyword, productId, status, syncState, sizeOptimized, dateType, startDate, endDate, ownerUserId));
        } catch (BusinessException e) {
            // 401/403 由全局异常处理返回，不能降级成"空结果"。
            throw e;
        } catch (IllegalArgumentException e) {
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            // 兜底：统计源（MySQL/关联表）不可用时返回"可展示的空结果 + note"，
            // 不返回 500、也不把失败伪装成"商品统计全是 0"。
            log.error("查询搜图商品同步统计列表失败", e);
            return Result.success(unavailablePage(
                    "商品同步统计暂不可用：" + describe(e) + "。请稍后重试（本次未返回任何统计数字，不表示没有数据）"));
        }
    }

    /**
     * 单商品搜图同步明细（图片索引行 / 失败记录 / 任务水位 / 商品图）。
     */
    @GetMapping("/sync/products/{productId}")
    @Operation(summary = "单商品搜图同步明细",
            description = "返回指定商品的同步计数、图片索引行明细（含访问地址）、最近失败记录与向量同步任务水位；"
                    + "不限定卖家，商品不存在或已删除返回 404")
    public Result<AdminSyncProductDetail> syncProductDetail(@PathVariable("productId") Long productId) {
        try {
            adminPermissionUtil.checkAdminPermission("搜图商品同步明细查询", PermissionService.PERM_IMAGE_SEARCH_STATS);
            AdminSyncProductDetail detail = adminImageSearchSyncProductService.productDetail(productId);
            if (detail == null) {
                return Result.error(404, "商品不存在或已删除");
            }
            return Result.success(detail);
        } catch (BusinessException e) {
            throw e;
        } catch (IllegalArgumentException e) {
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            log.error("查询单商品搜图同步明细失败: productId={}", productId, e);
            return Result.error(STATS_UNAVAILABLE_CODE, STATS_UNAVAILABLE_TEXT);
        }
    }

    /** 统计不可用时的可展示空结果（字段与正常响应同构，只有 note 说明原因）。 */
    private Map<String, Object> unavailablePage(String note) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("records", new ArrayList<>());
        payload.put("total", 0L);
        payload.put("page", 1);
        payload.put("size", 20);
        payload.put("totalExact", false);
        payload.put("statsSource", "unavailable");
        Map<String, String> timeRange = new LinkedHashMap<>();
        timeRange.put("start", null);
        timeRange.put("end", null);
        payload.put("timeRange", timeRange);
        payload.put("note", note);
        return payload;
    }

    private String describe(Exception e) {
        String message = e.getMessage();
        return message == null || message.trim().isEmpty() ? e.getClass().getSimpleName() : message.trim();
    }
}
