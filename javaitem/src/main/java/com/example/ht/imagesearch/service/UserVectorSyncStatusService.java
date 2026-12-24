package com.example.ht.imagesearch.service;

import com.example.ht.common.PageResult;
import com.example.ht.imagesearch.dto.VectorSyncProductDetail;
import com.example.ht.imagesearch.dto.VectorSyncProductItem;
import com.example.ht.imagesearch.dto.VectorSyncSummary;

/**
 * 小程序端「搜图 wor 向量同步状态 · 本人(卖家)商品」查询服务（需求 10.1 后端部分）。
 *
 * <p>同步状态编码（{@link #STATE_NOT_SYNCED} 等）与中文文案对应关系：
 * NOT_SYNCED-未同步、PENDING-待同步、SYNCING-同步中、SUCCESS-成功、FAILED-失败。</p>
 *
 * <p>字段口径为 Java 侧按仓库可查证据推算，Python 侧表（image_search_image_fact、
 * image_search_sync_task）字段精确取值待产品/Python 确认，详见实现类注释。</p>
 */
public interface UserVectorSyncStatusService {

    String STATE_NOT_SYNCED = "NOT_SYNCED";
    String STATE_PENDING = "PENDING";
    String STATE_SYNCING = "SYNCING";
    String STATE_SUCCESS = "SUCCESS";
    String STATE_FAILED = "FAILED";

    String TEXT_NOT_SYNCED = "未同步";
    String TEXT_PENDING = "待同步";
    String TEXT_SYNCING = "同步中";
    String TEXT_SUCCESS = "成功";
    String TEXT_FAILED = "失败";

    /**
     * 本人商品向量同步状态分页列表。
     *
     * @param userId    当前登录用户（卖家）
     * @param page      页码（从 1 开始）
     * @param size      每页条数
     * @param keyword   商品名模糊关键字（可空）
     * @param status    同步状态过滤（编码或中文，可空）
     * @param startDate 起始日期/时间（按 sys_product.create_time，可空）
     * @param endDate   结束日期/时间（按 sys_product.create_time，可空）
     * @param sortType  排序：lastSyncTimeDesc(默认)/createTimeDesc/createTimeAsc
     */
    PageResult<VectorSyncProductItem> pageProducts(Long userId, int page, int size,
                                                   String keyword, String status,
                                                   String startDate, String endDate,
                                                   String sortType);

    /**
     * 单商品向量同步状态详情（含失败原因列表）。
     */
    VectorSyncProductDetail productDetail(Long userId, Long productId);

    /**
     * 本人商品向量同步状态汇总统计（列表头）。
     */
    VectorSyncSummary summary(Long userId, String keyword, String startDate, String endDate);
}
