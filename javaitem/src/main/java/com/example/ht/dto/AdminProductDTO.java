package com.example.ht.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 管理后台商品信息DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class AdminProductDTO {

    /**
     * 商品ID
     */
    private Long id;

    /**
     * 商品名称
     */
    private String name;

    /**
     * 商品描述
     */
    private String description;

    /**
     * 商品图片列表（JSON格式）
     */
    private String imageList;

    /**
     * 售价
     */
    private BigDecimal price;

    /**
     * 库存
     */
    private Integer inventory;

    /**
     * 商品状态：0-草稿，1-已发布，2-已下架
     */
    private Integer status;

    /**
     * 状态文本
     */
    private String statusText;

    /**
     * 创建者ID
     */
    private Long createUserId;

    /**
     * 创建者昵称
     */
    private String createUserNickname;

    /**
     * 标签分类列表（JSON格式）
     */
    private String categoryList;

    /**
     * 条形码
     */
    private String barcode;

    /**
     * 货号
     */
    private String productCode;

    /**
     * 重量（kg）
     */
    private BigDecimal weight;

    /**
     * 创建时间
     */
    private String createTime;

    /**
     * 更新时间
     */
    private String updateTime;
}