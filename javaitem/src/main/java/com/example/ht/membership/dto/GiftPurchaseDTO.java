package com.example.ht.membership.dto;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;

/**
 * 赠送购买请求DTO
 * 购买新卡密直接赠送给下级代理商
 */
@Data
public class GiftPurchaseDTO {

    /** 接收人用户ID */
    @NotNull(message = "目标用户ID不能为空")
    private Long targetUserId;

    /** 套餐ID（会员套餐admin_package或代理商套餐admin_package_card） */
    @NotNull(message = "套餐ID不能为空")
    private Long packageId;

    /** 卡密类型：1=会员卡密, 2=代理商卡密 */
    @NotNull(message = "卡密类型不能为空")
    private Integer cardType;

    /** 购买数量 */
    @NotNull(message = "购买数量不能为空")
    @Min(value = 1, message = "购买数量最少1张")
    @Max(value = 100, message = "购买数量最多100张")
    private Integer quantity;

    /** 支付方式：1=微信支付, 2=佣金支付 */
    @NotNull(message = "支付方式不能为空")
    private Integer paymentMethod;
}
