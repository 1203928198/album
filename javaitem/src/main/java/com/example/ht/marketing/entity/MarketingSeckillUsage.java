package com.example.ht.marketing.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
@Data @TableName("shop_marketing_seckill_usage")
public class MarketingSeckillUsage {
    @TableId(type=IdType.AUTO) private Long id;
    private Long activityId;
    private Long userId;
    private Long quantity;
}
