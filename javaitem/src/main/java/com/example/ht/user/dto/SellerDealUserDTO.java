package com.example.ht.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 卖家成交（交易）用户 DTO（小程序端 /user/seller/deal-users）
 *
 * <p>口径：当前登录卖家（{@code order_info.seller_id}）在时间窗口内“已支付/成交”订单
 * 按买家（{@code order_info.user_id}）聚合，一位买家一行。</p>
 *
 * <p>字段口径：
 * <ul>
 *   <li>orderCount 销售订单数、salesAmount 成交额：窗口内该买家的已支付订单；</li>
 *   <li>pendingShipment 待发货数：上述订单中 {@code order_status=1}（待发货）；</li>
 *   <li>shipped 已发货数：上述订单中 {@code order_status IN (2,3)} 或已有 {@code ship_time}；</li>
 *   <li>afterSalesCount 售后数：该买家在窗口内提交的售后单数（{@code refund_order.create_time} 归窗口，全部状态）；</li>
 *   <li>refundAmount 退款金额：该买家在窗口内退款成功（{@code refund_status=3}，按 {@code refund_time}）的金额；</li>
 *   <li>profit 利润：该买家订单的商品成交额（{@code order_item.total_amount}）
 *       - 拿货价成本（{@code order_item.quantity × sys_product.price1}），与卖家统计 profit 口径一致。</li>
 * </ul>
 *
 * @author ht
 * @since 2026-09-12
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "卖家成交用户")
public class SellerDealUserDTO {

    @Schema(description = "买家用户ID", example = "2001")
    private Long userId;

    @Schema(description = "买家昵称", example = "小明")
    private String nickname;

    @Schema(description = "买家头像", example = "/api/files/images/public/avatar.png")
    private String avatarUrl;

    @Schema(description = "销售订单数（窗口内已支付订单数）", example = "5")
    private Long orderCount;

    @Schema(description = "成交额（元，含运费，订单口径）", example = "560.00")
    private String salesAmount;

    @Schema(description = "待发货数", example = "2")
    private Long pendingShipment;

    @Schema(description = "已发货数", example = "3")
    private Long shipped;

    @Schema(description = "售后数（窗口内该买家提交的售后单数）", example = "1")
    private Long afterSalesCount;

    @Schema(description = "退款金额（元，窗口内退款成功金额）", example = "99.00")
    private String refundAmount;

    @Schema(description = "利润（元，商品成交额 - 拿货价成本）", example = "168.00")
    private String profit;
}
