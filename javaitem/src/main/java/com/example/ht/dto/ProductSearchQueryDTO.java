package com.example.ht.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.Min;
import javax.validation.constraints.Size;

/**
 * 商品搜索请求DTO
 *
 * @author ht
 * @since 2024-01-01
 */
@Data
@Schema(description = "商品搜索请求")
public class ProductSearchQueryDTO {
    
    @Schema(description = "搜索关键词", example = "手机")
    @Size(max = 100, message = "搜索关键词不能超过100个字符")
    private String keyword;
    private Boolean hasVideo;
    private Integer minImages;
    private Integer maxImages;
    private Boolean hasPriceText;
    private Boolean textOnly;
    
    @Schema(description = "分类筛选", example = "电子产品")
    private String category;
    
    @Schema(description = "最低价格", example = "10.00")
    private String minPrice;
    
    @Schema(description = "最高价格", example = "999.99")
    private String maxPrice;
    
    @Schema(description = "排序字段", allowableValues = {"create_time", "update_time", "price", "name"}, example = "create_time")
    private String sortField = "create_time";
    
    @Schema(description = "排序方向", allowableValues = {"asc", "desc"}, example = "desc")
    private String sortDirection = "desc";
    
    @Schema(description = "页码", example = "1")
    @Min(value = 1, message = "页码必须大于0")
    private Integer page = 1;
    
    @Schema(description = "每页大小", example = "20")
    @Min(value = 1, message = "每页大小必须大于0")
    private Integer size = 20;
    
    @Schema(description = "是否只显示有库存商品", example = "true")
    private Boolean onlyInStock = false;
    
    @Schema(description = "地区筛选", example = "北京")
    private String region;

    // 新增：创建时间范围（yyyy-MM-dd），服务端将自动扩展
    @Schema(description = "开始日期(yyyy-MM-dd)", example = "2025-01-01")
    private String startTime;

    @Schema(description = "结束日期(yyyy-MM-dd)", example = "2025-01-31")
    private String endTime;

    @Schema(description = "商品状态筛选(仅查询已发布商品)", hidden = true)
    private Integer status = 1; // 默认只查询已发布的商品
}