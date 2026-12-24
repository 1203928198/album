package com.example.ht.shopstat.event;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 商品事务提交后应用到店铺统计表的增量。
 */
@Getter
@AllArgsConstructor
public class ShopStatProductChangedEvent {
    private final Long userId;
    private final Long productId;
    private final long productDelta;
    private final long onSaleDelta;
    private final boolean dynamicActive;
}
