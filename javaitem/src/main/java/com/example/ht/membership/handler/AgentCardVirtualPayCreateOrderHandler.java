package com.example.ht.membership.handler;

import com.example.ht.common.payment.MpVirtualPayCreateOrderHandler;
import com.example.ht.enums.OrderType;
import com.example.ht.membership.service.MembershipService;
import com.example.ht.payment.dto.VirtualPayCreateOrderDto;
import com.example.ht.payment.dto.VirtualPayResponseDto;
import com.example.ht.storage.service.StoragePackageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 微信虚拟支付购买代理商卡密订单处理器
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AgentCardVirtualPayCreateOrderHandler implements MpVirtualPayCreateOrderHandler {
    private final MembershipService membershipService;

    /**
     * 获取支持的订单类型
     *
     * @return 订单类型
     */
    @Override
    public OrderType supportedOrderType() {
        return OrderType.AGENT_CARD_PURCHASE;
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
        return membershipService.purchaseAgentCardByWechatVirtualPay(userId, dto.getPackageId(), dto.getQuantity(), dto.getWxCode(), userIp);
    }
}
