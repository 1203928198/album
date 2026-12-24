package com.example.ht.imagesearch.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 单张图片的向量同步失败明细（需求 10.1 详情接口失败原因列表项）。
 *
 * <p>来源表按优先级：vector_sync_failed_item（仓库 DDL 存在）→
 * image_search_sync_task(last_error，任务表状态 3/4) → image_search_image_fact
 * （错误字段）；来源表缺失时对应字段为空。</p>
 */
@Data
public class VectorSyncFailItem implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 数据来源表：vector_sync_failed_item / image_search_sync_task / image_search_image_fact */
    private String source;

    /** 图片索引ID（sys_product_doc_index.id / 事实表 index_id） */
    private Long indexId;

    /** 文档ID（sys_doc.id） */
    private Long docId;

    /** 错误类型（error_type，可空） */
    private String errorType;

    /** 失败原因（error_message / last_error） */
    private String errorMessage;

    /** 重试次数 */
    private Integer retryCount;

    /** 首次失败时间 */
    private LocalDateTime firstFailTime;

    /** 最近失败时间 */
    private LocalDateTime lastFailTime;
}
