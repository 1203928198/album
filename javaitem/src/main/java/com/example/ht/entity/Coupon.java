package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 优惠券实体类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
@TableName("coupon")
public class Coupon {

    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 优惠券名称
     */
    @TableField("name")
    private String name;

    /**
     * 优惠券类型：1-满减券，2-折扣券，3-免费券
     */
    @TableField("type")
    private Integer type;

    /**
     * 优惠券状态：0-未发布，1-已发布，2-已停用
     */
    @TableField("status")
    private Integer status;

    /**
     * 发放总数量
     */
    @TableField("total_count")
    private Integer totalCount;

    /**
     * 已发放数量
     */
    @TableField("issued_count")
    private Integer issuedCount;

    /**
     * 已使用数量
     */
    @TableField("used_count")
    private Integer usedCount;

    /**
     * 面值/优惠金额
     */
    @TableField("discount_amount")
    private BigDecimal discountAmount;

    /**
     * 折扣比例（百分制，如80表示8折）
     */
    @TableField("discount_percent")
    private BigDecimal discountPercent;

    /**
     * 使用门槛（满多少可用）
     */
    @TableField("min_amount")
    private BigDecimal minAmount;

    /**
     * 有效期开始时间
     */
    @TableField("valid_start_time")
    private LocalDateTime validStartTime;

    /**
     * 有效期结束时间
     */
    @TableField("valid_end_time")
    private LocalDateTime validEndTime;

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
     * 每人限领数量：0-不限制
     */
    @TableField("per_user_limit")
    private Integer perUserLimit;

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