package com.example.ht.controller;

import com.example.ht.payment.controller.PayController;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.PostMapping;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertFalse;

class RefundEntryPointClosureTest {

    @Test
    void directRefundEntryPointsAreNotExposed() {
        assertFalse(hasPostMapping(WxPayController.class, "/refund"));
        assertFalse(hasPostMapping(PayController.class, "/refund"));
        // 小程序卖家主动退款入口 /order/refund/seller/initiate 需保留
    }

    private boolean hasPostMapping(Class<?> controllerType, String path) {
        return Arrays.stream(controllerType.getDeclaredMethods())
                .map(method -> method.getAnnotation(PostMapping.class))
                .filter(mapping -> mapping != null)
                .flatMap(mapping -> Arrays.stream(mapping.value()))
                .anyMatch(path::equals);
    }
}
