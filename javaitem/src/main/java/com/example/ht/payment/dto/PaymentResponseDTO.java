package com.example.ht.payment.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 支付响应DTO
 *
 * @author ht
 * @since 2024-01-01
 */
@Data
@Schema(name = "PaymentResponseDTO", description = "支付订单/预下单响应")
public class PaymentResponseDTO {

    /**
     * 支付订单号
     */
    @Schema(description = "支付订单号")
    private String payOrderNo;

    /**
     * 业务订单号
     */
    @Schema(description = "业务订单号")
    private String orderNo;

    /**
     * 支付金额
     */
    @Schema(description = "支付金额，单位：元，字符串格式")
    private String payAmount;

    /**
     * 支付方式
     */
    @Schema(description = "支付方式")
    private String payMethod;

    /**
     * 支付状态
     */
    @Schema(description = "支付状态")
    private String payStatus;

    /**
     * 支付状态描述
     */
    @Schema(description = "支付状态描述")
    private String payStatusDesc;

    /**
     * 预支付交易会话标识
     */
    @Schema(description = "预支付交易会话标识")
    private String prepayId;

    /**
     * 调起支付的参数（JSON格式）
     */
    @Schema(description = "调起支付的参数（JSON格式）")
    private String payParams;

    /**
     * 过期时间
     */
    @Schema(description = "过期时间，字符串格式")
    private String expireTime;

    /**
     * 创建时间
     */
    @Schema(description = "创建时间，字符串格式")
    private String createTime;

    // 小程序支付参数
    @Schema(description = "小程序AppId")
    private String appId;
    @Schema(description = "时间戳")
    private String timeStamp;
    @Schema(description = "随机串")
    private String nonceStr;
    @JsonProperty("package")
    @Schema(description = "预支付包参数字段名为package")
    private String packageStr;
    @Schema(description = "签名类型")
    private String signType;
    @Schema(description = "签名")
    private String paySign;
    @Schema(description = "商户号")
    private String merchantNo;
}