package com.example.ht.membership.handler;

import com.example.ht.common.payment.MpVirtualPayCreateOrderHandler;
import com.example.ht.enums.OrderType;
import com.example.ht.membership.service.MembershipService;
import com.example.ht.payment.dto.VirtualPayCreateOrderDto;
import com.example.ht.payment.dto.VirtualPayResponseDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 会员卡密购买订单虚拟支付创建订单处理器
 * 只处理会员卡密购买（OrderType=4, packageId 指向 admin_package 表）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CardVirtualPayCreateOrderHandler implements MpVirtualPayCreateOrderHandler {
    private final MembershipService membershipService;
    /**
     * 获取支持的订单类型
     *
     * @return 订单类型
     */
    @Override
    public OrderType supportedOrderType() {
        return OrderType.CARD_PURCHASE;
    }

    /**
     * 处理支付成功回调
     * @param userId 用户ID
     * @param dto 创建订单DTO
     * @param userIp 用户IP
     * @return 订单信息
     */
    @Override
    public VirtualPayResponseDto handleCreateOrder(Long userId, VirtualPayCreateOrderDto dto, String userIp) throws Exception {
        return membershipService.purchaseAgensthroughByWechatVirtualPayAlone(userId, dto.getPackageId(), dto.getQuantity(), dto.getWxCode(), userIp);
    }
}
