package com.example.ht.feed.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 动态统计实体
 * 
 * @author ht
 * @since 2025-08-29
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("feed_statistics")
public class FeedStatistics implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 用户ID
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 统计日期
     */
    @TableField("stat_date")
    private LocalDate statDate;

    /**
     * 发布动态数
     */
    @TableField("publish_count")
    private Integer publishCount;

    /**
     * 商品上架数
     */
    @TableField("product_publish_count")
    private Integer productPublishCount;

    /**
     * 商品购买数
     */
    @TableField("product_purchase_count")
    private Integer productPurchaseCount;

    /**
     * 关注数
     */
    @TableField("follow_count")
    private Integer followCount;

    /**
     * 获得点赞数
     */
    @TableField("like_received_count")
    private Integer likeReceivedCount;

    /**
     * 获得评论数
     */
    @TableField("comment_received_count")
    private Integer commentReceivedCount;

    /**
     * 获得浏览数
     */
    @TableField("view_received_count")
    private Integer viewReceivedCount;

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
}