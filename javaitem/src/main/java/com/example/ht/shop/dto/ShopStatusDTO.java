package com.example.ht.shop.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 店铺状态更新DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
@Schema(name = "ShopStatusDTO", description = "店铺状态更新")
public class ShopStatusDTO {
    
    @Schema(description = "店铺状态：0-关闭，1-营业中", example = "1")
    private Integer status;
}