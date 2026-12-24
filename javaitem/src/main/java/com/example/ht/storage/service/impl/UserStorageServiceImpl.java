package com.example.ht.storage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.ht.common.PageResult;
import com.example.ht.doc.entity.SysDoc;
import com.example.ht.doc.mapper.SysDocMapper;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.imagesearch.service.ImageSearchSyncTaskPublisher;
import com.example.ht.common.util.PerceptualHashUtil;
import com.example.ht.newdata.entity.AdminPackage;
import com.example.ht.newdata.mapper.AdminPackageMapper;
import com.example.ht.service.FileUploadService;
import com.example.ht.storage.dto.AutoCleanupConfigDTO;
import com.example.ht.storage.dto.CleanupCategoryDTO;
import com.example.ht.storage.dto.CleanupImageDTO;
import com.example.ht.storage.dto.CleanupResultDTO;
import com.example.ht.storage.dto.DuplicateCandidateDTO;
import com.example.ht.storage.dto.StorageOverviewDTO;
import com.example.ht.storage.dto.StorageUsageDTO;
import com.example.ht.storage.dto.RecycleBinItemDTO;
import com.example.ht.storage.entity.StorageAutoCleanupConfig;
import com.example.ht.storage.entity.StorageRecycleBin;
import com.example.ht.storage.mapper.AutoCleanupConfigMapper;
import com.example.ht.storage.mapper.RecycleBinMapper;
import com.example.ht.storage.mapper.StorageMapper;
import com.example.ht.storage.mapper.UserStoragePurchaseMapper;
import com.example.ht.storage.service.StorageEsStatsService;
import com.example.ht.storage.service.UserStorageService;
import com.example.ht.storage.util.DocSizeEstimator;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.newdata.service.SystemConfigService;
import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * 用户存储空间服务实现
 */
@Slf4j
@Service
public class UserStorageServiceImpl implements UserStorageService {

    private final StorageMapper storageMapper;
    private final UserMapper userMapper;
    private final SysDocMapper sysDocMapper;
    private final SysDocService sysDocService;
    private final AdminPackageMapper adminPackageMapper;
    private final AutoCleanupConfigMapper autoCleanupConfigMapper;
    private final RecycleBinMapper recycleBinMapper;
    private final SystemConfigService systemConfigService;
    private final UserStoragePurchaseMapper userStoragePurchaseMapper;
    private final FileUploadService fileUploadService;
    private final UserStorageService self;
    private final ImageSearchSyncTaskPublisher imageSearchSyncTaskPublisher;
    private final StorageEsStatsService storageEsStatsService;
    private final RedisTemplate<String, Object> redisTemplate;

    public UserStorageServiceImpl(StorageMapper storageMapper,
                                  UserMapper userMapper,
                                  SysDocMapper sysDocMapper,
                                  @Lazy SysDocService sysDocService,
                                  AdminPackageMapper adminPackageMapper,
                                  AutoCleanupConfigMapper autoCleanupConfigMapper,
                                  RecycleBinMapper recycleBinMapper,
                                  SystemConfigService systemConfigService,
                                  UserStoragePurchaseMapper userStoragePurchaseMapper,
                                  FileUploadService fileUploadService,
                                  @Lazy UserStorageService self,
                                  ImageSearchSyncTaskPublisher imageSearchSyncTaskPublisher,
                                  StorageEsStatsService storageEsStatsService,
                                  RedisTemplate<String, Object> redisTemplate) {
        this.storageMapper = storageMapper;
        this.userMapper = userMapper;
        this.sysDocMapper = sysDocMapper;
        this.sysDocService = sysDocService;
        this.adminPackageMapper = adminPackageMapper;
        this.autoCleanupConfigMapper = autoCleanupConfigMapper;
        this.recycleBinMapper = recycleBinMapper;
        this.systemConfigService = systemConfigService;
        this.userStoragePurchaseMapper = userStoragePurchaseMapper;
        this.fileUploadService = fileUploadService;
        this.self = self;
        this.imageSearchSyncTaskPublisher = imageSearchSyncTaskPublisher;
        this.storageEsStatsService = storageEsStatsService;
        this.redisTemplate = redisTemplate;
    }

    /**
     * 云空间聚合结果缓存 key 前缀。
     *
     * <p>带版本号 v2：2026-10 修正了素材单价（500KB/20MB → 30KB/2.4MB），
     * 旧 key 里存的是按老单价算出的 4.43TB 错误快照。改前缀让它们自然失效，
     * 既不用手工清 Redis，也不会出现「重启后先显示 4T 再掉下来」的脏读。</p>
     */
    private static final String STORAGE_AGG_CACHE_PREFIX = "storage:agg:v2:";

    /**
     * 聚合结果物理缓存时长（Redis TTL），仅作兜底回收。
     *
     * <p>大账号一次全表聚合要 20 秒以上（sys_doc 500 万行、无覆盖索引，2026-10-30 实测 23~25 秒）。
     * 若沿用 10 分钟短 TTL，key 一到点就消失，此刻到达的请求必然等满 6 秒后超时，
     * 退化到 ES 口径（该用户 1.22GB）与真实值（403GB）相差 300 倍，界面直接跳变。
     * 因此物理 TTL 拉长到一天，真正的刷新时机交给 computedAt 的软过期判断。</p>
     */
    private static final long STORAGE_AGG_CACHE_HOURS = 24;

    /**
     * 软过期阈值（10 分钟）：超过该时长先返回旧值、后台异步刷新（stale-while-revalidate）。
     *
     * <p>等价于「每 10 分钟刷新一次」的业务预期，但过期那一刻不删 key，
     * 因此不会出现「缓存消失 → 等 6 秒超时 → 掉到 ES 降级值」的跳变。</p>
     */
    private static final long STORAGE_AGG_STALE_MINUTES = 10;

    /** 聚合飞行锁：同一用户同一时刻只允许一个库查询，其余请求共用结果 */
    private static final ConcurrentHashMap<Long, CompletableFuture<StorageAggregate>> STORAGE_AGG_FLIGHT =
            new ConcurrentHashMap<>();

    /** 云空间聚合快照（总量 + 图片/视频分项） */
    public static class StorageAggregate {
        private long totalBytes;
        private long imageBytes;
        private long videoBytes;
        private long imageCount;
        private long videoCount;
        private long computedAt;

        public long getTotalBytes() { return totalBytes; }
        public void setTotalBytes(long totalBytes) { this.totalBytes = totalBytes; }
        public long getImageBytes() { return imageBytes; }
        public void setImageBytes(long imageBytes) { this.imageBytes = imageBytes; }
        public long getVideoBytes() { return videoBytes; }
        public void setVideoBytes(long videoBytes) { this.videoBytes = videoBytes; }
        public long getImageCount() { return imageCount; }
        public void setImageCount(long imageCount) { this.imageCount = imageCount; }
        public long getVideoCount() { return videoCount; }
        public void setVideoCount(long videoCount) { this.videoCount = videoCount; }
        public long getComputedAt() { return computedAt; }
        public void setComputedAt(long computedAt) { this.computedAt = computedAt; }
    }

    private StorageAggregate queryStorageAggregate(Long userId) {
        Map<String, Object> raw = storageMapper.selectUserStorageAggregate(userId);
        StorageAggregate agg = new StorageAggregate();
        agg.setTotalBytes(readLongValue(raw, "totalBytes"));
        agg.setImageBytes(readLongValue(raw, "imageBytes"));
        agg.setVideoBytes(readLongValue(raw, "videoBytes"));
        agg.setImageCount(readLongValue(raw, "imageCount"));
        agg.setVideoCount(readLongValue(raw, "videoCount"));
        agg.setComputedAt(System.currentTimeMillis());
        return agg;
    }

    private StorageAggregate readStorageAggregateCache(Long userId) {
        try {
            Object value = redisTemplate.opsForValue().get(STORAGE_AGG_CACHE_PREFIX + userId);
            if (value == null) {
                return null;
            }
            String json = value instanceof String ? (String) value : JSONUtil.toJsonStr(value);
            return JSONUtil.toBean(json, StorageAggregate.class);
        } catch (Exception e) {
            log.warn("读取云空间聚合缓存失败 userId={}", userId, e);
            return null;
        }
    }

    /** 判断聚合快照是否已软过期（超过 {@link #STORAGE_AGG_STALE_MINUTES} 分钟未重算） */
    private boolean isStale(StorageAggregate agg) {
        long age = System.currentTimeMillis() - agg.getComputedAt();
        return age > TimeUnit.MINUTES.toMillis(STORAGE_AGG_STALE_MINUTES);
    }

    private void writeStorageAggregateCache(Long userId, StorageAggregate agg) {
        try {
            redisTemplate.opsForValue().set(STORAGE_AGG_CACHE_PREFIX + userId,
                    JSONUtil.toJsonStr(agg), STORAGE_AGG_CACHE_HOURS, TimeUnit.HOURS);
        } catch (Exception e) {
            log.warn("写入云空间聚合缓存失败 userId={}", userId, e);
        }
    }

