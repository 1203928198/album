package com.example.ht.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 管理端支付信息详情-业务订单摘要（需求6）
 *
 * <p>来源：order_info（以 payment_order.biz_order_no = order_info.order_no 关联），
 * 订单不存在或未落 order_info（如非订单场景）时为 null。
 * 金额 totalAmount 单位：元（decimal(15,2)）。
 */
@Data
@Schema(description = "支付信息详情-业务订单摘要（需求6）")
public class AdminPaymentInfoOrderDTO {

    @Schema(description = "业务订单主键ID（order_info.id）", example = "8001")
    private Long orderId;

    @Schema(description = "业务订单号（order_info.order_no）", example = "O17592916165748097")
    private String orderNo;

    @Schema(description = "订单类型：1-商品 2-会员 3-代理商", example = "1")
    private Integer orderType;

    @Schema(description = "订单状态：0-待付款 1-待发货 2-待收货 3-已完成 4-已取消 5-退款中 6-已退款", example = "1")
    private Integer orderStatus;

    @Schema(description = "订单级支付状态：0-未支付 1-已支付 2-部分退款 3-全额退款", example = "1")
    private Integer orderPayStatus;

    @Schema(description = "买家用户ID", example = "94")
    private Long userId;

    @Schema(description = "卖家用户ID", example = "88")
    private Long sellerId;

    @Schema(description = "商品ID（非商品类订单可为空）", example = "5001")
    private Long productId;

    @Schema(description = "商品名称", example = "测试商品A")
    private String productName;

    @Schema(description = "购买数量", example = "1")
    private Integer quantity;

    @Schema(description = "订单总金额（元）", example = "38.00")
    private BigDecimal totalAmount;

    @Schema(description = "订单备注", example = "")
    private String remark;

    @Schema(description = "业务订单创建时间", example = "2025-10-01T13:43:40")
    private LocalDateTime createTime;
}
