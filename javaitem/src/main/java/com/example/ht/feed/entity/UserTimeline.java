package com.example.ht.feed.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户时间线实体
 * 
 * @author ht
 * @since 2025-08-29
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("user_timeline")
public class UserTimeline implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 时间线ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 用户ID
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 动态ID
     */
    @TableField("feed_id")
    private Long feedId;

    /**
     * 动态发布者ID
     */
    @TableField("feed_user_id")
    private Long feedUserId;

    /**
     * 动态类型
     */
    @TableField("feed_type")
    private Integer feedType;

    /**
     * 时间线类型：1-关注动态, 2-推荐动态, 3-热门动态
     */
    @TableField("timeline_type")
    private Integer timelineType;

    /**
     * 推荐分数
     */
    @TableField("score")
    private BigDecimal score;

    /**
     * 是否已读：0-未读, 1-已读
     */
    @TableField("is_read")
    private Integer isRead;

    /**
     * 创建时间
     */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    // 时间线类型常量
    public static final Integer TIMELINE_TYPE_FOLLOWING = 1;
    public static final Integer TIMELINE_TYPE_RECOMMEND = 2;
    public static final Integer TIMELINE_TYPE_HOT = 3;

    // 已读状态常量
    public static final Integer READ_STATUS_UNREAD = 0;
    public static final Integer READ_STATUS_READ = 1;
}