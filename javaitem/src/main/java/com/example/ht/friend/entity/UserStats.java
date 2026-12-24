package com.example.ht.friend.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户统计信息实体
 * 
 * @author ht
 * @since 2025-08-29
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("user_stats")
public class UserStats implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 用户ID
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 关注数量
     */
    @TableField("follow_count")
    private Integer followCount;

    /**
     * 粉丝数量
     */
    @TableField("fans_count")
    private Integer fansCount;

    /**
     * 相互关注数量
     */
    @TableField("mutual_follow_count")
    private Integer mutualFollowCount;

    /**
     * 今日关注数量
     */
    @TableField("today_follow_count")
    private Integer todayFollowCount;

    /**
     * 最后关注时间
     */
    @TableField("last_follow_time")
    private LocalDateTime lastFollowTime;

    /**
     * 动态数量
     */
    @TableField("dynamic_count")
    private Integer dynamicCount;

    /**
     * 获赞总数
     */
    @TableField("like_received_count")
    private Integer likeReceivedCount;

    /**
     * 人气基数（配置值，用于和真实访问数合并展示）
     */
    @TableField("base_visit_count")
    private Integer baseVisitCount;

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