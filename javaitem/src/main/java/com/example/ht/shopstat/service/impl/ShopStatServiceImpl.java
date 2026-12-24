package com.example.ht.shopstat.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.config.RabbitMQConfig;
import com.example.ht.product.service.ProductEsService;
import com.example.ht.shop.entity.ShopInfo;
import com.example.ht.shop.mapper.ShopInfoMapper;
import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.shopstat.dto.ShopStatDTO;
import com.example.ht.shopstat.alert.ShopStatAlertService;
import com.example.ht.shopstat.entity.ShopStat;
import com.example.ht.shopstat.event.ShopReconcileMessage;
import com.example.ht.shopstat.event.ShopVisitEvent;
import com.example.ht.shopstat.mapper.ShopStatMapper;
import com.example.ht.shopstat.service.ShopStatService;
import com.example.ht.shopstat.summary.ProductUserSummaryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationAdapter;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class ShopStatServiceImpl implements ShopStatService {

    private static final String REDIS_KEY_PREFIX = "shop:stat:";
    private static final String REDIS_USER_SHOP_KEY_PREFIX = "shop:map:user:";
    private static final String REDIS_LINK_SHOP_KEY_PREFIX = "shop:map:link:";
    /** 店铺人气待刷新增量（自上次落库以来的访问数，GETDEL 原子消费）。 */
    private static final String REDIS_POP_DELTA_PREFIX = "shop:stat:popdelta:";
    /** 有待刷新增量、尚未落库的店铺ID集合（供定时任务批量落库）。 */
    private static final String REDIS_POP_DIRTY_KEY = "shop:stat:popdirty";
    /** 待同步到 shop_stat_view ES 的店铺集合；Set 自动合并同一店铺的高频变化。 */
    private static final String REDIS_ES_SYNC_DIRTY_KEY = "shop:stat:es:dirty";
    /** 待按 userId 精确重建的店主集合（sys_product 外部写入兜底）；Set 自动合并同一用户的高频变更。 */
    private static final String REDIS_REBUILD_DIRTY_KEY = "shop:stat:rebuild:dirty";
    /** 「按 userId 立即刷新」的去抖锁前缀：同一用户短时间内的多次变更只真正刷新一次。 */
    private static final String REDIS_ES_REFRESH_LOCK_PREFIX = "shop:stat:es:refresh:";
    /** 立即刷新的去抖窗口（毫秒）。 */
    private static final long ES_REFRESH_DEBOUNCE_MILLIS = 1500L;
    private static final long DEFAULT_REDIS_TTL_HOURS = 12L;
    private static final String REDIS_REBUILD_PENDING_PREFIX = "shop:stat:rebuild:pending:";
    private static final long REBUILD_PENDING_TTL_MINUTES = 10L;
    private static final String REBUILD_ALL_LOCK = "lock:shop-stat:rebuild-all";
    private static final long DEFAULT_REBUILD_ALL_LOCK_LEASE_MINUTES = 240L;
    private static final int DEFAULT_ES_SYNC_BATCH_SIZE = 200;
    private static final String GLOBAL_DEFAULT_VISIT_COUNT_KEY = "global_default_visit_count";
    /** 每日DB对账单次最多重建的漂移店铺数，超限分日消化，避免集中压库。 */
    private static final int MAX_DIVERGE_REBUILD_PER_RUN = 200;

    /** C端读取店铺统计的分布式锁前缀（未命中缓存时防止多实例同时重建，锁粒度=店铺）。 */
    private static final String REDIS_READ_LOCK_PREFIX = "lock:shop-stat:read:";
    /** 读锁等待时间（秒）：取不到锁不阻塞请求，直接走小表单行查询兜底。 */
    private static final long READ_LOCK_WAIT_SECONDS = 3L;
    /** 读锁持有时间（秒）：防止持锁实例宕机导致死锁，超时自动释放。 */
    private static final long READ_LOCK_LEASE_SECONDS = 10L;

    /** Redis 5.0 无 GETDEL 命令，用 Lua 原子取走增量并删除，避免多实例重复计数。 */
    private static final RedisScript<Long> GET_DEL_SCRIPT = new DefaultRedisScript<>(
            "local v = redis.call('GET', KEYS[1]); " +
            "if v then redis.call('DEL', KEYS[1]); return tonumber(v); end; return 0;",
            Long.class);

    private final ShopStatMapper shopStatMapper;
    private final ShopInfoMapper shopInfoMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final JdbcTemplate jdbcTemplate;
    private final SystemConfigService systemConfigService;
    private final RabbitTemplate rabbitTemplate;
    private final RedissonClient redissonClient;
    private final ProductUserSummaryService productUserSummaryService;
    private final ShopStatAlertService shopStatAlertService;
    private final com.example.ht.shopstat.es.ShopStatViewElasticsearchService shopStatViewEsService;
    private final com.example.ht.user.mapper.UserFollowMapper userFollowMapper;
    /** 店铺「商品总数」的 ES 实测计数来源（products 索引，与「店铺统计」页「全部数量」同源） */
    private final ProductEsService productEsService;

    /**
     * 统计数据的读取链路已经改为 ES；禁止默认预热全部店铺 Redis Key，避免店铺数增长时
     * Redis 的 Key 数量和启动/定时任务写入量随之线性膨胀。需要预热时再显式开启。
     */
    @Value("${shop-stat.redis-prewarm-enabled:false}")
    private boolean redisPrewarmEnabled;

    @Value("${shop-stat.redis-cache-ttl-hours:12}")
    private Long redisCacheTtlHours = DEFAULT_REDIS_TTL_HOURS;

    @Value("${shop-stat.rebuild-all-lock-lease-minutes:240}")
    private Long rebuildAllLockLeaseMinutes = DEFAULT_REBUILD_ALL_LOCK_LEASE_MINUTES;

    @Value("${shop-stat.es-sync-batch-size:200}")
    private Integer esSyncBatchSize = DEFAULT_ES_SYNC_BATCH_SIZE;

    @Override
    public ShopStatDTO getByShopId(Long shopId) {
        if (shopId == null) {
            return empty(null);
        }
        // 红线：读路径只走 ES（shop_stat_view 索引），不读 Redis 统计缓存、不查 MySQL shop_stat 回源。
        // shopId → userId 是关系映射（shop_info 小表），非统计回源，保留。
        Long userId = resolveUserIdByShopId(shopId);
        return getByUserId(userId);
    }

    /**
     * 只读 shop_stat 统计小表单行；行不存在时用 ensureRow 初始化（仅依赖 shop_info 小表），
     * 严禁走 {@link #rebuildOne(Long)} / COUNT sys_product 大表扫描。返回 null 表示店铺无统计且初始化失败。
     */
    private ShopStat loadStatRow(Long shopId) {
        ShopStat stat = shopStatMapper.selectById(shopId);
        if (stat == null) {
            ensureStatRow(shopId);
            stat = shopStatMapper.selectById(shopId);
        }
        return stat;
    }

    @Override
    public ShopStatDTO getByUserId(Long userId) {
        if (userId == null) {
            return empty(null);
        }
        // 红线：只查 ES，查无/故障/超时由 ES 服务返回完整默认数据；绝不降级 MySQL 兜底。
        // 例外：允许叠加 Redis 中「尚未落库的人气增量」——这是有意的写后即时可见补偿，
        // 不是 ES 故障时的降级读；该增量落库后归零、ES 值同步涨上，总和守恒，不会重复计数。
        Map<String, Object> es = shopStatViewEsService.getUserStat(userId);
        ShopStatDTO dto = fromEsStat(es);
        // 店铺是否存在由店主关系判断，不能用 ES 统计是否返回 shopId 判断。
        // 沿用既有的关系映射查询，不回源 MySQL 统计或扫描商品表。
        Long shopId = resolveShopIdByUserId(userId);
        dto.setShopId(shopId);
        addPendingPopularity(dto, shopId);
        return dto;
    }

    @Override
    public ShopStatDTO getByShopLink(String shopLink) {
        if (!StringUtils.hasText(shopLink)) {
            return empty(null);
        }
        Long shopId = resolveShopIdByShopLink(shopLink);
        if (shopId == null) {
            return empty(null);
        }
        Long userId = resolveUserIdByShopId(shopId);
        return getByUserId(userId);
    }

    /**
     * 店铺「商品总数」（统一口径）：优先 ES 商品索引 {@code products} 的实测计数
     * （{@code createUserId + deleted=0}，含下架），与「店铺统计」页「全部数量」同源；
     * ES 不可用时回落 {@code shop_stat_view} 预聚合 {@code product_total}。
     */
    @Override
    public long getShopProductTotal(Long userId) {
        if (userId == null) {
            return 0L;
        }
        Long esTotal = productEsService.countMyProductsAllStatusExact(userId);
        if (esTotal != null) {
            return esTotal;
        }
        ShopStatDTO dto = getByUserId(userId);
        return dto.getProductTotal() == null ? 0L : dto.getProductTotal();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void applyProductDeltaByUserId(Long userId, long productDelta, long onSaleDelta,
                                          Long dynamicProductId, boolean dynamicActive) {
        applyProductBatchDeltaByUserId(userId, productDelta, onSaleDelta,
                dynamicProductId == null ? null : java.util.Collections.singletonList(dynamicProductId),
                dynamicActive);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void applyProductBatchDeltaByUserId(Long userId, long productDelta, long onSaleDelta,
                                               Collection<Long> dynamicProductIds, boolean dynamicActive) {
        Long shopId = resolveShopIdByUserId(userId);
        if (shopId == null) {
            return;
        }
        if (productDelta != 0 || onSaleDelta != 0) {
            int updated = shopStatMapper.applyProductDelta(shopId, productDelta, onSaleDelta);
            if (updated == 0) {
                ensureStatRow(shopId);
                shopStatMapper.applyProductDelta(shopId, productDelta, onSaleDelta);
            }
        }
        long dynamicDelta = 0L;
        if (dynamicProductIds != null) {
            for (Long dynamicProductId : dynamicProductIds) {
                if (dynamicProductId == null) {
                    continue;
                }
                int changed = dynamicActive
                        ? shopStatMapper.insertTodayDynamic(shopId, dynamicProductId)
                        : shopStatMapper.deleteTodayDynamic(shopId, dynamicProductId);
                if (changed > 0) {
                    dynamicDelta += dynamicActive ? 1L : -1L;
                }
            }
        }
        if (dynamicDelta != 0L) {
            int updated = shopStatMapper.applyDynamicDelta(shopId, dynamicDelta);
            if (updated == 0) {
                ensureStatRow(shopId);
                shopStatMapper.applyDynamicDelta(shopId, dynamicDelta);
            }
        }
        refreshRedis(shopId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void incrementPopularityByUserId(Long userId) {
        Long shopId = resolveShopIdByUserId(userId);
        if (shopId == null) {
            return;
        }
        int updated = shopStatMapper.incrementPopularity(shopId);
        if (updated == 0) {
            ensureStatRow(shopId);
            shopStatMapper.incrementPopularity(shopId);
        }
        refreshRedis(shopId);
    }

    @Override
    public void recordShopVisit(Long visitorUserId, Long shopUserId, String pageUrl,
                                String referrerUrl, String deviceType, String userAgent, String ipAddress) {
        if (shopUserId == null) {
            return;
        }
        Long shopId = resolveShopIdByUserId(shopUserId);
        if (shopId == null) {
            return;
        }
        try {
            // 人气计数：Redis 原子自增 + 标记待落库店铺，同步响应不落 DB
            stringRedisTemplate.opsForValue().increment(popDeltaKey(shopId), 1L);
            stringRedisTemplate.opsForSet().add(REDIS_POP_DIRTY_KEY, String.valueOf(shopId));
        } catch (Exception e) {
            // Redis 不可用时放弃本次计数，不让访问路径抛错
            log.warn("店铺人气Redis自增失败，shopId={}", shopId, e);
            return;
        }
        publishVisitEvent(shopId, shopUserId, visitorUserId, pageUrl, referrerUrl,
                deviceType, userAgent, ipAddress);
    }

    @Override
    public void flushPendingPopularityDeltas() {
        Set<String> dirty;
        try {
            dirty = stringRedisTemplate.opsForSet().members(REDIS_POP_DIRTY_KEY);
        } catch (Exception e) {
            log.warn("读取店铺人气待刷新集合失败", e);
            return;
        }
        if (dirty == null || dirty.isEmpty()) {
            return;
        }
        int applied = 0;
        for (String member : dirty) {
            Long shopId = parseShopId(member);
            if (shopId == null) {
                continue;
            }
            long delta;
            try {
                Long value = stringRedisTemplate.execute(
                        GET_DEL_SCRIPT, Collections.singletonList(popDeltaKey(shopId)));
                delta = value == null ? 0L : value;
            } catch (Exception e) {
                log.warn("读取店铺人气增量失败，shopId={}", shopId, e);
                continue;
            }
            if (delta > 0) {
                int updated = shopStatMapper.applyPopularityDelta(shopId, delta);
                if (updated == 0) {
                    ensureStatRow(shopId);
                    shopStatMapper.applyPopularityDelta(shopId, delta);
                }
                refreshRedis(shopId);
                applied++;
            }
            try {
                stringRedisTemplate.opsForSet().remove(REDIS_POP_DIRTY_KEY, member);
            } catch (Exception e) {
                log.warn("移除店铺待刷新标记失败，shopId={}", shopId, e);
            }
        }
        if (applied > 0) {
            log.info("店铺人气增量落库完成，店铺数={}", applied);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updatePopularityBaseByUserId(Long userId, long popularityBase) {
        Long shopId = resolveShopIdByUserId(userId);
        if (shopId == null) {
            return;
        }
        int updated = shopStatMapper.updatePopularityBase(shopId, Math.max(0L, popularityBase));
        if (updated == 0) {
            ensureStatRow(shopId);
            shopStatMapper.updatePopularityBase(shopId, Math.max(0L, popularityBase));
        }
        refreshRedis(shopId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void refreshPopularityBases() {
        jdbcTemplate.update(
                "UPDATE shop_stat ss JOIN shop_info s ON s.id = ss.shop_id " +
                "SET ss.popularity_base = COALESCE(s.base_visit_count, ?), " +
                "ss.version = ss.version + 1, ss.sync_time = NOW()",
                resolveGlobalPopularityBase());
        syncAllToRedis();
        queueAllShopStatViewSync();
    }

    @Override
    public void syncAllToRedis() {
        if (!redisPrewarmEnabled) {
            log.debug("店铺统计 Redis 全量预热已关闭；统计读取走 ES，店铺映射按需写入缓存");
            return;
        }
        List<ShopStat> rows = shopStatMapper.selectList(null);
        for (ShopStat row : rows) {
            writeRedis(toDTO(row));
        }
        List<ShopInfo> shops = shopInfoMapper.selectList(
                new LambdaQueryWrapper<ShopInfo>()
                        .select(ShopInfo::getId, ShopInfo::getUserId, ShopInfo::getShopLink));
        for (ShopInfo shop : shops) {
            writeShopMappings(shop);
        }
        log.info("店铺统计Redis同步完成，统计数量={}，映射数量={}", rows.size(), shops.size());
    }

    /**
     * 标记单店铺 ES 文档需要刷新。统计写入处常在事务中调用本方法，必须等事务提交成功后
     * 才可让后台任务读取并同步，避免 ES 写入已回滚的中间状态。
     */
    @Override
    public void queueShopStatViewSync(final Long shopId) {
        if (shopId == null || !shopStatViewEsService.isEnabled()) {
            return;
        }
        if (TransactionSynchronizationManager.isActualTransactionActive()
                && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronizationAdapter() {
                @Override
                public void afterCommit() {
                    addShopStatViewSyncDirty(shopId);
                }
            });
            return;
        }
        addShopStatViewSyncDirty(shopId);
    }

    @Override
    public void queueShopStatViewSyncByUserId(Long userId) {
        if (userId == null) {
            return;
        }
        queueShopStatViewSync(resolveShopIdByUserId(userId));
    }

    /**
     * 按 userId 立即刷新 shop_stat_view ES 文档（关注/取关等场景，避免等 5 秒轮询）。
     *
     * <p>执行链路：{@code userId → shopId}（shop_info 小表，带 Redis 映射缓存）→ 回查 shop_stat 行
     * → 复用 {@link #syncShopStatView}（内部现算粉丝数并 upsert 到 ES）。</p>
     *
     * <p>三道保险：
     * <ol>
     *   <li>Redis {@code SETNX} 去抖（{@link #ES_REFRESH_DEBOUNCE_MILLIS} 毫秒）：同一用户短时间内的
     *       多次变更只真正刷新一次，去抖命中时转投 Redis 脏集合；</li>
     *   <li>刷新失败时回投 Redis 脏集合，由 5 秒轮询重试；</li>
     *   <li>每日 02:20 全量同步兜底。</li>
     * </ol>
     * </p>
     *
     * <p>本方法在 {@code canalEsExecutor} 线程池中异步执行（队列满会抛
     * {@code RejectedExecutionException}，由调用方捕获后回投脏集合），
     * 因此调用方即使处于事务中也不会读到未提交的数据。</p>
     *
     * @param userId 店主 userId（即 shop_stat_view 文档 _id）
     */
    @Override
    @org.springframework.scheduling.annotation.Async("canalEsExecutor")
    public void refreshShopStatViewByUserId(Long userId) {
        if (userId == null) {
            return;
        }
        doRefreshShopStatView(userId, null);
    }

    /**
     * 按 shopId 立即刷新 shop_stat_view ES 文档（shop_stat 表 Canal binlog 链路使用）。
     *
     * <p>shop_stat 的 binlog 行只带 {@code shop_id}，需要先在异步线程内解析
     * {@code shopId → userId}（shop_info 主键查询），再走与
     * {@link #refreshShopStatViewByUserId(Long)} 完全相同的刷新逻辑。</p>
     *
     * <p>解析动作放在本方法（异步线程）而不是 Canal handler 内：canal 客户端单线程顺序消费，
     * handler 里任何同步查库都会阻塞后续 binlog 事件。</p>
     *
     * @param shopId 店铺 ID（shop_stat 主键）
     */
    @Override
    @org.springframework.scheduling.annotation.Async("canalEsExecutor")
    public void refreshShopStatViewByShopId(Long shopId) {
        if (shopId == null) {
            return;
        }
        doRefreshShopStatView(null, shopId);
    }

    /**
     * 立即刷新 shop_stat_view 的公共实现：{@code userId} / {@code shopId} 二选一，缺哪个解析哪个。
     *
     * <p>与原有 user_follow 链路行为保持一致：Redis {@code SETNX} 去抖 key <b>统一用 userId</b>，
     * 使同一用户在去抖窗口内来自 shop_stat / user_follow 的变更自动合并为一次 ES 写入；
     * 映射解析失败、去抖命中、写入失败一律回落 Redis 脏集合，由 5 秒轮询重试。</p>
     */
    private void doRefreshShopStatView(Long userId, Long shopId) {
        if (!shopStatViewEsService.isEnabled()) {
            return;
        }
        // 归一：两个入口各自补齐缺失的一端（shopId 是 DB 查询键，userId 是 ES 文档 _id）
        try {
            if (userId == null) {
                userId = resolveUserIdByShopId(shopId);
                if (userId == null) {
                    log.debug("shop_stat_view 立即刷新跳过：未找到 shopId 对应店主, shopId={}", shopId);
                    return;
                }
            } else if (shopId == null) {
                shopId = resolveShopIdByUserId(userId);
                if (shopId == null) {
                    log.debug("shop_stat_view 立即刷新跳过：未找到 userId 对应店铺, userId={}", userId);
                    return;
                }
            }
        } catch (Exception e) {
            log.warn("[shop-stat] shop_stat_view 立即刷新解析店铺映射失败，转投脏集合, userId={}, shopId={}",
                    userId, shopId, e);
            queueByKnownId(userId, shopId);
            return;
        }

        boolean debounced = false;
        try {
            Boolean acquired = stringRedisTemplate.opsForValue().setIfAbsent(
                    REDIS_ES_REFRESH_LOCK_PREFIX + userId,
                    "1",
                    Duration.ofMillis(ES_REFRESH_DEBOUNCE_MILLIS));
            debounced = !Boolean.TRUE.equals(acquired);
        } catch (Exception e) {
            // Redis 不可用时不阻断刷新，按未去抖处理
            log.debug("shop_stat_view 立即刷新去抖失败，按未去抖处理, userId={}", userId, e);
        }
        if (debounced) {
            queueShopStatViewSync(shopId);
            return;
        }
        try {
            ShopStat stat = shopStatMapper.selectById(shopId);
            if (stat == null) {
                log.debug("shop_stat_view 立即刷新跳过：shop_stat 无此行, userId={}, shopId={}", userId, shopId);
                return;
            }
            if (syncShopStatView(shopId, stat)) {
                log.info("[shop-stat] shop_stat_view 立即刷新成功, userId={}, shopId={}", userId, shopId);
            } else {
                queueShopStatViewSync(shopId);
            }
        } catch (Exception e) {
            log.warn("[shop-stat] shop_stat_view 立即刷新失败，转投脏集合, userId={}, shopId={}", userId, shopId, e);
            queueShopStatViewSync(shopId);
        }
    }

    /** 已知信息回落 Redis 脏集合：优先用 shopId（免一次映射解析），其次退化为 userId 解析。 */
    private void queueByKnownId(Long userId, Long shopId) {
        if (shopId != null) {
            queueShopStatViewSync(shopId);
        } else if (userId != null) {
            queueShopStatViewSyncByUserId(userId);
        }
    }

    @Override
    public void queueAllShopStatViewSync() {
        if (!shopStatViewEsService.isEnabled()) {
            return;
        }
        if (TransactionSynchronizationManager.isActualTransactionActive()
                && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronizationAdapter() {
                @Override
                public void afterCommit() {
                    addAllShopStatViewSyncDirty();
                }
            });
            return;
        }
        addAllShopStatViewSyncDirty();
    }

    /**
     * 消费 Redis dirty set 中的一批店铺并同步 ES。失败项重新写回 Set，下次轮询重试；
     * 因此同步链路不会因一次 ES 短暂故障而丢失变更。
     */
    @Override
    public int syncPendingShopStatViews() {
        if (!shopStatViewEsService.isEnabled()) {
            return 0;
        }
        String firstRawShopId;
        try {
            firstRawShopId = stringRedisTemplate.opsForSet().pop(REDIS_ES_SYNC_DIRTY_KEY);
        } catch (Exception e) {
            log.warn("读取 shop_stat_view ES 待同步队列失败", e);
            return 0;
        }
        if (firstRawShopId == null) {
            return 0;
        }
        Long firstShopId = parseShopId(firstRawShopId);
        if (firstShopId == null) {
            return 0;
        }
        if (!shopStatViewEsService.ensureIndex()) {
            addShopStatViewSyncDirty(firstShopId);
            return 0;
        }
        int synced = 0;
        for (int i = 0; i < esSyncBatchSize(); i++) {
            Long shopId;
            if (i == 0) {
                shopId = firstShopId;
            } else {
                String rawShopId;
                try {
                    rawShopId = stringRedisTemplate.opsForSet().pop(REDIS_ES_SYNC_DIRTY_KEY);
                } catch (Exception e) {
                    log.warn("读取 shop_stat_view ES 待同步队列失败", e);
                    break;
                }
                if (rawShopId == null) {
                    break;
                }
                shopId = parseShopId(rawShopId);
            }
            if (shopId == null) {
                continue;
            }
            try {
                ShopStat stat = shopStatMapper.selectById(shopId);
                if (syncShopStatView(shopId, stat)) {
                    synced++;
                } else {
                    addShopStatViewSyncDirty(shopId);
                }
            } catch (Exception e) {
                log.warn("读取店铺统计并同步 ES 失败，等待下次重试，shopId={}", shopId, e);
                addShopStatViewSyncDirty(shopId);
            }
        }
        return synced;
    }

    /**
     * 按 userId 标记店铺统计待精确重建：只写 Redis Set（自动去重），不做任何查库 / 重建。
     *
     * <p>供 sys_product 的 Canal 链路调用——外部商品同步进程 / 直接 SQL 写库不会发统计事件，
     * 这里只做极轻的入队动作，避免阻塞 canal 消费线程；真正的重建由定时任务批量消费。</p>
     */
    @Override
    public void queueShopStatRebuildByUserId(Long userId) {
        if (userId == null) {
            return;
        }
        try {
            stringRedisTemplate.opsForSet().add(REDIS_REBUILD_DIRTY_KEY, String.valueOf(userId));
        } catch (Exception e) {
            // 队列不可用不阻断 canal 主流程；重建兜底失效由每日全量重建 / 对账兜住
            log.warn("标记店铺统计待重建失败，userId={}", userId, e);
        }
    }

    /**
     * 取出一批待重建的店主 userId（Set 去重后逐个 pop，最多 max 个）。
     *
     * <p>与 {@link #syncPendingShopStatViews()} 同一模式：调用方（定时任务）逐个调用
     * {@link #rebuildByUserId(Long)}，失败回队重试；本方法不直接重建，确保 rebuildByUserId
     * 的事务代理生效（避免同类自调用丢失 {@code @Transactional}）。</p>
     */
    @Override
    public List<Long> popPendingShopStatRebuildUserIds(int max) {
        List<Long> userIds = new ArrayList<>();
        if (max <= 0) {
            return userIds;
        }
        for (int i = 0; i < max; i++) {
            String raw;
            try {
                raw = stringRedisTemplate.opsForSet().pop(REDIS_REBUILD_DIRTY_KEY);
            } catch (Exception e) {
                log.warn("读取店铺统计待重建队列失败", e);
                break;
            }
            if (raw == null) {
                break;
            }
            Long userId = parseShopId(raw);
            if (userId != null) {
                userIds.add(userId);
            }
        }
        return userIds;
    }

    @Override
    public void syncAllShopStatView() {
        try {
            if (!shopStatViewEsService.isEnabled()) {
                log.info("shop_stat_view 同步未启用（shop-stat-view-sync-enabled=false），跳过全量同步");
                return;
            }
            if (!shopStatViewEsService.ensureIndex()) {
                log.warn("shop_stat_view 索引不可用，跳过本次全量同步");
                return;
            }
            List<ShopStat> rows = shopStatMapper.selectList(null);
            int synced = 0;
            int skipped = 0;
            for (ShopStat row : rows) {
                if (row == null || row.getShopId() == null) {
                    continue;
                }
                Long userId = resolveUserIdByShopId(row.getShopId());
                if (userId == null) {
                    skipped++;
                    continue;
                }
                Integer fans = userFollowMapper.countFollowers(userId);
                shopStatViewEsService.upsertUserStat(
                        userId,
                        fans == null ? 0L : fans.longValue(),
                        row.getNewProductNum(),
                        row.getDynamicNum(),
                        row.getProductTotal(),
                        row.getPopularity(),
                        row.getPopularityBase(),
                        row.getShopId());
                synced++;
            }
            log.info("shop_stat_view 全量同步完成，同步={}，跳过={}，总计={}", synced, skipped, rows.size());
        } catch (Exception e) {
            log.error("shop_stat_view 全量同步失败", e);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resetDailyDynamic() {
        shopStatMapper.resetDailyDynamic();
        shopStatMapper.deleteExpiredDynamicItems();
        syncAllToRedis();
    }

    @Override
    @org.springframework.scheduling.annotation.Async("taskExecutor")
    public void initShopStatForNewShop(Long userId, Long shopId) {
        try {
            // 新商家初始化 ES 文档：已存在则跳过，不存在写入全 0 基准；后续预聚合任务刷新真实值
            shopStatViewEsService.initUserStat(userId, shopId);
        } catch (Exception e) {
            log.warn("新商家 ES 统计初始化失败，userId={}, shopId={}", userId, shopId, e);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rebuildByUserId(Long userId) {
        // 主库整店重建已停用；必须在删除动态种子、覆盖统计等操作之前退出。
        if (!productUserSummaryService.isAvailable()) {
            log.info("主库店铺统计重建已停用，跳过重建，userId={}", userId);
            return;
        }
        Long shopId = resolveShopIdByUserId(userId);
        if (shopId == null) {
            return;
        }
        // 先清空当日动态种子，再按从库来源回填，保证 dynamic_num 口径一致
        jdbcTemplate.update(
                "DELETE FROM shop_stat_dynamic_item WHERE shop_id = ? AND stat_date = CURRENT_DATE",
                shopId);

        // 确保统计行存在（applyExactCounts 是 UPDATE，行缺失时需先建行）
        ensureStatRow(shopId);

        // 仅保留从库分页查询、VALUES 回填流程。
        {
            // 分页普通 SELECT 查询今日动态商品，避免 INSERT SELECT 对商品表加锁。
            final int pageSize = 500;
            long offset = 0;
            while (true) {
                List<Long> dynamicIds = productUserSummaryService.pageDynamicProductIds(userId, offset, pageSize);
                /* 主库分页扫描停用，原代码保留。
                List<Long> dynamicIds = jdbcTemplate.queryForList(
                                "SELECT id FROM sys_product " +
                                "WHERE create_user_id = ? AND deleted = 0 AND status = 1 " +
                                "AND (create_time >= CURRENT_DATE OR update_time >= CURRENT_DATE) " +
                                "ORDER BY id LIMIT ? OFFSET ?",
                                Long.class, userId, pageSize, offset);
                */
                if (dynamicIds.isEmpty()) {
                    break;
                }
                jdbcTemplate.batchUpdate(
                        "INSERT IGNORE INTO shop_stat_dynamic_item(shop_id, stat_date, product_id) " +
                        "VALUES(?, CURRENT_DATE, ?)",
                        dynamicIds, dynamicIds.size(),
                        (ps, dynamicProductId) -> {
                            ps.setLong(1, shopId);
                            ps.setLong(2, dynamicProductId);
                        });
                offset += dynamicIds.size();
                if (dynamicIds.size() < pageSize) {
                    break;
                }
            }
            // 普通 SELECT 读取计数，精确覆盖商品类列（不动人气/人气基数，避免回灌丢失人气）
            ProductUserSummaryService.Counts counts = productUserSummaryService.queryCountsByUserId(userId);
            /* 主库聚合统计停用，原代码保留。
            ProductUserSummaryService.Counts counts = jdbcTemplate.queryForObject(
                            "SELECT " +
                            "COALESCE(SUM(CASE WHEN deleted = 0 THEN 1 ELSE 0 END), 0), " +
                            "COALESCE(SUM(CASE WHEN deleted = 0 AND status = 1 THEN 1 ELSE 0 END), 0), " +
                            "COALESCE(SUM(CASE WHEN deleted = 0 AND status = 1 " +
                            "AND (create_time >= CURRENT_DATE OR update_time >= CURRENT_DATE) THEN 1 ELSE 0 END), 0) " +
                            "FROM sys_product WHERE create_user_id = ?",
                            (rs, rowNum) -> new ProductUserSummaryService.Counts(
                                    rs.getLong(1), rs.getLong(2), rs.getLong(3)), userId);
            */
            if (counts == null) {
                throw new IllegalStateException("店铺统计重建读取计数失败，userId=" + userId);
            }
            shopStatMapper.applyExactCounts(
                    shopId, counts.getProductTotal(), counts.getOnSaleTotal(), counts.getDynamicTotal());
        }
        /* 旧主库降级分支停用，原代码保留。
        } else {
            // 降级：未配置从库时回退原主库聚合（仅临时/本地环境；生产应配置从库读取）
            log.warn("从库未配置，店铺统计重建回退主库聚合，userId={}, shopId={}", userId, shopId);
            jdbcTemplate.update(
                    "INSERT IGNORE INTO shop_stat_dynamic_item(shop_id, stat_date, product_id) " +
                    "SELECT ?, CURRENT_DATE, p.id FROM sys_product p " +
                    "WHERE p.create_user_id = ? AND p.deleted = 0 AND p.status = 1 " +
                    "AND (p.create_time >= CURRENT_DATE OR p.update_time >= CURRENT_DATE)",
                    shopId, userId);
            if (!rebuildOne(shopId)) {
                throw new IllegalStateException("店铺统计精确重建失败，shopId=" + shopId);
            }
        }
        */
        refreshRedis(shopId);
        log.info("店铺商品统计精确重建完成，userId={}, shopId={}", userId, shopId);
    }

    @Override
    public void rebuildAll() {
        RLock rebuildLock = redissonClient.getLock(REBUILD_ALL_LOCK);
        boolean locked = false;
        try {
            locked = rebuildLock.tryLock(0, rebuildAllLockLeaseMinutes(), TimeUnit.MINUTES);
            if (!locked) {
                throw new IllegalStateException("店铺统计全量重建正在执行，请稍后重试");
            }
            rebuildAllInternal();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("等待店铺统计全量重建锁时被中断", e);
        } finally {
            if (locked && rebuildLock.isHeldByCurrentThread()) {
                rebuildLock.unlock();
            }
        }
    }

    private void rebuildAllInternal() {
        long startedAt = System.currentTimeMillis();
        jdbcTemplate.update("DELETE FROM shop_stat_dynamic_item WHERE stat_date = CURRENT_DATE");

        // 主库分批重建：按 shop_id 游标分页，每批限定店铺范围走索引，
        // 避免单条 SQL 对 sys_product 全表 JOIN/GROUP BY 造成长时间占用；人气保留现值不重算。
        final int batchSize = 500;
        long lastId = 0L;
        long totalShops = 0L;
        while (true) {
            List<ShopInfo> batch = shopInfoMapper.selectList(new LambdaQueryWrapper<ShopInfo>()
                    .gt(ShopInfo::getId, lastId)
                    .orderByAsc(ShopInfo::getId)
                    .last("LIMIT " + batchSize));
            if (batch.isEmpty()) {
                break;
            }
            rebuildAllBatch(batch);
            totalShops += batch.size();
            lastId = batch.get(batch.size() - 1).getId();
            if (batch.size() < batchSize) {
                break;
            }
        }

        jdbcTemplate.update("DELETE ss FROM shop_stat ss LEFT JOIN shop_info s ON s.id = ss.shop_id WHERE s.id IS NULL");
        syncAllToRedis();
        log.info("店铺统计全量重算完成，店铺数={}，耗时={}ms", totalShops, System.currentTimeMillis() - startedAt);
    }

    /**
     * 主库分批重建一批店铺（shop_stat + shop_stat_dynamic_item）。
     *
     * <p>每批通过 {@code shop_id IN (...)} 限定范围，sys_product 聚合走 create_user_id 索引，
     * 避免全表扫描；人气不重算（INSERT 为 0，已存在行保留 shop_stat.popularity 现值），
     * 由 Redis 增量链路维护单调不减。</p>
     */
    private void rebuildAllBatch(List<ShopInfo> batch) {
        List<Long> shopIds = new ArrayList<>(batch.size());
        List<Long> userIds = new ArrayList<>(batch.size());
        for (ShopInfo shop : batch) {
            if (shop == null || shop.getId() == null) {
                continue;
            }
            shopIds.add(shop.getId());
            if (shop.getUserId() != null) {
                userIds.add(shop.getUserId());
            }
        }
        if (shopIds.isEmpty()) {
            return;
        }
        String shopIdList = buildInList(shopIds);
        String userIdList = buildInList(userIds);
        long globalBase = resolveGlobalPopularityBase();

        // 1) 本批店铺今日动态商品回填（限定 shop_id 范围，走索引）
        /* 原 INSERT SELECT 停用，保留供核对。
        Object[] dynamicArgs = shopIds.toArray();
        jdbcTemplate.update(
                "INSERT IGNORE INTO shop_stat_dynamic_item(shop_id, stat_date, product_id) " +
                "SELECT s.id, CURRENT_DATE, p.id " +
                "FROM shop_info s JOIN sys_product p ON p.create_user_id = s.user_id " +
                "WHERE s.id IN (" + shopIdList + ") AND p.deleted = 0 AND p.status = 1 " +
                "AND (p.create_time >= CURRENT_DATE OR p.update_time >= CURRENT_DATE)",
                dynamicArgs);
        */
        final int productPageSize = 500;
        long productOffset = 0L;
        while (true) {
            List<Object> pageArgs = new ArrayList<>(shopIds);
            pageArgs.add(productPageSize);
            pageArgs.add(productOffset);
            List<Object[]> dynamicRows = jdbcTemplate.query(
                    "SELECT s.id, CURRENT_DATE, p.id " +
                    "FROM shop_info s JOIN sys_product p ON p.create_user_id = s.user_id " +
                    "WHERE s.id IN (" + shopIdList + ") AND p.deleted = 0 AND p.status = 1 " +
                    "AND (p.create_time >= CURRENT_DATE OR p.update_time >= CURRENT_DATE) " +
                    "ORDER BY p.id, s.id LIMIT ? OFFSET ?",
                    (rs, rowNum) -> new Object[]{rs.getLong(1), rs.getDate(2), rs.getLong(3)},
                    pageArgs.toArray());
            if (dynamicRows.isEmpty()) break;
            jdbcTemplate.batchUpdate(
                    "INSERT IGNORE INTO shop_stat_dynamic_item(shop_id, stat_date, product_id) VALUES(?, ?, ?)",
                    dynamicRows);
            productOffset += dynamicRows.size();
            if (dynamicRows.size() < productPageSize) break;
        }

        // 2) 本批店铺聚合计数覆盖 shop_stat（人气保留现值）
        // 参数顺序：globalBase → userIds（p 子查询 IN）→ shopIds（d 子查询 IN）→ shopIds（外层 WHERE IN）
        List<Object> statArgs = new ArrayList<>(1 + shopIds.size() * 2 + userIds.size());
        statArgs.add(globalBase);
        statArgs.addAll(userIds);
        statArgs.addAll(shopIds);
        statArgs.addAll(shopIds);
        /* 原 INSERT SELECT 停用，保留供核对。
        jdbcTemplate.update(
                "INSERT INTO shop_stat " +
                "(shop_id, product_total, new_product_num, popularity, popularity_base, dynamic_num, stat_date, version, sync_time) " +
                "SELECT s.id, COALESCE(p.product_total, 0), COALESCE(p.on_sale_total, 0), " +
                "0, COALESCE(s.base_visit_count, ?), " +
                "COALESCE(d.dynamic_total, 0), CURRENT_DATE, 1, NOW() " +
                "FROM shop_info s " +
                "LEFT JOIN (SELECT create_user_id, " +
                "SUM(CASE WHEN deleted = 0 THEN 1 ELSE 0 END) product_total, " +
                "SUM(CASE WHEN deleted = 0 AND status = 1 THEN 1 ELSE 0 END) on_sale_total " +
                "FROM sys_product WHERE create_user_id IN (" + userIdList + ") GROUP BY create_user_id) p " +
                "ON p.create_user_id = s.user_id " +
                "LEFT JOIN (SELECT shop_id, COUNT(*) dynamic_total FROM shop_stat_dynamic_item " +
                "WHERE stat_date = CURRENT_DATE AND shop_id IN (" + shopIdList + ") GROUP BY shop_id) d ON d.shop_id = s.id " +
                "WHERE s.id IN (" + shopIdList + ") " +
                "ON DUPLICATE KEY UPDATE " +
                "product_total = VALUES(product_total), new_product_num = VALUES(new_product_num), " +
                "popularity = shop_stat.popularity, popularity_base = VALUES(popularity_base), " +
                "dynamic_num = VALUES(dynamic_num), stat_date = VALUES(stat_date), " +
                "version = shop_stat.version + 1, sync_time = VALUES(sync_time)",
                statArgs.toArray());
        */
        List<Object[]> statRows = jdbcTemplate.query(
                    "SELECT s.id, COALESCE(p.product_total, 0), COALESCE(p.on_sale_total, 0), " +
                    "0, COALESCE(s.base_visit_count, ?), " +
                    "COALESCE(d.dynamic_total, 0), CURRENT_DATE, 1, NOW() " +
                    "FROM shop_info s " +
                    "LEFT JOIN (SELECT create_user_id, " +
                    "SUM(CASE WHEN deleted = 0 THEN 1 ELSE 0 END) product_total, " +
                    "SUM(CASE WHEN deleted = 0 AND status = 1 THEN 1 ELSE 0 END) on_sale_total " +
                    "FROM sys_product WHERE create_user_id IN (" + userIdList + ") GROUP BY create_user_id) p " +
                    "ON p.create_user_id = s.user_id " +
                    "LEFT JOIN (SELECT shop_id, COUNT(*) dynamic_total FROM shop_stat_dynamic_item " +
                    "WHERE stat_date = CURRENT_DATE AND shop_id IN (" + shopIdList + ") GROUP BY shop_id) d ON d.shop_id = s.id " +
                    "WHERE s.id IN (" + shopIdList + ") ",
                (rs, rowNum) -> new Object[]{rs.getLong(1), rs.getLong(2), rs.getLong(3),
                        rs.getLong(4), rs.getLong(5), rs.getLong(6), rs.getDate(7),
                        rs.getLong(8), rs.getTimestamp(9)},
                statArgs.toArray());
        if (!statRows.isEmpty()) {
            jdbcTemplate.batchUpdate(
                    "INSERT INTO shop_stat " +
                    "(shop_id, product_total, new_product_num, popularity, popularity_base, dynamic_num, stat_date, version, sync_time) " +
                    "VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?) " +
                    "ON DUPLICATE KEY UPDATE " +
                    "product_total = VALUES(product_total), new_product_num = VALUES(new_product_num), " +
                    "popularity = shop_stat.popularity, popularity_base = VALUES(popularity_base), " +
                    "dynamic_num = VALUES(dynamic_num), stat_date = VALUES(stat_date), " +
                    "version = shop_stat.version + 1, sync_time = VALUES(sync_time)",
                    statRows);
        }
    }

    /** 把 id 列表拼成 SQL IN 子句的占位串（"?,?,?"），空列表返回 "NULL" 使 IN 恒不匹配。 */
    private String buildInList(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return "NULL";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append('?');
        }
        return sb.toString();
    }

    /**
     * 分层 DB 对账（小时增量校验 + 每日兜底全量），只读从库，绝不在主库扫描商品大表。
     *
     * <p>基准来源：
     * <ul>
     *   <li>小时校验（{@code onlyRecentHour=true}）：取最近 1 小时发生变更的店铺
     *       （shop_stat.sync_time 落在窗口内，主库小表单行），逐店从从库 sys_product
     *       create_user_id 索引读真实计数比对，不一致投递重建 MQ；</li>
     *   <li>每日兜底（{@code onlyRecentHour=false}）：对比 shop_stat 与从库预聚合小表
     *       {@code product_user_summary}（聚合任务在从库 GROUP BY 产出），发现漂移批量
     *       投递重建 MQ。</li>
     * </ul>
     * 漂移店铺统一投递重建 MQ（独立队列消费限流 + DLQ），由 ShopStatReconcileConsumer
     * 执行 {@link #rebuildByUserId(Long)}；单次上限 {@link #MAX_DIVERGE_REBUILD_PER_RUN}，
     * 超限分轮消化。MQ 不可用时降级直跑（低频兜底）。从库未配置时整体跳过。</p>
     */
    @Override
    public void reconcileDrift(boolean onlyRecentHour) {
        if (!productUserSummaryService.isAvailable()) {
            log.warn("从库未配置（spring.datasource-slave.enabled=false），跳过店铺统计DB对账，onlyRecentHour={}",
                    onlyRecentHour);
            return;
        }
        long startedAt = System.currentTimeMillis();
        List<Long> driftedUserIds = new ArrayList<>();
        int compared = 0;
        LocalDate today = LocalDate.now();

        if (onlyRecentHour) {
            // 小时校验：最近1小时变更店铺，逐店从从库索引读真实计数（仅读，不重建）
            List<ShopStat> recent = shopStatMapper.selectList(new LambdaQueryWrapper<ShopStat>()
                    .ge(ShopStat::getSyncTime, LocalDateTime.now().minusHours(1)));
            Map<Long, Long> shopToUser = loadShopToUserMap();
            for (ShopStat stat : recent) {
                Long userId = shopToUser.get(stat.getShopId());
                if (userId == null) {
                    continue;
                }
                compared++;
                ProductUserSummaryService.Counts counts = productUserSummaryService.queryCountsByUserId(userId);
                if (counts == null) {
                    continue;
                }
                boolean diverged = safe(stat.getProductTotal()) != counts.getProductTotal()
                        || safe(stat.getNewProductNum()) != counts.getOnSaleTotal()
                        || safe(stat.getDynamicNum()) != counts.getDynamicTotal()
                        || stat.getStatDate() == null || !today.equals(stat.getStatDate());
                if (diverged) {
                    driftedUserIds.add(userId);
                }
            }
        } else {
            // 每日兜底：对比 shop_stat 与从库聚合小表（整表加载，行数=店铺数，很小）
            Map<Long, ShopStat> statMap = new HashMap<>();
            for (ShopStat stat : shopStatMapper.selectList(null)) {
                statMap.put(stat.getShopId(), stat);
            }
            Map<Long, Long> shopToUser = loadShopToUserMap();
            Map<Long, ProductUserSummaryService.SummaryRow> summaryByUser = productUserSummaryService.queryAllAsMap();
            Map<Long, Long> userToShop = invert(shopToUser);

            for (ShopStat stat : statMap.values()) {
                Long userId = shopToUser.get(stat.getShopId());
                if (userId == null) {
                    continue;
                }
                ProductUserSummaryService.SummaryRow row = summaryByUser.get(userId);
                if (row == null) {
                    continue; // 聚合表尚未覆盖该店，本轮跳过
                }
                compared++;
                boolean diverged = safe(stat.getProductTotal()) != row.getProductTotal()
                        || safe(stat.getNewProductNum()) != row.getOnSaleTotal()
                        || safe(stat.getDynamicNum()) != row.getDynamicTotal()
                        || stat.getStatDate() == null || !today.equals(stat.getStatDate());
                if (diverged) {
                    driftedUserIds.add(userId);
                }
            }
            // 反向：聚合表有、shop_stat 无行的店铺（新店从未建行）也判定漂移
            for (ProductUserSummaryService.SummaryRow row : summaryByUser.values()) {
                Long shopId = row.getUserId() == null ? null : userToShop.get(row.getUserId());
                if (shopId != null && !statMap.containsKey(shopId)) {
                    compared++;
                    driftedUserIds.add(row.getUserId());
                }
            }
        }

        // 去重 + 限量投递重建 MQ
        Set<Long> seen = new HashSet<>();
        int sent = 0;
        int exceeded = 0;
        for (Long userId : driftedUserIds) {
            if (!seen.add(userId)) {
                continue;
            }
            if (sent >= MAX_DIVERGE_REBUILD_PER_RUN) {
                exceeded++;
                continue;
            }
            if (sendRebuildMessage(userId)) {
                sent++;
            } else {
                // MQ 不可用降级直跑（低频兜底，与消费端同一条重建路径）
                try {
                    rebuildByUserId(userId);
                    sent++;
                } catch (Exception e) {
                    log.error("店铺统计对账降级直跑重建失败，userId={}", userId, e);
                }
            }
        }
        if (exceeded > 0) {
            log.warn("店铺统计对账漂移店铺超过单次上限，剩余={} 个留待下轮继续", exceeded);
        }
        // 每日兜底漂移店铺数告警（超标走 ERROR 日志 + Redis 冷却）
        if (!onlyRecentHour) {
            shopStatAlertService.alertDriftShops(seen.size());
        }
        log.info("店铺统计对账完成，onlyRecentHour={}，对比店铺={}，漂移={}，本次重建={}，耗时={}ms",
                onlyRecentHour, compared, seen.size(), sent,
                System.currentTimeMillis() - startedAt);
    }

    /**
     * 加载 shop_id → user_id 映射（shop_info 小表，全量很小，用于对账换算）。
     */
    private Map<Long, Long> loadShopToUserMap() {
        Map<Long, Long> map = new HashMap<>();
        // RowCallbackHandler 语义：框架逐行回调，全量遍历
        jdbcTemplate.query("SELECT id, user_id FROM shop_info WHERE user_id IS NOT NULL",
                rs -> {
                    map.put(rs.getLong("id"), rs.getLong("user_id"));
                });
        return map;
    }

    private Map<Long, Long> invert(Map<Long, Long> source) {
        Map<Long, Long> result = new HashMap<>();
        for (Map.Entry<Long, Long> entry : source.entrySet()) {
            result.put(entry.getValue(), entry.getKey());
        }
        return result;
    }

    /**
     * 投递单店铺重建 MQ 消息。同一店铺在短窗口内只允许一条待处理消息，避免大面积漂移时
     * 重复消息占满消费者；消费端仍使用幂等键防止 broker 重投。
     *
     * @return true=已投递或已有待处理任务；false=MQ 不可用（由调用方降级直跑）
     */
    private boolean sendRebuildMessage(Long userId) {
        if (userId == null) {
            return true;
        }
        String pendingKey = REDIS_REBUILD_PENDING_PREFIX + userId;
        boolean pendingSlotAcquired = false;
        try {
            Boolean acquired = stringRedisTemplate.opsForValue().setIfAbsent(
                    pendingKey, "1", Duration.ofMinutes(REBUILD_PENDING_TTL_MINUTES));
            if (Boolean.FALSE.equals(acquired)) {
                log.debug("店铺统计重建任务已在队列中，跳过重复投递，userId={}", userId);
                return true;
            }
            pendingSlotAcquired = Boolean.TRUE.equals(acquired);
        } catch (Exception e) {
            // Redis 故障时不能阻断统计修复，仍投递 MQ，由消费端幂等保护。
            log.warn("获取店铺统计重建队列槽位失败，继续投递，userId={}", userId, e);
        }
        try {
            ShopReconcileMessage message = ShopReconcileMessage.builder()
                    .bizType(ShopReconcileMessage.BIZ_SHOP_STAT_REBUILD)
                    .idempotencyKey("shop-stat-rebuild:" + userId + ":"
                            + (System.currentTimeMillis() / TimeUnit.MINUTES.toMillis(REBUILD_PENDING_TTL_MINUTES)))
                    .userId(userId)
                    .runAt(LocalDateTime.now())
                    .build();
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.RECONCILE_EXCHANGE, RabbitMQConfig.RECONCILE_ROUTING_KEY, message);
            return true;
        } catch (Exception e) {
            if (pendingSlotAcquired) {
                try {
                    stringRedisTemplate.delete(pendingKey);
                } catch (Exception deleteError) {
                    log.warn("清理未投递重建任务的 Redis 槽位失败，userId={}", userId, deleteError);
                }
            }
            log.error("投递店铺统计重建消息失败，userId={}", userId, e);
            return false;
        }
    }

    /**
     * 单店铺统计重建（仅从库未配置时的降级路径，从库可用时由 rebuildByUserId 走聚合小表）。
     *
     * <p>优化点：合并原 3 次 sys_product 相关子查询为单次 LEFT JOIN + 条件聚合；
     * 不再 count user_visit_log 重算人气——人气保留 shop_stat 现值（INSERT 为 0，
     * 已存在行不覆盖 popularity），由 Redis 增量链路维护单调不减。</p>
     */
    private boolean rebuildOne(Long shopId) {
        try {
            ShopInfo shop = shopInfoMapper.selectById(shopId);
            long effectiveBase = shop != null && shop.getBaseVisitCount() != null
                    ? Math.max(0L, shop.getBaseVisitCount().longValue())
                    : resolveGlobalPopularityBase();
            jdbcTemplate.update(
                    "INSERT INTO shop_stat " +
                    "(shop_id, product_total, new_product_num, popularity, popularity_base, dynamic_num, stat_date, version, sync_time) " +
                    "SELECT s.id, " +
                    "COALESCE(SUM(CASE WHEN p.deleted = 0 THEN 1 ELSE 0 END), 0), " +
                    "COALESCE(SUM(CASE WHEN p.deleted = 0 AND p.status = 1 THEN 1 ELSE 0 END), 0), " +
                    "0, ?, " +
                    "COALESCE(SUM(CASE WHEN p.deleted = 0 AND p.status = 1 " +
                    "AND (p.create_time >= CURRENT_DATE OR p.update_time >= CURRENT_DATE) THEN 1 ELSE 0 END), 0), " +
                    "CURRENT_DATE, 1, NOW() " +
                    "FROM shop_info s LEFT JOIN sys_product p ON p.create_user_id = s.user_id " +
                    "WHERE s.id = ? " +
                    "ON DUPLICATE KEY UPDATE product_total = VALUES(product_total), " +
                    "new_product_num = VALUES(new_product_num), " +
                    "popularity = shop_stat.popularity, popularity_base = VALUES(popularity_base), " +
                    "dynamic_num = VALUES(dynamic_num), stat_date = VALUES(stat_date), " +
                    "version = shop_stat.version + 1, sync_time = VALUES(sync_time)",
                    effectiveBase, shopId);
            return true;
        } catch (DataAccessException e) {
            log.error("初始化店铺统计失败，shopId={}", shopId, e);
            return false;
        }
    }

    private void publishVisitEvent(Long shopId, Long shopUserId, Long visitorUserId, String pageUrl,
                                   String referrerUrl, String deviceType, String userAgent, String ipAddress) {
        try {
            ShopVisitEvent event = ShopVisitEvent.builder()
                    .shopId(shopId)
                    .shopUserId(shopUserId)
                    .visitorUserId(visitorUserId)
                    .pageUrl(pageUrl)
                    .referrerUrl(referrerUrl)
                    .deviceType(deviceType)
                    .userAgent(userAgent)
                    .ipAddress(ipAddress)
                    .visitTime(LocalDateTime.now())
                    .build();
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.VISIT_EXCHANGE, RabbitMQConfig.VISIT_ROUTING_KEY, event);
        } catch (Exception e) {
            // 消息投递失败只影响访问明细，人气计数已由 Redis 保障
            log.warn("店铺访问消息投递失败，shopId={}", shopId, e);
        }
    }

    private void addPendingPopularity(ShopStatDTO dto, Long shopId) {
        if (dto == null || dto.getPopularity() == null) {
            return;
        }
        long delta = readPendingPopularityDelta(shopId);
        if (delta > 0) {
            dto.setPopularity(dto.getPopularity() + delta);
        }
    }

    private long readPendingPopularityDelta(Long shopId) {
        try {
            String value = stringRedisTemplate.opsForValue().get(popDeltaKey(shopId));
            if (!StringUtils.hasText(value)) {
                return 0L;
            }
            return Math.max(0L, Long.parseLong(value.trim()));
        } catch (Exception e) {
            return 0L;
        }
    }

    /**
     * 批量取「Redis 中尚未落库的人气增量」（与 {@link #getByUserId(Long)} 的
     * {@code addPendingPopularity} 同口径）。全部按集合批量：一次 {@code shop_info IN} + 一次 Redis multiGet，
     * 绝不按用户循环单查；Redis 不可用 / 无增量 / 无店铺映射时返回 0，不抛异常。
     */
    @Override
    public Map<Long, Long> getPendingPopularityDeltas(Collection<Long> userIds) {
        Map<Long, Long> result = new HashMap<>();
        if (userIds == null || userIds.isEmpty()) {
            return result;
        }
        // ① 批量解析 userId → shopId（shop_info 小表，一次 IN 查询）
        Map<Long, Long> shopIdByUser = new HashMap<>();
        try {
            for (ShopInfo shop : shopInfoMapper.selectList(new LambdaQueryWrapper<ShopInfo>()
                    .select(ShopInfo::getId, ShopInfo::getUserId)
                    .in(ShopInfo::getUserId, userIds))) {
                if (shop != null && shop.getUserId() != null && shop.getId() != null) {
                    shopIdByUser.put(shop.getUserId(), shop.getId());
                }
            }
        } catch (Exception e) {
            log.warn("[shop-stat] 批量解析 userId→shopId 失败，人气增量按 0 处理", e);
            return result;
        }
        if (shopIdByUser.isEmpty()) {
            return result;
        }
        // ② 一次 multiGet 读取待落库增量（key = shop:stat:popdelta:{shopId}）
        List<Long> orderedUserIds = new ArrayList<>(shopIdByUser.keySet());
        List<String> keys = new ArrayList<>(orderedUserIds.size());
        for (Long userId : orderedUserIds) {
            keys.add(popDeltaKey(shopIdByUser.get(userId)));
        }
        try {
            List<String> values = stringRedisTemplate.opsForValue().multiGet(keys);
            if (values == null) {
                return result;
            }
            for (int i = 0; i < orderedUserIds.size() && i < values.size(); i++) {
                String value = values.get(i);
                if (!StringUtils.hasText(value)) {
                    continue;
                }
                try {
                    long delta = Long.parseLong(value.trim());
                    if (delta > 0) {
                        result.put(orderedUserIds.get(i), delta);
                    }
                } catch (NumberFormatException ignore) {
                    // 非法值按 0 处理
                }
            }
        } catch (Exception e) {
            log.warn("[shop-stat] 批量读取人气增量失败，按 0 处理", e);
        }
        return result;
    }

    private Long parseShopId(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String popDeltaKey(Long shopId) {
        return REDIS_POP_DELTA_PREFIX + shopId;
    }

    private Long resolveShopIdByUserId(Long userId) {
        if (userId == null) {
            return null;
        }
        Long cachedShopId = readMappedShopId(userShopMappingKey(userId));
        if (cachedShopId != null) {
            return cachedShopId;
        }
        ShopInfo shop = shopInfoMapper.selectOne(new LambdaQueryWrapper<ShopInfo>()
                .eq(ShopInfo::getUserId, userId)
                .last("LIMIT 1"));
        if (shop == null || shop.getId() == null) {
            return null;
        }
        writeShopMappings(shop);
        return shop.getId();
    }

    private Long resolveShopIdByShopLink(String shopLink) {
        if (!StringUtils.hasText(shopLink)) {
            return null;
        }
        String normalizedLink = shopLink.trim().toLowerCase();
        Long cachedShopId = readMappedShopId(linkShopMappingKey(normalizedLink));
        if (cachedShopId != null) {
            return cachedShopId;
        }
        ShopInfo shop = shopInfoMapper.selectByLink(normalizedLink);
        if (shop == null || shop.getId() == null) {
            return null;
        }
        writeShopMappings(shop);
        return shop.getId();
    }

    private void ensureStatRow(Long shopId) {
        shopStatMapper.ensureRow(shopId, resolveGlobalPopularityBase());
    }

    private void refreshRedis(Long shopId) {
        ShopStat stat = shopStatMapper.selectById(shopId);
        if (stat != null) {
            writeRedis(toDTO(stat));
            queueShopStatViewSync(shopId);
        }
    }

    /**
     * 将 shop_stat 最新统计同步到 shop_stat_view ES 索引（首页统计查询用）。
     *
     * <p>仅当 {@code image-search.shop-stat-view-sync-enabled=true} 时执行；
     * 任一环节失败仅记日志，不阻断统计主流程（商品列表/搜图等核心功能不受影响）。</p>
     */
    private boolean syncShopStatView(Long shopId, ShopStat stat) {
        try {
            if (!shopStatViewEsService.isEnabled() || stat == null) {
                return true;
            }
            // shopId → userId 映射（shop_info 小表）
            Long userId = resolveUserIdByShopId(shopId);
            if (userId == null) {
                return true;
            }
            Integer fans = userFollowMapper.countFollowers(userId);
            return shopStatViewEsService.upsertUserStat(
                    userId,
                    fans == null ? 0L : fans.longValue(),
                    stat.getNewProductNum(),
                    stat.getDynamicNum(),
                    stat.getProductTotal(),
                    stat.getPopularity(),
                    stat.getPopularityBase(),
                    shopId);
        } catch (Exception e) {
            log.warn("shop_stat_view 增量同步失败，等待下次重试，shopId={}", shopId, e);
            return false;
        }
    }

    private void addShopStatViewSyncDirty(Long shopId) {
        try {
            stringRedisTemplate.opsForSet().add(REDIS_ES_SYNC_DIRTY_KEY, String.valueOf(shopId));
        } catch (Exception e) {
            // 同步队列不可用时不阻断业务；每日全量同步仍会补齐 ES。
            log.warn("标记 shop_stat_view ES 待同步店铺失败，shopId={}", shopId, e);
        }
    }

    private void addAllShopStatViewSyncDirty() {
        try {
            List<ShopStat> rows = shopStatMapper.selectList(new LambdaQueryWrapper<ShopStat>()
                    .select(ShopStat::getShopId));
            int queued = 0;
            final int redisBatchSize = 500;
            for (int from = 0; from < rows.size(); from += redisBatchSize) {
                int to = Math.min(rows.size(), from + redisBatchSize);
                List<String> shopIds = new ArrayList<>(to - from);
                for (ShopStat row : rows.subList(from, to)) {
                    if (row != null && row.getShopId() != null) {
                        shopIds.add(String.valueOf(row.getShopId()));
                    }
                }
                if (!shopIds.isEmpty()) {
                    stringRedisTemplate.opsForSet().add(
                            REDIS_ES_SYNC_DIRTY_KEY, shopIds.toArray(new String[0]));
                    queued += shopIds.size();
                }
            }
            log.info("shop_stat_view 全量变更已加入 ES 增量队列，店铺数={}", queued);
        } catch (Exception e) {
            log.warn("批量标记 shop_stat_view ES 待同步店铺失败", e);
        }
    }

    /** shopId → userId 映射（shop_info 小表，单行查询）。 */
    private Long resolveUserIdByShopId(Long shopId) {
        if (shopId == null) {
            return null;
        }
        try {
            com.example.ht.shop.entity.ShopInfo shop = shopInfoMapper.selectById(shopId);
            return shop == null ? null : shop.getUserId();
        } catch (Exception e) {
            log.warn("查询 shopId→userId 映射失败，shopId={}", shopId, e);
            return null;
        }
    }

    private ShopStatDTO readRedis(Long shopId) {
        try {
            Map<Object, Object> values = stringRedisTemplate.opsForHash().entries(redisKey(shopId));
            if (values == null || values.isEmpty()) {
                return null;
            }
            return ShopStatDTO.builder()
                    .shopId(shopId)
                    .productTotal(asLong(values.get("productTotal")))
                    .newProductNum(asLong(values.get("newProductNum")))
                    .popularity(asLong(values.get("popularity")))
                    .popularityBase(asLong(values.get("popularityBase")))
                    .dynamicNum(asLong(values.get("dynamicNum")))
                    .version(asLong(values.get("version")))
                    .syncTime(asDateTime(values.get("syncTime")))
                    .build();
        } catch (Exception e) {
            log.warn("读取店铺统计Redis失败，降级数据库单行查询，shopId={}", shopId, e);
            return null;
        }
    }

    private void writeRedis(ShopStatDTO dto) {
        if (dto == null || dto.getShopId() == null) {
            return;
        }
        try {
            Map<String, String> values = new HashMap<>();
            values.put("productTotal", String.valueOf(safe(dto.getProductTotal())));
            values.put("newProductNum", String.valueOf(safe(dto.getNewProductNum())));
            values.put("popularity", String.valueOf(safe(dto.getPopularity())));
            values.put("popularityBase", String.valueOf(safe(dto.getPopularityBase())));
            values.put("dynamicNum", String.valueOf(safe(dto.getDynamicNum())));
            values.put("version", String.valueOf(safe(dto.getVersion())));
            values.put("syncTime", dto.getSyncTime() == null ? "" : dto.getSyncTime().toString());
            stringRedisTemplate.opsForHash().putAll(redisKey(dto.getShopId()), values);
            stringRedisTemplate.expire(redisKey(dto.getShopId()), redisCacheTtlHours(), TimeUnit.HOURS);
        } catch (Exception e) {
            // Redis失败不影响数据库统计基准，后续小时校验会自动回填。
            log.warn("写入店铺统计Redis失败，shopId={}", dto.getShopId(), e);
        }
    }

    private Long readMappedShopId(String key) {
        try {
            String value = stringRedisTemplate.opsForValue().get(key);
            if (!StringUtils.hasText(value)) {
                return null;
            }
            return Long.valueOf(value);
        } catch (Exception e) {
            log.warn("读取店铺ID映射Redis失败，key={}", key, e);
            return null;
        }
    }

    private void writeShopMappings(ShopInfo shop) {
        if (shop == null || shop.getId() == null) {
            return;
        }
        try {
            if (shop.getUserId() != null) {
                stringRedisTemplate.opsForValue().set(
                        userShopMappingKey(shop.getUserId()),
                        String.valueOf(shop.getId()),
                        redisCacheTtlHours(),
                        TimeUnit.HOURS);
            }
            if (StringUtils.hasText(shop.getShopLink())) {
                stringRedisTemplate.opsForValue().set(
                        linkShopMappingKey(shop.getShopLink().trim().toLowerCase()),
                        String.valueOf(shop.getId()),
                        redisCacheTtlHours(),
                        TimeUnit.HOURS);
            }
        } catch (Exception e) {
            log.warn("写入店铺ID映射Redis失败，shopId={}", shop.getId(), e);
        }
    }

    private ShopStatDTO toDTO(ShopStat stat) {
        return ShopStatDTO.builder()
                .shopId(stat.getShopId())
                .productTotal(safe(stat.getProductTotal()))
                .newProductNum(safe(stat.getNewProductNum()))
                .popularity(safe(stat.getPopularity()))
                .popularityBase(safe(stat.getPopularityBase()))
                .dynamicNum(safe(stat.getDynamicNum()))
                .version(safe(stat.getVersion()))
                .syncTime(stat.getSyncTime())
                .build();
    }

    /**
     * 把 ES shop_stat_view 查询结果转成 ShopStatDTO（预聚合数据，无 MySQL 回源）。
     *
     * <p>ES 服务保证返回完整字段结构（查无/故障/超时也是全 0 默认值），
     * 这里只做类型转换；version 由预聚合侧暂不写入 ES，固定为 0。</p>
     */
    private ShopStatDTO fromEsStat(Map<String, Object> es) {
        if (es == null || es.isEmpty()) {
            return empty(null);
        }
        return ShopStatDTO.builder()
                .shopId(es.get("shopId") == null ? null : asLong(es.get("shopId")))
                .fansCount(asLong(es.get("fansCount")))
                .productTotal(asLong(es.get("productTotal")))
                .newProductNum(asLong(es.get("newProductNum")))
                .popularity(asLong(es.get("popularity")))
                .popularityBase(asLong(es.get("popularityBase")))
                .dynamicNum(asLong(es.get("dynamicNum")))
                .version(0L)
                .syncTime(LocalDateTime.now())
                .build();
    }

    private ShopStatDTO empty(Long shopId) {
        return ShopStatDTO.builder()
                .shopId(shopId)
                .productTotal(0L)
                .newProductNum(0L)
                .popularity(0L)
                .popularityBase(0L)
                .dynamicNum(0L)
                .version(0L)
                .syncTime(LocalDateTime.now())
                .build();
    }

    private String redisKey(Long shopId) {
        return REDIS_KEY_PREFIX + shopId;
    }

    private String userShopMappingKey(Long userId) {
        return REDIS_USER_SHOP_KEY_PREFIX + userId;
    }

    private String linkShopMappingKey(String shopLink) {
        return REDIS_LINK_SHOP_KEY_PREFIX + shopLink;
    }

    private long redisCacheTtlHours() {
        long configured = redisCacheTtlHours == null ? DEFAULT_REDIS_TTL_HOURS : redisCacheTtlHours;
        return Math.max(1L, Math.min(configured, 72L));
    }

    private long rebuildAllLockLeaseMinutes() {
        long configured = rebuildAllLockLeaseMinutes == null
                ? DEFAULT_REBUILD_ALL_LOCK_LEASE_MINUTES : rebuildAllLockLeaseMinutes;
        return Math.max(10L, Math.min(configured, 24L * 60L));
    }

    private int esSyncBatchSize() {
        int configured = esSyncBatchSize == null ? DEFAULT_ES_SYNC_BATCH_SIZE : esSyncBatchSize;
        return Math.max(1, Math.min(configured, 1000));
    }

    private long resolveGlobalPopularityBase() {
        String value = systemConfigService.getConfigValueByKey(GLOBAL_DEFAULT_VISIT_COUNT_KEY);
        if (!StringUtils.hasText(value)) {
            return 0L;
        }
        try {
            return Math.max(0L, Long.parseLong(value.trim()));
        } catch (NumberFormatException e) {
            log.warn("全局默认人气基数格式错误: {}", value);
            return 0L;
        }
    }

    private static long safe(Long value) {
        return value == null ? 0L : value;
    }

    private static Long asLong(Object value) {
        if (value == null || !StringUtils.hasText(String.valueOf(value))) {
            return 0L;
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private static LocalDateTime asDateTime(Object value) {
        if (value == null || !StringUtils.hasText(String.valueOf(value))) {
            return null;
        }
        try {
            return LocalDateTime.parse(String.valueOf(value));
        } catch (Exception e) {
            return null;
        }
    }
}
