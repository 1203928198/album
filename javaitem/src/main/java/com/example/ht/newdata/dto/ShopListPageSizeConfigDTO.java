package com.example.ht.newdata.dto;

import lombok.Data;

/**
 * 店铺商品列表（风格4 列表式）每页显示条数配置 DTO。
 *
 * <p>两个字段都可为空：为 null 表示本次不修改该项配置（与既有
 * {@code MoveTaskQueueConfigDTO} 的语义保持一致）。
 */
@Data
public class ShopListPageSizeConfigDTO {

    /** 置顶列表每页显示条数 */
    private Integer pinnedPageSize;

    /** 普通列表每页显示条数 */
    private Integer normalPageSize;
}
