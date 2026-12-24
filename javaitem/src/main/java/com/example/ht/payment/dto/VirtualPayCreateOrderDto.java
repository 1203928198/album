package com.example.ht.payment.dto;

import com.example.ht.enums.OrderType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.stereotype.Component;

import javax.validation.constraints.NotNull;

/**
 * 虚拟支付创建订单DTO
 * 1. 卡密赠送选择佣金支付时，不需要paymentMethod参数, 直接走agent/gift-purchase接口
 */
@Data
@Schema(description = "虚拟支付创建订单DTO")
public class VirtualPayCreateOrderDto {
    @Schema(description = "订单类型, OrderType枚举值，必填")
    @NotNull(message = "订单类型不能为空")
    private Integer orderType;
    @Schema(description = "wx.login返回的code, 必填")
    @NotNull(message = "wx.login返回的code不能为空")
    private String wxCode;
    @Schema(description = "套餐ID, 必填")
    @NotNull(message = "套餐ID不能为空")
    private Long packageId;
    @Schema(description = "购买数量, 必填")
    @NotNull(message = "购买数量不能为空")
    private Integer quantity;

    /** 卡密类型：1=会员卡密, 2=代理商卡密 */
    @Schema(description = "卡密类型，orderType为CARD_TRANSFER卡密赠送时必填, 1=会员卡密, 2=代理商卡密")
    private Integer cardType;
    @Schema(description = "目标用户ID，orderType为CARD_TRANSFER卡密赠送时必填,")
    private Long targetUserId;
}
