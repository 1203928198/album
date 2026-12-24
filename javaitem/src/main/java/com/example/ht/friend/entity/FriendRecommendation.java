package com.example.ht.friend.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 好友推荐实体
 * 
 * @author ht
 * @since 2025-08-29
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("friend_recommendation")
public class FriendRecommendation implements Serializable {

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
     * 推荐的用户ID
     */
    @TableField("recommended_user_id")
    private Long recommendedUserId;

    /**
     * 推荐类型: 1-共同好友, 2-兴趣相似, 3-地理位置, 4-购买行为
     */
    @TableField("recommendation_type")
    private Integer recommendationType;

    /**
     * 推荐分数
     */
    @TableField("score")
    private BigDecimal score;

    /**
     * 推荐理由
     */
    @TableField("reason")
    private String reason;

    /**
     * 共同好友数量
     */
    @TableField("mutual_friends_count")
    private Integer mutualFriendsCount;

    /**
     * 状态: 1-有效, 0-无效
     */
    @TableField("status")
    private Integer status;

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

    // 推荐类型常量
    public static final Integer TYPE_MUTUAL_FRIENDS = 1;
    public static final Integer TYPE_SIMILAR_INTERESTS = 2;
    public static final Integer TYPE_LOCATION = 3;
    public static final Integer TYPE_PURCHASE_BEHAVIOR = 4;

    // 状态常量
    public static final Integer STATUS_ACTIVE = 1;
    public static final Integer STATUS_INACTIVE = 0;
}