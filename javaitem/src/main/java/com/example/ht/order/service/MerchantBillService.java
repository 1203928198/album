package com.example.ht.order.service;

import com.example.ht.dto.MerchantBillCreateDTO;
import com.example.ht.dto.OrderCreateResponseDTO;

/**
 * 商家开单（代客下单）
 */
public interface MerchantBillService {

    /**
     * 卖家为客户创建订单
     *
     * @param sellerId 当前登录卖家
     * @param dto      开单参数
     */
    OrderCreateResponseDTO create(Long sellerId, MerchantBillCreateDTO dto);
}
