package com.example.ht.imagesearch.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 小程序端「我的商品 · 搜图 wor 向量同步状态」列表行（需求 10.1 后端部分）。
 *
 * <p>同步状态口径（Java 侧推算，Python 侧字段取值语义待产品确认）：
 * <ul>
 *   <li>syncStatus 取值与说明见 {@link com.example.ht.imagesearch.service.UserVectorSyncStatusService}；</li>
 *   <li>商品级状态优先级：无图→未同步；有失败图→失败；全部成功→成功；
 *       有处理中图或部分成功→同步中；其余（全部仍在队列）→待同步。</li>
 * </ul>
 */
@Data
public class VectorSyncProductItem implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 商品ID（sys_product.id） */
    private Long productId;

    /** 商品名（sys_product.name） */
    private String productName;

    /** 封面：优先 sys_product.main_image，其次 image_list 首项，再按 docId 解析（见服务实现注释） */
    private String cover;

    /** 分类展示名（category_list 中分类ID按序解析 product_category.category_name，多个以 / 连接） */
    private String category;

    /** 商品状态：0-草稿，1-已发布，2-已下架（sys_product.status） */
    private Integer status;

    /** 向量同步状态编码：NOT_SYNCED-未同步 / PENDING-待同步 / SYNCING-同步中 / SUCCESS-成功 / FAILED-失败 */
    private String syncStatus;

    /** 向量同步状态中文：未同步 / 待同步 / 同步中 / 成功 / 失败 */
    private String syncStatusText;

    /** 参与向量同步的图片总数（按 sys_product_doc_index 行数推算） */
    private Integer imageTotalCount;

    /** 已成功同步图片数 */
    private Integer syncedCount;

    /** 失败图片数 */
    private Integer failedCount;

    /** 同步中图片数（任务已认领/处理中） */
    private Integer syncingCount;

    /** 待同步图片数（尚未开始/无记录） */
    private Integer pendingCount;

    /** 最近一次同步成功时间（可空：尚无任何图片同步成功） */
    private LocalDateTime lastSyncTime;

    /** 最近一次同步尝试时间（成功/失败/处理中任意来源的最新时间，可空） */
    private LocalDateTime lastAttemptTime;

    /** 重试次数合计（取自同步任务的 retry_count 汇总；无任务表时为 0） */
    private Integer retryCount;

    /** 最近一次失败原因（失败时优先取 vector_sync_failed_item，其次任务 last_error / fact 错误字段；可空） */
    private String lastFailReason;

    /** 商品创建时间（sys_product.create_time） */
    private LocalDateTime createTime;

    /**
     * 商品的多张图片 URL（甲方需求2：列表要像「批量分享」页一样多图展示）。
     *
     * <p>取值顺序与批量分享页一致：{@code sys_product.image_list}（JSON 数组，存 URL）
     * 按原序取，若为空则用 {@code image_doc_ids} 解析访问地址（{@code sysDocService}），
     * 最多回填 {@link com.example.ht.imagesearch.service.impl.UserVectorSyncStatusServiceImpl}
     * 的 {@code MAX_ITEM_IMAGES} 张；再为空则退回封面单图。</p>
     *
     * <p>这里只回填**当前页**商品（最多 size 行），不额外增加全量查询。</p>
     */
    private java.util.List<String> images;
}
