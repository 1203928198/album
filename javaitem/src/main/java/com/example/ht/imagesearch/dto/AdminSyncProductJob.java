package com.example.ht.imagesearch.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 管理端「搜图同步统计 · 商品明细」的向量同步任务水位行
 * （前端 {@code detail.vectorSyncJobs[]} 表格：jobName / lastId / lastUpdateTime / updateTime）。
 *
 * <p>来源表 {@code vector_sync_state}。<b>这是 job 级全局游标水位，不是本商品专属数据</b>，
 * 前端文案已注明"仅供参考"。</p>
 */
@Data
public class AdminSyncProductJob implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 任务名（vector_sync_state.job_name） */
    private String jobName;

    /** 游标ID（vector_sync_state.last_id） */
    private Long lastId;

    /** 最后推进时间（vector_sync_state.last_update_time） */
    private LocalDateTime lastUpdateTime;

    /** 行更新时间（vector_sync_state.update_time） */
    private LocalDateTime updateTime;
}
