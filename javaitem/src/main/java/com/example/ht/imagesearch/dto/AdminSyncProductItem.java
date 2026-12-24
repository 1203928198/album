package com.example.ht.imagesearch.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 管理端「搜图同步统计 · 商品列表」行（管理端页面
 * {@code image-search-product-stats/index.vue} 的契约对象）。
 *
 * <p><b>字段名逐字对应前端表格列</b>（前端已写死，不能改名）：
 * productId / mainImage / productName / productStatus / productStatusLabel /
 * candidateImages / vectorImages / syncedImages / failedImages / pendingImages /
 * syncState / syncStateLabel / lastSyncTime / lastActivityTime。</p>
 *
 * <p>计数口径与页面 tooltip 完全一致：
 * candidateImages=同步候选图片数（sys_product_doc_index 索引行数）；
 * vectorImages=向量处理数（已有 image_search_image_fact 行的图片数）；
 * syncedImages=sync_status=1 且 doc_deleted=0 的图片数；
 * failedImages=error_type/error_message 非空的图片数；
 * pendingImages=尚未同步完成的图片数（候选图−已同步−失败，不小于 0；
 * 候选图少于已有 fact 行时以 fact 行数为准 —— 含还没有产出向量、fact 里没有行的图片）。</p>
 */
@Data
public class AdminSyncProductItem implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 商品ID（sys_product.id） */
    private Long productId;

    /** 主图URL（sys_product.main_image，其次 image_list 首项，再按 main_image_doc_id 解析；可空） */
    private String mainImage;

    /** 商品名 */
    private String productName;

    /** 商品状态：0-草稿，1-已发布，2-已下架（sys_product.status） */
    private Integer productStatus;

    /** 商品状态中文：草稿/已发布/已下架/未知 */
    private String productStatusLabel;

    /** 同步候选图片数：sys_product_doc_index 中该商品的索引行数 */
    private Integer candidateImages;

    /** 向量处理数：已有 image_search_image_fact 结果行的图片数（无结果行=尚未处理） */
    private Integer vectorImages;

    /** 已同步图片数：fact.sync_status=1 且 fact.doc_deleted=0 */
    private Integer syncedImages;

    /** 失败图片数：fact.error_type/error_message 非空 */
    private Integer failedImages;

    /**
     * 待处理图片数：候选图 − 已同步 − 失败（不小于 0；候选图少于已有 fact 行时以 fact 行数为准）。
     * 口径与 {@code resolvePendingImages} / 列表页 note 完全一致。
     */
    private Integer pendingImages;

    /** 商品级同步状态：no_image / pending / partial / failed / synced */
    private String syncState;

    /** 商品级同步状态中文：无图片/无索引候选 / 待向量同步 / 部分完成 / 同步失败 / 已同步 */
    private String syncStateLabel;

    /** 最近一次同步成功时间（max(fact.sync_time)，可空） */
    private LocalDateTime lastSyncTime;

    /** 最近活动时间：同步/尝试/索引更新/商品更新时间取最新 */
    private LocalDateTime lastActivityTime;

    /** 商品属主（sys_product.create_user_id；管理端为"全部用户"时用于区分卖家） */
    private Long ownerUserId;

    // ------------------------------------------------------------------
    // 图片大小优化可见性（甲方需求：「搜图同步向量图片大小优化最低」）
    // 口径：Python worker 实测写入 image_search_image_fact 的 embed_width/embed_max_pixels；
    // 列未采集（迁移未执行/历史行）时三个计数为空，前端显示"—"，不用 0 冒充。
    // ------------------------------------------------------------------

    /** 已采集图片大小的图片数（fact.image_bytes 非空） */
    private Integer sizeMeasuredImages;

    /** 已被「图片大小优化」缩略的图片数（fact.embed_width 非空 = 原图超预算被等比缩略） */
    private Integer optimizedImages;

    /** 原图直接向量化的图片数（已采集尺寸但未触发缩略） */
    private Integer originalSizeImages;
}
