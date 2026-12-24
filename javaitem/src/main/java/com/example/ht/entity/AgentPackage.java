package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 代理商套餐实体
 *
 * @author ht
 * @since 2025-01-01
 */
@Data
@TableName("agent_package")
public class AgentPackage implements Serializable {
    private static final long serialVersionUID = 1L;

    public static final int STATUS_DISABLED = 0;
    public static final int STATUS_ENABLED = 1;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 套餐名称
     */
    @TableField("package_name")
    private String packageName;

    /**
     * 套餐价格
     */
    @TableField("price")
    private BigDecimal price;

    /**
     * 批发折扣（0-1之间的小数，0.9表示9折）
     */
    @TableField("discount")
    private BigDecimal discount;

    /**
     * 包含的会员套餐ID列表（JSON数组）
     */
    @TableField("membership_ids")
    private String membershipIds;

    /**
     * 会员套餐对应的卡密数量（JSON对象）
     * 格式：{"1": 10, "2": 20}
     */
    @TableField("membership_cards")
    private String membershipCards;

    /**
     * 套餐描述
     */
    @TableField("description")
    private String description;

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

    /**
     * 逻辑删除：0=未删除，1=已删除
     */
    @TableLogic
    @TableField("deleted")
    private Integer deleted;
}
