package com.example.ht.controller;

import com.example.ht.entity.OrderInfo;
import com.example.ht.entity.RefundOrder;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.mapper.RefundOrderMapper;
import com.github.binarywang.wxpay.service.WxPayService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WxPayControllerSecurityTest {

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void refundQueryRejectsAnotherUsersOrderBeforeCallingWechat() throws Exception {
        WxPayService wxPayService = mock(WxPayService.class);
        OrderInfoMapper orderInfoMapper = mock(OrderInfoMapper.class);
        OrderInfo foreignOrder = order(200L, 300L, "ORDER-OTHER");
        when(orderInfoMapper.selectByOrderNo("ORDER-OTHER")).thenReturn(foreignOrder);
        authenticateAs(100L);

        assertThrows(AccessDeniedException.class,
                () -> controller(wxPayService, orderInfoMapper, mock(RefundOrderMapper.class))
                        .refundQuery(null, "ORDER-OTHER", null, null));
        verify(wxPayService, never()).refundQuery(null, "ORDER-OTHER", null, null);
    }

    @Test
    void refundQueryAllowsTheOrdersOwner() throws Exception {
        WxPayService wxPayService = mock(WxPayService.class);
        OrderInfoMapper orderInfoMapper = mock(OrderInfoMapper.class);
        OrderInfo ownOrder = order(100L, 300L, "ORDER-MINE");
        when(orderInfoMapper.selectByOrderNo("ORDER-MINE")).thenReturn(ownOrder);
        authenticateAs(100L);

        controller(wxPayService, orderInfoMapper, mock(RefundOrderMapper.class))
                .refundQuery(null, "ORDER-MINE", null, null);

        verify(wxPayService).refundQuery(null, "ORDER-MINE", null, null);
    }

    @Test
    void refundQueryRejectsAnotherUsersRefundNumber() throws Exception {
        WxPayService wxPayService = mock(WxPayService.class);
        OrderInfoMapper orderInfoMapper = mock(OrderInfoMapper.class);
        RefundOrderMapper refundOrderMapper = mock(RefundOrderMapper.class);
        RefundOrder foreignRefund = new RefundOrder();
        foreignRefund.setId(30L);
        foreignRefund.setOrderId(20L);
        when(refundOrderMapper.selectByRefundNo("REFUND-OTHER")).thenReturn(foreignRefund);
        when(orderInfoMapper.selectById(20L)).thenReturn(order(200L, 300L, "ORDER-OTHER"));
        authenticateAs(100L);

        assertThrows(AccessDeniedException.class,
                () -> controller(wxPayService, orderInfoMapper, refundOrderMapper)
                        .refundQuery(null, null, "REFUND-OTHER", null));
        verify(wxPayService, never()).refundQuery(null, null, "REFUND-OTHER", null);
    }

    private WxPayController controller(WxPayService wxPayService, OrderInfoMapper orderInfoMapper,
                                        RefundOrderMapper refundOrderMapper) {
        return new WxPayController(wxPayService, orderInfoMapper, refundOrderMapper);
    }

    private OrderInfo order(Long userId, Long sellerId, String orderNo) {
        OrderInfo order = new OrderInfo();
        order.setId(20L);
        order.setUserId(userId);
        order.setSellerId(sellerId);
        order.setOrderNo(orderNo);
        return order;
    }

    private void authenticateAs(Long userId) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(String.valueOf(userId), null));
    }
}
