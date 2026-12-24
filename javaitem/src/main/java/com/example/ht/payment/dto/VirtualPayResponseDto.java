package com.example.ht.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(name = "VirtualPayResponseDto", description = "虚拟支付订单/预下单响应")
public class VirtualPayResponseDto {


    /**
     * 业务订单号
     */
    @Schema(description = "业务订单号")
    private String orderNo;

    /**
     * 购买数量
     */
    @Schema(description = "购买数量")
    private Integer buyQuantity;

    @Schema(description = "openid")
    private String openId;

    /**
     * 支付状态
     */
    @Schema(description = "支付状态")
    private String payStatus;

    /**
     * 支付状态描述
     */
    @Schema(description = "支付状态描述")
    private String payStatusDesc;

    // 虚拟支付配置中的offerid
    @Schema(description = "虚拟支付配置中的offerid")
    private String offerId;

    // 道具单价(分），道具直购模式必填，，与微信后台单价一致
    @Schema(description = "道具单价(分），道具直购模式必填，，与微信后台单价一致")
    private Integer goodsPrice;

    // 道具优惠价格（分），道具直购模式必填，如用户使用优惠券、积分等，需要以低于道具价格下单时可传入，传入后该价格即为实际下单价格。
    @Schema(description = "道具优惠价格（分），道具直购模式必填，如用户使用优惠券、积分等，需要以低于道具价格下单时可传入，传入后该价格即为实际下单价格。")
    private Integer activitySellingPrice;

    // 透传数据, 发货通知时会透传给开发者
    @Schema(description = "透传数据, 发货通知时会透传给开发者")
    private String attach;

    // 道具ID,道具直购必填
    @Schema(description = "道具ID，道具直购必填")
    private String productId;

    @Schema(description = "签名")
    private String paySign;

    @Schema(description = "用户态签名")
    private String signature;

    @Schema(description = "环境")
    private String env;

    @Schema(description = "signData")
    private String signData;
}
