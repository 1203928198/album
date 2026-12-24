package com.example.ht.shop.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(name = "ShopHeaderDTO", description = "店铺首屏轻量头部数据")
public class ShopHeaderDTO {
    @Schema(description = "店铺ID")
    private Long shopId;
    @Schema(description = "店主用户ID")
    private Long ownerUserId;
    @Schema(description = "店铺名称")
    private String shopName;
    @Schema(description = "店铺个性签名")
    private String shopDesc;
    @Schema(description = "店铺Logo")
    private String shopLogo;
    @Schema(description = "店主昵称")
    private String ownerNickname;
    @Schema(description = "店主头像")
    private String ownerAvatar;
    @Schema(description = "店铺链接后缀")
    private String shopLink;
    @Schema(description = "店铺主题")
    private String theme;
    @Schema(description = "背景原图地址")
    private String backgroundUrl;
    @Schema(description = "背景图720宽缩略图地址")
    private String backgroundThumbnailUrl;
    @Schema(description = "背景图文档ID")
    private Long backgroundDocId;
}
