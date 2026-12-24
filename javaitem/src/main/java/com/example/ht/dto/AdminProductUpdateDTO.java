package com.example.ht.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;

/**
 * 管理后台商品更新DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class AdminProductUpdateDTO {

    /**
     * 商品ID
     */
    @NotNull(message = "商品ID不能为空")
    private Long productId;

    /**
     * 商品状态：0-草稿，1-已发布，2-已下架
     */
    private Integer status;

    /**
     * 操作原因
     */
    private String reason;

    /**
     * 商品分类字符串
     */
    private String category;
    /**
     * 商品名称
     */
    private String name;
    /**
     * 商品价格
     */
    private BigDecimal price;
    /**
     * 商品存库
     */
    private Integer inventory;
    /**
     * 商品图
     */
    private String imageData;
    /**
     * 商品详情图
     */
    private String detailData;
    /**
     * 商品描述
     */
    private String description;
}