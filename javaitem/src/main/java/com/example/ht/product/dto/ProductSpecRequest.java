package com.example.ht.product.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class ProductSpecRequest {
    private Long productId;
    private List<ProductSpecItem> specs;

    @Data
    public static class ProductSpecItem {
        private String specName;
        private String specValue;
        private String subSpecName;
        private String subSpecValue;
        private BigDecimal price;
        private BigDecimal price1;
        private BigDecimal price2;
        private BigDecimal price3;
        private BigDecimal price4;
        private Integer stock;
        private BigDecimal weight;
//        @JsonDeserialize(using = StringToListDeserializer.class)
        private String image;
    }
}