package com.example.ht.checkout.dto;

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
 * 收银台付款请求DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "PaymentRequest", description = "收银台付款请求参数")
public class PaymentRequest {
    
    /**
     * 商家用户ID
     */
    @NotNull(message = "商家用户ID不能为空")
    @Schema(description = "商家用户ID", required = true)
    private Long merchantUserId;
    
    /**
     * 支付金额
     */
    @NotNull(message = "支付金额不能为空")
    @DecimalMin(value = "0.01", message = "支付金额必须大于0")
    @Schema(description = "支付金额，单位：元", required = true)
    private BigDecimal amount;
    
    /**
     * 订单标题
     */
    @NotBlank(message = "订单标题不能为空")
    @Schema(description = "订单标题，用于支付页面展示", required = true)
    private String subject;
    
    /**
     * 订单备注
     */
    @Schema(description = "订单备注，在订单页面展示")
    private String remark;
    
    /**
     * 客户端IP
     */
    @Schema(description = "客户端IP地址")
    private String clientIp;

    /**
     * 微信登录code（可选）
     * 如果传入，则用此code换取实时openid发起支付
     */
    @Schema(description = "当前微信用户的wx.login code，用于获取实时openid")
    private String wxCode;
}
