package com.example.ht.shopstat.event;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 复杂商品写入完成后，按店主从业务表精确重建单店统计。
 */
@Getter
@AllArgsConstructor
public class ShopStatUserRebuildEvent {
    private final Long userId;
}
