package com.example.ht.imagesearch.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link ImageSearchStatsSwrCache} 单元测试。
 *
 * <p>覆盖管理端统计页性能改造的关键语义（2026-10-31）：
 * <ol>
 *   <li>未命中 → 同步执行 loader 并写缓存（首次请求仍慢一次，行为与改造前一致）；</li>
 *   <li>命中且新鲜 → 直接返回缓存，<b>不再打上游</b>（页面轮询秒回的核心）；</li>
 *   <li>命中但过期 → 立即返回旧值 + 后台异步重建（SWR，用户不等冷查）；</li>
 *   <li>后台重建失败 → 保留旧值、释放单飞标记，不影响页面；</li>
 *   <li>{@code evictAll} → 精确删除登记过的 key（"重新读取统计"后必须看到新值）；</li>
 *   <li>开关关闭 / Redis 异常 → 退化为直接执行 loader，不能让管理端报错。</li>
 * </ol>
 */
class ImageSearchStatsSwrCacheTest {

    private static final String CACHE_KEY = "overview:2:total::";
    private static final String DATA_KEY = "imageSearch:stats:swr:data:" + CACHE_KEY;
    private static final String TS_KEY = "imageSearch:stats:swr:ts:" + CACHE_KEY;
    private static final String REFRESHING_KEY = "imageSearch:stats:swr:refreshing:" + CACHE_KEY;
    private static final String KEY_SET = "imageSearch:stats:swr:keys";

    private StringRedisTemplate redisTemplate;
    private ValueOperations<String, String> valueOperations;
    private SetOperations<String, String> setOperations;
    private ImageSearchStatsSwrCache cache;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redisTemplate = mock(StringRedisTemplate.class);
        valueOperations = mock(ValueOperations.class);
        setOperations = mock(SetOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(redisTemplate.opsForSet()).thenReturn(setOperations);
        // 用同步执行器模拟后台刷新，便于断言
        Executor executor = Runnable::run;
        cache = new ImageSearchStatsSwrCache(redisTemplate, new ObjectMapper(), executor);
        // @Value 字段在单测里不会被注入，这里手工赋值（与生产配置默认值一致：开启 / 30s 新鲜期 / 600s TTL）
        ReflectionTestUtils.setField(cache, "enabled", true);
        ReflectionTestUtils.setField(cache, "freshSeconds", 30L);
        ReflectionTestUtils.setField(cache, "dataTtlSeconds", 600L);
    }

    private Map<String, Object> payload(long totalImages) {
        Map<String, Object> map = new HashMap<String, Object>();
        map.put("totalImages", totalImages);
        return map;
    }

    private String json(long totalImages) throws Exception {
        return new ObjectMapper().writeValueAsString(payload(totalImages));
    }

    @Test
    void cacheMiss_runsLoaderAndWritesCache() {
        when(valueOperations.get(DATA_KEY)).thenReturn(null);

        AtomicInteger calls = new AtomicInteger();
        Map<String, Object> fresh = payload(100L);
        Supplier<Map<String, Object>> loader = () -> {
            calls.incrementAndGet();
            return fresh;
        };

        Map<String, Object> result = cache.get(CACHE_KEY, loader);

        assertSame(fresh, result);
        assertEquals(1, calls.get());
        // 数据 + 时间戳写入，且把 key 登记进集合（供 evictAll 精确删除）
        verify(valueOperations).set(eq(DATA_KEY), anyString(), eq(600L), eq(TimeUnit.SECONDS));
        verify(valueOperations).set(eq(TS_KEY), anyString(), eq(600L), eq(TimeUnit.SECONDS));
        verify(setOperations).add(KEY_SET, CACHE_KEY);
    }

    @Test
    void freshCacheHit_returnsCachedValueWithoutCallingLoader() throws Exception {
        when(valueOperations.get(DATA_KEY)).thenReturn(json(100L));
        when(valueOperations.get(TS_KEY)).thenReturn(String.valueOf(System.currentTimeMillis()));

        AtomicInteger calls = new AtomicInteger();
        Map<String, Object> result = cache.get(CACHE_KEY, () -> {
            calls.incrementAndGet();
            return payload(999L);
        });

        assertEquals(100L, ((Number) result.get("totalImages")).longValue());
        assertEquals(0, calls.get(), "新鲜期内不得再打上游（否则页面轮询仍会等 6~7 秒）");
        verify(valueOperations, never()).setIfAbsent(anyString(), anyString(), anyLong(), any());
    }

