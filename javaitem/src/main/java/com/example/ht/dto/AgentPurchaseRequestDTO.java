package com.example.ht.dto;

import lombok.Data;

import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import java.io.Serializable;

/**
 * 代理商购买请求DTO
 *
 * @author ht
 * @since 2025-12-02
 */
@Data
public class AgentPurchaseRequestDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 代理商套餐ID
     */
    @NotNull(message = "套餐ID不能为空")
    private Long packageId;

    /**
     * 购买数量
     */
    @NotNull(message = "购买数量不能为空")
    @Min(value = 1, message = "购买数量至少为1")
    private Integer quantity;

    /**
     * 支付方式
     */
    @NotNull(message = "支付方式不能为空")
    private String paymentMethod;
}
