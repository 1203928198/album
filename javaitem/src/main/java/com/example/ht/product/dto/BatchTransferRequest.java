package com.example.ht.product.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
public class BatchTransferRequest {
    /**
     * 要转存的商品ID列表
     */
    private List<Long> productIds;

    /**
     * 商品价格覆盖规则（可选）
     * key: 商品ID
     * value: 新的价格信息
     */
    private Map<Long, PriceOverride> priceOverrides;

    /**
     * 全局价格设置（可选）
     */
    private GlobalPriceSettings globalSettings;

    /**
     * 是否自动调整库存（默认：保持原库存）
     */
    private Boolean adjustStock = false;

    /**
     * 新库存值（如果adjustStock为true）
     */
    private Integer newStock;

    /**
     * 价格覆盖信息
     */
    @Data
    public static class PriceOverride {
        private BigDecimal price;           // 售价
        private BigDecimal price1;          // 拿货价
        private BigDecimal price2;          // 批发价
        private BigDecimal price3;          // 打包价
        private BigDecimal price4;          // 代发价
        private BigDecimal priceMarkupFixed; // 固定加价
        private BigDecimal priceMarkupRatio; // 比例加价百分比
    }

    /**
     * 全局价格设置
     */
    @Data
    public static class GlobalPriceSettings {
        private String markupType;          // 加价类型: fixed/ratio
        private BigDecimal markupValue;     // 加价值或百分比
        private Boolean applyToAll = false; // 是否应用到所有商品
    }
}