package com.example.ht.dto;

import lombok.Data;

/**
 * 订单创建响应DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class OrderCreateResponseDTO {

    /**
     * 订单号
     */
    private String orderNo;

    /**
     * 支付金额
     */
    private String payAmount;

    /**
     * 订单状态
     */
    private String status;

    /**
     * 创建时间
     */
    private String createTime;
}