package com.example.ht.storage.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户自动清理配置
 */
@Data
@TableName("storage_auto_cleanup_config")
public class StorageAutoCleanupConfig implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 用户ID */
    @TableField("user_id")
    private Long userId;

    /** 是否启用自动清理 */
    @TableField("enabled")
    private Boolean enabled;

    /** 清理间隔(天) */
    @TableField("cleanup_interval_days")
    private Integer cleanupIntervalDays;

    /** 保留近几个月的图文 */
    @TableField("retain_months")
    private Integer retainMonths;

    /** 定时清理类别JSON数组(orphan/duplicate/has_video/upstream_delisted/no_view)，空=旧逻辑仅按月清理图文 */
    @TableField("cleanup_categories")
    private String cleanupCategories;

    /** 近N个月无浏览类别阈值 */
    @TableField("no_view_months")
    private Integer noViewMonths;

    /** 排除的商品ID列表(JSON字符串) */
    @TableField("exclude_product_ids")
    private String excludeProductIds;

    /** 上次自动清理时间 */
    @TableField("last_cleanup_time")
    private LocalDateTime lastCleanupTime;

    /** 创建时间 */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
