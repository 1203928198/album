package com.example.ht.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 支付请求DTO
 *
 * 注意：对外入参字段必须与接口文档一致（orderNo、payMethod、scene）
 */
@Data
@Schema(name = "PaymentRequestDTO", description = "支付预下单请求参数")
public class PaymentRequestDTO {

    /**
     * 业务订单号
     */
    @NotBlank(message = "订单号不能为空")
    @Schema(description = "业务订单号")
    private String orderNo;

    /**
     * 支付方式：WECHAT_MP,ALIPAY_MP,BALANCE,DOUGONG等
     */
    @NotBlank(message = "支付方式不能为空")
    @Schema(description = "支付方式：WECHAT_MP, ALIPAY_MP, BALANCE，DOUGONG 等")
    private String payMethod;

    /**
     * 支付场景：MINI_PROGRAM,APP,H5,PC等
     * 接口文档字段名：scene
     */
    @Schema(description = "支付场景：MINI_PROGRAM, APP, H5, PC 等", example = "MINI_PROGRAM")
    private String scene;

    /**
     * 客户端IP
     */
    @Schema(description = "客户端IP，由服务端根据请求头推断并回填")
    private String clientIp;

    /**
     * 附加数据
     */
    @Schema(description = "附加数据，将在回调时原样返回")
    private String attach;

    /**
     * 同步跳转地址
     */
    @Schema(description = "同步跳转地址")
    private String returnUrl;

    /**
     * 微信登录code（用于实时获取openId）
     * 小程序调用 wx.login() 获取
     */
    @Schema(description = "微信登录code，用于实时获取openId，小程序调用wx.login()获取")
    private String code;
}