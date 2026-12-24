package com.example.ht.marketing.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("shop_marketing_tag")
public class MarketingTag {
    @TableId(type=IdType.AUTO)
    private Long id;
    private Long activityId;
    private Long tagId;
}
