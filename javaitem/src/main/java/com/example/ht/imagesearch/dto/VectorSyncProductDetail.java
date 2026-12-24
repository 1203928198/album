package com.example.ht.imagesearch.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 小程序端「我的商品 · 搜图 wor 向量同步状态」单商品详情（需求 10.1 后端部分）。
 *
 * <p>图片级计数口径与 {@link VectorSyncProductItem} 相同；失败明细优先读
 * vector_sync_failed_item，其次 image_search_sync_task(last_error)，再其次
 * image_search_image_fact 的错误字段（均需表存在，缺失时自动降级）。</p>
 */
@Data
public class VectorSyncProductDetail implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 商品ID */
    private Long productId;

    /** 商品名 */
    private String productName;

    /** 封面URL */
    private String cover;

    /** 分类展示名 */
    private String category;

    /** 商品状态：0-草稿，1-已发布，2-已下架 */
    private Integer status;

    /** 同步状态编码 */
    private String syncStatus;

    /** 同步状态中文 */
    private String syncStatusText;

    /** 图片总数（sys_product_doc_index 行数） */
    private Integer imageTotalCount;

    /** 已成功同步图片数 */
    private Integer syncedCount;

    /** 同步中图片数 */
    private Integer syncingCount;

    /** 待同步图片数 */
    private Integer pendingCount;

    /** 失败图片数 */
    private Integer failedCount;

    /** 失败图片涉及的失败条数（vector_sync_failed_item 行数，供参考） */
    private Integer failedItemCount;

    /** 重试次数合计（同步任务 retry_count 汇总；无任务表时按失败明细 retry_count 求和） */
    private Integer retryCount;

    /** 最近一次同步成功时间 */
    private LocalDateTime lastSyncTime;

    /** 最近一次同步尝试时间 */
    private LocalDateTime lastAttemptTime;

    /** 失败原因列表（按失败时间倒序，最多返回 50 条） */
    private List<VectorSyncFailItem> failedItems;

    /** 商品创建时间 */
    private LocalDateTime createTime;

    /** 商品多张图片 URL（甲方需求2，口径同 {@link VectorSyncProductItem#getImages()}） */
    private List<String> images;
}
