package com.example.ht.publicapi.dto;

import com.example.ht.product.dto.ProductRequest;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 公开商品详情 DTO（H5 短链匿名访问用）
 *
 * <p>相比 {@link com.example.ht.product.dto.ProductDetailDTO}：</p>
 * <ul>
 *   <li>剔除 createUserId（用户ID不暴露给游客）</li>
 *   <li>剔除 viewer（可见性配置内部用）</li>
 *   <li>剔除 hideDescPrice / autoFillPrice / hideContact 等商家配置项</li>
 *   <li>剔除 priceMarkupType / priceMarkupRatio / priceMarkupFixed / priceRule（加价规则内部用）</li>
 * </ul>
 */
@Data
@Schema(name = "PublicProductDetailDTO", description = "公开商品详情返回（匿名/H5 短链）")
public class PublicProductDetailDTO {
    @Schema(description = "商品ID")
    private Long id;
    @Schema(description = "商品名称")
    private String name;
    @Schema(description = "商品描述")
    private String description;
    @Schema(description = "商品图片列表")
    private List<String> imageList;
    @Schema(description = "商品详情图列表")
    private List<String> detailList;
    @Schema(description = "分类列表")
    private List<Map<String, Object>> categoryList;
    @Schema(description = "货源列表")
    private List<Map<String, Object>> sourceList;
    @Schema(description = "条形码")
    private String barcode;
    @Schema(description = "货号")
    private String productCode;
    private String searchCode;
    @Schema(description = "发货方式")
    private String deliveryMethod;
    @Schema(description = "固定价")
    private BigDecimal fixedPrice;
    @Schema(description = "是否展示购买/购物车，按店主视角计算，访客直接复用")
    private Boolean purchaseActionsVisible;
    @Schema(description = "价格信息")
    private ProductRequest.PriceInfo price;
    @Schema(description = "价格信息1")
    private ProductRequest.PriceInfo price1;
    @Schema(description = "价格信息2")
    private ProductRequest.PriceInfo price2;
    @Schema(description = "价格信息3")
    private ProductRequest.PriceInfo price3;
    @Schema(description = "价格信息4")
    private ProductRequest.PriceInfo price4;
    @Schema(description = "价格区间类型")
    private String priceRangeType;
    @Schema(description = "库存")
    private Integer inventory;
    @Schema(description = "重量")
    private BigDecimal weight;
    @Schema(description = "备注信息")
    private ProductRequest.RemarkInfo remark;
    @Schema(description = "规格列表")
    private List<ProductRequest.SpecInfo> specList;
    @Schema(description = "规格详情列表")
    private List<ProductRequest.SpecDetailInfo> specDetailList;
    @Schema(description = "商品状态")
    private Integer status;
    @Schema(description = "创建时间")
    private LocalDateTime createTime;
    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
    @Schema(description = "图片 docId 列表")
    private List<Long> imageDocIds;
    @Schema(description = "详情图 docId 列表")
    private List<Long> detailDocIds;
    @Schema(description = "店铺名称")
    private String shopName;
    @Schema(description = "店铺Logo URL")
    private String shopLogo;
    @Schema(description = "店铺链接后缀")
    private String shopLink;
    @Schema(description = "店主昵称（公开展示用）")
    private String ownerNickname;
    @Schema(description = "店主头像 URL（公开展示用）")
    private String ownerAvatar;
}
