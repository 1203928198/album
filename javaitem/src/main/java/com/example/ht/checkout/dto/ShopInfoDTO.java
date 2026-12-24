package com.example.ht.checkout.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 商家信息DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "商家信息")
public class ShopInfoDTO {
    
    @Schema(description = "商家用户ID")
    private Long shopUserId;
    
    @Schema(description = "商家昵称")
    private String nickname;
    
    @Schema(description = "头像链接")
    private String avatarUrl;
}
