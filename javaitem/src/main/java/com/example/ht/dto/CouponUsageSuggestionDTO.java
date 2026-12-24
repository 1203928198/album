package com.example.ht.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 优惠券使用建议DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
@Schema(description = "优惠券使用建议")
public class CouponUsageSuggestionDTO {

    @Schema(description = "建议类型：1-可用建议，2-使用限制提示，3-使用技巧")
    private Integer suggestionType;

    @Schema(description = "建议标题")
    private String title;

    @Schema(description = "建议内容")
    private String content;
    
    @Schema(description = "详细描述")
    private String description;
    
    @Schema(description = "预期节省金额")
    private BigDecimal expectedSavings;
    
    @Schema(description = "建议的操作列表")
    private List<String> suggestedActions;

    @Schema(description = "优惠券ID")
    private Long couponId;

    @Schema(description = "优惠券名称")
    private String couponName;

    @Schema(description = "预期优惠金额")
    private BigDecimal expectedDiscountAmount;

    @Schema(description = "使用条件说明")
    private String usageCondition;

    @Schema(description = "适用商品列表")
    private List<Long> applicableProductIds;

    @Schema(description = "建议优先级：1-高，2-中，3-低")
    private Integer priority;

    @Schema(description = "是否推荐使用")
    private Boolean recommended;
    
    @Schema(description = "推荐的优惠券列表")
    private List<CouponSuggestionDTO> recommendedCoupons;
    
    /**
     * 优惠券建议内部DTO
     */
    @Data
    @Schema(description = "优惠券建议")
    public static class CouponSuggestionDTO {
        
        @Schema(description = "优惠券ID")
        private Long couponId;
        
        @Schema(description = "用户优惠券ID")
        private Long userCouponId;
        
        @Schema(description = "优惠券名称")
        private String couponName;
        
        @Schema(description = "优惠金额")
        private BigDecimal discountAmount;
        
        @Schema(description = "使用条件")
        private String useCondition;
        
        @Schema(description = "过期时间")
        private String expireTime;
        
        @Schema(description = "是否推荐")
        private Boolean recommended;
        
        @Schema(description = "推荐原因")
        private String recommendReason;
    }
}