package com.example.ht.shop.cache;

import cn.hutool.json.JSONUtil;
import com.example.ht.shop.dto.ShopHomeDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link ShopHomeSwrCacheService} SWR 长效缓存逻辑单元测试。
 */
class ShopHomeSwrCacheServiceTest {

    private StringRedisTemplate stringRedisTemplate;
    private ValueOperations<String, String> valueOperations;
    private Executor executor;
    private ShopHomeSwrCacheService service;

    private static final String DATA_KEY = "shopHome:swr:data:home:abc:null";
    private static final String TS_KEY = "shopHome:swr:ts:home:abc:null";
    private static final String REFRESHING_KEY = "shopHome:swr:refreshing:home:abc:null";

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        stringRedisTemplate = mock(StringRedisTemplate.class);
        valueOperations = mock(ValueOperations.class);
        executor = Runnable::run; // 同步执行异步任务，便于断言
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        service = new ShopHomeSwrCacheService(stringRedisTemplate, executor);
    }

    private ShopHomeDTO sampleDto() {
        ShopHomeDTO dto = new ShopHomeDTO();
        dto.setShopId(1L);
        dto.setShopName("测试店铺");
        return dto;
    }

    /** 设置：数据命中 + 时间戳陈旧（60s 前）+ 刷新标记可抢占。 */
    private void stubStaleCache() {
        when(valueOperations.get(DATA_KEY)).thenReturn(JSONUtil.toJsonStr(sampleDto()));
        when(valueOperations.get(TS_KEY))
                .thenReturn(String.valueOf(System.currentTimeMillis() - 60_000L));
        when(valueOperations.setIfAbsent(eq(REFRESHING_KEY), eq("1"), eq(60L), eq(TimeUnit.SECONDS)))
                .thenReturn(true);
    }

    @Test
    void cacheHit_returnsCachedValueAndSkipsLoader() {
        when(valueOperations.get(DATA_KEY)).thenReturn(JSONUtil.toJsonStr(sampleDto()));
        // 时间戳存在且足够新 → 不触发刷新
        when(valueOperations.get(TS_KEY))
                .thenReturn(String.valueOf(System.currentTimeMillis()));

        AtomicInteger loaderCalls = new AtomicInteger();
        Supplier<ShopHomeDTO> loader = () -> {
            loaderCalls.incrementAndGet();
            return sampleDto();
        };

        ShopHomeDTO result = service.get("home:abc:null", ShopHomeDTO.class, loader);

        assertEquals(1L, result.getShopId());
        assertEquals(0, loaderCalls.get());
        // 新鲜缓存不应尝试抢占刷新标记
        verify(valueOperations, never()).setIfAbsent(anyString(), anyString(), anyLong(), any());
    }

    @Test
    void cacheMiss_loadsAndWritesCache() {
        when(valueOperations.get(DATA_KEY)).thenReturn(null);

        AtomicInteger loaderCalls = new AtomicInteger();
        ShopHomeDTO fresh = sampleDto();
        Supplier<ShopHomeDTO> loader = () -> {
            loaderCalls.incrementAndGet();
            return fresh;
        };

        ShopHomeDTO result = service.get("home:abc:null", ShopHomeDTO.class, loader);

        assertSame(fresh, result);
        assertEquals(1, loaderCalls.get());
        verify(valueOperations).set(eq(DATA_KEY), anyString(), eq(600L), eq(TimeUnit.SECONDS));
        verify(valueOperations).set(eq(TS_KEY), anyString(), eq(600L), eq(TimeUnit.SECONDS));
    }

    @Test
    void staleCache_returnsOldValueAndTriggersAsyncRefresh() {
        stubStaleCache();

        AtomicInteger loaderCalls = new AtomicInteger();
        ShopHomeDTO fresh = new ShopHomeDTO();
        fresh.setShopId(2L);
        fresh.setShopName("新数据");
        Supplier<ShopHomeDTO> loader = () -> {
            loaderCalls.incrementAndGet();
            return fresh;
        };

        ShopHomeDTO result = service.get("home:abc:null", ShopHomeDTO.class, loader);

        // 返回旧值（SWR 核心）
        assertEquals(1L, result.getShopId());
        // loader 在后台刷新时被调用，且刷新结果写回缓存
        assertEquals(1, loaderCalls.get());
        // 抢占标记 + 任务完成后释放标记
        verify(valueOperations).setIfAbsent(eq(REFRESHING_KEY), eq("1"), eq(60L), eq(TimeUnit.SECONDS));
        verify(stringRedisTemplate).delete(REFRESHING_KEY);
        verify(valueOperations).set(eq(DATA_KEY), anyString(), eq(600L), eq(TimeUnit.SECONDS));
    }

    @Test
    void freshCache_noRefreshTriggered() {
        when(valueOperations.get(DATA_KEY)).thenReturn(JSONUtil.toJsonStr(sampleDto()));
        when(valueOperations.get(TS_KEY))
                .thenReturn(String.valueOf(System.currentTimeMillis() - 5_000L)); // 5s 前，未到 30s

        AtomicInteger loaderCalls = new AtomicInteger();
        service.get("home:abc:null", ShopHomeDTO.class, () -> {
            loaderCalls.incrementAndGet();
            return sampleDto();
        });

        assertEquals(0, loaderCalls.get());
        verify(valueOperations, never()).setIfAbsent(anyString(), anyString(), anyLong(), any());
    }

    @Test
    void refreshingFlagBusy_skipsRefreshKeepsOldValue() {
        when(valueOperations.get(DATA_KEY)).thenReturn(JSONUtil.toJsonStr(sampleDto()));
        when(valueOperations.get(TS_KEY))
                .thenReturn(String.valueOf(System.currentTimeMillis() - 60_000L));
        // 刷新标记已被其他请求抢占 → 跳过本次刷新
        when(valueOperations.setIfAbsent(eq(REFRESHING_KEY), eq("1"), eq(60L), eq(TimeUnit.SECONDS)))
                .thenReturn(false);

        AtomicInteger loaderCalls = new AtomicInteger();
        ShopHomeDTO result = service.get("home:abc:null", ShopHomeDTO.class, () -> {
            loaderCalls.incrementAndGet();
            return sampleDto();
        });

        assertEquals(1L, result.getShopId());
        assertEquals(0, loaderCalls.get());
        verify(stringRedisTemplate, never()).delete(REFRESHING_KEY);
    }

    @Test
    void redisReadFailure_fallsThroughToLoader() {
        when(valueOperations.get(DATA_KEY))
                .thenThrow(new RuntimeException("redis read error"));

        ShopHomeDTO fresh = sampleDto();
        AtomicInteger loaderCalls = new AtomicInteger();
        ShopHomeDTO result = service.get("home:abc:null", ShopHomeDTO.class, () -> {
            loaderCalls.incrementAndGet();
            return fresh;
        });

        assertSame(fresh, result);
        assertEquals(1, loaderCalls.get());
    }

    @Test
    void nullLoaderResult_isNotCached() {
        when(valueOperations.get(DATA_KEY)).thenReturn(null);

        ShopHomeDTO result = service.get("home:abc:null", ShopHomeDTO.class, () -> null);

        assertNull(result);
        verify(valueOperations, never()).set(anyString(), anyString(), anyLong(), any());
    }

    @Test
    void deserializationFailure_treatedAsMiss() {
        when(valueOperations.get(DATA_KEY)).thenReturn("{not-json");

        ShopHomeDTO fresh = sampleDto();
        ShopHomeDTO result = service.get("home:abc:null", ShopHomeDTO.class, () -> fresh);

        assertSame(fresh, result);
    }

    @Test
    void multipleStaleRequests_refreshExecutedOncePerInterval() {
        // 第一次：陈旧 → 抢占标记成功 → 触发刷新（同步 executor 内完成任务并释放标记）
        stubStaleCache();

        AtomicInteger loaderCalls = new AtomicInteger();
        Supplier<ShopHomeDTO> loader = () -> {
            loaderCalls.incrementAndGet();
            return sampleDto();
        };

        service.get("home:abc:null", ShopHomeDTO.class, loader);
        // 第二次：模拟刷新后时间戳已更新 → 不再触发
        when(valueOperations.get(TS_KEY))
                .thenReturn(String.valueOf(System.currentTimeMillis()));
        service.get("home:abc:null", ShopHomeDTO.class, loader);

        assertEquals(1, loaderCalls.get());
        verify(valueOperations, times(1)).setIfAbsent(eq(REFRESHING_KEY), eq("1"), eq(60L), eq(TimeUnit.SECONDS));
    }

    @Test
    void refreshingFlagReleasedEvenWhenLoaderFails() {
        when(valueOperations.get(DATA_KEY)).thenReturn(JSONUtil.toJsonStr(sampleDto()));
        when(valueOperations.get(TS_KEY))
                .thenReturn(String.valueOf(System.currentTimeMillis() - 60_000L));
        when(valueOperations.setIfAbsent(eq(REFRESHING_KEY), eq("1"), eq(60L), eq(TimeUnit.SECONDS)))
                .thenReturn(true);

        Supplier<ShopHomeDTO> failingLoader = () -> {
            throw new RuntimeException("build failed");
        };

        service.get("home:abc:null", ShopHomeDTO.class, failingLoader);

        // loader 抛异常后标记仍被释放（finally）
        verify(stringRedisTemplate).delete(REFRESHING_KEY);
    }
}
