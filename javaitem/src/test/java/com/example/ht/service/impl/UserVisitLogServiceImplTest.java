package com.example.ht.service.impl;

import com.example.ht.dto.ShopVisitLogRequest;
import com.example.ht.shopstat.service.ShopStatService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import javax.servlet.http.HttpServletRequest;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link UserVisitLogServiceImpl} 店铺访问去重逻辑单元测试。
 */
class UserVisitLogServiceImplTest {

    private ShopStatService shopStatService;
    private StringRedisTemplate stringRedisTemplate;
    private ValueOperations<String, String> valueOperations;
    private UserVisitLogServiceImpl service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        shopStatService = mock(ShopStatService.class);
        stringRedisTemplate = mock(StringRedisTemplate.class);
        valueOperations = mock(ValueOperations.class);
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        service = new UserVisitLogServiceImpl(shopStatService, stringRedisTemplate, mock(com.example.ht.mapper.UserVisitLogMapper.class));
    }

    @Test
    void shopUserIdNull_returnsTrueWithoutAnyRedisAccess() {
        assertTrue(service.logShopVisit(1L, null, null, null));

        verify(stringRedisTemplate, never()).opsForValue();
        verify(shopStatService, never()).recordShopVisit(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void firstVisitByLoggedInUser_countsAndPersists() {
        when(valueOperations.setIfAbsent(eq("visit:dedup:u:100:200"), eq("1"), eq(10L), eq(TimeUnit.MINUTES)))
                .thenReturn(true);

        boolean result = service.logShopVisit(100L, 200L, new ShopVisitLogRequest(), mock(HttpServletRequest.class));

        assertTrue(result);
        verify(shopStatService).recordShopVisit(eq(100L), eq(200L), any(), any(), any(), any(), any());
    }

    @Test
    void repeatedVisitWithinWindowByLoggedInUser_isDeduped() {
        when(valueOperations.setIfAbsent(eq("visit:dedup:u:100:200"), eq("1"), eq(10L), eq(TimeUnit.MINUTES)))
                .thenReturn(false);

        boolean result = service.logShopVisit(100L, 200L, new ShopVisitLogRequest(), mock(HttpServletRequest.class));

        assertTrue(result);
        verify(shopStatService, never()).recordShopVisit(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void anonymousUser_dedupKeyUsesClientIp() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("X-Forwarded-For")).thenReturn("203.0.113.7");
        when(valueOperations.setIfAbsent(eq("visit:dedup:ip:203.0.113.7:200"), eq("1"), eq(10L), eq(TimeUnit.MINUTES)))
                .thenReturn(true);

        boolean result = service.logShopVisit(null, 200L, new ShopVisitLogRequest(), request);

        assertTrue(result);
        verify(shopStatService).recordShopVisit(eq(null), eq(200L), any(), any(), any(), any(), eq("203.0.113.7"));
    }

    @Test
    void anonymousUserWithoutIp_usesUnknownFallback() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("X-Forwarded-For")).thenReturn(null);
        when(request.getHeader("X-Real-IP")).thenReturn(null);
        when(request.getRemoteAddr()).thenReturn(null);
        when(valueOperations.setIfAbsent(eq("visit:dedup:ip:unknown:200"), eq("1"), eq(10L), eq(TimeUnit.MINUTES)))
                .thenReturn(true);

        boolean result = service.logShopVisit(null, 200L, new ShopVisitLogRequest(), request);

        assertTrue(result);
        verify(shopStatService).recordShopVisit(eq(null), eq(200L), any(), any(), any(), any(), eq(null));
    }

    @Test
    void redisException_fallsThroughAndCounts() {
        when(valueOperations.setIfAbsent(any(), any(), anyLong(), any())).thenThrow(new RuntimeException("redis down"));

        boolean result = service.logShopVisit(100L, 200L, new ShopVisitLogRequest(), mock(HttpServletRequest.class));

        assertTrue(result);
        verify(shopStatService).recordShopVisit(eq(100L), eq(200L), any(), any(), any(), any(), any());
    }

    @Test
    void ipAddressPassedToRecordShopVisit_usesForwardedForFirstEntry() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("X-Forwarded-For")).thenReturn("198.51.100.9, 10.0.0.1");
        when(valueOperations.setIfAbsent(eq("visit:dedup:u:5:9"), eq("1"), eq(10L), eq(TimeUnit.MINUTES)))
                .thenReturn(true);

        service.logShopVisit(5L, 9L, new ShopVisitLogRequest(), request);

        ArgumentCaptor<String> ipCaptor = ArgumentCaptor.forClass(String.class);
        verify(shopStatService).recordShopVisit(eq(5L), eq(9L), any(), any(), any(), any(), ipCaptor.capture());
        assertEquals("198.51.100.9", ipCaptor.getValue());
    }

    @Test
    void requestBodyFieldsPropagated() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        ShopVisitLogRequest body = new ShopVisitLogRequest();
        body.setPageUrl("/pages/shop/home");
        body.setReferrerUrl("/pages/index");
        body.setDeviceType("android");
        when(request.getHeader("User-Agent")).thenReturn("wechat-miniapp");
        when(valueOperations.setIfAbsent(any(), any(), anyLong(), any())).thenReturn(true);

        service.logShopVisit(1L, 2L, body, request);

        ArgumentCaptor<String> urlCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> refCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> deviceCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> uaCaptor = ArgumentCaptor.forClass(String.class);
        verify(shopStatService).recordShopVisit(eq(1L), eq(2L), urlCaptor.capture(), refCaptor.capture(),
                deviceCaptor.capture(), uaCaptor.capture(), any());
        assertEquals("/pages/shop/home", urlCaptor.getValue());
        assertEquals("/pages/index", refCaptor.getValue());
        assertEquals("android", deviceCaptor.getValue());
        assertEquals("wechat-miniapp", uaCaptor.getValue());
    }
}
