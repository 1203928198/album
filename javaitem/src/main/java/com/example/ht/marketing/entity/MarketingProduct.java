package com.example.ht.marketing.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("shop_marketing_product")
public class MarketingProduct {
    @TableId(type=IdType.AUTO)
    private Long id;
    private Long activityId;
    private Long productId;
    private BigDecimal seckillPrice;
    private LocalDateTime seckillStartsAt;
    private LocalDateTime seckillEndsAt;
    private Integer seckillPerUserLimit;
    private Boolean seckillEnded;
}
