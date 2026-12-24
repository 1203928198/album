package com.example.ht.payment.dto;

import com.example.ht.payment.entity.PaymentOrder;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 管理端支付信息详情（需求6）
 *
 * <p>结构：
 * <ul>
 *   <li>paymentOrder：payment_order 全字段（含 pay_params 等原始数据，仅管理端查看）；</li>
 *   <li>orderInfo：order_info 摘要（按 bizOrderNo=order_no 关联，可为 null）；</li>
 *   <li>refunds：该支付单关联退款记录列表（按 pay_order_no 关联，按创建时间倒序，可为空列表）。</li>
 * </ul>
 * 金额单位均为“元”，无分转元换算。
 */
@Data
@Schema(description = "管理端支付信息详情（需求6：payment_order全字段+order_info摘要+退款记录）")
public class AdminPaymentInfoDetailDTO {

    @Schema(description = "支付单全字段（payment_order）")
    private PaymentOrder paymentOrder;

    @Schema(description = "业务订单摘要（order_info，无则null）")
    private AdminPaymentInfoOrderDTO orderInfo;

    @Schema(description = "关联退款记录列表（无则空列表）")
    private List<AdminPaymentInfoRefundDTO> refunds;
}
