package com.example.ht.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 管理端支付信息页头汇总卡（需求6，与列表同一筛选条件聚合）
 *
 * <p>口径说明：
 * <ul>
 *   <li>totalCount   = 命中筛选条件的支付单笔数（COUNT 全部状态）；</li>
 *   <li>successAmount = 命中支付单中 pay_status IN (3支付成功, 6已退款) 的 payment_amount 合计（元）。
 *       口径：6=已退款 是"支付成功后发生（全额）退款"，仍属成功收款口径（与成功笔数一致）；
 *       已退还款项由 refundAmount 单独体现；</li>
 *   <li>failCount    = 命中支付单中 pay_status = 4(支付失败) 的笔数；</li>
 *   <li>refundAmount = 命中支付单关联退款单（refund_order.pay_order_no = payment_order.pay_order_no）
 *       中 refund_status = 3(退款成功) 的 refund_amount 合计（元，sum 保留2位小数，无退款返回 0.00）。</li>
 * </ul>
 * 金额一律为“元”，库中 decimal(15,2) 直接求和，不做分转元。
 */
@Data
@Schema(description = "管理端支付信息汇总（需求6：总数/成功金额/失败数/退款金额）")
public class AdminPaymentInfoStatsDTO {

    @Schema(description = "命中筛选的支付单总数（笔）", example = "120")
    private Long totalCount;

    @Schema(description = "成功金额（元）：pay_status∈(3,6) 的 payment_amount 合计", example = "8600.00")
    private BigDecimal successAmount;

    @Schema(description = "失败笔数：pay_status=4 的支付单数", example = "3")
    private Long failCount;

    @Schema(description = "退款金额（元）：命中支付单关联退款单(refund_status=3)的 refund_amount 合计", example = "200.00")
    private BigDecimal refundAmount;
}
