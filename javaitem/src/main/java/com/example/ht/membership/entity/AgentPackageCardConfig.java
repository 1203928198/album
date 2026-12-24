package com.example.ht.membership.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 代理商套餐卡密配置实体类
 * 配置每个代理商套餐包含的各类型会员卡密数量
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
@TableName("agent_package_card_config")
public class AgentPackageCardConfig implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 配置ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 代理商套餐ID（关联admin_package_card.id）
     */
    @TableField("agent_package_id")
    private Long agentPackageId;

    /**
     * 会员套餐ID（关联admin_package.id）
     */
    @TableField("membership_package_id")
    private Long membershipPackageId;

    /**
     * 卡密数量
     */
    @TableField("card_count")
    private Integer cardCount;

    /**
     * 卡密类型：1=会员卡密，2=代理商卡密
     */
    @TableField("card_type")
    private Integer cardType;

    /**
     * 目标代理商套餐ID（card_type=2时指向admin_package_card.id）
     */
    @TableField("target_agent_package_id")
    private Long targetAgentPackageId;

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
