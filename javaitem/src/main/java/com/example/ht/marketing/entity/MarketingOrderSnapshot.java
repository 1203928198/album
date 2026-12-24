package com.example.ht.marketing.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
@Data @TableName("shop_marketing_order_snapshot")
public class MarketingOrderSnapshot {
    @TableId(type=IdType.AUTO) private Long id;
    private String orderNo;
    private Long userId;
    private Long shopUserId;
    private Long promotionId;
    private Long userCouponId;
    private BigDecimal goodsTotal;
    private BigDecimal shippingFee;
    private BigDecimal promotionDiscount;
    private BigDecimal couponDiscount;
    private BigDecimal payableTotal;
    private String quoteSnapshot;
    private LocalDateTime createdAt;
    private LocalDateTime paidAt;
}
