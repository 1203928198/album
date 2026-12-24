package com.example.ht.imagesearch.service;

import com.example.ht.imagesearch.dto.AdminSyncProductDetail;

import java.util.Map;

/**
 * 管理端「搜图同步统计 · 商品维度」查询服务
 * （对应管理端页面 {@code image-search-product-stats/index.vue} 的两个接口）。
 *
 * <p>与小程序端 {@link UserVectorSyncStatusService}（按 {@code create_user_id} 限定为卖家本人商品）
 * 的区别：这里的 {@code ownerUserId} 是<b>可选</b>条件，不传即"全部用户"，
 * 满足管理端跨卖家的排查需求；数据全部来自 MySQL 的
 * {@code sys_product} / {@code sys_product_doc_index} / {@code image_search_image_fact}
 * （有界查询，只查当前页商品），失败明细与任务水位复用
 * {@link com.example.ht.imagesearch.support.VectorSyncQuerySupport}，
 * 与 C 端同一份 SQL 口径。</p>
 *
 * <p><b>C 端行为不受影响</b>：本服务是新增类型，C 端的
 * {@code /user/vector-sync/*} 调用链（Controller → UserVectorSyncStatusService →
 * ImageSearchSyncStatsService/Python /stats/*）没有任何改动。</p>
 */
public interface AdminImageSearchSyncProductService {

    String STATE_NO_IMAGE = "no_image";
    String STATE_PENDING = "pending";
    String STATE_PARTIAL = "partial";
    String STATE_FAILED = "failed";
    String STATE_SYNCED = "synced";

    /**
     * 商品维度同步统计分页列表（全部用户或指定卖家）。
     *
     * @param page        页码（从 1 开始）
     * @param size        每页条数（上限 100）
     * @param keyword     商品名模糊；纯数字按商品ID精确匹配
     * @param productId   商品ID精确匹配（可空）
     * @param status      商品上下架状态 0-草稿 1-已发布 2-已下架（可空）
     * @param syncState   同步状态过滤 no_image/pending/partial/failed/synced（可空）
     * @param sizeOptimized 图片大小优化过滤 {@code optimized}（已被缩略）/ {@code original}
     *                    （原图直接向量化）（可空=全部）；与 {@code syncState} 同属
     *                    "商品级派生条件"，在最近 {@code STATE_FILTER_WINDOW} 个商品窗口内过滤
     * @param dateType    total/today/yesterday/recent7/recent30/custom
     * @param startDate   dateType=custom 时的起始日 yyyy-MM-dd（含当天）
     * @param endDate     dateType=custom 时的结束日 yyyy-MM-dd（含当天）
     * @param ownerUserId 指定卖家（可空=全部用户）
     * @return {records,total,page,size,note,statsSource,timeRange{start,end},totalExact}
     */
    Map<String, Object> pageProducts(int page, int size, String keyword, Long productId, Integer status,
                                     String syncState, String sizeOptimized, String dateType,
                                     String startDate, String endDate, Long ownerUserId);

    /**
     * 单商品同步明细（不限定卖家；商品不存在或已删除时返回 {@code null}，由 Controller 转 404）。
     */
    AdminSyncProductDetail productDetail(Long productId);
}
