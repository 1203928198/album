package com.example.ht.membership.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 套餐权益关联实体类
 * 用于配置每个套餐包含哪些权益
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
@TableName("membership_package_benefit")
public class MembershipPackageBenefit implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 关联ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 套餐ID（关联admin_package.id）
     */
    @TableField("package_id")
    private Long packageId;

    /**
     * 权益ID（关联membership_benefit_define.id）
     */
    @TableField("benefit_id")
    private Long benefitId;

    /**
     * 是否启用：0-否，1-是
     */
    @TableField("is_enabled")
    private Integer isEnabled;

    /**
     * 权益值（如空间大小具体值：300G/1T/无限）
     */
    @TableField("benefit_value")
    private String benefitValue;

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
