package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 返佣公告实体
 *
 * @author ht
 * @since 2025-12-01
 */
@Data
@TableName("referral_announcement")
public class ReferralAnnouncement implements Serializable {
    private static final long serialVersionUID = 1L;

    // 公告类型常量
    public static final int TYPE_SYSTEM = 1;
    public static final int TYPE_RULE = 2;

    // 状态常量
    public static final int STATUS_DISABLED = 0;
    public static final int STATUS_ENABLED = 1;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 公告标题
     */
    @TableField("title")
    private String title;

    /**
     * 公告内容
     */
    @TableField("content")
    private String content;

    /**
     * 公告类型：1=系统公告，2=规则说明
     */
    @TableField("announcement_type")
    private Integer announcementType;

    /**
     * 排序
     */
    @TableField("sort_order")
    private Integer sortOrder;

    /**
     * 状态：0=禁用，1=启用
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
}
