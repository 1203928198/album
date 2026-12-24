package com.example.ht.imagesearch.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 管理端「搜图同步统计 · 商品明细」中的一行图片索引明细。
 *
 * <p>对应前端明细抽屉 {@code detail.images[]} 表格的每一列（字段名逐字一致）：
 * indexId / docId / role / roleLabel / sortNum / embeddingId / embeddingStatus /
 * syncStatus / qdrantPointId / syncTime / lastAttemptTime / errorType /
 * errorMessage / factDocDeleted / accessUrl。</p>
 *
 * <p>数据来源：{@code sys_product_doc_index}（索引行，决定"有哪些图片"）
 * LEFT JOIN {@code image_search_image_fact}（向量同步结果行，按 index_id 关联）。
 * 没有 fact 行的图片即"待同步"：syncStatus/embeddingId/syncTime 等字段为空，且
 * factDocDeleted 为空（前端 {@code Number(null)!==1}，不会误显示"文档已删除"）。</p>
 */
@Data
public class AdminSyncProductImage implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 图片索引ID（sys_product_doc_index.id） */
    private Long indexId;

    /** 文档ID（sys_doc.id） */
    private Long docId;

    /** 图片角色：1-主图，2-轮播图，3-详情图（sys_product_doc_index.role） */
    private Integer role;

    /** 图片角色中文：主图/轮播图/详情图/其他 */
    private String roleLabel;

    /** 组内排序号（sys_product_doc_index.sort_num） */
    private Integer sortNum;

    /** 向量ID（fact.embedding_id，可空=尚未生成向量） */
    private Long embeddingId;

    /** 向量状态（fact.embedding_status：0-未处理，1-成功，2/3-失败类；可空） */
    private Integer embeddingStatus;

    /** 同步状态（fact.sync_status：0-待同步，1-成功，2-失败；可空=无 fact 行） */
    private Integer syncStatus;

    /** Qdrant 点ID（fact.qdrant_point_id，可空） */
    private String qdrantPointId;

    /** 同步成功时间（fact.sync_time，可空） */
    private LocalDateTime syncTime;

    /** 最近一次同步尝试时间（fact.last_attempt_time，可空） */
    private LocalDateTime lastAttemptTime;

    /** 错误类型（fact.error_type，可空） */
    private String errorType;

    /** 错误信息（fact.error_message，可空） */
    private String errorMessage;

    /** 文档是否已删除（fact.doc_deleted：1=已删除；可空=无 fact 行） */
    private Integer factDocDeleted;

    /** 访问地址（按 docId 走 sys_doc 现有解析规则；文档已删除/失效时为空） */
    private String accessUrl;

    // ------------------------------------------------------------------
    // 图片大小优化可见性（甲方需求：「目前每个图片同步向量大小是多少kb」）
    // 数据来源：Python worker 在既有取图/解码流程里实测写入 image_search_image_fact
    // （image_bytes/image_width/image_height/embed_width/embed_height/embed_max_pixels）。
    // 迁移 tu/migrations/002_image_fact_image_size.sql 未执行时为 null（前端显示"—"）。
    // ------------------------------------------------------------------

    /** 原图字节数（实测；管理端换算 KB 展示） */
    private Long imageBytes;

    /** 原图像素宽度 */
    private Integer imageWidth;

    /** 原图像素高度 */
    private Integer imageHeight;

    /** 原图像素总数（宽×高） */
    private Long imagePixels;

    /** 向量化输入宽度（= 缩略后宽度；空 = 未触发大小优化） */
    private Integer embedWidth;

    /** 向量化输入高度（= 缩略后高度；空 = 未触发大小优化） */
    private Integer embedHeight;

    /** 本次生效的向量化像素预算（当时的 IMAGE_MAX_EMBED_PIXELS） */
    private Integer embedMaxPixels;

    /**
     * 是否被「图片大小优化」缩略：{@code true}=已缩略、{@code false}=原图直接向量化、
     * {@code null}=未采集（历史行/迁移未执行）。
     */
    private Boolean sizeOptimized;

    /** 优化判定中文：已缩略（大小优化生效）/ 原图直接向量化 / 空=未采集 */
    private String sizeOptimizedLabel;

    /** 展示文案：{@code 4000×3000 · 230.5 KB}（缺数据时为空） */
    private String imageSizeLabel;
}
