package com.example.ht.membership.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 返佣配置实体类
 * 配置每个会员套餐的返佣比例
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
@TableName("commission_config")
public class CommissionConfig implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 状态：禁用 */
    public static final int STATUS_DISABLED = 0;
    /** 状态：启用 */
    public static final int STATUS_ENABLED = 1;

    /** 配置类型：会员套餐 */
    public static final int CONFIG_TYPE_MEMBER = 1;
    /** 配置类型：代理商套餐 */
    public static final int CONFIG_TYPE_AGENT = 2;

    /**
     * 配置ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 套餐ID（会员关联admin_package.id，代理商关联admin_package_card.id）
     */
    @TableField("package_id")
    private Long packageId;

    /**
     * 配置类型：1=会员套餐, 2=代理商套餐
     */
    @TableField("config_type")
    private Integer configType;

    /**
     * 返佣比例（百分比，如10.00表示10%）
     */
    @TableField("commission_rate")
    private BigDecimal commissionRate;

    /**
     * 状态：0-禁用，1-启用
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
