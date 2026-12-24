package com.example.ht.shopstat.service.impl;

import com.example.ht.common.Result;
import com.example.ht.product.service.ProductEsService;
import com.example.ht.shop.controller.ShopController;
import com.example.ht.shop.entity.ShopInfo;
import com.example.ht.shop.mapper.ShopInfoMapper;
import com.example.ht.shopstat.dto.ShopStatDTO;
import com.example.ht.shopstat.es.ShopStatViewElasticsearchService;
import com.example.ht.shopstat.mapper.ShopStatMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Exercises the real statistics service and controller without a database, Redis or ES connection. */
class ShopStatsSummaryTest {
    private ShopInfoMapper shops;
    private ShopStatMapper stats;
    private JdbcTemplate jdbc;
    private ValueOperations<String, String> values;
    private ShopStatViewElasticsearchService es;
    private ProductEsService products;
    private ShopStatServiceImpl service;
    private ShopController controller;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        SecurityContextHolder.clearContext();
        shops = mock(ShopInfoMapper.class);
        stats = mock(ShopStatMapper.class);
        jdbc = mock(JdbcTemplate.class);
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        es = mock(ShopStatViewElasticsearchService.class);
        products = mock(ProductEsService.class);
        service = new ShopStatServiceImpl(stats, shops, redis, jdbc,
                null, null, null, null, null, es, null, products);
        controller = new ShopController(null, null, shops, null, null, null, null, null, service, null);
    }

    private void existingShop() {
        ShopInfo shop = new ShopInfo();
        shop.setId(521L);
        shop.setUserId(1054L);
        when(shops.selectOne(any())).thenReturn(shop);
    }

    @Test
    void statisticsWithoutShopIdKeepTheirValuesAndUseTheRealShopRelation() {
        existingShop();
        Map<String, Object> document = new HashMap<>();
        document.put("productTotal", 99L);
        document.put("dynamicNum", 3L);
        document.put("popularity", 8L);
        when(es.getUserStat(1054L)).thenReturn(document);
        ShopStatDTO result = service.getByUserId(1054L);
        assertEquals(521L, result.getShopId());
        assertEquals(99L, result.getProductTotal());
        assertEquals(3L, result.getDynamicNum());
        assertEquals(8L, result.getPopularity());
        verify(shops, times(1)).selectOne(any());
        verifyNoInteractions(stats, jdbc);
    }

    @Test
    void existingShopReturnsSuccessfulSummaryWhenStatisticsAreMissing() {
        existingShop();
        when(es.getUserStat(1054L)).thenReturn(Collections.emptyMap());
        when(products.countMyProductsAllStatusExact(1054L)).thenReturn(700L);
        Result<Map<String, Object>> result = controller.statsSummary(1054L);
        assertTrue(result.getSuccess());
        assertEquals(200, result.getCode());
        assertEquals(0L, result.getData().get("todayDynamicCount"));
        assertEquals(0L, result.getData().get("shopVisitCount"));
        assertEquals(700L, result.getData().get("totalDynamicCount"));
        verifyNoInteractions(stats, jdbc);
    }

    @Test
    void staleStatisticsCannotTurnANonexistentShopIntoAnExistingShop() {
        when(es.getUserStat(1054L)).thenReturn(Collections.singletonMap("shopId", 999L));
        Result<Map<String, Object>> result = controller.statsSummary(1054L);
        assertFalse(result.getSuccess());
        assertEquals(404, result.getCode());
        verifyNoInteractions(products, stats, jdbc);
    }

    @Test
    void unavailableRedisStillResolvesTheShopWithoutReadingStatisticsTables() {
        existingShop();
        when(values.get(anyString())).thenThrow(new IllegalStateException("Redis unavailable"));
        when(es.getUserStat(1054L)).thenReturn(Collections.emptyMap());
        assertEquals(521L, service.getByUserId(1054L).getShopId());
        verifyNoInteractions(stats, jdbc);
    }

    @Test
    void noTargetAndNoLoginStillReturnsUnauthorized() {
        assertEquals(401, controller.statsSummary(null).getCode());
        verifyNoInteractions(es, shops, products, stats, jdbc);
    }
}
