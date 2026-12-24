package com.example.ht.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 支付准备响应DTO
 * 包含订单信息和已签名的支付参数
 *
 * @author ysg - 资深架构师
 * @since 2025-11-27
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "支付准备响应")
public class PaymentPrepareResponseDTO {

    @Schema(description = "订单ID")
    private Long orderId;

    @Schema(description = "订单号")
    private String orderNo;

    @Schema(description = "后端重新计算的总金额（权威）")
    private BigDecimal totalAmount;

    @Schema(description = "支付订单号")
    private String payOrderNo;

    @Schema(description = "已签名的支付参数")
    private PaymentParams paymentParams;

    /**
     * 支付参数
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "支付参数")
    public static class PaymentParams {
        @Schema(description = "时间戳")
        private String timeStamp;

        @Schema(description = "随机字符串")
        private String nonceStr;

        @Schema(description = "订单详情扩展字符串")
        private String packageValue;

        @Schema(description = "签名类型")
        private String signType;

        @Schema(description = "支付签名（由后端生成）")
        private String paySign;

        @Schema(description = "其他支付参数")
        private Map<String, Object> extra;
    }
}
