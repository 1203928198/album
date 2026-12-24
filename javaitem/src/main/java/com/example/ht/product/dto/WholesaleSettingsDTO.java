package com.example.ht.product.dto;

import lombok.Data;
@Data

public class WholesaleSettingsDTO {
        private String unit;                // 销售单位：件/手/打/箱
        private Integer unitQuantity;       // 单位数量（一手等于几件）
        private Integer minQuantity;        // 最小起购量
        private String purchaseType;        // 拿款方式
}
