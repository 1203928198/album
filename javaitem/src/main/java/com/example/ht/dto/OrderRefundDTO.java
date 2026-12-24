package com.example.ht.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;

/**
 * 订单退款请求（接口文档 /order/refund 要求的入参）
 */
@Data
@Schema(name = "OrderRefundDTO", description = "订单退款入参：{orderNo, reason, amount, refundType, description}")
public class OrderRefundDTO {

    /** 订单号 */
    @NotBlank(message = "订单号不能为空")
    private String orderNo;

    /** 退款原因 */
    @NotBlank(message = "退款原因不能为空")
    private String reason;

    /** 金额（字符串，小数，示例：198.00） */
    @NotBlank(message = "退款金额不能为空")
    @Pattern(regexp = "^\\d+(\\.\\d{1,2})?$", message = "金额格式不正确")
    private String amount;
    
    /** 退款类型：仅退款 或 退货退款 */
    private String refundType;
    
    /** 退款说明 */
    private String description;
    
    /** 退款凭证图片（逗号分隔的URL） */
    private String proofImages;
}

