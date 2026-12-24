package com.example.ht.dto;

import lombok.Data;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * 充值请求数据传输对象
 */
@Data
public class RechargeRequestDTO {
    
    /**
     * 用户ID
     */
    @NotNull(message = "用户ID不能为空")
    private Long userId;
    
    /**
     * 充值金额
     */
    @NotNull(message = "充值金额不能为空")
    @DecimalMin(value = "0.01", message = "充值金额必须大于0")
    private BigDecimal amount;
    
    /**
     * 支付方式：1-微信支付，2-支付宝，3-银行卡
     */
    @NotNull(message = "支付方式不能为空")
    private Integer payMethod;
    
    /**
     * 备注
     */
    private String remark;
}
