package com.example.ht.shopstat.event;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.List;

/**
 * 批量商品操作的店铺统计增量，合并刷新一次 Redis。
 */
@Getter
@AllArgsConstructor
public class ShopStatProductBatchChangedEvent {
    private final Long userId;
    private final List<Long> productIds;
    private final long productDelta;
    private final long onSaleDelta;
    private final boolean dynamicActive;
}