    @Test
    void staleCacheHit_returnsOldValueAndRefreshesInBackground() throws Exception {
        when(valueOperations.get(DATA_KEY)).thenReturn(json(100L));
        when(valueOperations.get(TS_KEY))
                .thenReturn(String.valueOf(System.currentTimeMillis() - 60_000L));
        when(valueOperations.setIfAbsent(eq(REFRESHING_KEY), eq("1"), eq(120L), eq(TimeUnit.SECONDS)))
                .thenReturn(true);

        AtomicInteger calls = new AtomicInteger();
        Map<String, Object> result = cache.get(CACHE_KEY, () -> {
            calls.incrementAndGet();
            return payload(200L);
        });

        // SWR 核心：本次请求拿到的是旧值，但后台已经重建（同步执行器下当场完成）
        assertEquals(100L, ((Number) result.get("totalImages")).longValue());
        assertEquals(1, calls.get());
        verify(valueOperations).set(eq(DATA_KEY), anyString(), eq(600L), eq(TimeUnit.SECONDS));
        verify(redisTemplate).delete(REFRESHING_KEY);
    }

    @Test
    void refreshFailure_keepsOldValueAndReleasesFlag() throws Exception {
        when(valueOperations.get(DATA_KEY)).thenReturn(json(100L));
        when(valueOperations.get(TS_KEY))
                .thenReturn(String.valueOf(System.currentTimeMillis() - 60_000L));
        when(valueOperations.setIfAbsent(eq(REFRESHING_KEY), eq("1"), eq(120L), eq(TimeUnit.SECONDS)))
                .thenReturn(true);

        Map<String, Object> result = cache.get(CACHE_KEY, () -> {
            throw new IllegalStateException("上游超时");
        });

        assertEquals(100L, ((Number) result.get("totalImages")).longValue());
        // 失败也必须释放刷新标记，否则该 key 在 TTL 内永远不再刷新
        verify(redisTemplate).delete(REFRESHING_KEY);
    }

    @Test
    void evictAll_deletesEveryRegisteredKey() {
        Set<String> keys = new LinkedHashSet<String>(Arrays.asList(CACHE_KEY));
        when(setOperations.members(KEY_SET)).thenReturn(keys);

        cache.evictAll();

        verify(redisTemplate).delete(DATA_KEY);
        verify(redisTemplate).delete(TS_KEY);
        verify(redisTemplate).delete(REFRESHING_KEY);
        verify(redisTemplate).delete(KEY_SET);
    }

    @Test
    void disabled_alwaysRunsLoader() {
        ReflectionTestUtils.setField(cache, "enabled", false);
        AtomicInteger calls = new AtomicInteger();
        Map<String, Object> fresh = payload(100L);

        Map<String, Object> result = cache.get(CACHE_KEY, () -> {
            calls.incrementAndGet();
            return fresh;
        });

        assertSame(fresh, result);
        assertEquals(1, calls.get());
        verify(valueOperations, never()).get(anyString());
    }

    @Test
    void redisReadFailure_fallsBackToLoader() {
        when(valueOperations.get(DATA_KEY)).thenThrow(new RuntimeException("redis down"));

        Map<String, Object> fresh = payload(100L);
        Map<String, Object> result = cache.get(CACHE_KEY, () -> fresh);

        assertSame(fresh, result, "Redis 不可用时也必须能返回统计（降级为实时取数）");
    }

    @Test
    void warmup_withoutCache_submitsBackgroundBuild() {
        when(valueOperations.get(DATA_KEY)).thenReturn(null);
        // 预热"没有缓存时"走的是后台构建，同样要先抢占单飞标记
        when(valueOperations.setIfAbsent(eq(REFRESHING_KEY), eq("1"), eq(120L), eq(TimeUnit.SECONDS)))
                .thenReturn(true);

        AtomicInteger calls = new AtomicInteger();
        cache.warmup(CACHE_KEY, () -> {
            calls.incrementAndGet();
            return payload(100L);
        });

        assertEquals(1, calls.get());
        verify(valueOperations).set(eq(DATA_KEY), anyString(), eq(600L), eq(TimeUnit.SECONDS));
    }

    @Test
    void warmup_withFreshCache_doesNothing() throws Exception {
        when(valueOperations.get(DATA_KEY)).thenReturn(json(100L));
        when(valueOperations.get(TS_KEY)).thenReturn(String.valueOf(System.currentTimeMillis()));

        AtomicInteger calls = new AtomicInteger();
        cache.warmup(CACHE_KEY, () -> {
            calls.incrementAndGet();
            return payload(200L);
        });

        assertEquals(0, calls.get(), "缓存仍新鲜时预热不应打上游");
    }

    @Test
    void cacheKeyHelpers_areStableForWarmupMatching() {
        // 预热 key 必须与真实请求 key 一致（null 与空串归一），否则预热条目永远不会被命中
        String fromNulls = ImageSearchStatsCacheKeys.overviewKey(2L, "total", null, null);
        String fromEmpty = ImageSearchStatsCacheKeys.overviewKey(2L, "total", "", "  ");
        assertEquals(fromNulls, fromEmpty);
        assertTrue(fromNulls.startsWith("overview:2:total"));

        String usersFromNulls = ImageSearchStatsCacheKeys.userStatsKey(
                2L, 1, 20, null, null, "total", null, null);
        String usersFromEmpty = ImageSearchStatsCacheKeys.userStatsKey(
                2L, 1, 20, "", "", "total", "", "");
        assertEquals(usersFromNulls, usersFromEmpty);
    }
}
