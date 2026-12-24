package com.example.ht.marketing.dto;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
@Data
public class MarketingProductSeckillSetting {
    private Long activityId;
    private Long productId;
    private Long shopUserId;
    private BigDecimal price;
    private LocalDateTime startsAt;
    private LocalDateTime endsAt;
    private Integer perUserLimit;
    private Boolean ended;
    private Boolean independent;
    private String status;
}
