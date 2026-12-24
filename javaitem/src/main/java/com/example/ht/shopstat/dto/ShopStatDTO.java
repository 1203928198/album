package com.example.ht.shopstat.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Data
@Builder
public class ShopStatDTO {
    private Long shopId;
    private Long fansCount;
    private Long productTotal;
    private Long newProductNum;
    private Long popularity;
    private Long popularityBase;
    private Long dynamicNum;
    private Long version;
    private LocalDateTime syncTime;

    /**
     * 保持店铺页字段名不变：
     * totalDynamicCount -> 页面“总数”（口径 = deleted=0 全部未删除商品；实际调用方会用
     *   {@code ShopStatService.getShopProductTotal} 从 ES 商品索引 products 取实测计数覆盖此值，
     *   这里仅作 ES 不可用时的预聚合 {@code product_total} 回落）
     * todayDynamicCount -> 页面“上新”
     * shopVisitCount -> 页面“人气”
     */
    public Map<String, Object> toLegacySummary() {
        Map<String, Object> result = new HashMap<>();
        result.put("totalDynamicCount", safe(productTotal));
        result.put("todayDynamicCount", safe(dynamicNum));
        result.put("shopVisitCount", getDisplayPopularity());
        result.put("productTotal", safe(productTotal));
        result.put("syncTime", syncTime);
        return result;
    }

    public long getDisplayPopularity() {
        return safe(popularity) + safe(popularityBase);
    }

    private static long safe(Long value) {
        return value == null ? 0L : value;
    }
}
