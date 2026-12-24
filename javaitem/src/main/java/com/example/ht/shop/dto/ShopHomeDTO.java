package com.example.ht.shop.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(name = "ShopHomeDTO", description = "店铺主页返回")
public class ShopHomeDTO {
    @Schema(description = "店铺ID")
    private Long shopId;
    @Schema(description = "店铺名称")
    private String shopName;
    @Schema(description = "Logo URL")
    private String shopLogo;
    @Schema(description = "简介")
    private String shopDesc;
    @Schema(description = "营业状态 1/0")
    private Integer status;
    @Schema(description = "Banner 图列表")
    private List<String> banner;
    @Schema(description = "Banner 图 docId 列表")
    private List<Long> bannerDocIds;
    @Schema(description = "主题")
    private String theme;
    @Schema(description = "商品排序：created=按发布时间 / updated=按更新时间")
    private String productSort;
    @Schema(description = "店铺小程序码URL")
    private String shopQrCode;
    @Schema(description = "店铺链接后缀")
    private String shopLink;
    @Schema(description = "相册链接浏览器标题")
    private String linkTitle;
    @Schema(description = "相册链接浏览器图标")
    private String linkIcon;
    @Schema(description = "相册链接关键词")
    private String linkKeywords;
    @Schema(description = "相册链接描述")
    private String linkDescription;
    @Schema(description = "推荐商品TopN")
    private List<ShopRecommendProductDTO> productsTopN;
    // 差异字段（仅“我的店铺”返回）
    @Schema(description = "是否展示管理入口，仅本人店铺返回")
    private Boolean canManage;
    @Schema(description = "是否允许修改基础信息/装修，仅本人店铺返回")
    private Boolean allowUpdate;
    @Schema(description = "是否允许营业/关闭，仅本人店铺返回")
    private Boolean allowToggleStatus;

    @Schema(description = "相册可见性：0=所有人可见，1=密码访问")
    private Integer albumVisibility;
    @Schema(description = "是否需要密码才能查看相册")
    private Boolean needPassword;
    @Schema(description = "店铺全部未删除商品总数（含下架）")
    private Integer totalDynamicCount;
    @Schema(description = "店铺今日上新数量")
    private Integer todayDynamicCount;
    @Schema(description = "店铺访问总次数")
    private Long shopVisitCount;
}

