package com.example.ht.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "按卖家分组的购物车信息")
public class SellerCartGroupDTO {

    @Schema(description = "卖家ID")
    private Long sellerId;

    @Schema(description = "卖家名称")
    private String sellerName;

    @Schema(description = "卖家头像")
    private String sellerAvatarName;

    @Schema(description = "该卖家的购物车项列表")
    private List<CartItemDTO> items;
}