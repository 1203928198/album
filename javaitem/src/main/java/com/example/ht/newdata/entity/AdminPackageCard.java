package com.example.ht.newdata.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 代理商套餐表（套餐卡密关联表）
 *
 * @author BlackJack
 * @date 2026-01-12
 * @update BlackJack 2026-01-12 增加 discountRate, sortOrder, deleted 字段
 */
@Data
@TableName("admin_package_card")
public class AdminPackageCard implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 状态：禁用 */
    public static final int STATUS_DISABLED = 0;
    /** 状态：启用 */
    public static final int STATUS_ENABLED = 1;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 套餐名称 */
    @TableField("package_name")
    private String packageName;

    /** 套餐价格（精确到分） */
    @TableField("package_price")
    private BigDecimal packagePrice;

    /** 批发折扣率（如0.85表示8.5折） */
    @TableField("discount_rate")
    private BigDecimal discountRate;

    /** 包含卡密数量（关联会员套餐表的卡密数量总和） */
    @TableField("card_count")
    private Integer cardCount;

    /** 套餐描述 */
    @TableField("description")
    private String description;

    /** 排序 */
    @TableField("sort_order")
    private Integer sortOrder;

    /** 套餐状态（1=启用，0=禁用） */
    @TableField("status")
    private Integer status;

    /** 代理商等级：1=一级代理商，2=二级代理商 */
    @TableField("agent_level")
    private Integer agentLevel;

    /** 活动价（为NULL时无活动价） */
    @TableField("activity_price")
    private BigDecimal activityPrice;

    /** 时长类型：1=天，2=月，3=年 */
    @TableField("duration_type")
    private Integer durationType;

    /** 时长数值（如：30天、6个月、1年） */
    @TableField("duration_value")
    private Integer durationValue;

    /** 活动开始时间 */
    @TableField("activity_start_time")
    private LocalDateTime activityStartTime;

    /** 活动结束时间 */
    @TableField("activity_end_time")
    private LocalDateTime activityEndTime;

    /** 套餐图片URL */
    @TableField("package_image")
    private String packageImage;

    /** 返佣比例（百分比，如10.00=10%） */
    @TableField("rebate_ratio")
    private BigDecimal rebateRatio;

    /** 预计返佣金额 */
    @TableField("estimated_rebate")
    private BigDecimal estimatedRebate;

    /** 记录创建时间 */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 记录最后修改时间 */
    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 逻辑删除：0-未删除，1-已删除 */
    @TableLogic
    @TableField("deleted")
    private Integer deleted;

    /**
     * 微信虚拟支付道具id,唯一
     */
    @TableField("mp_product_id")
    private String mpProductId;
}