package com.example.ht.marketing.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Merchant input. Shop ownership is always obtained from the authenticated user. */
@Data
public class MarketingDefinition {
    private Long id;
    private String category;
    private String ruleType;
    private String title;
    private LocalDateTime startsAt;
    private LocalDateTime endsAt;
    private String scope;
    private List<Long> productIds = new ArrayList<>();
    private String audience;
    private List<Long> tagIds = new ArrayList<>();
    private String priceBasis;
    private Boolean mixProducts = true;
    private Boolean stackable = false;
    private Integer issueTotal;
    private Integer perUserLimit;
    private String shippingThreshold;
    private String instructions;
    private List<Rule> rules = new ArrayList<>();

    @Data @NoArgsConstructor @AllArgsConstructor
    public static class Rule {
        private BigDecimal threshold;
        /** Money for reductions/bundles; ratio (0.9 = nine tenths) for discounts. */
        private BigDecimal benefit;
    }
}
