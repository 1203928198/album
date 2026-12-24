package com.example.ht.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 商品搜索结果DTO
 *
 * @author ht
 * @since 2024-01-01
 */
@Data
@Schema(description = "商品搜索结果")
public class ProductSearchResultDTO {

    private String avatarName;  // 添加卖家头像字段
    
    @Schema(description = "商品ID", example = "1001")
    private Long id;
    
    @Schema(description = "商品名称", example = "iPhone 15 Pro")
    private String name;
    
    @Schema(description = "商品描述", example = "苹果最新旗舰手机")
    private String description;
    
    @Schema(description = "商品价格", example = "8999.00")
    private BigDecimal price;

    @Schema(description = "当前用户可见的展示价格", example = "8999.00")
    private String displayPrice;

    @Schema(description = "展示价格数值，用于排序", example = "8999.00")
    private BigDecimal displayPriceNum;

    @Schema(description = "展示价格标签", example = "批发价")
    private String displayPriceLabel;
    
    @Schema(description = "固定价格", example = "8999.00")
    private BigDecimal fixedPrice;
    
    @Schema(description = "价格类型", example = "1")
    private Integer priceType;
    
    @Schema(description = "商品图片列表")
    private List<String> imageList;
    
    @Schema(description = "商品首图", example = "https://example.com/image1.jpg")
    private String mainImage;
    
    @Schema(description = "分类列表")
    private List<String> categoryList;
    
    @Schema(description = "库存数量", example = "100")
    private Integer inventory;
    
    @Schema(description = "商品条码", example = "1234567890123")
    private String barcode;
    
    @Schema(description = "商品编码", example = "PROD001")
    private String productCode;
    private String searchCode;
    
    @Schema(description = "可见性", example = "PUBLIC")
    private String viewer;
    
    @Schema(description = "商品状态", example = "1")
    private Integer status;
    
    @Schema(description = "创建时间", example = "2024-01-01 10:00:00")
    private String createTime;
    
    @Schema(description = "更新时间", example = "2024-01-01 12:00:00")  
    private String updateTime;
    
    @Schema(description = "卖家ID", example = "1001")
    private Long sellerId;

    @Schema(description = "来源用户ID", example = "1001")
    private String sourceUserId;
    
    @Schema(description = "卖家昵称", example = "商家小李")
    private String sellerNickname;
    
    @Schema(description = "地区", example = "北京")
    private String region;
    
    @Schema(description = "匹配度评分(搜索相关性)", example = "0.95")
    private Double relevanceScore;
}
