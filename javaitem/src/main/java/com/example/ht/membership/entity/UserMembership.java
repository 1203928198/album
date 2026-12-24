package com.example.ht.membership.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户会员记录实体类
 * 记录用户的会员开通历史
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
@TableName("user_membership")
public class UserMembership implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 开通来源：微信支付 */
    public static final int SOURCE_TYPE_WECHAT_PAY = 1;
    /** 开通来源：卡密激活 */
    public static final int SOURCE_TYPE_CARD_ACTIVATE = 2;

    /** 状态：已过期 */
    public static final int STATUS_EXPIRED = 0;
    /** 状态：生效中 */
    public static final int STATUS_ACTIVE = 1;

    /**
     * 记录ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 用户ID
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 套餐ID（关联admin_package.id）
     */
    @TableField("package_id")
    private Long packageId;

    /**
     * 开通来源：1-微信支付，2-卡密激活
     */
    @TableField("source_type")
    private Integer sourceType;

    /**
     * 来源ID（订单号或卡密号）
     */
    @TableField("source_id")
    private String sourceId;

    /**
     * 会员开始时间
     */
    @TableField("start_time")
    private LocalDateTime startTime;

    /**
     * 会员结束时间
     */
    @TableField("end_time")
    private LocalDateTime endTime;

    /**
     * 状态：0-已过期，1-生效中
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