    /**
     * 清除聚合快照，让下次查询重新算图片 / 视频分项。
     *
     * <p>清理、恢复、永久删除这类「用户主动批量操作」必须调用本方法。
     * 总量走 {@code user.used_storage_bytes} 是立刻变的，而分项挂在聚合缓存上，
     * 不主动清就会出现「总量降了、图片明细没降」的自相矛盾展示。</p>
     *
     * <p>单张上传 / 删除不调用：那样每条记录都要打一次 Redis，
     * 分项最多旧 10 分钟（软过期后自动重算），收益不抵成本。</p>
     */
    private void clearStorageAggregateCache(Long userId) {
        try {
            redisTemplate.delete(STORAGE_AGG_CACHE_PREFIX + userId);
        } catch (Exception e) {
            log.warn("清除云空间聚合缓存失败 userId={}", userId, e);
        }
        // 批量清理/恢复后重复分组必然变化，同批清掉快照，避免列表短时间展示已清理的文件
        clearDuplicateSnapshotCache(userId);
    }

    /** 后台异步刷新聚合缓存，用于配额校验等不能阻塞的链路。 */
    private void refreshStorageAggregateAsync(Long userId) {
        STORAGE_AGG_FLIGHT.computeIfAbsent(userId, key -> {
            CompletableFuture<StorageAggregate> f = new CompletableFuture<>();
            CompletableFuture.runAsync(() -> {
                try {
                    StorageAggregate agg = queryStorageAggregate(key);
                    writeStorageAggregateCache(key, agg);
                    f.complete(agg);
                } catch (Exception e) {
                    f.completeExceptionally(e);
                }
            }, CLEANUP_EXECUTOR);
            f.whenComplete((v, e) -> STORAGE_AGG_FLIGHT.remove(key, f));
            return f;
        });
    }

    /**
     * 默认存储配额：50GB（当系统配置未设置时的回退值）
     */
    private static final long DEFAULT_STORAGE_QUOTA_FALLBACK = 50L * 1024 * 1024 * 1024;

    /** 回收站批量写入单批行数（避免单条多值 INSERT 过长） */
    private static final int RECYCLE_BIN_BATCH_SIZE = 500;

    private static final AtomicInteger CLEANUP_THREAD_ID = new AtomicInteger(1);
    private static final ExecutorService CLEANUP_EXECUTOR = new ThreadPoolExecutor(
            14, 14, 60L, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(32),
            new ThreadFactory() {
                @Override
                public Thread newThread(Runnable r) {
                    Thread t = new Thread(r);
                    t.setName("cleanup-count-" + CLEANUP_THREAD_ID.getAndIncrement());
                    return t;
                }
            },
            new ThreadPoolExecutor.AbortPolicy()
    );

    /**
     * 飞行中查询去重：同一 userId 同时只允许一个 doGetCleanupCategories 在执行，
     * 后来的请求复用同一个 CompletableFuture 等待结果，避免慢查询堆积。
     */
    private final ConcurrentHashMap<Long, CompletableFuture<List<CleanupCategoryDTO>>> cleanupFlightMap = new ConcurrentHashMap<>();

