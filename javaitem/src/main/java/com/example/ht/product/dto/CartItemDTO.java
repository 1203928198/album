package com.example.ht.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 购物车项DTO
 */
@Data
@Schema(description = "购物车项信息")
public class CartItemDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "购物车项ID")
    private Long id;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "商品ID")
    private Long productId;

    @Schema(description = "商品名称")
    private String productName;

    @Schema(description = "商品图片")
    private String productImage;

    @Schema(description = "商品规格")
    private String productSpec;

    @Schema(description = "商品规格名称")
    private String productSpecName;

    @Schema(description = "商品价格")
    private BigDecimal productPrice;

    @Schema(description = "商品库存")
    private Integer productStock;

    @Schema(description = "数量")
    private Integer quantity;

    @Schema(description = "是否选中")
    private Boolean selected;

    @Schema(description = "创建时间")
    private String createTime;

    @Schema(description = "更新时间")
    private String updateTime;



    @Schema(description = "卖家ID")
    private Long sellerId;

    @Schema(description = "卖家名称")
    private String sellerName;

    @Schema(description = "卖家头像")
    private String sellerAvatarName;

    @Schema(description = "商品状态：0-草稿，1-已发布，2-已下架")
    private Integer productStatus;
}