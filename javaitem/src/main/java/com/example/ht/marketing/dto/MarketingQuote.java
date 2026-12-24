package com.example.ht.marketing.dto;
import lombok.Data;
import java.math.BigDecimal;
import java.util.*;
@Data
public class MarketingQuote {
    private Long shopUserId;
    private Long promotionId;
    private Long userCouponId;
    private String couponRuleType;
    private BigDecimal goodsTotalAmount;
    private BigDecimal shippingFee;
    private BigDecimal promotionDiscount;
    private BigDecimal couponDiscount;
    private BigDecimal totalAmount;
    private String couponUnavailableReason;
    private String quoteToken;
    private List<Item> items=new ArrayList<>();
    private Map<Long,Long> seckillQuantities=new LinkedHashMap<>();
    @Data public static class Item {
        private Long productId;
        private String productSpec;
        private Integer quantity;
        private BigDecimal unitPrice;
        private BigDecimal amount;
        private Long seckillActivityId;
        private Integer seckillPerUserLimit;
    }
}
