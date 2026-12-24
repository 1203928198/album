package com.example.ht.product.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 商品同步任务实体
 *
 * @author ysg
 * @date 2025-11-30
 */
@Data
@TableName("product_sync_task")
public class ProductSyncTask {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 任务编号
     */
    @TableField("task_no")
    private String taskNo;

    /**
     * 用户ID
     */
//    @TableField("user_id")
    @TableField("create_user_id")
    private Long userId;

    /**
     * 来源类型: taobao, pinduoduo, 1688, generic
     */
    @TableField("source_type")
    private String sourceType;

    /**
     * 来源URL
     */
    @TableField("source_url")
    private String sourceUrl;

//    /**
//     * 总数量
//     */
//    @TableField("total_count")
//    private Integer totalCount;
//
//    /**
//     * 成功数量
//     */
//    @TableField("success_count")
//    private Integer successCount;
//
//    /**
//     * 失败数量
//     */
//    @TableField("failed_count")
//    private Integer failedCount;

    /**
     * 状态: 0-待处理, 1-处理中, 2-成功, 3-部分失败, 4-失败
     */
    @TableField("status")
    private Integer status;

    /**
     * 加价策略: fixed_10, percent_20, range_10_50
     */
//    @TableField("price_strategy")
//    private String priceStrategy;

    /**
     * 错误信息
     */
    @TableField("error_message")
    private String errorMessage;

    /**
     * 创建时间
     */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;


    /**
     * 总数量（计算字段，不持久化）
     */
    @TableField(exist = false)
    private Integer totalCount;

    /**
     * 成功数量（计算字段，不持久化）
     */
    @TableField(exist = false)
    private Integer successCount;

    /**
     * 失败数量（计算字段，不持久化）
     */
    @TableField(exist = false)
    private Integer failedCount;

    /**
     * 价格策略（计算字段，不持久化）
     */
    @TableField(exist = false)
    private String priceStrategy;
}
