package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 店铺人气基数调整日志实体
 *
 * @author ht
 * @since 2026-07-11
 */
@Data
@TableName("base_visit_count_adjust_log")
public class BaseVisitCountAdjustLog implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 用户ID（店主）
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 用户名
     */
    @TableField("username")
    private String username;

    /**
     * 当前用户昵称，仅用于管理端展示，不写入日志表。
     */
    @TableField(exist = false)
    private String nickname;

    /**
     * 店主展示名称，优先昵称。
     */
    @TableField(exist = false)
    private String displayName;

    /**
     * 店铺名称
     */
    @TableField("shop_name")
    private String shopName;

    /**
     * 店主头像地址，仅用于管理端展示，不写入日志表。
     */
    @TableField(exist = false)
    private String avatarUrl;

    /**
     * 店主头像文档ID，用于解析头像地址，不写入日志表。
     */
    @TableField(exist = false)
    private Long avatarDocId;

    /**
     * 变更前的值
     */
    @TableField("before_value")
    private Integer beforeValue;

    /**
     * 增减值（正=增加，负=减少）
     */
    @TableField("delta")
    private Integer delta;

    /**
     * 变更后的值
     */
    @TableField("after_value")
    private Integer afterValue;

    /**
     * 操作人ID（管理员）
     */
    @TableField("operator_id")
    private Long operatorId;

    /**
     * 操作人名称
     */
    @TableField("operator_name")
    private String operatorName;

    /**
     * 当前操作人昵称，仅用于管理端展示。
     */
    @TableField(exist = false)
    private String operatorNickname;

    /**
     * 操作人展示名称，优先昵称。
     */
    @TableField(exist = false)
    private String operatorDisplayName;

    /**
     * 备注
     */
    @TableField("remark")
    private String remark;

    /**
     * 创建时间
     */
    @TableField("create_time")
    private LocalDateTime createTime;
}
