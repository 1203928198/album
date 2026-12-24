package com.example.ht.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import java.io.Serializable;

/**
 * 购物车更新DTO
 */
@Data
@Schema(description = "更新购物车请求参数")
public class CartUpdateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotNull(message = "购物车项ID不能为空")
    @Schema(description = "购物车项ID")
    private Long cartItemId;

    @Schema(description = "商品数量（可选，不传则不更新）")
    @Min(value = 1, message = "数量必须大于0")
    private Integer quantity;
    
    @Schema(description = "是否选中：0-未选中，1-选中（可选，不传则不更新）")
    private Integer selected;
}