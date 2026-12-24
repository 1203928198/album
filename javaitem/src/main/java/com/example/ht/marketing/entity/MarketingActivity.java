package com.example.ht.marketing.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("shop_marketing_activity")
public class MarketingActivity {
    @TableId(type=IdType.AUTO)
    private Long id;
    private Long shopUserId;
    private String category;
    private String ruleType;
    private String title;
    private LocalDateTime startsAt;
    private LocalDateTime endsAt;
    private String scope;
    private String audience;
    @TableField(updateStrategy=FieldStrategy.IGNORED)
    private String priceBasis;
    private Boolean mixProducts;
    private Boolean stackable;
    @TableField(updateStrategy=FieldStrategy.IGNORED)
    private Integer issueTotal;
    private Integer issuedCount;
    @TableField(updateStrategy=FieldStrategy.IGNORED)
    private Integer perUserLimit;
    @TableField(updateStrategy=FieldStrategy.IGNORED)
    private String shippingThreshold;
    @TableField(updateStrategy=FieldStrategy.IGNORED)
    private String instructions;
    private String shareToken;
    private Boolean ended;
    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
