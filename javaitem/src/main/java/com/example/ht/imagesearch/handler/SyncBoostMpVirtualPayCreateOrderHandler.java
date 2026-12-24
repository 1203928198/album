package com.example.ht.imagesearch.handler;

import com.example.ht.common.payment.MpVirtualPayCreateOrderHandler;
import com.example.ht.enums.OrderType;
import com.example.ht.imagesearch.service.SyncBoostUserService;
import com.example.ht.payment.dto.VirtualPayCreateOrderDto;
import com.example.ht.payment.dto.VirtualPayResponseDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 微信虚拟支付购买同步加速套餐订单处理器
 *
 * <p>实现 {@link MpVirtualPayCreateOrderHandler}，由 MpVirtualPayCreateOrderHandlerRegistry
 * 按 OrderType.SYNC_BOOST(10) 自动注册，使统一入口 /virtualPayment/purchase
 * （VirtualPayCreateOrderDto.orderType = OrderType.SYNC_BOOST.getCode()）可购买同步加速套餐。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SyncBoostMpVirtualPayCreateOrderHandler implements MpVirtualPayCreateOrderHandler {

    private final SyncBoostUserService syncBoostUserService;

    @Override
    public OrderType supportedOrderType() {
        return OrderType.SYNC_BOOST;
    }

    @Override
    public VirtualPayResponseDto handleCreateOrder(Long userId, VirtualPayCreateOrderDto dto, String userIp) throws Exception {
        log.info("同步加速套餐微信虚拟支付下单: userId={}, packageId={}, quantity={}",
                userId, dto.getPackageId(), dto.getQuantity());
        // quantity 由套餐自身天数决定，购买数量暂固定按 1 份处理（与 storage 模板一致）
        return syncBoostUserService.purchaseByWechatVirtualPay(
                userId, dto.getPackageId(), dto.getWxCode(), userIp);
    }
}
