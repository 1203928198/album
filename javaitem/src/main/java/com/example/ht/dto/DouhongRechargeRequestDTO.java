package com.example.ht.dto;

import lombok.Data;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 斗洪支付充值请求DTO
 *
 * @author ht
 * @since 2025-12-02
 */
@Data
public class DouhongRechargeRequestDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 充值金额（元）
     */
    @NotNull(message = "充值金额不能为空")
    @DecimalMin(value = "1.0", message = "充值金额不能小于1元")
    private BigDecimal amount;

    /**
     * 支付方式：1-微信，2-支付宝
     */
    @NotNull(message = "支付方式不能为空")
    private Integer payMethod;

    /**
     * 充值备注（可选）
     */
    private String remark;

    /**
     * 回调地址（可选，使用默认配置）
     */
    private String notifyUrl;
}
