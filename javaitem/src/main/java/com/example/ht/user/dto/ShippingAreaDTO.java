package com.example.ht.user.dto;

import lombok.Data;
import java.math.BigDecimal;

@Data
public class ShippingAreaDTO {
    private Long id;

    private String name;

    private String provinces;

    private String type;

    private BigDecimal fixedPrice;

    private BigDecimal freeThreshold;

    private Boolean conditionFree;

    private Integer freeQuantity;

    private Integer maxQuantity;

    private BigDecimal baseFee;

    private Integer addQuantity;

    private BigDecimal addFee;

    private BigDecimal maxWeight;

    private BigDecimal addWeight;
}