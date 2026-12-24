package com.example.ht.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 购物车价格快照DTO
 */
@Data
@Schema(description = "购物车价格快照信息")
public class CartPriceSnapshotDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "购物车项ID")
    private Long cartItemId;

    @Schema(description = "商品ID")
    private Long productId;

    @Schema(description = "商品名称")
    private String productName;

    @Schema(description = "商品规格")
    private String productSpec;

    @Schema(description = "原始单价")
    private BigDecimal originalPrice;

    @Schema(description = "促销单价")
    private BigDecimal promotionPrice;

    @Schema(description = "最终单价")
    private BigDecimal finalPrice;

    @Schema(description = "数量")
    private Integer quantity;

    @Schema(description = "小计金额")
    private BigDecimal subtotal;

    @Schema(description = "节省金额")
    private BigDecimal savedAmount;

    @Schema(description = "库存状态：0-缺货，1-充足，2-紧张")
    private Integer stockStatus;

    @Schema(description = "库存数量")
    private Integer stockQuantity;

    @Schema(description = "是否选中")
    private Boolean selected;

    @Schema(description = "应用的促销活动")
    private List<PromotionInfoDTO> appliedPromotions;

    @Schema(description = "可用优惠券")
    private List<CouponInfoDTO> availableCoupons;

    @Schema(description = "价格变动提示")
    private List<PriceChangeNoticeDTO> priceChangeNotices;

    /**
     * 促销信息DTO
     */
    @Data
    @Schema(description = "促销信息")
    public static class PromotionInfoDTO implements Serializable {
        private static final long serialVersionUID = 1L;

        @Schema(description = "促销ID")
        private Long promotionId;

        @Schema(description = "促销名称")
        private String promotionName;

        @Schema(description = "促销类型")
        private Integer promotionType;

        @Schema(description = "优惠金额")
        private BigDecimal discountAmount;

        @Schema(description = "促销描述")
        private String description;

        @Schema(description = "是否可叠加")
        private Boolean stackable;
    }

    /**
     * 优惠券信息DTO
     */
    @Data
    @Schema(description = "优惠券信息")
    public static class CouponInfoDTO implements Serializable {
        private static final long serialVersionUID = 1L;

        @Schema(description = "优惠券ID")
        private Long couponId;

        @Schema(description = "用户优惠券ID")
        private Long userCouponId;

        @Schema(description = "优惠券名称")
        private String couponName;

        @Schema(description = "优惠券类型")
        private Integer couponType;

        @Schema(description = "优惠金额")
        private BigDecimal discountAmount;

        @Schema(description = "最低消费金额")
        private BigDecimal minAmount;

        @Schema(description = "是否可用")
        private Boolean available;

        @Schema(description = "不可用原因")
        private String unavailableReason;

        @Schema(description = "过期时间")
        private String expireTime;
    }

    /**
     * 价格变动提示DTO
     */
    @Data
    @Schema(description = "价格变动提示")
    public static class PriceChangeNoticeDTO implements Serializable {
        private static final long serialVersionUID = 1L;

        @Schema(description = "提示类型")
        private Integer noticeType;

        @Schema(description = "提示消息")
        private String message;

        @Schema(description = "严重程度")
        private Integer severity;
    }
}