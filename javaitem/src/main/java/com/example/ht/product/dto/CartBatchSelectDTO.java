package com.example.ht.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.List;


/**
 * 购物车批量选择DTO
 */
@Data
@Schema(description = "批量选择购物车项请求参数")
public class CartBatchSelectDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotNull(message = "购物车项ID列表不能为空")
    @Schema(description = "购物车项ID列表")
    private List<Long> cartItemIds;

    @NotNull(message = "选择状态不能为空")
    @Schema(description = "选择状态：true-选中，false-取消")
    private Boolean selectStatus;
}