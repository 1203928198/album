package com.example.ht.product.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
public class ProductSpecDTO {
    private Long productId;
    private String productName;
    private Map<String, List<ProductSpecDetail>> groupedByColor;
    private Map<String, List<ProductSpecDetail>> groupedBySize;
    private List<ProductSpecDetail> allSpecs;

    @Data
    public static class ProductSpecDetail {
        private Long id;
        private String specKey;
        private String specValue;
        private String subSpecValue;
        private BigDecimal price;
        private BigDecimal price1;
        private BigDecimal price2;
        private BigDecimal price3;
        private BigDecimal price4;
        private Integer stock;
        private BigDecimal weight;
        private String image;
    }
}