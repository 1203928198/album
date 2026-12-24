package com.example.ht.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Positive;
import java.math.BigDecimal;
import java.util.List;

/**
 * 支付准备请求DTO
 * 用于购物车结算时，一次性完成订单创建和支付准备
 *
 * @author ysg - 资深架构师
 * @since 2025-11-27
 */
@Data
@Schema(description = "支付准备请求")
public class PaymentPrepareRequestDTO {

    @Schema(description = "购物车项ID列表")
    @NotEmpty(message = "购物车项ID列表不能为空")
    private List<Long> cartItemIds;

    @Schema(description = "商品详情列表")
    @NotEmpty(message = "商品列表不能为空")
    private List<CartItemInfo> items;

    @Schema(description = "前端计算的总金额（仅供参考）")
    @NotNull(message = "前端金额不能为空")
    @Positive(message = "前端金额必须大于0")
    private BigDecimal clientTotalAmount;

    @Schema(description = "收货地址ID")
    @NotNull(message = "收货地址ID不能为空")
    private Long shippingAddressId;

    @Schema(description = "订单备注")
    private String remark;

    @Schema(description = "支付方式", example = "douhong")
    @NotNull(message = "支付方式不能为空")
    private String paymentMethod;

    @Schema(description = "支付渠道", example = "wechat_mini")
    @NotNull(message = "支付渠道不能为空")
    private String paymentChannel;

    /**
     * 购物车商品信息
     */
    @Data
    @Schema(description = "购物车商品信息")
    public static class CartItemInfo {
        @Schema(description = "购物车项ID")
        @NotNull(message = "购物车项ID不能为空")
        private Long cartItemId;

        @Schema(description = "商品ID")
        @NotNull(message = "商品ID不能为空")
        private Long productId;

        @Schema(description = "商品名称")
        private String productName;

        @Schema(description = "商品价格")
        @Positive(message = "商品价格必须大于0")
        private BigDecimal price;

        @Schema(description = "商品数量")
        @Positive(message = "商品数量必须大于0")
        private Integer quantity;

        @Schema(description = "小计金额")
        private BigDecimal subtotal;
    }
}
