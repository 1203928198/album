package com.example.ht.marketing.dto;
import lombok.Data;
import java.math.BigDecimal;
import java.util.*;
@Data
public class MarketingCatalogProduct {
    private Long id;
    private String name;
    private List<String> images=new ArrayList<>();
    private List<Variant> variants=new ArrayList<>();
    @Data public static class Variant {
        private String label;
        private Long stock;
        private BigDecimal originalPrice;
        private BigDecimal price;
        private Long seckillActivityId;
        private java.time.LocalDateTime seckillStartsAt;
        private java.time.LocalDateTime seckillEndsAt;
        private Integer seckillPerUserLimit;
    }
}
