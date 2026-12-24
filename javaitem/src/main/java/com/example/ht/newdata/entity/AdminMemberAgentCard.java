package com.example.ht.newdata.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 会员-代理商卡密关联表
 */
@Data
@TableName("admin_member_agent_card")
public class AdminMemberAgentCard implements Serializable {
    @TableId(type = IdType.AUTO)
    private Integer id;

    /** 会员ID（关联会员表主键） */
    @TableField("member_id")
    private Long memberId;

    /** 关联代理商ID（关联代理商表主键） */
    @TableField("agent_id")
    private Long agentId;

    /** 卡密数量 */
    @TableField("card_count")
    private Integer cardCount;

    /** 记录创建时间 */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 记录最后修改时间 */
    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}