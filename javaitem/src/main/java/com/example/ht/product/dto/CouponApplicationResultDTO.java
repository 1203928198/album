package com.example.ht.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 优惠券应用结果DTO
 */
@Data
@Schema(description = "优惠券应用结果")
public class CouponApplicationResultDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "是否成功", requiredMode = Schema.RequiredMode.REQUIRED)
    private Boolean success;

    @Schema(description = "错误信息")
    private String errorMessage;

    @Schema(description = "用户优惠券ID")
    private Long userCouponId;

    @Schema(description = "优惠券名称")
    private String couponName;

    @Schema(description = "优惠金额")
    private BigDecimal discountAmount;

    @Schema(description = "应用优惠券的商品列表")
    private List<Long> appliedItems;

    @Schema(description = "优惠详情")
    private List<DiscountDetailDTO> discountDetails;

    /**
     * 优惠详情DTO
     */
    @Data
    @Schema(description = "优惠详情")
    public static class DiscountDetailDTO implements Serializable {
        private static final long serialVersionUID = 1L;

        @Schema(description = "商品ID")
        private Long productId;

        @Schema(description = "商品名称")
        private String productName;

        @Schema(description = "优惠金额")
        private BigDecimal discountAmount;

        @Schema(description = "优惠后价格")
        private BigDecimal finalPrice;
    }
}