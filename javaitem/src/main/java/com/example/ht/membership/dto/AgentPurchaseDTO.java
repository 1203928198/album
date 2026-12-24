package com.example.ht.membership.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;

/**
 * 代理商购买请求DTO
 */
@Data
public class AgentPurchaseDTO {
    /** 代理商套餐ID */
    @NotNull(message = "套餐ID不能为空")
    private Long planId;
    
    /** 购买数量，默认1 */
    private Integer quantity = 1;
    
    /** 支付方式 */
    private String payMethod = "WECHAT_MP";
}
