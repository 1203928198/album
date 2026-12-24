package com.example.ht.product.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class PriceAdjustmentDTO {
    private String priceType;          // 价格类型：拿货价/售价/批发价等
    private String operation;          // 操作：increase/decrease
    private String adjustType;         // 调整类型：fixed/ratio
    private BigDecimal adjustValue;    // 调整值
    private Boolean roundToTwo;        // 是否去掉小数点后两位
}
