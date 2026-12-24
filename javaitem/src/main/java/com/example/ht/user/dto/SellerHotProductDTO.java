package com.example.ht.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 卖家热销商品 DTO（小程序端 /user/seller/hot-products）
 *
 * <p>口径：当前登录卖家（{@code order_info.seller_id}）在时间窗口内“已支付/成交”订单
 * （{@code deleted=0 AND pay_status IN (1,2,3) AND pay_time 非空 AND order_status NOT IN (0,4,15,16)}）
 * 的订单明细聚合，按商品成交额倒序取 TopN。</p>
 *
 * <p>甲方反馈“看不出来是什么商品”，因此名称、图片、规格三项必须给全：
 * <ul>
 *   <li>productName：订单明细快照 {@code order_item.product_name}，缺失时回退 {@code sys_product.name}；</li>
 *   <li>productImage：{@code sys_product.image_list} 首图 → {@code sys_product.main_image}(cover)
 *       → 订单明细快照 {@code order_item.product_image}；</li>
 *   <li>productSpec：订单明细快照 {@code order_item.product_spec}（买家实际购买的规格，如“红色 / M”）。</li>
 * </ul>
 *
 * @author ht
 * @since 2026-09-12
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "卖家热销商品")
public class SellerHotProductDTO {

    @Schema(description = "商品ID", example = "1001")
    private Long productId;

    @Schema(description = "商品名称", example = "纯棉短袖T恤")
    private String productName;

    @Schema(description = "商品图片（image_list 首图或 cover）", example = "/api/files/images/2026/09/xxx.jpg")
    private String productImage;

    @Schema(description = "规格信息（买家实际购买的规格快照）", example = "红色 / M")
    private String productSpec;

    @Schema(description = "成交数量（件）", example = "36")
    private Long salesQuantity;

    @Schema(description = "成交额（元，订单明细口径，不含运费）", example = "1782.00")
    private String salesAmount;

    @Schema(description = "成交订单数（去重订单号）", example = "21")
    private Long orderCount;
}
