package com.example.ht.shop.cache;

import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * 店铺首页 SWR（stale-while-revalidate）长效缓存服务。
 *
 * <p>核心语义：读多写少、允许短暂陈旧。
 * <ul>
 *   <li>缓存命中 → 立即返回旧值，不阻塞响应；若距上次刷新超过 {@link #REFRESH_INTERVAL_SECONDS}，
 *       则抢占「刷新中」标记（Redis SETNX）提交异步任务后台重建，同一时刻仅一个刷新任务；</li>
 *   <li>缓存未命中 → 同步执行 {@code loader} 构建并写缓存；</li>
 *   <li>数据 TTL 长效（{@link #DATA_TTL_SECONDS}），由时间戳 key 控制实际刷新频率，
 *       避免 @Cacheable 短期 TTL 到期后同步回源造成的尖峰；</li>
 *   <li>Redis 异常一律降级：读失败按未命中处理（走 loader），写失败忽略，不阻断业务。</li>
 * </ul>
 */
@Slf4j
@Service
public class ShopHomeSwrCacheService {

    private final StringRedisTemplate stringRedisTemplate;
    private final Executor swrRefreshExecutor;

    /** 数据 key 前缀（value 为 JSON 字符串）。 */
    private static final String DATA_PREFIX = "shopHome:swr:data:";
    /** 最近刷新时间戳 key 前缀（value 为毫秒时间戳字符串）。 */
    private static final String TS_PREFIX = "shopHome:swr:ts:";
    /** 「刷新中」标记 key 前缀：抢占成功才提交异步刷新，防止刷新任务堆积。 */
    private static final String REFRESHING_PREFIX = "shopHome:swr:refreshing:";
    /** 数据长效 TTL（秒）：兜底防数据永久驻留，实际刷新频率由时间戳控制。 */
    private static final long DATA_TTL_SECONDS = 600L;
    /** 陈旧阈值（秒）：距上次刷新超过该值即触发后台重建。 */
    private static final long REFRESH_INTERVAL_SECONDS = 30L;
    /** 刷新标记 TTL（秒）：任务异常未释放时自动过期，避免永久阻塞后续刷新。 */
    private static final long REFRESHING_TTL_SECONDS = 60L;

    public ShopHomeSwrCacheService(StringRedisTemplate stringRedisTemplate,
                                   @Qualifier("swrRefreshExecutor") Executor swrRefreshExecutor) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.swrRefreshExecutor = swrRefreshExecutor;
    }

    /**
     * SWR 读取：命中返回旧值（触发异步刷新），未命中同步构建。
     *
     * @param cacheKey 缓存 key（业务方自行保证区分视角，如 {@code home:{link}:{userId}}）
     * @param type     反序列化目标类型
     * @param loader   未命中/刷新时构建新数据的回调
     * @param <T>      缓存数据类型
     * @return 缓存值或新构建值；loader 返回 null 时不写缓存
     */
    public <T> T get(String cacheKey, Class<T> type, Supplier<T> loader) {
        T cached = read(cacheKey, type);
        if (cached != null) {
            // SWR：立即返回旧值，陈旧则后台异步重建，不阻塞当前请求
            triggerRefresh(cacheKey, type, loader);
            return cached;
        }
        T fresh = loader.get();
        write(cacheKey, type, fresh);
        return fresh;
    }

    /**
     * 主动失效指定缓存 key（写后置一致性）。
     *
     * <p>SWR 语义允许"短暂陈旧"：缓存命中即返回旧值，只在距上次刷新超过
     * {@link #REFRESH_INTERVAL_SECONDS} 秒时才后台重建。对"商家刚保存就要立即看到"的场景
     * （相册网址标题/图标/描述/关键字、店铺链接后缀变更）必须显式失效，
     * 否则商家刷新页面看到的仍是旧值，会被当成"保存了没生效"。</p>
     *
     * <p>同时删除 data / ts / refreshing 三类 key：只删 data 会因 ts 未过期而长期不重建。</p>
     *
     * <p>注：这里只删业务方给定的确定 key，不用 KEYS/SCAN 前缀扫描 ——
     * {@code home:{link}:{viewerUserId}} 是按访客维度分散的 key，前缀扫描在线上代价过高；
     * 其它访客视角最多陈旧 {@link #REFRESH_INTERVAL_SECONDS} 秒后由 SWR 自动重建。</p>
     *
     * @param cacheKeys 业务 cacheKey（不含 {@link #DATA_PREFIX} 前缀，如 {@code public:abc}）
     */
    public void evict(String... cacheKeys) {
        if (cacheKeys == null || cacheKeys.length == 0) {
            return;
        }
        try {
            for (String cacheKey : cacheKeys) {
                if (cacheKey == null || cacheKey.isEmpty()) {
                    continue;
                }
                stringRedisTemplate.delete(DATA_PREFIX + cacheKey);
                stringRedisTemplate.delete(TS_PREFIX + cacheKey);
                stringRedisTemplate.delete(REFRESHING_PREFIX + cacheKey);
            }
        } catch (Exception e) {
            // Redis 不可用时不能让保存链路失败：SWR 本身会在阈值后重建
            log.warn("失效店铺首页SWR缓存失败，忽略: keys={}", String.join(",", cacheKeys), e);
        }
    }

    private <T> T read(String cacheKey, Class<T> type) {
        try {
            String json = stringRedisTemplate.opsForValue().get(DATA_PREFIX + cacheKey);
            if (json == null || json.isEmpty()) {
                return null;
            }
            return JSONUtil.toBean(json, type);
        } catch (Exception e) {
            log.warn("读取店铺首页SWR缓存失败，按未命中处理: key={}", cacheKey, e);
            return null;
        }
    }

    private <T> void write(String cacheKey, Class<T> type, T value) {
        if (value == null) {
            return; // 不缓存空值
        }
        try {
            stringRedisTemplate.opsForValue().set(
                    DATA_PREFIX + cacheKey, JSONUtil.toJsonStr(value), DATA_TTL_SECONDS, TimeUnit.SECONDS);
            stringRedisTemplate.opsForValue().set(
                    TS_PREFIX + cacheKey, String.valueOf(System.currentTimeMillis()), DATA_TTL_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("写入店铺首页SWR缓存失败，忽略: key={}", cacheKey, e);
        }
    }

    private <T> void triggerRefresh(String cacheKey, Class<T> type, Supplier<T> loader) {
        try {
            // 1) 距上次刷新不足阈值，无需重建
            String tsStr = stringRedisTemplate.opsForValue().get(TS_PREFIX + cacheKey);
            if (tsStr != null && !tsStr.isEmpty()) {
                long last = Long.parseLong(tsStr);
                if (System.currentTimeMillis() - last < REFRESH_INTERVAL_SECONDS * 1000L) {
                    return;
                }
            }
            // 2) 抢占「刷新中」标记（SETNX 原子）：抢不到说明已有刷新任务在途，跳过，
            //    避免并发请求反复提交刷新任务堆积（buildHomeDTO 含 DB 查询，堆积会拖慢请求）
            String refreshingKey = REFRESHING_PREFIX + cacheKey;
            Boolean acquired = stringRedisTemplate.opsForValue()
                    .setIfAbsent(refreshingKey, "1", REFRESHING_TTL_SECONDS, TimeUnit.SECONDS);
            if (!Boolean.TRUE.equals(acquired)) {
                return;
            }
            // 3) 提交异步刷新；任务完成/失败后释放标记（TTL 兜底防永久阻塞）。
            //    专用 swrRefreshExecutor（DiscardPolicy）保证请求线程不被刷新任务阻塞
            swrRefreshExecutor.execute(() -> {
                try {
                    T fresh = loader.get();
                    write(cacheKey, type, fresh);
                } catch (Exception e) {
                    log.warn("店铺首页SWR异步刷新失败: key={}", cacheKey, e);
                } finally {
                    try {
                        stringRedisTemplate.delete(refreshingKey);
                    } catch (Exception e) {
                        log.warn("释放店铺首页SWR刷新标记失败，等待TTL自动过期: key={}", cacheKey, e);
                    }
                }
            });
        } catch (Exception e) {
            log.warn("触发店铺首页SWR刷新失败，忽略: key={}", cacheKey, e);
        }
    }
}
