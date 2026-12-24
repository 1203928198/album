package com.example.ht.product.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 商品分类实体
 *
 * @author ht
 * @since 2024-01-01
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("product_category")
public class ProductCategory implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 父分类ID，0表示一级分类
     */
    private Long parentId;

    /**
     * 关联的全部父分类ID，逗号分隔；首个与 parentId 一致（主父）
     */
    private String parentIds;

    /**
     * 分类名称
     */
    private String categoryName;

    /**
     * 分类图标
     */
    private String categoryIcon;

    /**
     * 排序
     */
    private Integer sortOrder;

    /**
     * 分类级别：1-一级分类，2-二级分类
     */
    private Integer level;

    /**
     * 状态：0-禁用，1-启用
     */
    private Integer status;

    /**
     * 创建时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    // 添加树形结构需要的字段
    @TableField(exist = false)
    private List<ProductCategory> children;

    // 添加关联的商品列表字段
    @TableField(exist = false)
    private List<Product> products;

    // 关联商品ID列表，用于编辑页提交时保留未加载商品的绑定关系
    @TableField(exist = false)
    private List<Long> productIds;

    // 关联商品总数
    @TableField(exist = false)
    private Long productCount;

    // 添加getter和setter方法
    public List<ProductCategory> getChildren() {
        if (children == null) {
            children = new ArrayList<>();
        }
        return children;
    }

    public void setChildren(List<ProductCategory> children) {
        this.children = children;
    }

    public List<Product> getProducts() {
        if (products == null) {
            products = new ArrayList<>();
        }
        return products;
    }

    public void setProducts(List<Product> products) {
        this.products = products;
    }
}
