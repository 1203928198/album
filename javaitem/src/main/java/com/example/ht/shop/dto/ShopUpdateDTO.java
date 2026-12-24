package com.example.ht.shop.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "店铺更新请求")
public class ShopUpdateDTO {

    @Schema(description = "店铺名称")
    private String shopName;

    @Schema(description = "店铺Logo")
    private String shopLogo;

    @Schema(description = "店铺Logo docId")
    private Long shopLogoDocId;

    @Schema(description = "店铺描述")
    private String shopDesc;

    @Schema(description = "店铺链接后缀")
    private String shopLink;

    @Schema(description = "相册链接浏览器标题")
    private String linkTitle;

    @Schema(description = "相册链接浏览器图标")
    private String linkIcon;

    @Schema(description = "相册链接关键词，最多100个字符")
    private String linkKeywords;

    @Schema(description = "相册链接描述，最多200个字符")
    private String linkDescription;

    @Schema(description = "自定义域名，空字符串表示解绑")
    private String customDomain;

    @Schema(description = "自定义域名协议：http/https")
    private String customDomainProtocol;

    @Schema(description = "自定义域名HTTPS证书文件docId")
    private Long customDomainCertDocId;

    @Schema(description = "自定义域名HTTPS私钥文件docId")
    private Long customDomainPrivateKeyDocId;

    @Schema(description = "店铺二维码 docId")
    private Long shopQrCodeDocId;

    @Schema(description = "Banner图片列表")
    private List<String> banner;

    @Schema(description = "Banner图片 docId 列表")
    private List<Long> bannerDocIds;

    @Schema(description = "主题")
    private String theme;

    @Schema(description = "商品排序：created=按发布时间 / updated=按更新时间")
    private String productSort;

    @Schema(description = "推荐商品ID列表")
    private List<Long> recommendProductIds;

    @Schema(description = "是否解绑自定义域名（true表示解绑）", hidden = true)
    private Boolean unbindDomain = false;
}
