package com.example.ht.product.dto.transfer;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class PriceOverrideDTO {
    private String price;
    private String price1;
    private String price2;
    private String price3;
    private String price4;
    private BigDecimal priceMarkupFixed;
    private BigDecimal priceMarkupRatio;
}

