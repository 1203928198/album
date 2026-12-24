package com.example.ht.common.payment;

import com.example.ht.enums.OrderType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 虚拟支付创建订单处理器注册表
 * 自动发现并管理所有 MpVirtualPayCreateOrderHandler 实现
 *
 */
@Slf4j
@Component
public class MpVirtualPayCreateOrderHandlerRegistry {

    private final Map<Integer, MpVirtualPayCreateOrderHandler> handlers = new HashMap<>();

    /**
     * 构造函数，通过 Spring 依赖注入自动发现所有 Handler
     *
     * @param handlerList 所有 MpVirtualPayCreateOrderHandler 实现类列表
     */
    @Autowired
    public MpVirtualPayCreateOrderHandlerRegistry(List<MpVirtualPayCreateOrderHandler> handlerList) {
        for (MpVirtualPayCreateOrderHandler handler : handlerList) {
            OrderType orderType = handler.supportedOrderType();
            if (handlers.containsKey(orderType.getCode())) {
                throw new IllegalStateException(
                    "Duplicate PaymentSuccessHandler for OrderType: " + orderType.getName() + 
                    ", existing: " + handlers.get(orderType.getCode()).getClass().getSimpleName() +
                    ", new: " + handler.getClass().getSimpleName());
            }
            handlers.put(orderType.getCode(), handler);
            log.info("注册虚拟支付创建订单处理器: orderType={}, handler={}",
                orderType.getName(), handler.getClass().getSimpleName());
        }
        log.info("虚拟支付创建订单处理器注册完成，共注册 {} 个处理器", handlers.size());
    }

    /**
     * 根据订单类型获取创建订单处理器
     *
     * @param orderType 订单类型代码
     * @return 对应的处理器，如果不存在则返回 null
     */
    public MpVirtualPayCreateOrderHandler getHandler(Integer orderType) {
        return handlers.get(orderType);
    }
}
