package com.example.ht.product.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 商品来源用户ID映射实体（供应商追溯新增数据源）
 * 对应表：sys_product_source_user
 *
 * @author ht
 * @since 2026-08-18
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("sys_product_source_user")
public class ProductSourceUser implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 商品ID（对应 sys_product.id）
     */
    @TableField("product_id")
    private Long productId;

    /**
     * 用户ID（商品所属用户，对应 sys_product.create_user_id）
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 来源用户信息 JSON 数组字符串（示例：[{"id":"1171","nickname":"小然123"}]，
     * id 为被转存商品的创建用户ID）
     */
    @TableField("source_user_id")
    private String sourceUserId;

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
}
