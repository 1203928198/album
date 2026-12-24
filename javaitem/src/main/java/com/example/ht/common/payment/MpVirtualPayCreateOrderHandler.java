package com.example.ht.common.payment;

import com.example.ht.entity.OrderInfo;
import com.example.ht.enums.OrderType;
import com.example.ht.payment.dto.VirtualPayCreateOrderDto;
import com.example.ht.payment.dto.VirtualPayResponseDto;
import com.example.ht.payment.entity.PaymentOrder;

public interface MpVirtualPayCreateOrderHandler {
    /**
     * 获取支持的订单类型
     *
     * @return 订单类型
     */
    OrderType supportedOrderType();

    /**
     * 处理支付成功回调
     * @param userId 用户ID
     * @param dto 创建订单DTO
     * @param userIp 用户IP
     * @return 订单信息
     */
    VirtualPayResponseDto handleCreateOrder(Long userId, VirtualPayCreateOrderDto dto, String userIp) throws Exception;
}
