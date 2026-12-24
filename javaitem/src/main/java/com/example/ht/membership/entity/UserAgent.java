package com.example.ht.membership.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 代理商信息实体类
 * 记录用户成为代理商的信息
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
@TableName("user_agent")
public class UserAgent implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 状态：禁用 */
    public static final int STATUS_DISABLED = 0;
    /** 状态：启用 */
    public static final int STATUS_ENABLED = 1;

    /**
     * 代理商记录ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 用户ID（关联sys_user.id）
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 代理商套餐ID（关联admin_package_card.id）
     */
    @TableField("agent_package_id")
    private Long agentPackageId;

    /** 代理商等级：1=一级代理商，2=二级代理商 */
    @TableField("agent_level")
    private Integer agentLevel;

    /** 上级代理商用户ID（卡密来源人，NULL表示自行购买无上级） */
    @TableField("parent_agent_user_id")
    private Long parentAgentUserId;

    /**
     * 状态：0-禁用，1-启用
     */
    @TableField("status")
    private Integer status;

    /**
     * 成为代理商时间
     */
    @TableField("become_time")
    private LocalDateTime becomeTime;

    /** 代理商资格过期时间（NULL表示永久） */
    @TableField("expire_time")
    private LocalDateTime expireTime;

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
