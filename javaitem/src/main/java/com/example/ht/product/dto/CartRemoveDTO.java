package com.example.ht.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.List;

/**
 * 购物车移除DTO
 */
@Data
@Schema(description = "移除购物车项请求参数")
public class CartRemoveDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    public interface SingleRemove {}
    public interface BatchRemove {}

    @NotNull(groups = SingleRemove.class, message = "购物车项ID不能为空")
    private Long cartItemId;

    @NotEmpty(groups = BatchRemove.class, message = "购物车项ID列表不能为空")
    private List<Long> cartItemIds;
}