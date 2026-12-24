package com.example.ht.marketing.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("shop_marketing_user_coupon")
public class MarketingUserCoupon {
    @TableId(type=IdType.AUTO)
    private Long id;
    private Long activityId;
    private Long shopUserId;
    private Long userId;
    private Integer claimNumber;
    private String definitionSnapshot;
    private LocalDateTime claimedAt;
    private String status;
    private String orderNo;
    private LocalDateTime occupiedAt;
    private LocalDateTime redeemedAt;
}
