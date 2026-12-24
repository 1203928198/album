package com.example.ht.product.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class MultiPriceRuleDTO {
    private String priceMode; // change/keep/remove
    private String priceType; // fixed/ratio/uniform/multi
    private String priceMethod; // add/subtract
    private BigDecimal amount;
    private Boolean roundToTwo;
    private Boolean removeOriginalPrice;
    private Boolean removeOfficialPrice;
    private MultiPriceConfigDTO multiPriceConfig;

    @Data
    public static class MultiPriceConfigDTO {
        private String basePrice; // 最低价/售价/批发价等
        private String calcType; // fixed/ratio（multi 规则中 amount 的含义：固定金额/比例%）
        private List<PriceCalculationDTO> calculations;
    }

    @Data
    public static class PriceCalculationDTO {
        private String priceType; // 拿货价/售价/批发价等
        private String operation; // add/subtract
        private BigDecimal amount;
    }
}
