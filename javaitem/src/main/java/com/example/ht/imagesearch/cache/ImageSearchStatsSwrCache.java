package com.example.ht.imagesearch.cache;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * 管理端「搜图同步统计」SWR（stale-while-revalidate）缓存。
 *
 * <p>【2026-10-31 新增｜性能：管理端 image-search-service 页面很慢】</p>
 *
 * <p><b>为什么要加这一层：</b>管理端「同步状态」页的两个主接口
 * （{@code /admin/image-search-services/sync/overview} 与 {@code .../sync/users}）
 * 每次请求都会穿透到 Python 向量服务，由后者对 Elasticsearch 的 {@code search_stat}
 * 索引（实测 424 万文档）做实时聚合。本机实测：概览冷查 <b>5.8~7.3s</b>、用户首页冷查
 * <b>3.5~3.7s</b>；而上游只有 5 秒缓存，管理端却每 30 秒轮询一次 → <b>每次轮询都是冷查</b>，
 * 页面长期"转圈"。</p>
 *
 * <p><b>本类的语义（与 {@code ShopHomeSwrCacheService} 同一套模式）：</b></p>
 * <ul>
 *   <li><b>命中即返回旧值</b>，不阻塞请求；若距上次刷新超过 {@link #freshSeconds}，
 *       则抢占「刷新中」标记（Redis SETNX）后提交后台异步重建，同一 key 同时只有一个刷新任务；</li>
 *   <li><b>未命中才同步构建</b>（首次打开页面仍会慢一次，除非预热任务已把缓存准备好）；</li>
 *   <li><b>数据 TTL 长效</b>（{@link #dataTtlSeconds}），实际刷新频率由时间戳 key 控制，
 *       避免 TTL 到期瞬间大量并发同步回源打爆上游；</li>
 *   <li><b>Redis 异常一律降级</b>：读失败按未命中走 loader，写失败忽略，绝不让管理端报错。</li>
 * </ul>
 *
 * <p><b>为什么用 Redis 而不是进程内 Map：</b>后端可能多实例部署，用 Redis 才能让"谁刷新过"
 * 对其它实例可见，避免每个实例各自打一遍上游；同时进程重启后缓存仍在，管理端不会立刻变慢。</p>
 *
 * <p><b>陈旧度：</b>最坏情况下页面看到的数据比真实值旧 {@link #freshSeconds} 秒
 * （后台刷新开始到写回之间）。甲方侧本来就按 30 秒/60 秒轮询，这个口径与其一致。</p>
 */
@Slf4j
@Service
public class ImageSearchStatsSwrCache {

    /** 数据 key 前缀（value 为 JSON 字符串）。 */
    private static final String DATA_PREFIX = "imageSearch:stats:swr:data:";
    /** 最近刷新时间戳 key 前缀（value 为毫秒时间戳）。 */
    private static final String TS_PREFIX = "imageSearch:stats:swr:ts:";
    /** 「刷新中」标记 key 前缀：抢到才提交后台刷新，防止刷新任务堆积。 */
    private static final String REFRESHING_PREFIX = "imageSearch:stats:swr:refreshing:";
    /**
     * 已写入过的业务 key 集合。
     *
     * <p>用于 {@link #evictAll()}：统计接口的参数组合是有界的（serviceId × dateType × 分页 × 少量筛选），
     * 用集合记录实际出现过的 key，失效时逐个删除，避免在共享 Redis 上做 {@code KEYS/SCAN} 前缀扫描。</p>
     */
    private static final String KEY_SET = "imageSearch:stats:swr:keys";

    /** 「刷新中」标记 TTL（秒）：任务异常未释放时自动过期，避免永久阻塞后续刷新。 */
    private static final long REFRESHING_TTL_SECONDS = 120L;

    /** {@code Map<String,Object>} 的 Jackson 类型引用（避免每次请求都 new）。 */
    private static final TypeReference<Map<String, Object>> MAP_TYPE =
            new TypeReference<Map<String, Object>>() { };

    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;
    private final Executor refreshExecutor;

    /** 缓存开关：默认开启。线上如需回到"每次都实时打上游"的老行为，置 false 即可。 */
    @Value("${image-search.stats-cache.enabled:true}")
    private boolean enabled;

    /**
     * 新鲜期（秒）：距上次刷新超过该值就触发后台重建。
     *
     * <p>取值口径：与上游 Python 的 {@code STATS_OVERVIEW_CACHE_TTL_SECONDS}（30s）对齐，
     * 也与管理端概览轮询间隔（30s）对齐——既不会让用户看到太旧的数据，
     * 又保证每次轮询都命中缓存。</p>
     */
    @Value("${image-search.stats-cache.fresh-seconds:30}")
    private long freshSeconds;

    /**
     * 数据 TTL（秒）：兜底防数据永久驻留（例如某组筛选条件再也不被访问）。
     * 实际刷新频率由 {@link #freshSeconds} 控制，与 TTL 无关。
     */
    @Value("${image-search.stats-cache.data-ttl-seconds:600}")
    private long dataTtlSeconds;

    public ImageSearchStatsSwrCache(StringRedisTemplate stringRedisTemplate,
                                    ObjectMapper objectMapper,
                                    @Qualifier("imageSearchStatsExecutor") Executor refreshExecutor) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.objectMapper = objectMapper;
        this.refreshExecutor = refreshExecutor;
    }

    /**
     * SWR 读取：命中返回旧值（陈旧则后台异步重建），未命中同步构建。
     *
     * @param cacheKey 业务 key（调用方自行保证区分 serviceId/参数组合）
     * @param loader   构建新数据的回调；返回 null 时不写缓存
     * @return 缓存值或新构建值（永不返回 null 之外的意外异常——loader 抛错时向上抛，由调用方转成接口错误）
     */
    public Map<String, Object> get(String cacheKey, Supplier<Map<String, Object>> loader) {
        if (!enabled) {
            return loader.get();
        }
        Map<String, Object> cached = read(cacheKey);
        if (cached != null) {
            // SWR：立即返回旧值；陈旧则后台重建，不阻塞当前请求
            triggerRefresh(cacheKey, loader);
            return cached;
        }
        Map<String, Object> fresh = loader.get();
        write(cacheKey, fresh);
        return fresh;
    }

    /**
     * 预热：只触发后台刷新，不返回数据、不阻塞调用线程。
     *
     * <p>用途：定时预热任务在管理端无人访问时也把缓存保持在新鲜期内，
     * 这样运营第一次打开页面也是秒开（而不是等 6~7 秒的冷查）。
     * 复用与 {@link #get} 相同的「时间戳 + SETNX 单飞」逻辑，因此重复预热不会堆积任务。</p>
     *
     * @param cacheKey 业务 key
     * @param loader   构建回调
     */
    public void warmup(String cacheKey, Supplier<Map<String, Object>> loader) {
        if (!enabled) {
            return;
        }
        try {
            if (read(cacheKey) == null) {
                // 没有旧值时后台直接构建一次（不占用调用线程）
                submitRefresh(cacheKey, loader);
                return;
            }
            triggerRefresh(cacheKey, loader);
        } catch (Exception e) {
            log.warn("预热搜图统计缓存失败（忽略）: key={}", cacheKey, e);
        }
    }

    /**
     * 失效全部统计缓存。
     *
     * <p>调用时机：管理端点「重新读取统计」触发 {@code /sync/refresh}、或「失败重试」改动数据之后——
     * 这些操作语义就是"我要看最新数字"，不能继续返回 SWR 旧值。
     * 实现上用 {@link #KEY_SET} 记录过的 key 逐个删除（不做前缀扫描）。</p>
     */
    public void evictAll() {
        if (!enabled) {
            return;
        }
        try {
            Set<String> keys = stringRedisTemplate.opsForSet().members(KEY_SET);
            if (keys == null || keys.isEmpty()) {
                return;
            }
            for (String key : keys) {
                if (key == null || key.isEmpty()) {
                    continue;
                }
                stringRedisTemplate.delete(DATA_PREFIX + key);
                stringRedisTemplate.delete(TS_PREFIX + key);
                stringRedisTemplate.delete(REFRESHING_PREFIX + key);
            }
            stringRedisTemplate.delete(KEY_SET);
            log.info("已失效搜图统计SWR缓存, key数={}", keys.size());
        } catch (Exception e) {
            // 失效失败只影响"刚刷新就能看到新值"的体验，SWR 仍会在新鲜期后自动重建
            log.warn("失效搜图统计SWR缓存失败（忽略）: {}", e.getMessage(), e);
        }
    }

    private Map<String, Object> read(String cacheKey) {
        try {
            String json = stringRedisTemplate.opsForValue().get(DATA_PREFIX + cacheKey);
            if (json == null || json.isEmpty()) {
                return null;
            }
            Map<String, Object> parsed = objectMapper.readValue(json, MAP_TYPE);
            // 返回可变副本：调用方（applySimplifiedStats/validateOverviewConsistency）会就地改 Map，
            // 不能让它改到反序列化出来给下一次复用的对象上（虽然每次都重新反序列化，这里仍按防御式处理）
            return parsed == null ? null : new LinkedHashMap<String, Object>(parsed);
        } catch (Exception e) {
            log.warn("读取搜图统计SWR缓存失败，按未命中处理: key={}", cacheKey, e);
            return null;
        }
    }

    private void write(String cacheKey, Map<String, Object> value) {
        if (value == null) {
            return; // 不缓存空值
        }
        try {
            String json = objectMapper.writeValueAsString(value);
            stringRedisTemplate.opsForValue()
                    .set(DATA_PREFIX + cacheKey, json, dataTtlSeconds, TimeUnit.SECONDS);
            stringRedisTemplate.opsForValue()
                    .set(TS_PREFIX + cacheKey, String.valueOf(System.currentTimeMillis()),
                            dataTtlSeconds, TimeUnit.SECONDS);
            // 登记 key，便于 evictAll() 精确删除（集合本身给一个较长 TTL 兜底）
            stringRedisTemplate.opsForSet().add(KEY_SET, cacheKey);
            stringRedisTemplate.expire(KEY_SET, dataTtlSeconds * 2, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("写入搜图统计SWR缓存失败（忽略）: key={}", cacheKey, e);
        }
    }

    /** 距上次刷新已超过新鲜期才触发；用 SETNX 单飞，避免并发请求同时提交刷新任务。 */
    private void triggerRefresh(String cacheKey, Supplier<Map<String, Object>> loader) {
        try {
            String tsStr = stringRedisTemplate.opsForValue().get(TS_PREFIX + cacheKey);
            if (tsStr != null && !tsStr.isEmpty()) {
                long last = Long.parseLong(tsStr);
                if (System.currentTimeMillis() - last < freshSeconds * 1000L) {
                    return; // 还在新鲜期内，无需重建
                }
            }
            submitRefresh(cacheKey, loader);
        } catch (Exception e) {
            log.warn("触发搜图统计SWR刷新失败（忽略）: key={}", cacheKey, e);
        }
    }

    /**
     * 提交一次后台重建（带 SETNX 单飞）。
     *
     * @param cacheKey 业务 key
     * @param loader   构建回调
     */
    private void submitRefresh(String cacheKey, Supplier<Map<String, Object>> loader) {
        String refreshingKey = REFRESHING_PREFIX + cacheKey;
        Boolean acquired = stringRedisTemplate.opsForValue()
                .setIfAbsent(refreshingKey, "1", REFRESHING_TTL_SECONDS, TimeUnit.SECONDS);
        if (!Boolean.TRUE.equals(acquired)) {
            return; // 已有刷新任务在途
        }
        refreshExecutor.execute(() -> {
            try {
                Map<String, Object> fresh = loader.get();
                write(cacheKey, fresh);
            } catch (Exception e) {
                // 后台刷新失败：保留旧值，等下一次新鲜期到点再重试，不影响已有页面
                log.warn("搜图统计SWR后台刷新失败: key={}, msg={}", cacheKey, e.getMessage());
            } finally {
                try {
                    stringRedisTemplate.delete(refreshingKey);
                } catch (Exception e) {
                    log.warn("释放搜图统计SWR刷新标记失败，等待TTL自动过期: key={}", cacheKey, e);
                }
            }
        });
    }
}
