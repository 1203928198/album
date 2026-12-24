package com.example.ht.feed.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 动态互动实体
 * 
 * @author ht
 * @since 2025-08-29
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("feed_interaction")
public class FeedInteraction implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 互动ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 动态ID
     */
    @TableField("feed_id")
    private Long feedId;

    /**
     * 互动用户ID
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 互动类型：1-点赞, 2-评论, 3-分享, 4-收藏
     */
    @TableField("interaction_type")
    private Integer interactionType;

    /**
     * 互动内容（评论内容）
     */
    @TableField("content")
    private String content;

    /**
     * 创建时间
     */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    // 互动类型常量
    public static final Integer INTERACTION_TYPE_LIKE = 1;
    public static final Integer INTERACTION_TYPE_COMMENT = 2;
    public static final Integer INTERACTION_TYPE_SHARE = 3;
    public static final Integer INTERACTION_TYPE_FAVORITE = 4;
}