    private static final ScheduledExecutorService TIMEOUT_SCHEDULER =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "cleanup-timeout");
                t.setDaemon(true);
                return t;
            });

    private static <T> CompletableFuture<T> withTimeout(CompletableFuture<T> future, long timeout, TimeUnit unit) {
        CompletableFuture<T> result = new CompletableFuture<>();
        TIMEOUT_SCHEDULER.schedule(() -> {
            if (!future.isDone()) {
                result.completeExceptionally(new TimeoutException("query timeout after " + timeout + " " + unit));
            }
        }, timeout, unit);
        future.whenComplete((val, ex) -> {
            if (ex != null) {
                result.completeExceptionally(ex);
            } else {
                result.complete(val);
            }
        });
        return result;
    }

    /**
     * 获取默认存储配额（从系统配置读取，回退50GB）
     */
    private long getDefaultStorageQuota() {
        try {
            String value = systemConfigService.getConfigValueByKey("default_storage_quota_gb");
            if (value != null && !value.isEmpty()) {
                return Long.parseLong(value) * 1024 * 1024 * 1024;
            }
        } catch (Exception e) {
            log.warn("读取默认存储配额配置失败，使用回退值50GB", e);
        }
        return DEFAULT_STORAGE_QUOTA_FALLBACK;
    }

    @Override
    public StorageOverviewDTO getStorageOverview(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            return null;
        }

        // ES 仅用于补充「文案」分项，它挂了不该让整个云空间接口 500 ——
        // 总量与图片 / 视频都来自 MySQL，照常返回，文案按未就绪处理。
        StorageEsStatsService.StorageBytesStats esStats;
        try {
            esStats = storageEsStatsService.sumUserStorage(userId);
        } catch (Exception e) {
            log.warn("ES 云空间聚合失败，文案分项按未就绪处理 userId={}", userId, e);
            esStats = StorageEsStatsService.StorageBytesStats.builder().build();
        }
        boolean esReady = esStats.isComplete();

        // 已用空间只认 user.used_storage_bytes：写入 / 删除时增量维护，读的是一行主键。
        // 既不扫 sys_doc（该账号 506 万行要 23 秒），也不做超时降级，
        // 因此首次访问拿到的就是真实值，不会先显示 ES 口径的 1.22GB 再跳成 403GB。
        long usedBytes = user.getUsedStorageBytes() != null ? user.getUsedStorageBytes() : 0L;

        // 素材分项来自 sys_doc 聚合缓存：命中直接用；未命中立即触发后台计算并返回 null，
        // 前端按「加载中」渲染。绝不用 ES 口径冒充分项 —— 该账号 ES 仅 1.22GB，
        // 与真实值相差 300 倍，那正是数字乱跳的根源。
        StorageAggregate aggregate = readStorageAggregateCache(userId);
        if (aggregate == null || isStale(aggregate)) {
            refreshStorageAggregateAsync(userId);
        }

        Long imageBytes = aggregate != null ? aggregate.getImageBytes() : null;
        Long videoBytes = aggregate != null ? aggregate.getVideoBytes() : null;
        Integer imageCount = null;
        Integer videoCount = null;
        if (aggregate != null) {
            imageCount = aggregate.getImageCount() > Integer.MAX_VALUE
                    ? Integer.MAX_VALUE : (int) aggregate.getImageCount();
            videoCount = aggregate.getVideoCount() > Integer.MAX_VALUE
                    ? Integer.MAX_VALUE : (int) aggregate.getVideoCount();
        }
        if (!esReady) {
            log.debug("ES 商品文档未完成回填，文案大小暂不计入: userId={}, 覆盖 {}/{}",
                    userId, esStats.getFilledProductCount(), esStats.getProductCount());
        }

        // 判断是否是会员（同时检查 isVip 标记和 vipExpireTime 是否已过期）
        boolean isVip = user.getIsVip() != null && user.getIsVip() == 1
                && user.getVipExpireTime() != null
                && user.getVipExpireTime().isAfter(LocalDateTime.now());

        // 获取总配额（根据会员状态）
        Long totalBytes = getUserStorageQuota(userId);

        // 获取套餐信息
        String packageName = "免费版";
        if (isVip && user.getPackageId() != null) {
            AdminPackage pkg = adminPackageMapper.selectById(user.getPackageId());
            if (pkg != null && pkg.getPackageName() != null) {
                packageName = pkg.getPackageName();
            }
        }

        // 计算可清理空间（各分类累加，上限不超过已用空间）
        Long cleanableBytes = 0L;
        List<CleanupCategoryDTO> categories = self.getCleanupCategories(userId);
        for (CleanupCategoryDTO cat : categories) {
            cleanableBytes += cat.getSizeBytes();
        }
        if (cleanableBytes > usedBytes) {
            cleanableBytes = usedBytes;
        }

        // 不可清理 = 已用 - 可清理
        Long inUseBytes = usedBytes - cleanableBytes;
        if (inUseBytes < 0) inUseBytes = 0L;

        // 使用率
        double usagePercent = totalBytes > 0 ? (usedBytes * 100.0 / totalBytes) : 0;

        // 计算剩余可存数量
        long remainingBytes = totalBytes - usedBytes;
        if (remainingBytes < 0) remainingBytes = 0;
        long estimatedNormal = remainingBytes / (1536 * 1024);    // 1.5MB
        long estimatedHd = remainingBytes / (13L * 1024 * 1024);  // 13MB

        // 格式化描述
        String storageDesc = String.format("含图片、视频和文本（还可存普通图%s张/高清图%d张）",
                estimatedNormal >= 10000 ? String.format("%.1f万", estimatedNormal / 10000.0) : String.valueOf(estimatedNormal),
                estimatedHd);

        // 计算到期时间：仅取升级包（扩容包）最晚到期时间，无订单则不显示
        String expireDate = null;
        LocalDateTime purchaseExpire = userStoragePurchaseMapper.selectLatestExpireTime(userId);
        if (purchaseExpire != null) {
            expireDate = purchaseExpire.toLocalDate().toString();
        }

        return StorageOverviewDTO.builder()
                .usedBytes(usedBytes)
                .totalBytes(totalBytes)
                .usagePercent(Math.round(usagePercent * 100) / 100.0)
                .usedDisplay(formatBytes(usedBytes))
                .totalDisplay(formatBytes(totalBytes))
                .inUseBytes(inUseBytes)
                .cleanableBytes(cleanableBytes)
                .inUseDisplay(formatBytes(inUseBytes))
                .cleanableDisplay(formatBytes(cleanableBytes))
                // 图片/视频：来自 sys_doc 聚合，首次访问尚未算完时为 null（前端渲染加载中）；
                // 文案：ES 未完成回填时置空（不虚构 0 值）
                .imageBytes(imageBytes)
                .imageDisplay(imageBytes != null ? formatBytes(imageBytes) : null)
                .videoBytes(videoBytes)
                .videoDisplay(videoBytes != null ? formatBytes(videoBytes) : null)
                .textBytes(esReady ? esStats.getTextBytes() : null)
                .textDisplay(esReady ? formatBytes(esStats.getTextBytes()) : null)
                .upgradableDisplay("可升级")
                .isVip(isVip)
                .packageName(packageName)
                .imageCount(imageCount)
                .videoCount(videoCount)
                // 商品数只认 ES 商品索引（含上下架），未回填完时置空，前端显示「统计中」
                .productCount(esReady ? Long.valueOf(esStats.getProductCount()) : null)
                .estimatedNormalImages(estimatedNormal)
                .estimatedHdImages(estimatedHd)
                .storageDescription(storageDesc)
                .expireDate(expireDate)
                .build();
    }

    /**
     * 云空间用量轻量查询：不扫 sys_doc、不查 ES、不计算清理分类，也不读聚合缓存。
     *
     * <p>已用空间只取 {@code user.used_storage_bytes} 冗余字段（写入 / 删除时增量维护），
     * 一次主键查询即可，耗时恒定毫秒级，可供首页 / 个人中心高频调用。</p>
     *
     * <p>刻意不读聚合缓存：缓存里可能残留按历史单价算出的旧值，
     * 而冗余字段刚做过全量校准，是当前唯一可信来源。</p>
     */
    @Override
    public StorageUsageDTO getStorageUsage(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            return null;
        }

        long usedBytes = user.getUsedStorageBytes() != null ? user.getUsedStorageBytes() : 0L;

        long totalBytes = getUserStorageQuota(userId);
        double usagePercent = totalBytes > 0 ? (usedBytes * 100.0 / totalBytes) : 0;

        return StorageUsageDTO.builder()
                .usedBytes(usedBytes)
                .totalBytes(totalBytes)
                .usagePercent(Math.round(usagePercent * 100) / 100.0)
                .usedDisplay(formatBytes(usedBytes))
                .totalDisplay(formatBytes(totalBytes))
                .build();
    }

    @Override
    @Cacheable(value = "cleanup:categories", key = "#userId")
    public List<CleanupCategoryDTO> getCleanupCategories(Long userId) {
        // 飞行锁：缓存未命中进入方法体时，同一 userId 同时只允许一个线程执行实际查询，
        // 其他线程复用第一个线程的 CompletableFuture 等待结果。
        CompletableFuture<List<CleanupCategoryDTO>> existing = cleanupFlightMap.putIfAbsent(
                userId, new CompletableFuture<>());
        if (existing != null) {
            try {
                return existing.get(60, TimeUnit.SECONDS);
            } catch (TimeoutException e) {
                log.warn("cleanup 飞行锁等待超时 userId={}", userId);
                return Collections.emptyList();
            } catch (Exception e) {
                log.warn("cleanup 飞行锁异常 userId={}", userId, e);
                return Collections.emptyList();
            }
        }

        CompletableFuture<List<CleanupCategoryDTO>> selfFuture = cleanupFlightMap.get(userId);
        try {
            List<CleanupCategoryDTO> result = doGetCleanupCategories(userId);
            selfFuture.complete(result);
            return result;
        } catch (Exception e) {
            selfFuture.completeExceptionally(e);
            throw e;
        } finally {
            cleanupFlightMap.remove(userId);
        }
    }

    private List<CleanupCategoryDTO> doGetCleanupCategories(Long userId) {
        List<CleanupCategoryDTO> categories = new ArrayList<>();

        // 每个统计查询最多跑 5 秒，超时返回空值不阻塞后续分类渲染 (Java 8 兼容)
        // 1. 6个月前的图文
        CompletableFuture<Map<String, Object>> f1 = withTimeout(CompletableFuture.supplyAsync(
                () -> storageMapper.countOldMonthsImages(userId, 6), CLEANUP_EXECUTOR),
                5, TimeUnit.SECONDS);

        // 2. 商品图片（含上架和下架）
        CompletableFuture<Map<String, Object>> f2 = withTimeout(CompletableFuture.supplyAsync(
                () -> storageMapper.countDelistedProductImages(userId), CLEANUP_EXECUTOR),
                5, TimeUnit.SECONDS);

        // 3. 孤立图片
        CompletableFuture<Map<String, Object>> f3 = withTimeout(CompletableFuture.supplyAsync(
                () -> storageMapper.countOrphanImages(userId), CLEANUP_EXECUTOR),
                5, TimeUnit.SECONDS);

        // 4. 重复图片（count 场景仅用 sha256）
        CompletableFuture<Map<String, Object>> f4 = withTimeout(CompletableFuture.supplyAsync(
                () -> storageMapper.countDuplicateImages(userId), CLEANUP_EXECUTOR),
                5, TimeUnit.SECONDS);

        // 5. 含视频的
        CompletableFuture<Map<String, Object>> f5 = withTimeout(CompletableFuture.supplyAsync(
                () -> storageMapper.countVideoFiles(userId), CLEANUP_EXECUTOR),
                5, TimeUnit.SECONDS);

        // 6. 上游已下架的（转存商品原商品下架）—— 数据量大，不限时，不参与 allOf 阻塞
        CompletableFuture<Map<String, Object>> f6 = CompletableFuture.supplyAsync(
                () -> storageMapper.countUpstreamDelistedImages(userId), CLEANUP_EXECUTOR);

        // 7. 近6个月无浏览的
        CompletableFuture<Map<String, Object>> f7 = withTimeout(CompletableFuture.supplyAsync(
                () -> storageMapper.countNoViewImages(userId, 6), CLEANUP_EXECUTOR),
                5, TimeUnit.SECONDS);

        CompletableFuture<Map<String, Object>> f8 = withTimeout(CompletableFuture.supplyAsync(
                () -> storageMapper.countTransferredProductImages(userId), CLEANUP_EXECUTOR),
                5, TimeUnit.SECONDS);

        CompletableFuture<Map<String, Object>> f9 = withTimeout(CompletableFuture.supplyAsync(
                () -> storageMapper.countMovedProductImages(userId), CLEANUP_EXECUTOR),
                5, TimeUnit.SECONDS);

        // 只等待前 5 秒内能完成的（f6 不参与阻塞，跑完后下次缓存命中即可用）
        CompletableFuture.allOf(f1, f2, f3, f4, f5, f7, f8, f9)
                .exceptionally(e -> null)
                .join();

        categories.add(buildCategory("old_months", "6个月前的图文", "clock",
                getResult(f1, "countOldMonthsImages"), null));
        categories.add(buildCategory("user_delisted", "商品图片", "archive",
                getResult(f2, "countDelistedProductImages"), null));
        categories.add(buildCategory("orphan", "孤立图片", "unlink",
                getResult(f3, "countOrphanImages"), null));
        categories.add(buildCategory("duplicate", "重复图片", "copy",
                getResult(f4, "countDuplicateImages"), null));
        categories.add(buildCategory("has_video", "含视频的", "video",
                getResult(f5, "countVideoFiles"), null));
        // f6 数据量大可能慢，取已完成的即时结果，没完成就空值（下次缓存命中即可）
        Map<String, Object> f6Result = f6.isDone() ? getResult(f6, "countUpstreamDelistedImages") : Collections.emptyMap();
        categories.add(buildCategory("upstream_delisted", "上游已下架的", "cloud-download",
                f6Result, null));
        categories.add(buildCategory("no_view_6months", "近6个月无浏览的", "eye-off",
                getResult(f7, "countNoViewImages"), null));
        categories.add(buildCategory("transferred", "转存商品", "share",
                getResult(f8, "countTransferredProductImages"), null));
        categories.add(buildCategory("moved", "搬家商品", "reload",
                getResult(f9, "countMovedProductImages"), null));

        return categories;
    }

    private CleanupCategoryDTO buildCategory(String type, String name, String icon,
                                              Map<String, Object> stats, String note) {
        int fileCount = 0;
        long sizeBytes = 0L;

        if (stats != null) {
            Object countObj = stats.get("fileCount");
            Object sizeObj = stats.get("sizeBytes");
            if (countObj != null) {
                fileCount = ((Number) countObj).intValue();
            }
            if (sizeObj != null) {
                sizeBytes = ((Number) sizeObj).longValue();
            }
        }

        return CleanupCategoryDTO.builder()
                .categoryType(type)
                .categoryName(name)
                .icon(icon)
                .fileCount(fileCount)
                .sizeBytes(sizeBytes)
                .sizeDisplay(formatBytes(sizeBytes))
                .note(note)
                .build();
    }

    /** 安全获取 Future 结果，异常时返回空 Map 并记录日志 */
    private Map<String, Object> getResult(CompletableFuture<Map<String, Object>> future, String name) {
        try {
            return future.join();
        } catch (Exception e) {
            log.error("清理分类统计失败: {}", name, e);
            return Collections.emptyMap();
        }
    }

    @Override
    public PageResult<CleanupImageDTO> getCleanupImages(Long userId, String categoryType,
                                                   Integer months, int page, int size) {
        int offset = (page - 1) * size;
        List<CleanupImageDTO> images;

        switch (categoryType) {
            case "old_months":
                images = storageMapper.selectOldMonthsImages(userId, months != null ? months : 6, offset, size);
                break;
            case "user_delisted":
                images = storageMapper.selectDelistedProductImages(userId, offset, size);
                break;
            case "orphan":
                images = storageMapper.selectOrphanImages(userId, offset, size);
                break;
            case "duplicate":
                images = loadDuplicateImages(userId, offset, size);
                break;
            case "has_video":
                images = storageMapper.selectVideoFiles(userId, offset, size);
                break;
            case "upstream_delisted":
                images = storageMapper.selectUpstreamDelistedImages(userId, offset, size);
                break;
            case "no_view_6months":
                images = storageMapper.selectNoViewImages(userId, 6, offset, size);
                break;
            case "transferred":
                images = storageMapper.selectTransferredProductImages(userId, offset, size);
                break;
            case "moved":
                images = storageMapper.selectMovedProductImages(userId, offset, size);
                break;
            default:
                images = new ArrayList<>();
        }

        // 填充缩略图URL和大小显示
        if (!images.isEmpty()) {
            List<Long> docIdList = images.stream()
                    .map(CleanupImageDTO::getDocId)
                    .filter(id -> id != null)
                    .collect(Collectors.toList());

            Map<Long, String> urlMap = sysDocService.resolveAccessUrlByIds(docIdList);

            for (CleanupImageDTO img : images) {
                if (img.getDocId() != null) {
                    img.setThumbnailUrl(urlMap.get(img.getDocId()));
                }
                img.setSizeDisplay(formatBytes(img.getSizeBytes()));
            }
        }

        Long total = null;
        if (page == 1) {
            total = (long) getCleanupImagesCount(userId, categoryType, months);
        }

        PageResult<CleanupImageDTO> result = new PageResult<>();
        result.setItems(images);
        result.setTotal(total);
        result.setPage(page);
        result.setSize(size);
        return result;
    }

    @Override
    public int getCleanupImagesCount(Long userId, String categoryType, Integer months) {
        Map<String, Object> stats;

        switch (categoryType) {
            case "old_months":
                stats = storageMapper.countOldMonthsImages(userId, months != null ? months : 6);
                break;
            case "user_delisted":
                stats = storageMapper.countDelistedProductImages(userId);
                break;
            case "orphan":
                stats = storageMapper.countOrphanImages(userId);
                break;
            case "duplicate":
                try {
                    DuplicateSnapshot snapshot = getDuplicateSnapshot(userId);
                    stats = new HashMap<>();
                    stats.put("fileCount", snapshot.getDocIds().size());
                    stats.put("sizeBytes", snapshot.getTotalBytes());
                } catch (Exception e) {
                    log.warn("重复图片快照统计异常，回退sha256: {}", e.getMessage());
                    stats = storageMapper.countDuplicateImages(userId);
                }
                break;
            case "has_video":
                stats = storageMapper.countVideoFiles(userId);
                break;
            case "upstream_delisted":
                stats = storageMapper.countUpstreamDelistedImages(userId);
                break;
            case "no_view_6months":
                stats = storageMapper.countNoViewImages(userId, 6);
                break;
            case "transferred":
                stats = storageMapper.countTransferredProductImages(userId);
                break;
            case "moved":
                stats = storageMapper.countMovedProductImages(userId);
                break;
            default:
                return 0;
        }

        if (stats != null && stats.get("fileCount") != null) {
            return ((Number) stats.get("fileCount")).intValue();
        }
        return 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "cleanup:categories", key = "#userId")
    public CleanupResultDTO cleanupImages(Long userId, List<Long> docIds) {
        if (docIds == null || docIds.isEmpty()) {
            return CleanupResultDTO.empty();
        }

        log.info("开始清理图片: userId={}, docIds数量={}", userId, docIds.size());

        // 1. 查询要删除的图片（验证归属）
        List<SysDoc> docs = sysDocMapper.selectList(
                new LambdaQueryWrapper<SysDoc>()
                        .in(SysDoc::getId, docIds)
                        .eq(SysDoc::getOwnerUserId, userId)
                        .eq(SysDoc::getDeleted, 0)
        );

        if (docs.isEmpty()) {
            log.warn("未找到可删除的图片: userId={}", userId);
            return CleanupResultDTO.empty();
        }

        // 2. 所有图片均可删除（不再过滤上架商品图片）
        List<SysDoc> deletableDocs = docs;

        // 3. 计算总大小：口径与 StorageMapper.xml 聚合保持一致，
        //    size_bytes 为 NULL 的素材按类型估算，否则释放量会被算成 0、越清理数字越大
        long totalBytes = deletableDocs.stream()
                .mapToLong(doc -> DocSizeEstimator.estimate(
                        doc.getMimeType(), doc.getExt(), doc.getSizeBytes()))
                .sum();

        List<Long> deletableIds = deletableDocs.stream()
                .map(SysDoc::getId)
                .collect(Collectors.toList());

        // 4. 批量写入回收站（30天后自动彻底删除）
        //    回收站存估算值，保证「删除扣减」与「恢复加回」金额相等，来回操作不产生漂移
        LocalDateTime expireTime = LocalDateTime.now().plusDays(30);
        List<StorageRecycleBin> recycleBinItems = deletableDocs.stream().map(doc -> {
            StorageRecycleBin recycleBin = new StorageRecycleBin();
            recycleBin.setUserId(userId);
            recycleBin.setDocId(doc.getId());
            recycleBin.setFileName(doc.getOriginalName());
            recycleBin.setSizeBytes(DocSizeEstimator.estimate(
                    doc.getMimeType(), doc.getExt(), doc.getSizeBytes()));
            recycleBin.setThumbnail(null);
            recycleBin.setExpireTime(expireTime);
            return recycleBin;
        }).collect(Collectors.toList());
        for (int i = 0; i < recycleBinItems.size(); i += RECYCLE_BIN_BATCH_SIZE) {
            recycleBinMapper.insertBatch(recycleBinItems.subList(
                    i, Math.min(i + RECYCLE_BIN_BATCH_SIZE, recycleBinItems.size())));
        }

        // 5. 标记删除
        sysDocMapper.update(null, new LambdaUpdateWrapper<SysDoc>()
                .in(SysDoc::getId, deletableIds)
                .set(SysDoc::getDeleted, 1)
                .set(SysDoc::getUpdateTime, LocalDateTime.now()));
        imageSearchSyncTaskPublisher.enqueueByDocIds(deletableIds);

        // 6. 更新用户已用空间，并清掉分项缓存
        // （手动清理、一键清理、按类别清理最终都汇到本方法，改这一处即可覆盖三条路径）
        updateUsedStorage(userId, -totalBytes);
        clearStorageAggregateCache(userId);

        int skippedCount = docs.size() - deletableDocs.size();
        log.info("清理完成: userId={}, 删除{}张, 释放{}, 跳过{}张",
                userId, deletableDocs.size(), formatBytes(totalBytes), skippedCount);

        return CleanupResultDTO.builder()
                .cleanedCount(deletableDocs.size())
                .cleanedBytes(totalBytes)
                .cleanedDisplay(formatBytes(totalBytes))
                .skippedCount(skippedCount)
                .skippedReason(skippedCount > 0 ? "部分图片正在被上架商品使用" : null)
                .build();
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED, readOnly = true)
    public boolean checkStorageQuota(Long userId, long requiredBytes) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            return false;
        }

        // 走缓存；未命中用冗余字段 + 异步刷新，不在上传链路上做全表 SUM
        StorageAggregate cachedAgg = readStorageAggregateCache(userId);
        long usedBytes;
        if (cachedAgg != null) {
            usedBytes = cachedAgg.getTotalBytes();
        } else {
            usedBytes = user.getUsedStorageBytes() != null ? user.getUsedStorageBytes() : 0L;
            refreshStorageAggregateAsync(userId);
        }

        // 实时计算总配额：默认额度 + VIP套餐额度 + 升级包额度
        long totalBytes = getUserStorageQuota(userId);
        return (usedBytes + requiredBytes) <= totalBytes;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateUsedStorage(Long userId, long deltaBytes) {
        if (deltaBytes == 0) return;

        userMapper.update(null, new LambdaUpdateWrapper<User>()
                .eq(User::getId, userId)
                .setSql("used_storage_bytes = COALESCE(used_storage_bytes, 0) + " + deltaBytes));

        // 聚合缓存只保留图片 / 视频分项，总量已由 used_storage_bytes 承担，
        // 因此这里不需要再对缓存做增量修正，分项会随下一次软过期重算。
        log.debug("更新用户存储空间: userId={}, delta={}", userId, formatBytes(deltaBytes));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void syncUsedStorage(Long userId) {
        Long actualUsed;
        // 用一次聚合同时校正 user 冗余字段与概览缓存
        try {
            StorageAggregate agg = queryStorageAggregate(userId);
            writeStorageAggregateCache(userId, agg);
            actualUsed = agg.getTotalBytes();
        } catch (Exception e) {
            log.warn("同步已用空间失败 userId={}", userId, e);
            return;
        }

        userMapper.update(null, new LambdaUpdateWrapper<User>()
                .eq(User::getId, userId)
                .set(User::getUsedStorageBytes, actualUsed));

        log.info("同步用户存储空间: userId={}, usedBytes={}", userId, formatBytes(actualUsed));
    }

    @Override
    public long getUserStorageQuota(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            return getDefaultStorageQuota();
        }

        // 额外购买的存储空间（从购买记录表查询生效中且未过期的）
        long extraStorage = userStoragePurchaseMapper.sumActiveStorageBytes(userId);

        // 判断是否是会员（同时检查 isVip 标记和 vipExpireTime 是否已过期）
        boolean isVip = user.getIsVip() != null && user.getIsVip() == 1
                && user.getVipExpireTime() != null
                && user.getVipExpireTime().isAfter(LocalDateTime.now());

        // 非会员使用默认配额 + 额外购买
        if (!isVip) {
            return getDefaultStorageQuota() + extraStorage;
        }

        // 会员：默认配额 + 套餐配额 + 额外购买（叠加关系）
        if (user.getPackageId() != null) {
            AdminPackage pkg = adminPackageMapper.selectById(user.getPackageId());
            if (pkg != null) {
                // 优先使用 storageBytes
                if (pkg.getStorageBytes() != null && pkg.getStorageBytes() > 0) {
                    return getDefaultStorageQuota() + pkg.getStorageBytes() + extraStorage;
                }
                // 如果 storageBytes 为空，则从 storageSize 和 unit 计算
                Long calculatedBytes = calculateStorageBytes(pkg.getStorageSize(), pkg.getUnit());
                if (calculatedBytes != null && calculatedBytes > 0) {
                    return getDefaultStorageQuota() + calculatedBytes + extraStorage;
                }
            }
        }

        // 会员但没有套餐配置，也返回默认配额 + 额外购买
        return getDefaultStorageQuota() + extraStorage;
    }

    /**
     * 根据 storageSize 和 unit 计算存储字节数
     */
    private Long calculateStorageBytes(String storageSize, String unit) {
        if (storageSize == null || storageSize.isEmpty()) {
            return null;
        }
        try {
            long size = Long.parseLong(storageSize);
            if (size <= 0) {
                return null;
            }
            String u = (unit != null) ? unit.toUpperCase() : "G";
            switch (u) {
                case "T":
                    return size * 1024L * 1024L * 1024L * 1024L;
                case "G":
                default:
                    return size * 1024L * 1024L * 1024L;
            }
        } catch (NumberFormatException e) {
            log.warn("无法解析存储空间大小: {}", storageSize);
            return null;
        }
    }

    /**
     * 从聚合结果 Map 中读取数值（列别名大小写由驱动决定，这里忽略大小写匹配）
     */
    private static long readLongValue(Map<String, Object> map, String key) {
        if (map == null || map.isEmpty()) {
            return 0L;
        }
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            if (entry.getKey() != null && entry.getKey().equalsIgnoreCase(key)) {
                Object value = entry.getValue();
                if (value instanceof Number) {
                    return ((Number) value).longValue();
                }
                if (value != null) {
                    try {
                        return Long.parseLong(value.toString());
                    } catch (NumberFormatException ignored) {
                        return 0L;
                    }
                }
                return 0L;
            }
        }
        return 0L;
    }

    /**
     * 格式化字节数为可读字符串
     */
    private String formatBytes(Long bytes) {
        if (bytes == null || bytes == 0) {
            return "0B";
        }

        final String[] units = {"B", "KB", "MB", "GB", "TB"};
        int unitIndex = 0;
        double size = bytes;

        while (size >= 1024 && unitIndex < units.length - 1) {
            size /= 1024;
            unitIndex++;
        }

        if (size == (long) size) {
            return String.format("%d%s", (long) size, units[unitIndex]);
        } else {
            return String.format("%.2f%s", size, units[unitIndex]);
        }
    }

    @Override
    public AutoCleanupConfigDTO getAutoCleanupConfig(Long userId) {
        StorageAutoCleanupConfig config = autoCleanupConfigMapper.selectOne(
                new LambdaQueryWrapper<StorageAutoCleanupConfig>()
                        .eq(StorageAutoCleanupConfig::getUserId, userId)
        );
        AutoCleanupConfigDTO dto = new AutoCleanupConfigDTO();
        if (config != null) {
            dto.setEnabled(config.getEnabled());
            dto.setRetainMonths(config.getRetainMonths());
            if (config.getExcludeProductIds() != null) {
                dto.setExcludeProductIds(JSONUtil.toList(config.getExcludeProductIds(), Long.class));
            } else {
                dto.setExcludeProductIds(new ArrayList<>());
            }
            if (config.getCleanupCategories() != null && !config.getCleanupCategories().isEmpty()) {
                try {
                    dto.setCleanupCategories(filterAutoCleanupCategories(
                            JSONUtil.toList(config.getCleanupCategories(), String.class)));
                } catch (Exception e) {
                    log.warn("解析定时清理类别失败: {}", config.getCleanupCategories(), e);
                    dto.setCleanupCategories(new ArrayList<>());
                }
            } else {
                dto.setCleanupCategories(new ArrayList<>());
            }
            dto.setNoViewMonths(config.getNoViewMonths() != null ? config.getNoViewMonths() : 6);
        } else {
            dto.setEnabled(false);
            dto.setRetainMonths(6);
            dto.setExcludeProductIds(new ArrayList<>());
            dto.setCleanupCategories(new ArrayList<>());
            dto.setNoViewMonths(6);
        }
        return dto;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveAutoCleanupConfig(Long userId, AutoCleanupConfigDTO configDTO) {
        StorageAutoCleanupConfig config = autoCleanupConfigMapper.selectOne(
                new LambdaQueryWrapper<StorageAutoCleanupConfig>()
                        .eq(StorageAutoCleanupConfig::getUserId, userId)
        );

        // 保留时间最低2个月
        int retainMonths = configDTO.getRetainMonths() != null ? configDTO.getRetainMonths() : 6;
        if (retainMonths < 2) retainMonths = 2;

        String excludeJson = configDTO.getExcludeProductIds() != null
                ? JSONUtil.toJsonStr(configDTO.getExcludeProductIds())
                : null;

        List<String> categories = filterAutoCleanupCategories(configDTO.getCleanupCategories());
        String categoriesJson = categories.isEmpty() ? "" : JSONUtil.toJsonStr(categories);
        int noViewMonths = configDTO.getNoViewMonths() != null && configDTO.getNoViewMonths() > 0
                ? configDTO.getNoViewMonths() : 6;

        if (config == null) {
            config = new StorageAutoCleanupConfig();
            config.setUserId(userId);
            config.setEnabled(configDTO.getEnabled() != null ? configDTO.getEnabled() : false);
            config.setRetainMonths(retainMonths);
            config.setCleanupIntervalDays(3);
            config.setExcludeProductIds(excludeJson);
            config.setCleanupCategories(categoriesJson);
            config.setNoViewMonths(noViewMonths);
            autoCleanupConfigMapper.insert(config);
        } else {
            config.setEnabled(configDTO.getEnabled() != null ? configDTO.getEnabled() : config.getEnabled());
            config.setRetainMonths(retainMonths);
            if (configDTO.getExcludeProductIds() != null) {
                config.setExcludeProductIds(excludeJson);
            }
            config.setCleanupCategories(categoriesJson);
            config.setNoViewMonths(noViewMonths);
            autoCleanupConfigMapper.updateById(config);
        }

        log.info("保存自动清理配置: userId={}, enabled={}, retainMonths={}, categories={}, noViewMonths={}",
                userId, config.getEnabled(), retainMonths, categoriesJson, noViewMonths);
    }

    /** 定时清理允许的类别白名单 */
    private static final Set<String> AUTO_CLEANUP_CATEGORIES = new HashSet<>(Arrays.asList(
            "orphan", "duplicate", "has_video", "upstream_delisted", "no_view"));

    /** 过滤非法类别并去重，保持传入顺序 */
    private List<String> filterAutoCleanupCategories(List<String> categories) {
        if (categories == null || categories.isEmpty()) {
            return new ArrayList<>();
        }
        return categories.stream()
                .filter(c -> c != null && AUTO_CLEANUP_CATEGORIES.contains(c))
                .distinct()
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "cleanup:categories", key = "#userId")
    public CleanupResultDTO oneClickCleanup(Long userId, int retainMonths, List<Long> excludeProductIds) {
        if (retainMonths < 2) retainMonths = 2;

        log.info("开始一键清理: userId={}, retainMonths={}, excludeProducts={}", userId, retainMonths,
                excludeProductIds != null ? excludeProductIds.size() : 0);

        // 查询超过保留期限的图片
        List<CleanupImageDTO> candidates = storageMapper.selectOldMonthsImages(userId, retainMonths, 0, 10000);

        if (candidates.isEmpty()) {
            log.info("一键清理: 没有可清理的图片");
            return CleanupResultDTO.empty();
        }

        return cleanupCandidates(userId, candidates, excludeProductIds, "一键清理");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "cleanup:categories", key = "#userId")
    public CleanupResultDTO oneClickCleanupByCategories(Long userId, List<String> categories,
                                                        int noViewMonths, List<Long> excludeProductIds) {
        List<String> validCategories = filterAutoCleanupCategories(categories);
        if (validCategories.isEmpty()) {
            return CleanupResultDTO.empty();
        }
        if (noViewMonths < 1) noViewMonths = 6;

        log.info("开始按类别清理: userId={}, categories={}, noViewMonths={}", userId, validCategories, noViewMonths);

        // 跨类别去重（同一图片可能命中多个类别）
        Set<Long> seen = new HashSet<>();
        List<CleanupImageDTO> candidates = new ArrayList<>();
        for (String category : validCategories) {
            try {
                for (CleanupImageDTO img : fetchCategoryCandidates(userId, category, noViewMonths)) {
                    if (img.getDocId() != null && seen.add(img.getDocId())) {
                        candidates.add(img);
                    }
                }
            } catch (Exception e) {
                log.warn("按类别清理拉取候选失败: userId={}, category={}", userId, category, e);
            }
        }

        if (candidates.isEmpty()) {
            log.info("按类别清理: 没有可清理的图片");
            return CleanupResultDTO.empty();
        }

        return cleanupCandidates(userId, candidates, excludeProductIds, "按类别清理");
    }

    /** 拉取单个类别的清理候选（与清理分类列表同一查询口径） */
    private List<CleanupImageDTO> fetchCategoryCandidates(Long userId, String category, int noViewMonths) {
        switch (category) {
            case "orphan":
                return storageMapper.selectOrphanImages(userId, 0, 10000);
            case "duplicate":
                try {
                    DuplicateSnapshot snapshot = getDuplicateSnapshot(userId);
                    if (snapshot.getDocIds().isEmpty()) {
                        return Collections.emptyList();
                    }
                    int limit = Math.min(snapshot.getDocIds().size(), 10000);
                    return loadCleanupRowsByIds(userId, new ArrayList<>(snapshot.getDocIds().subList(0, limit)));
                } catch (Exception e) {
                    log.warn("重复图片快照查询异常，回退pHash: {}", e.getMessage());
                    return storageMapper.selectPerceptualDuplicateImages(userId, 10, 0, 10000);
                }
            case "has_video":
                return storageMapper.selectVideoFiles(userId, 0, 10000);
            case "upstream_delisted":
                return storageMapper.selectUpstreamDelistedImages(userId, 0, 10000);
            case "no_view":
                return storageMapper.selectNoViewImages(userId, noViewMonths, 0, 10000);
            default:
                return Collections.emptyList();
        }
    }

    /** 排除保护商品后分批清理候选图片（进回收站+减容量链路见 cleanupImages） */
    private CleanupResultDTO cleanupCandidates(Long userId, List<CleanupImageDTO> candidates,
                                               List<Long> excludeProductIds, String logTag) {
        // 排除受保护商品的图片
        if (excludeProductIds != null && !excludeProductIds.isEmpty()) {
            List<Long> protectedDocIds = storageMapper.selectDocIdsByProductIds(userId, excludeProductIds);
            if (!protectedDocIds.isEmpty()) {
                Set<Long> protectedSet = new HashSet<>(protectedDocIds);
                candidates = candidates.stream()
                        .filter(img -> !protectedSet.contains(img.getDocId()))
                        .collect(Collectors.toList());
            }
        }

        if (candidates.isEmpty()) {
            log.info("{}: 排除保护商品后没有可清理的图片", logTag);
            return CleanupResultDTO.empty();
        }

        List<Long> docIds = candidates.stream()
                .map(CleanupImageDTO::getDocId)
                .collect(Collectors.toList());

        // 分批清理（每批100张）
        int totalCleaned = 0;
        long totalCleanedBytes = 0L;
        int totalSkipped = 0;

        for (int i = 0; i < docIds.size(); i += 100) {
            List<Long> batch = docIds.subList(i, Math.min(i + 100, docIds.size()));
            CleanupResultDTO batchResult = cleanupImages(userId, batch);
            totalCleaned += batchResult.getCleanedCount();
            totalCleanedBytes += batchResult.getCleanedBytes();
            totalSkipped += batchResult.getSkippedCount();
        }

        log.info("{}完成: userId={}, 删除{}张, 释放{}, 跳过{}张",
                logTag, userId, totalCleaned, formatBytes(totalCleanedBytes), totalSkipped);

        return CleanupResultDTO.builder()
                .cleanedCount(totalCleaned)
                .cleanedBytes(totalCleanedBytes)
                .cleanedDisplay(formatBytes(totalCleanedBytes))
                .skippedCount(totalSkipped)
                .skippedReason(totalSkipped > 0 ? "部分图片正在被上架商品使用" : null)
                .build();
    }

    @Override
    public List<RecycleBinItemDTO> getRecycleBinList(Long userId, int page, int size) {
        int offset = (page - 1) * size;
        List<StorageRecycleBin> list = recycleBinMapper.selectList(
                new LambdaQueryWrapper<StorageRecycleBin>()
                        .eq(StorageRecycleBin::getUserId, userId)
                        .gt(StorageRecycleBin::getExpireTime, LocalDateTime.now())
                        .orderByDesc(StorageRecycleBin::getCreateTime)
                        .last("LIMIT " + offset + ", " + size)
        );

        if (list.isEmpty()) {
            return new java.util.ArrayList<>();
        }

        // 收集所有docId，批量查询图片URL和商品信息
        List<Long> docIds = list.stream()
                .map(StorageRecycleBin::getDocId)
                .filter(id -> id != null)
                .collect(Collectors.toList());

        // 查询图片URL（忽略deleted状态）
        Map<Long, String> urlMap = sysDocService.resolveAccessUrlByIdsIgnoreDeleted(docIds);

        // 查询商品关联信息
        Map<Long, com.example.ht.storage.dto.RecycleBinProductInfoDTO> productInfoMap = new java.util.HashMap<>();
        if (!docIds.isEmpty()) {
            List<com.example.ht.storage.dto.RecycleBinProductInfoDTO> productInfoList =
                    storageMapper.selectProductInfoByDocIds(userId, docIds);
            for (com.example.ht.storage.dto.RecycleBinProductInfoDTO info : productInfoList) {
                productInfoMap.put(info.getDocId(), info);
            }
        }

        return list.stream().map(item -> {
            Long docId = item.getDocId();
            com.example.ht.storage.dto.RecycleBinProductInfoDTO productInfo = productInfoMap.get(docId);

            return RecycleBinItemDTO.builder()
                    .id(item.getId())
                    .docId(docId)
                    .fileName(item.getFileName())
                    .sizeBytes(item.getSizeBytes())
                    .sizeDisplay(formatBytes(item.getSizeBytes() != null ? item.getSizeBytes() : 0L))
                    .thumbnailUrl(urlMap.get(docId))
                    .expireTime(item.getExpireTime() != null ? item.getExpireTime().toString() : null)
                    .createTime(item.getCreateTime() != null ? item.getCreateTime().toString() : null)
                    .productId(productInfo != null ? productInfo.getProductId() : null)
                    .productName(productInfo != null ? productInfo.getProductName() : null)
                    .productPrice(productInfo != null ? productInfo.getProductPrice() : null)
                    .productStatus(productInfo != null ? productInfo.getProductStatus() : null)
                    .productDeleted(productInfo != null ? productInfo.getProductDeleted() : null)
                    .mimeType(productInfo != null ? productInfo.getMimeType() : null)
                    .build();
        }).collect(Collectors.toList());
    }

    @Override
    public int getRecycleBinCount(Long userId) {
        return recycleBinMapper.selectCount(
                new LambdaQueryWrapper<StorageRecycleBin>()
                        .eq(StorageRecycleBin::getUserId, userId)
                        .gt(StorageRecycleBin::getExpireTime, LocalDateTime.now())
        ).intValue();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "cleanup:categories", key = "#userId")
    public void restoreFromRecycleBin(Long userId, List<Long> recycleBinIds) {
        if (recycleBinIds == null || recycleBinIds.isEmpty()) return;

        List<StorageRecycleBin> items = recycleBinMapper.selectList(
                new LambdaQueryWrapper<StorageRecycleBin>()
                        .in(StorageRecycleBin::getId, recycleBinIds)
                        .eq(StorageRecycleBin::getUserId, userId)
        );

        if (items.isEmpty()) return;

        // 恢复 sys_doc 的 deleted 状态（使用原生SQL绕过 @TableLogic）
        List<Long> docIds = items.stream().map(StorageRecycleBin::getDocId).collect(Collectors.toList());
        sysDocMapper.restoreDeletedByIds(docIds, userId);
        imageSearchSyncTaskPublisher.enqueueByDocIds(docIds);

        // 更新已用空间（恢复）
        long restoredBytes = items.stream()
                .mapToLong(item -> item.getSizeBytes() != null ? item.getSizeBytes() : 0L)
                .sum();
        updateUsedStorage(userId, restoredBytes);
        clearStorageAggregateCache(userId);

        // 删除回收站记录
        recycleBinMapper.deleteBatchIds(recycleBinIds);

        log.info("恢复图片: userId={}, 恢复{}张, 大小{}", userId, items.size(), formatBytes(restoredBytes));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CleanupResultDTO permanentDelete(Long userId, List<Long> recycleBinIds) {
        if (recycleBinIds == null || recycleBinIds.isEmpty()) {
            return CleanupResultDTO.empty();
        }

        List<StorageRecycleBin> items = recycleBinMapper.selectList(
                new LambdaQueryWrapper<StorageRecycleBin>()
                        .in(StorageRecycleBin::getId, recycleBinIds)
                        .eq(StorageRecycleBin::getUserId, userId)
        );

        if (items.isEmpty()) {
            return CleanupResultDTO.empty();
        }

        long totalBytes = items.stream()
                .mapToLong(item -> item.getSizeBytes() != null ? item.getSizeBytes() : 0L)
                .sum();

        // 从 COS 删除实际文件，并物理删除 sys_doc 记录
        List<Long> docIds = items.stream().map(StorageRecycleBin::getDocId).collect(Collectors.toList());
        deleteFilesFromStorage(docIds);

        // 删除回收站记录
        recycleBinMapper.deleteBatchIds(recycleBinIds);

        log.info("永久删除: userId={}, 删除{}张, 大小{}", userId, items.size(), formatBytes(totalBytes));

        return CleanupResultDTO.builder()
                .cleanedCount(items.size())
                .cleanedBytes(totalBytes)
                .cleanedDisplay(formatBytes(totalBytes))
                .skippedCount(0)
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CleanupResultDTO emptyRecycleBin(Long userId) {
        List<StorageRecycleBin> items = recycleBinMapper.selectList(
                new LambdaQueryWrapper<StorageRecycleBin>()
                        .eq(StorageRecycleBin::getUserId, userId)
        );

        if (items.isEmpty()) {
            return CleanupResultDTO.empty();
        }

        long totalBytes = items.stream()
                .mapToLong(item -> item.getSizeBytes() != null ? item.getSizeBytes() : 0L)
                .sum();

        // 从 COS 删除实际文件，并物理删除 sys_doc 记录
        List<Long> docIds = items.stream().map(StorageRecycleBin::getDocId).collect(Collectors.toList());
        deleteFilesFromStorage(docIds);

        // 删除回收站记录
        List<Long> ids = items.stream().map(StorageRecycleBin::getId).collect(Collectors.toList());
        recycleBinMapper.deleteBatchIds(ids);

        log.info("清空回收站: userId={}, 删除{}张, 大小{}", userId, items.size(), formatBytes(totalBytes));

        return CleanupResultDTO.builder()
                .cleanedCount(items.size())
                .cleanedBytes(totalBytes)
                .cleanedDisplay(formatBytes(totalBytes))
                .skippedCount(0)
                .build();
    }

    /**
     * 从云存储删除实际文件，并物理删除 sys_doc 记录
     */
    private void deleteFilesFromStorage(List<Long> docIds) {
        if (docIds == null || docIds.isEmpty()) return;
        imageSearchSyncTaskPublisher.enqueueBeforeDocDelete(docIds);

        // 查询 sys_doc 记录（绕过 @TableLogic，因为回收站中的记录已被标记 deleted=1）
        List<SysDoc> docs = new ArrayList<>();
        try {
            docs = sysDocMapper.selectByIdsIgnoreDeleted(docIds);
        } catch (Exception e) {
            log.warn("查询待删除文件信息失败，跳过COS文件删除", e);
        }

        // 删除云存储上的实际文件
        if (!docs.isEmpty()) {
            List<String> fileKeys = new ArrayList<>();
            for (SysDoc doc : docs) {
                // storageType=1 用 localKey（实际也存在COS），storageType=2 用 cosKey
                String fileKey = null;
                if (doc.getStorageType() != null && doc.getStorageType() == 2) {
                    fileKey = doc.getCosKey();
                } else {
                    fileKey = doc.getLocalKey();
                }
                if (fileKey != null && !fileKey.isEmpty()) {
                    fileKeys.add(fileKey);
                }
            }
            if (!fileKeys.isEmpty()) {
                int deleted = fileUploadService.deleteFiles(fileKeys);
                log.info("COS文件删除: 总计{}个, 成功{}个", fileKeys.size(), deleted);
            }
        }

        int rows = sysDocMapper.physicalDeleteByIds(docIds);
        log.info("物理删除sys_doc记录: {}条", rows);
    }

    /**
     * 给重复图片列表分配 groupId
     * 后端已按 phash/sha256 排序，相邻的相似图片分为同一组
     */
    private void assignDuplicateGroupIds(List<CleanupImageDTO> images) {
        if (images == null || images.isEmpty()) return;

        int groupId = 1;
        images.get(0).setGroupId(groupId);

        for (int i = 1; i < images.size(); i++) {
            CleanupImageDTO prev = images.get(i - 1);
            CleanupImageDTO curr = images.get(i);

            boolean sameGroup = false;
            if (curr.getPhash() != null && prev.getPhash() != null) {
                // pHash 模式：汉明距离 ≤ 10 为同组
                sameGroup = PerceptualHashUtil.isSimilar(curr.getPhash(), prev.getPhash(), 10);
            } else if (curr.getSha256() != null && prev.getSha256() != null) {
                // sha256 回退模式：完全相同为同组
                sameGroup = curr.getSha256().equals(prev.getSha256());
            }

            if (!sameGroup) {
                groupId++;
            }
            curr.setGroupId(groupId);
        }
    }

    // ==================== 重复图片快照（替代 n² 查重 SQL） ====================

    /**
     * 重复图片快照缓存 key 前缀。
     *
     * <p>v1：2026-11 把「SQL 两两比对」改成「Java 一次性分组 + 快照缓存」后新增的 key，
     * 与旧的聚合缓存互不影响。</p>
     */
    private static final String DUPLICATE_CACHE_PREFIX = "storage:dup:v1:";

    /** 快照物理 TTL：清理/上传等操作会主动清除，这里只做兜底回收 */
    private static final long DUPLICATE_CACHE_MINUTES = 10;

    /** 感知相似阈值（汉明距离），与历史口径保持一致 */
    private static final int DUPLICATE_HAMMING_THRESHOLD = 10;

    /** 单次 IN 查询的 docId 上限，避免 SQL 过长 */
    private static final int DUPLICATE_BATCH_SIZE = 500;

    /** 查重飞行锁：同一用户同一时刻只算一次，其余请求共用结果 */
    private static final ConcurrentHashMap<Long, CompletableFuture<DuplicateSnapshot>> DUPLICATE_FLIGHT =
            new ConcurrentHashMap<>();

    /**
     * 重复图片快照：按组排好序的 docId 列表 + 每个 docId 的分组号 + 总体积。
     *
     * <p>分组顺序即列表展示顺序，同一组的文件相邻，前端按 groupId 断组。</p>
     */
    public static class DuplicateSnapshot {
        private List<Long> docIds = new ArrayList<>();
        private Map<String, Integer> groupIds = new HashMap<>();
        private long totalBytes;
        private long computedAt;

        public List<Long> getDocIds() { return docIds; }
        public void setDocIds(List<Long> docIds) { this.docIds = docIds; }
        public Map<String, Integer> getGroupIds() { return groupIds; }
        public void setGroupIds(Map<String, Integer> groupIds) { this.groupIds = groupIds; }
        public long getTotalBytes() { return totalBytes; }
        public void setTotalBytes(long totalBytes) { this.totalBytes = totalBytes; }
        public long getComputedAt() { return computedAt; }
        public void setComputedAt(long computedAt) { this.computedAt = computedAt; }
    }

    /**
     * 取重复图片快照（先查缓存，未命中再算一次并回写）。
     *
     * <p>原来每次进「重复图片」页都要跑两条 n² 相关子查询（列表 + 总数），
     * 1000+ 文件时单条就要数秒。现在一次分组结果在 Redis 里复用，
     * 列表、总数、按类清理三条链路共用同一份快照。</p>
     */
    private DuplicateSnapshot getDuplicateSnapshot(Long userId) {
        DuplicateSnapshot cached = readDuplicateSnapshotCache(userId);
        if (cached != null) {
            return cached;
        }

        CompletableFuture<DuplicateSnapshot> existing = DUPLICATE_FLIGHT.putIfAbsent(
                userId, new CompletableFuture<>());
        if (existing != null) {
            try {
                return existing.get(30, TimeUnit.SECONDS);
            } catch (Exception e) {
                log.warn("重复图片快照等待超时 userId={}", userId, e);
                return new DuplicateSnapshot();
            }
        }

        CompletableFuture<DuplicateSnapshot> selfFuture = DUPLICATE_FLIGHT.get(userId);
        try {
            DuplicateSnapshot snapshot = computeDuplicateSnapshot(userId);
            selfFuture.complete(snapshot);
            writeDuplicateSnapshotCache(userId, snapshot);
            return snapshot;
        } catch (Exception e) {
            selfFuture.completeExceptionally(e);
            throw e;
        } finally {
            DUPLICATE_FLIGHT.remove(userId);
        }
    }

    private DuplicateSnapshot readDuplicateSnapshotCache(Long userId) {
        try {
            Object value = redisTemplate.opsForValue().get(DUPLICATE_CACHE_PREFIX + userId);
            if (value == null) {
                return null;
            }
            String json = value instanceof String ? (String) value : JSONUtil.toJsonStr(value);
            return JSONUtil.toBean(json, DuplicateSnapshot.class);
        } catch (Exception e) {
            log.warn("读取重复图片快照缓存失败 userId={}", userId, e);
            return null;
        }
    }

    private void writeDuplicateSnapshotCache(Long userId, DuplicateSnapshot snapshot) {
        try {
            redisTemplate.opsForValue().set(DUPLICATE_CACHE_PREFIX + userId,
                    JSONUtil.toJsonStr(snapshot), DUPLICATE_CACHE_MINUTES, TimeUnit.MINUTES);
        } catch (Exception e) {
            log.warn("写入重复图片快照缓存失败 userId={}", userId, e);
        }
    }

    /** 清理/恢复等批量操作后必须调用，否则列表会短时间展示已清理的文件 */
    private void clearDuplicateSnapshotCache(Long userId) {
        try {
            redisTemplate.delete(DUPLICATE_CACHE_PREFIX + userId);
        } catch (Exception e) {
            log.warn("清除重复图片快照缓存失败 userId={}", userId, e);
        }
    }

    /**
     * 一次性分组：sha256 完全相同 或 pHash 汉明距离 ≤ 10 视为同组（并查集，支持传递）。
     *
     * <p>复杂度 n² 但只做位运算，1000 个文件约几毫秒；比在 MySQL 里逐行 EXISTS 快两个数量级。</p>
     */
    private DuplicateSnapshot computeDuplicateSnapshot(Long userId) {
        DuplicateSnapshot snapshot = new DuplicateSnapshot();
        snapshot.setComputedAt(System.currentTimeMillis());

        List<DuplicateCandidateDTO> rows = storageMapper.selectDuplicateCandidates(userId);
        if (rows == null || rows.isEmpty()) {
            return snapshot;
        }

        int n = rows.size();
        int[] parent = new int[n];
        for (int i = 0; i < n; i++) {
            parent[i] = i;
        }

        // 1) sha256 完全相同
        Map<String, Integer> firstBySha = new HashMap<>();
        for (int i = 0; i < n; i++) {
            String sha = rows.get(i).getSha256();
            if (sha == null || sha.isEmpty()) {
                continue;
            }
            Integer first = firstBySha.putIfAbsent(sha, i);
            if (first != null) {
                union(parent, first, i);
            }
        }

        // 2) pHash 相似：先用 popcount 差值预过滤，再做异或位计数
        List<Integer> hashed = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (rows.get(i).getPhash() != null) {
                hashed.add(i);
            }
        }
        int m = hashed.size();
        int[] bits = new int[m];
        for (int i = 0; i < m; i++) {
            bits[i] = Long.bitCount(rows.get(hashed.get(i)).getPhash());
        }
        for (int a = 0; a < m; a++) {
            long pa = rows.get(hashed.get(a)).getPhash();
            for (int b = a + 1; b < m; b++) {
                if (Math.abs(bits[a] - bits[b]) > DUPLICATE_HAMMING_THRESHOLD) {
                    continue;
                }
                if (Long.bitCount(pa ^ rows.get(hashed.get(b)).getPhash()) <= DUPLICATE_HAMMING_THRESHOLD) {
                    union(parent, hashed.get(a), hashed.get(b));
                }
            }
        }

        // 3) 按根节点聚合，只保留 >= 2 个文件的组
        Map<Integer, List<Integer>> clusters = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) {
            clusters.computeIfAbsent(find(parent, i), key -> new ArrayList<>()).add(i);
        }
        List<List<Integer>> groups = new ArrayList<>();
        for (List<Integer> members : clusters.values()) {
            if (members.size() > 1) {
                groups.add(members);
            }
        }
        if (groups.isEmpty()) {
            return snapshot;
        }

        // 4) 组内按创建时间、组间按最小 phash 排序，保证同一组在列表中相邻
        final List<DuplicateCandidateDTO> sortedRows = rows;
        for (List<Integer> group : groups) {
            group.sort((a, b) -> {
                LocalDateTime ta = sortedRows.get(a).getCreateTime();
                LocalDateTime tb = sortedRows.get(b).getCreateTime();
                if (ta != null && tb != null) {
                    int cmp = ta.compareTo(tb);
                    if (cmp != 0) return cmp;
                } else if (ta == null && tb != null) {
                    return 1;
                } else if (ta != null) {
                    return -1;
                }
                Long da = sortedRows.get(a).getDocId();
                Long db = sortedRows.get(b).getDocId();
                if (da == null && db == null) return 0;
                if (da == null) return 1;
                if (db == null) return -1;
                return da.compareTo(db);
            });
        }
        groups.sort((g1, g2) -> {
            Long p1 = groupMinPhash(sortedRows, g1);
            Long p2 = groupMinPhash(sortedRows, g2);
            if (p1 == null && p2 != null) return 1;
            if (p1 != null && p2 == null) return -1;
            if (p1 != null) {
                int cmp = p1.compareTo(p2);
                if (cmp != 0) return cmp;
            }
            String s1 = groupMinSha(sortedRows, g1);
            String s2 = groupMinSha(sortedRows, g2);
            if (s1 == null && s2 != null) return 1;
            if (s1 != null && s2 == null) return -1;
            if (s1 != null) {
                int cmp = s1.compareTo(s2);
                if (cmp != 0) return cmp;
            }
            return 0;
        });

        List<Long> docIds = new ArrayList<>();
        Map<String, Integer> groupIds = new HashMap<>();
        long totalBytes = 0L;
        int groupId = 1;
        for (List<Integer> group : groups) {
            for (Integer index : group) {
                DuplicateCandidateDTO row = rows.get(index);
                if (row.getDocId() == null) {
                    continue;
                }
                docIds.add(row.getDocId());
                groupIds.put(String.valueOf(row.getDocId()), groupId);
                totalBytes += row.getSizeBytes() == null ? 0L : row.getSizeBytes();
            }
            groupId++;
        }

        snapshot.setDocIds(docIds);
        snapshot.setGroupIds(groupIds);
        snapshot.setTotalBytes(totalBytes);
        return snapshot;
    }

    private Long groupMinPhash(List<DuplicateCandidateDTO> rows, List<Integer> group) {
        Long min = null;
        for (Integer index : group) {
            Long phash = rows.get(index).getPhash();
            if (phash != null && (min == null || phash < min)) {
                min = phash;
            }
        }
        return min;
    }

    private String groupMinSha(List<DuplicateCandidateDTO> rows, List<Integer> group) {
        String min = null;
        for (Integer index : group) {
            String sha = rows.get(index).getSha256();
            if (sha != null && !sha.isEmpty() && (min == null || sha.compareTo(min) < 0)) {
                min = sha;
            }
        }
        return min;
    }

    private int find(int[] parent, int index) {
        while (parent[index] != index) {
            parent[index] = parent[parent[index]];
            index = parent[index];
        }
        return index;
    }

    private void union(int[] parent, int a, int b) {
        int rootA = find(parent, a);
        int rootB = find(parent, b);
        if (rootA != rootB) {
            parent[rootB] = rootA;
        }
    }

    /** 按快照分页取重复图片明细（顺序与分组一致） */
    private List<CleanupImageDTO> loadDuplicateImages(Long userId, int offset, int size) {
        try {
            DuplicateSnapshot snapshot = getDuplicateSnapshot(userId);
            List<Long> allIds = snapshot.getDocIds();
            if (allIds.isEmpty()) {
                return new ArrayList<>();
            }
            int from = Math.max(0, offset);
            if (from >= allIds.size()) {
                return new ArrayList<>();
            }
            int to = Math.min(from + size, allIds.size());
            List<Long> pageIds = new ArrayList<>(allIds.subList(from, to));
            List<CleanupImageDTO> rows = loadCleanupRowsByIds(userId, pageIds);

            Map<Long, CleanupImageDTO> byId = new HashMap<>();
            for (CleanupImageDTO row : rows) {
                if (row.getDocId() != null) {
                    byId.putIfAbsent(row.getDocId(), row);
                }
            }
            List<CleanupImageDTO> ordered = new ArrayList<>();
            for (Long docId : pageIds) {
                CleanupImageDTO row = byId.get(docId);
                if (row != null) {
                    row.setGroupId(snapshot.getGroupIds().get(String.valueOf(docId)));
                    ordered.add(row);
                }
            }
            return ordered;
        } catch (Exception e) {
            log.warn("重复图片快照查询异常，回退pHash SQL: userId={}, err={}", userId, e.getMessage());
            List<CleanupImageDTO> images = storageMapper.selectPerceptualDuplicateImages(userId, 10, offset, size);
            assignDuplicateGroupIds(images);
            return images;
        }
    }

    /** 按 docId 分批取明细，避免 IN 列表过长 */
    private List<CleanupImageDTO> loadCleanupRowsByIds(Long userId, List<Long> docIds) {
        List<CleanupImageDTO> rows = new ArrayList<>();
        if (docIds == null || docIds.isEmpty()) {
            return rows;
        }
        for (int i = 0; i < docIds.size(); i += DUPLICATE_BATCH_SIZE) {
            int end = Math.min(i + DUPLICATE_BATCH_SIZE, docIds.size());
            rows.addAll(storageMapper.selectCleanupImageRowsByIds(userId, docIds.subList(i, end)));
        }
        return rows;
    }
}
