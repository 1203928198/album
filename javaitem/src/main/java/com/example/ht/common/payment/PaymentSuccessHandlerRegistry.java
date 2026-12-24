package com.example.ht.common.payment;

import com.example.ht.enums.OrderType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 支付成功处理器注册表
 * 自动发现并管理所有 PaymentSuccessHandler 实现
 *
 * @author BlackJack
 * @date 2026-01-13
 */
@Slf4j
@Component
public class PaymentSuccessHandlerRegistry {

    private final Map<Integer, PaymentSuccessHandler> handlers = new HashMap<>();

    /**
     * 构造函数，通过 Spring 依赖注入自动发现所有 Handler
     *
     * @param handlerList 所有 PaymentSuccessHandler 实现类列表
     * @author BlackJack
     * @date 2026-01-13
     */
    @Autowired
    public PaymentSuccessHandlerRegistry(List<PaymentSuccessHandler> handlerList) {
        for (PaymentSuccessHandler handler : handlerList) {
            OrderType orderType = handler.supportedOrderType();
            if (handlers.containsKey(orderType.getCode())) {
                throw new IllegalStateException(
                    "Duplicate PaymentSuccessHandler for OrderType: " + orderType.getName() + 
                    ", existing: " + handlers.get(orderType.getCode()).getClass().getSimpleName() +
                    ", new: " + handler.getClass().getSimpleName());
            }
            handlers.put(orderType.getCode(), handler);
            log.info("注册支付成功处理器: orderType={}, handler={}", 
                orderType.getName(), handler.getClass().getSimpleName());
        }
        log.info("支付成功处理器注册完成，共注册 {} 个处理器", handlers.size());
    }

    /**
     * 根据订单类型获取处理器
     *
     * @param orderType 订单类型代码
     * @return 对应的处理器，如果不存在则返回 null
     * @author BlackJack
     * @date 2026-01-13
     */
    public PaymentSuccessHandler getHandler(Integer orderType) {
        return handlers.get(orderType);
    }
}
