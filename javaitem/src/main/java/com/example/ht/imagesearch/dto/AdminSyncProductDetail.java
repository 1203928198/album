package com.example.ht.imagesearch.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端「搜图同步统计 · 单商品明细」（前端抽屉 {@code detail}）。
 *
 * <p>字段名逐字对应前端读取路径，不能改名：
 * productId / productName / productStatus / productStatusLabel / syncState /
 * syncStateLabel / ownerUserId / candidateImages / vectorImages / syncedImages /
 * failedImages / pendingImages / lastSyncTime / lastActivityTime /
 * productCreateTime / productUpdateTime / candidateNote / productImageList /
 * images / recentFailures / vectorSyncJobs。</p>
 */
@Data
public class AdminSyncProductDetail implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 商品ID */
    private Long productId;

    /** 商品名 */
    private String productName;

    /**
     * 商品名来源：{@code description}（商品描述首行，正常情况）/ {@code name}（描述为空时的兜底）
     * / {@code null}（两者都空）。
     *
     * <p>甲方需求第 10 条「商品昵称应使用商品描述接口」：本库 {@code sys_product.name}
     * 756,123 行里仅 24 行非空，真实标题在 {@code sys_product.description}，因此商品名口径
     * 统一由 {@code ProductDisplayNameSupport} 解析（description 优先、name 兜底），
     * 本字段用于让消费者能一眼确认名字是从哪来的。</p>
     */
    private String productNameSource;

    /** 商品状态：0-草稿，1-已发布，2-已下架 */
    private Integer productStatus;

    /** 商品状态中文 */
    private String productStatusLabel;

    /** 商品级同步状态：no_image / pending / partial / failed / synced */
    private String syncState;

    /** 商品级同步状态中文 */
    private String syncStateLabel;

    /** 商品属主用户ID（sys_product.create_user_id） */
    private Long ownerUserId;

    /** 同步候选图片数（sys_product_doc_index 索引行数） */
    private Integer candidateImages;

    /** 向量处理数（已有 image_search_image_fact 结果行的图片数） */
    private Integer vectorImages;

    /** 已同步图片数（fact.sync_status=1 且 doc_deleted=0） */
    private Integer syncedImages;

    /** 失败图片数（fact.error_type/error_message 非空） */
    private Integer failedImages;

    /**
     * 待处理图片数（尚未同步完成的张数：候选图 − 已同步 − 失败，不小于 0；
     * 候选图少于已有 fact 行时以 fact 行数为准）。
     *
     * <p>口径与列表页一致，见 {@code AdminImageSearchSyncProductServiceImpl#resolvePendingImages}。</p>
     */
    private Integer pendingImages;

    /** 已被「图片大小优化」缩略的图片数（fact.embed_width 非空 = 原图超像素预算被等比缩略） */
    private Integer optimizedImages;

    /** 原图直接向量化的图片数（已采集尺寸但未触发缩略） */
    private Integer originalSizeImages;

    /** 已采集图片大小的图片数（image_search_image_fact.image_bytes/image_width 非空） */
    private Integer sizeMeasuredImages;

    /** 主图URL（列表页同一口径，便于抽屉标题区复用） */
    private String mainImage;

    /** 最近一次同步成功时间（max(fact.sync_time)） */
    private LocalDateTime lastSyncTime;

    /** 最近活动时间：同步/尝试/索引更新/商品更新时间取最新 */
    private LocalDateTime lastActivityTime;

    /** 商品创建时间（sys_product.create_time） */
    private LocalDateTime productCreateTime;

    /** 商品更新时间（sys_product.update_time） */
    private LocalDateTime productUpdateTime;

    /**
     * 口径与数据可用性说明（前端以 el-alert 展示）。
     * 无图片/无结果行/计数不可用/明细被截断时在这里如实写明，不编造数字。
     */
    private String candidateNote;

    /** 商品图URL列表（sys_product.main_image + image_list，空则按 image_doc_ids 解析） */
    private List<String> productImageList;

    /** 图片索引行明细（按 sys_product_doc_index 行输出，最多 {@code imageLimit} 行） */
    private List<AdminSyncProductImage> images;

    /** 该商品在 sys_product_doc_index 中的索引行总数（images 被截断时用于对照） */
    private Integer imageTotal;

    /** 图片索引行是否被截断（images.size() < imageTotal 时为 true） */
    private Boolean imagesTruncated;

    /** 最近失败记录（vector_sync_failed_item，最多 50 条；无表/无记录时为空列表） */
    private List<AdminSyncProductFailure> recentFailures;

    /** 向量同步任务水位（vector_sync_state；job 级，非本商品专属） */
    private List<AdminSyncProductJob> vectorSyncJobs;

    /** 数据来源标记，便于排查（前端不读，但契约文档里说明） */
    private String statsSource;

    /** 明细口径说明（与 candidateNote 同源，便于接口消费者直接读取） */
    private String note;
}
