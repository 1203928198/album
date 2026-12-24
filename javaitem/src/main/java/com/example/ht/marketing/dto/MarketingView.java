package com.example.ht.marketing.dto;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data @EqualsAndHashCode(callSuper=true)
public class MarketingView extends MarketingDefinition {
    private java.util.Map<Long,com.example.ht.marketing.entity.MarketingProduct> productOverrides=new java.util.LinkedHashMap<>();
    private Integer productPerUserLimit;
    private Long independentProductId;
    private Long shopUserId;
    private Integer issuedCount;
    private Boolean ended;
    private String shareToken;
    private String status;
}
