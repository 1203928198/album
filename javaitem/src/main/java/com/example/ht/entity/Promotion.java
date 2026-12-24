package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 促销活动实体类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
@TableName("promotion")
public class Promotion {

    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 促销名称
     */
    @TableField("name")
    private String name;

    /**
     * 促销类型：1-满减，2-折扣，3-买N送M，4-限时秒杀
     */
    @TableField("type")
    private Integer type;

    /**
     * 促销状态：0-未开始，1-进行中，2-已结束，3-已取消
     */
    @TableField("status")
    private Integer status;

    /**
     * 开始时间
     */
    @TableField("start_time")
    private LocalDateTime startTime;

    /**
     * 结束时间
     */
    @TableField("end_time")
    private LocalDateTime endTime;

    /**
     * 条件参数（JSON格式）
     * 满减：{"minAmount": 100}
     * 折扣：{"discount": 0.8}
     * 买N送M：{"buyCount": 3, "giveCount": 1}
     * 秒杀：{"originalPrice": 100, "seckillPrice": 50, "seckillStock": 10}
     */
    @TableField("condition_params")
    private String conditionParams;

    /**
     * 优惠参数（JSON格式）
     * 满减：{"reduceAmount": 20}
     * 折扣：{"discountPrice": 80}
     */
    @TableField("benefit_params")
    private String benefitParams;

    /**
     * 适用商品范围：1-全部商品，2-指定分类，3-指定商品
     */
    @TableField("product_scope")
    private Integer productScope;

    /**
     * 适用商品列表（JSON格式，商品ID数组）
     */
    @TableField("product_ids")
    private String productIds;

    /**
     * 适用分类列表（JSON格式，分类ID数组）
     */
    @TableField("category_ids")
    private String categoryIds;

    /**
     * 参与次数限制：0-不限制，其他数字表示限制次数
     */
    @TableField("usage_limit")
    private Integer usageLimit;

    /**
     * 每用户使用次数限制：0-不限制
     */
    @TableField("user_usage_limit")
    private Integer userUsageLimit;

    /**
     * 是否与其他优惠叠加：0-否，1-是
     */
    @TableField("stackable")
    private Integer stackable;

    /**
     * 优先级：数字越大优先级越高
     */
    @TableField("priority")
    private Integer priority;

    /**
     * 创建时间
     */
    @TableField("create_time")
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    @TableField("update_time")
    private LocalDateTime updateTime;

    /**
     * 创建人
     */
    @TableField("created_by")
    private Long createdBy;

    /**
     * 备注
     */
    @TableField("remark")
    private String remark;

    /**
     * 是否删除：0-否，1-是
     */
    @TableField("deleted")
    private Integer deleted;
}