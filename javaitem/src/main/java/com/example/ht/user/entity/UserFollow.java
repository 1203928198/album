package com.example.ht.user.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户关注关系实体
 *
 * @author ht
 * @since 2025-08-29
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("user_follow")
public class UserFollow implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 关注者用户ID
     */
    @TableField("follower_id")
    private Long followerId;

    /**
     * 被关注者用户ID
     */
    @TableField("followee_id")
    private Long followeeId;

    /**
     * 被关注者用户ID（历史列 following_id，兼容旧结构）
     */
    @TableField("following_id")
    private Long followingId;

    /**
     * 互相关注标志：1-互相关注，0-单向关注
     */
    @TableField("is_mutual")
    private Integer isMutual;

    /**
     * 备注名称
     */
    @TableField("remark")
    private String remark;

    /**
     * 关注状态: 1-正常关注, 0-已取消
     */
    @TableField("status")
    private Integer status;

    /**
     * 关注时间
     */
    @TableField("follow_time")
    private LocalDateTime followTime;

    /**
     * 取消关注时间
     */
    @TableField("unfollow_time")
    private LocalDateTime unfollowTime;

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

    // 常量定义
    public static final Integer STATUS_ACTIVE = 1;
    public static final Integer STATUS_INACTIVE = 0;

    // 兼容性方法：followingId 与 followeeId 同步
    public Long getFollowingId() {
        return this.followingId != null ? this.followingId : this.followeeId;
    }

    public void setFollowingId(Long followingId) {
        this.followeeId = followingId;
        this.followingId = followingId;
    }

    public void setFolloweeId(Long followeeId) {
        this.followeeId = followeeId;
        this.followingId = followeeId;
    }
}
