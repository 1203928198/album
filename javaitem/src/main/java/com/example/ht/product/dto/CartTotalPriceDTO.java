package com.example.ht.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 购物车总价DTO
 */
@Data
@Schema(description = "购物车总价信息")
public class CartTotalPriceDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "商品总数量")
    private Integer totalQuantity;

    @Schema(description = "商品原价总金额")
    private BigDecimal originalTotalAmount;

    @Schema(description = "促销优惠金额")
    private BigDecimal promotionDiscountAmount;

    @Schema(description = "优惠券折扣金额")
    private BigDecimal couponDiscountAmount;

    @Schema(description = "最终总金额")
    private BigDecimal finalTotalAmount;

    @Schema(description = "总节省金额")
    private BigDecimal totalSavedAmount;

    @Schema(description = "应用的促销活动")
    private List<String> appliedPromotions;

    @Schema(description = "应用的优惠券")
    private List<String> appliedCoupons;

    @Schema(description = "可用优惠券")
    private List<String> availableCoupons;

    @Schema(description = "价格变动提示")
    private List<String> priceNotices;

    @Schema(description = "是否有价格变动")
    private Boolean hasPriceChanges;

    @Schema(description = "是否有库存问题")
    private Boolean hasStockIssues;

    @Schema(description = "库存问题详情")
    private List<StockIssueDTO> stockIssues;

    /**
     * 库存问题DTO
     */
    @Data
    @Schema(description = "库存问题详情")
    public static class StockIssueDTO implements Serializable {
        private static final long serialVersionUID = 1L;

        @Schema(description = "商品ID")
        private Long productId;

        @Schema(description = "商品名称")
        private String productName;

        @Schema(description = "购物车数量")
        private Integer cartQuantity;

        @Schema(description = "可用库存")
        private Integer availableStock;

        @Schema(description = "缺货数量")
        private Integer shortageQuantity;
    }
}