package com.example.ht.common.payment;

import com.example.ht.entity.OrderInfo;
import com.example.ht.payment.dto.VirtualPayCreateOrderDto;
import com.example.ht.payment.dto.VirtualPayResponseDto;
import com.example.ht.payment.entity.PaymentOrder;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 小程序虚拟支付创建订单分发器
 * 负责根据业务类型分发创建订单的请求
 */

@Slf4j
@Component
@RequiredArgsConstructor
public class MpVirtualPayCreateOrderDispatcher {
    private final MpVirtualPayCreateOrderHandlerRegistry registry;

    /**
     * 分发创建订单请求回调到对应的业务处理器
     * @param userId 用户ID
     * @param virtualPayCreateOrderDto 创建订单DTO
     * @param userIp 用户IP
     * @author BlackJack
     * @date 2026-01-13
     */
    @SneakyThrows
    public VirtualPayResponseDto dispatch(Long userId, VirtualPayCreateOrderDto virtualPayCreateOrderDto, String userIp) {
        log.info("【分发器】开始分发支付成功回调: userId={}, virtualPayCreateOrderDto={}, userIp={}",
                userId, virtualPayCreateOrderDto, userIp);

        MpVirtualPayCreateOrderHandler handler = registry.getHandler(virtualPayCreateOrderDto.getOrderType());
        if (handler != null) {
            log.info("【分发器】找到处理器: packageId={}, orderType={}, handler={}",
                    virtualPayCreateOrderDto.getPackageId(), virtualPayCreateOrderDto.getOrderType(), handler.getClass().getSimpleName());
            try {
                VirtualPayResponseDto responseDto = handler.handleCreateOrder(userId, virtualPayCreateOrderDto, userIp);
                log.info("【分发器】支付成功回调处理完成: packageId={}", virtualPayCreateOrderDto.getPackageId());
                return responseDto;
            } catch (Exception e) {
                log.error("【分发器】处理器执行异常: packageId={}, handler={}, error={}",
                        virtualPayCreateOrderDto.getPackageId(), handler.getClass().getSimpleName(), e.getMessage(), e);
                throw e;
            }
        } else {
            log.warn("【分发器】未找到订单类型 {} 的支付成功处理器，跳过业务处理, packageId={}",
                    virtualPayCreateOrderDto.getOrderType(), virtualPayCreateOrderDto.getPackageId());
        }
        return null;
    }
}
