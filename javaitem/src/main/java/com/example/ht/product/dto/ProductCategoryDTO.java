package com.example.ht.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.io.Serializable;

/**
 * 商品分类DTO
 *
 * @author ht
 * @since 2024-01-01
 */
@Data
@Schema(description = "商品分类请求DTO")
public class ProductCategoryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "分类ID")
    private Long id;

    @NotNull(message = "父分类ID不能为空")
    @Schema(description = "父分类ID，0表示一级分类", required = true)
    private Long parentId;

    @NotBlank(message = "分类名称不能为空")
    @Schema(description = "分类名称", required = true)
    private String categoryName;

    @Schema(description = "分类图标")
    private String categoryIcon;

    @Schema(description = "排序")
    private Integer sortOrder;

    @NotNull(message = "分类级别不能为空")
    @Schema(description = "分类级别：1-一级分类，2-二级分类", required = true)
    private Integer level;

    @Schema(description = "商品ID")
    private String productIds;

    @Schema(description = "从当前分类移除的商品ID，逗号分隔")
    private String removedProductIds;

    @Schema(description = "是否按增量更新商品关联；true 时只添加 productIds、移除 removedProductIds，不全量替换")
    private Boolean incrementalProductUpdate;

    @Schema(description = "二级分类ID列表（用于一级分类添加时关联二级分类）")
    private String secondaryCategoryIds;
}
