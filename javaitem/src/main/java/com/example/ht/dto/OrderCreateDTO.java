package com.example.ht.dto;

import lombok.Data;

import javax.validation.Valid;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;

/**
 * 订单创建DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class OrderCreateDTO {

    /**
     * 订单项列表
     */
    @NotEmpty(message = "订单项不能为空")
    @Valid
    private List<OrderItemDTO> items;

    /**
     * 订单类型
     */
    @NotNull(message = "订单类型不能为空")
    private Integer orderType = 1;

    /**
     * 买家备注
     */
    private String buyerRemark;

    /**
     * 清关实名姓名；仅订单商品关联的运费模板要求实名时必填。
     */
    private String buyerRealName;

    /**
     * 清关实名身份证号；仅订单商品关联的运费模板要求实名时必填。
     */
    private String buyerIdCard;

    /**
     * 收货地址ID；自提时可不传。
     */
    private Long addressId;

    /**
     * 配送方式：express-快递（默认）/ pickup-自提
     */
    private String deliveryType = "express";

    /**
     * 自提提货点ID（deliveryType=pickup 时必填）
     */
    private Long pickupPointId;

    /**
     * 自提客户姓名（deliveryType=pickup 且模板要求必填时必填）
     */
    private String pickupContactName;

    /**
     * 自提客户手机号（deliveryType=pickup 且模板要求必填时必填）
     */
    private String pickupContactPhone;

    /**
     * 优惠券ID（可选）
     */
    private Long couponId;

    /** 独立营销模块：普通促销、已领取的用户券及服务端报价指纹。 */
    private Long promotionId;
    private Long userCouponId;
    private String quoteToken;

    /**
     * 渠道（如：MINI_PROGRAM）
     */
    private String channel;

    /**
     * 运费
     */
    private BigDecimal shippingFee;

    /**
     * 扩展信息
     */
    private Object ext;

    /**
     * 订单项DTO
     */
    @Data
    public static class OrderItemDTO {

        /**
         * 商品ID
         */
        @NotNull(message = "商品ID不能为空")
        private Long productId;

        /**
         * SKU ID（可选）
         */
        private Long skuId;

        /**
         * 商品规格（可选）
         */
        private String productSpec;

        /**
         * 数量
         */
        @NotNull(message = "数量不能为空")
        private Integer quantity;

        /**
         * 单价
         */
        @NotNull(message = "单价不能为空")
        private String price;
    }
}
