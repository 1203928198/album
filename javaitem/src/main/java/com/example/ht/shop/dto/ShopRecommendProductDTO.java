package com.example.ht.shop.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 店铺推荐商品DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
@Schema(name = "ShopRecommendProductDTO", description = "店铺推荐商品")
public class ShopRecommendProductDTO {
    
    @Schema(description = "商品ID")
    private Long productId;
    
    @Schema(description = "商品名称")
    private String productName;
    
    @Schema(description = "商品主图")
    private String productImage;
    
    @Schema(description = "商品价格")
    private BigDecimal price;
    
    @Schema(description = "库存数量")
    private Integer inventory;
    
    @Schema(description = "商品状态：1-上架，0-下架")
    private Integer status;
    
    @Schema(description = "排序权重")
    private Integer sort;
}