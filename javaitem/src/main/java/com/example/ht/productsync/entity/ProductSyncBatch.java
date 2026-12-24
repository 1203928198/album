package com.example.ht.productsync.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 产品同步任务（批次）
 */
@Data
@TableName("product_sync_batch")
public class ProductSyncBatch {

    public static final String STATUS_PENDING = "pending";
    public static final String STATUS_RUNNING = "running";
    public static final String STATUS_COMPLETED = "completed";
    public static final String STATUS_FAILED = "failed";

    public static final String TYPE_CREATE = "create";
    public static final String TYPE_UPDATE = "update";
    public static final String TYPE_REMOVE = "remove";

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 同步服务ID，0表示默认 */
    private Long serviceId;

    /** 任务类型：create-新增，update-更新，remove-下架 */
    private String batchType;

    /** 任务状态：pending-等待中，running-运行中，completed-已完成，failed-失败 */
    private String batchStatus;

    /** 总数 */
    private Integer totalCount;

    /** 成功数 */
    private Integer successCount;

    /** 失败数 */
    private Integer failedCount;

    /** 开始时间 */
    private LocalDateTime startTime;

    /** 结束时间 */
    private LocalDateTime endTime;

    /** 失败原因 */
    private String errorMessage;

    /**
     * 触发来源（ES 全量同步轮次统计用）：{@code switch}-管理端开关 / {@code manual}-手动接口 /
     * {@code startup}-启动自动。为 NULL 表示不是由 ES 全量同步执行器创建的批次。
     */
    private String triggerSource;

    /**
     * 结束方式：{@code completed}-跑完 / {@code stopped}-手动停止 / {@code failed}-连续错误中断 /
     * {@code skipped}-前置条件未满足。
     */
    private String outcome;

    /** 本轮起点商品ID（非 NULL 表示本轮为断点续跑） */
    private Long startLastId;

    /** 本轮终点商品ID */
    private Long endLastId;

    private LocalDateTime createTime;
}
