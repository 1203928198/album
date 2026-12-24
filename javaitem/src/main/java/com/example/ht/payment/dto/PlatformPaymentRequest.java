package com.example.ht.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * 平台支付请求DTO
 * 用于会员购买、代理商资格购买、代理商批发购买等平台收款场景
 *
 * @author BlackJack
 * @date 2026-01-14
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "PlatformPaymentRequest", description = "平台支付请求参数")
public class PlatformPaymentRequest {
    
    /**
     * 用户ID
     */
    @NotNull(message = "用户ID不能为空")
    @Schema(description = "用户ID", required = true)
    private Long userId;
    
    /**
     * 业务订单号
     */
    @NotBlank(message = "业务订单号不能为空")
    @Schema(description = "业务订单号", required = true)
    private String bizOrderNo;
    
    /**
     * 支付金额
     */
    @NotNull(message = "支付金额不能为空")
    @DecimalMin(value = "0.01", message = "支付金额必须大于0")
    @Schema(description = "支付金额，单位：元", required = true)
    private BigDecimal amount;
    
    /**
     * 订单类型：MEMBERSHIP/AGENT_PURCHASE/CARD_PURCHASE
     */
    @NotBlank(message = "订单类型不能为空")
    @Schema(description = "订单类型：MEMBERSHIP-会员购买, AGENT_PURCHASE-代理商资格购买, CARD_PURCHASE-卡密批发购买", required = true)
    private String orderType;
    
    /**
     * 订单标题
     */
    @NotBlank(message = "订单标题不能为空")
    @Schema(description = "订单标题，用于支付页面展示", required = true)
    private String subject;
    
    /**
     * 客户端IP
     */
    @Schema(description = "客户端IP地址")
    private String clientIp;

    /**
     * 当前微信用户的登录code（可选）
     * 如果传入，则用此code换取实时openid发起支付，解决登录账号与支付账号不一致的问题
     */
    @Schema(description = "当前微信用户的wx.login code，用于获取实时openid")
    private String payerWxCode;
}
