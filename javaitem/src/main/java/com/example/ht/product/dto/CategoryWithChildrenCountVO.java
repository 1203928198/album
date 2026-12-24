package com.example.ht.product.dto;

import com.example.ht.product.entity.ProductCategory;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class CategoryWithChildrenCountVO extends ProductCategory {
    /**
     * 子分类数量
     */
    private Integer childrenCount;

    /**
     * 商品数量（该分类下的商品总数）
     */
    private Long productCount;
}