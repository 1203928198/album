package com.example.ht.imagesearch.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 管理端「搜图同步统计 · 商品明细」的失败记录行
 * （前端 {@code detail.recentFailures[]} 表格：indexId / docId / jobName /
 * errorType / errorMessage / retryCount / firstFailTime / lastFailTime）。
 *
 * <p>来源表 {@code vector_sync_failed_item}（Python worker 写入，按 product_id 有界查，
 * 按 last_fail_time 倒序最多 50 条）。表不存在时返回空列表，绝不编造。</p>
 */
@Data
public class AdminSyncProductFailure implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 图片索引ID（vector_sync_failed_item.index_id = sys_product_doc_index.id） */
    private Long indexId;

    /** 文档ID（vector_sync_failed_item.doc_id） */
    private Long docId;

    /** 任务名（vector_sync_failed_item.job_name） */
    private String jobName;

    /** 错误类型（error_type） */
    private String errorType;

    /** 错误信息（error_message） */
    private String errorMessage;

    /** 已重试次数（retry_count） */
    private Integer retryCount;

    /** 首次失败时间（first_fail_time） */
    private LocalDateTime firstFailTime;

    /** 最近失败时间（last_fail_time） */
    private LocalDateTime lastFailTime;
}
