package com.example.ht.imagesearch.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.example.ht.config.ImageSearchClientConfig;
// 【2026-10-31 新增｜管理端 image-search-service 页面很慢】统计结果 SWR 缓存
import com.example.ht.imagesearch.cache.ImageSearchStatsCacheKeys;
import com.example.ht.imagesearch.cache.ImageSearchStatsSwrCache;
import com.example.ht.imagesearch.entity.ImageSearchServiceConfig;
import com.example.ht.imagesearch.es.ShopProductElasticsearchClient;
import com.example.ht.imagesearch.mapper.ImageSearchServiceConfigMapper;
import com.example.ht.imagesearch.service.ImageSearchSyncStatsService;
import com.example.ht.imagesearch.service.ImageSearchServiceEndpointResolver;
import com.example.ht.imagesearch.support.ImageSizeMetricsSupport;
import com.example.ht.imagesearch.support.ProductDisplayNameSupport;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * 管理端搜图统计代理。
 *
 * <p>总览、用户、图片明细和 Worker 统计全部由 Python 服务读取 ES 的
 * {@code search_stat} 返回。本类不查询任何MySQL统计表，也不提供MySQL/shadow
 * 降级路径；JdbcTemplate仅用于按当前页用户ID/商品ID轻量补充 sys_user 昵称账号
 * 与商品名（见 {@link #enrichUserIdentities} / {@link #enrichProductNames} /
 * {@link #enrichImageSizes}）——这三处都是有界只读补齐，不产生任何统计口径。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImageSearchSyncStatsServiceImpl implements ImageSearchSyncStatsService {

    private static final int MAX_IDENTITY_FILTER_USER_IDS = 200;

    /**
     * {@code /stats/canonical} 结果的进程内缓存时长。
     *
     * <p>管理端「同步状态」页每 30 秒静默轮询一次 {@code /sync/overview}，而
     * {@code /stats/canonical} 会真去 Qdrant 取一次点数（实测约 0.73s）。</p>
     *
     * <p>【2026-10-31 调整｜性能】原为 10 秒：调低是为了"页面数字不滞后"，但代价是
     * <b>几乎每次轮询都要多付 0.73s</b>的 Qdrant 实时计数。Qdrant 点数变化以分钟级计，
     * 且页面本身已按 30 秒轮询（概览还叠了 SWR 缓存），因此放宽到 60 秒：
     * 三轮轮询里只需付一次，页面观感无差别。</p>
     */
    private static final long CANONICAL_CACHE_TTL_MS = 60_000L;

    /**
     * 等待「并行预取 canonical」结果的最长时间。
     *
     * <p>canonical 的读取超时下限是 15 秒（见 {@link #loadCanonicalStats}），这里留 20 秒余量；
     * 超时按失败处理（只写 {@code qdrantStatsError}，其余统计照常返回），不会把整页拖死。</p>
     */
    private static final long CANONICAL_WAIT_TIMEOUT_MS = 20_000L;

    /**
     * 水位口径标记。与 Python 侧 {@code search_stat_repo._overview_from_summary}
     * 写入 {@code watermarkMode} 的**同一个字面量**，便于跨端对账。
     */
    private static final String WATERMARK_MODE = "pending_association_count";

    /** Only used for lightweight sys_user identity lookup, never statistics. */
    private final JdbcTemplate jdbcTemplate;
    private final ImageSearchServiceConfigMapper configMapper;
    private final ImageSearchServiceEndpointResolver endpointResolver;
    private final ObjectMapper objectMapper;
    private final ImageSearchClientConfig imageSearchClientConfig;
    private final ShopProductElasticsearchClient shopProductElasticsearchClient;
    /** 图片大小优化可见性：按当前页 indexId 从 image_search_image_fact 补齐实测图片大小。 */
    private final ImageSizeMetricsSupport imageSizeMetricsSupport;

    /** {@code /stats/canonical} 的短 TTL 缓存（按 serviceId 分桶）。 */
    private final Map<Long, CachedCanonicalStats> canonicalCache = new ConcurrentHashMap<Long, CachedCanonicalStats>();

    /**
     * 统计结果 SWR 缓存（Redis）。
     *
     * <p>【2026-10-31 新增｜管理端 image-search-service 页面很慢】概览与用户首页各自要等
     * Python 对 424 万行 {@code search_stat} 做实时聚合（实测 5.8~7.3s / 3.5~3.7s），
     * 而上游只有 5 秒缓存、管理端 30 秒才轮询一次 → 每次轮询都是冷查。加上本缓存后
     * 命中即秒回、过期由后台异步重建。</p>
     *
     * <p><b>为什么用字段注入并允许为空</b>：单元测试直接 {@code new ImageSearchSyncStatsServiceImpl(...)}
     * 构造本类（见 {@code ImageSearchSyncStats*Test}），没有 Spring 容器也就没有缓存 bean。
     * 为空时 {@link #cachedOrLoad} 直接执行 loader，行为与改造前完全一致——
     * 既避免为"测试注入"改动一堆既有用例，也保证生产环境一定走缓存。</p>
     */
    @Autowired(required = false)
    private ImageSearchStatsSwrCache statsSwrCache;

    /**
     * 统计专用执行器（并行预取 canonical / 后台重建）。
     *
     * <p>同样允许为空：单测环境下退化为"串行补 canonical"，功能不变、只是慢一点。</p>
     */
    @Autowired(required = false)
    @Qualifier("imageSearchStatsExecutor")
    private Executor imageSearchStatsExecutor;

    @Override
    public Map<String, Object> overview(Long serviceId, String dateType, String startDate, String endDate) {
        // 【2026-10-31 新增｜性能】先解析配置拿到稳定的 serviceId，用于拼缓存 key；
        // 随后整段"取上游统计 + 补 Qdrant/水位 + 口径收敛 + 一致性校验"放进 SWR 缓存：
        // 命中即秒回（旧值），过期由后台线程异步重建，用户不再每次轮询都等 6~7 秒。
        ImageSearchServiceConfig config = requireServiceConfig(serviceId);
        String normalizedDateType = normalizeDateType(dateType);
        String cacheKey = overviewCacheKey(config.getId(), normalizedDateType, startDate, endDate);
        return cachedOrLoad(cacheKey,
                () -> loadOverviewFresh(config, normalizedDateType, startDate, endDate));
    }

    /**
     * 概览统计的"真取数"路径（缓存未命中 / 后台重建时执行）。
     *
     * <p>【2026-10-31 性能改造】与改造前相比只多了两件事：</p>
     * <ol>
     *   <li><b>并行预取 canonical</b>：Python 镜像当前不返回 Qdrant 字段，Java 每次都要补一次
     *       {@code /stats/canonical}（0.73s）。它与 {@code /stats/overview} 互不依赖，
     *       因此先提交到 {@code imageSearchStatsExecutor} 并行跑，等概览回来再取结果，省掉串行叠加。</li>
     *   <li>其余口径（applySimplifiedStats / validateOverviewConsistency）一行未改。</li>
     * </ol>
     *
     * @param config   已解析的搜图服务配置（避免重复查库）
     * @param dateType 已归一化的时间范围
     * @param startDate 自定义开始日期（可空）
     * @param endDate   自定义结束日期（可空）
     * @return 概览统计（含 Qdrant/水位补齐与一致性标记）
     */
    private Map<String, Object> loadOverviewFresh(ImageSearchServiceConfig config, String dateType,
                                                  String startDate, String endDate) {
        CompletableFuture<Map<String, Object>> canonicalFuture = prefetchCanonicalAsync(config.getId());
        Map<String, Object> result = fetchRemoteStatsMap(config, "/stats/overview", remoteParams(
                "dateType", dateType,
                "startDate", startDate,
                "endDate", endDate
        ));
        long shopProductCount = shopProductElasticsearchClient.countAllProductsCached();
        result.put("totalProducts", shopProductCount);
        result.put("globalProductCountSource", "shop_product_es_cache");
        mergeCanonicalRuntimeStats(config.getId(), result, canonicalFuture);
        applySimplifiedStats(result);
        validateOverviewConsistency(result);
        return result;
    }

    /**
     * 概览缓存 key。
     *
     * <p>必须与 {@link #warmupStatsCache()} 里预热用的 key 完全一致，否则预热无效；
     * 因此统一由 {@link ImageSearchStatsCacheKeys} 生成，不在两处各自拼字符串。</p>
     */
    static String overviewCacheKey(Long configId, String dateType, String startDate, String endDate) {
        return ImageSearchStatsCacheKeys.overviewKey(configId, dateType, startDate, endDate);
    }

    /**
     * 用户统计缓存 key。
     *
     * <p>参与 key 的维度 = 会影响上游结果的维度（页码/页大小/关键词/状态/时间范围）。
     * 前端默认请求 {@code page=1&size=20&keyword=&dateType=total} 与预热请求生成的 key 一致
     * （空串与 null 都归一成空），所以预热条目能被首屏直接命中。</p>
     */
    static String userStatsCacheKey(Long configId, Integer page, Integer size, String keyword,
                                    String status, String dateType, String startDate, String endDate) {
        return ImageSearchStatsCacheKeys.userStatsKey(configId, page, size, keyword, status,
                dateType, startDate, endDate);
    }

    private static String blankToEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    /**
     * 走 SWR 缓存取数；缓存 bean 不存在（单元测试直接 new）时退化为直接执行 loader。
     *
     * @param cacheKey 缓存 key
     * @param loader   真取数回调
     * @return 统计结果
     */
    private Map<String, Object> cachedOrLoad(String cacheKey, Supplier<Map<String, Object>> loader) {
        ImageSearchStatsSwrCache cache = this.statsSwrCache;
        return cache == null ? loader.get() : cache.get(cacheKey, loader);
    }

    /**
     * 固化管理端「同步状态」页 12 项简易统计的口径。
     *
     * <p>页面只展示：总待同步 / 已同步 / 同步失败 / 一键转存待同步 / 批量转存待同步 /
     * 自动转存 / 搬家待同步 / 总用户 / 已完成用户 / 剩余用户 / 进度 / 最后同步时间。
     * 其中前 3 项与用户 4 项直接取自上游状态统计，本方法只做三件事：</p>
     * <ol>
     *   <li><b>把「进度」换成用户完成率</b>：上游 {@code progressPercent} 是图片级
     *       {@code (已同步+失败)/总图片}，而页面把「进度」放在「总用户/已完成用户/剩余用户」
     *       同一组里。两者混用会出现「用户都完成了、进度却 87%」这种自相矛盾的画面，
     *       所以这里另出 {@code userProgressPercent = 已完成用户 / 总用户}，
     *       上游 {@code progressPercent} 原样保留给其他页面。</li>
     *   <li><b>强制用户三项自洽</b>：{@code 总用户 = 已完成用户 + 剩余用户}。
     *       上游两个数字来自不同聚合（cardinality 与 filter），投影延迟时会出现
     *       「1 + 1 ≠ 2」；以「已完成」为锚点重算剩余，页面不会再出现对不上的三张卡。</li>
     *   <li><b>标注按来源待同步是否可用</b>：Python 侧新增 {@code transferPendingStats}，
     *       旧镜像不返回该字段。缺失时补一个 {@code available=false} 的空壳，
     *       前端据此显示 {@code -}，绝不把「取不到」渲染成「待同步 0 张」。</li>
     * </ol>
     *
     * <p>不新增任何统计口径：所有数字都能在同一份上游响应里找到出处。</p>
     */
    @SuppressWarnings("unchecked")
    static void applySimplifiedStats(Map<String, Object> result) {
        if (result == null) {
            return;
        }
        // 1) 图片三项：负数没有业务含义，统一夹到 0，避免上游异常值直接上屏
        result.put("pendingImages", nonNegative(result.get("pendingImages")));
        result.put("successImages", nonNegative(result.get("successImages")));
        result.put("failedImages", nonNegative(result.get("failedImages")));

        // 2) 用户三项 + 用户完成率
        Long totalUsers = firstLong(result.get("totalUsers"));
        if (totalUsers == null) {
            result.put("userProgressPercent", null);
        } else {
            long total = Math.max(0L, totalUsers.longValue());
            Long completedRaw = firstLong(result.get("completedUsers"));
            long completed = Math.min(total, Math.max(0L, completedRaw == null ? 0L : completedRaw.longValue()));
            result.put("totalUsers", total);
            result.put("completedUsers", completed);
            result.put("remainingUsers", Math.max(0L, total - completed));
            // 保留两位小数：总用户为 0 时按「没有待办」处理，进度 100%
            double progress = total == 0L
                    ? 100.0d
                    : Math.round(completed * 10000.0d / total) / 100.0d;
            result.put("userProgressPercent", progress);
        }

        // 3) 按来源待同步：旧镜像没有这个块，补空壳而不是省略键
        Object rawPending = result.get("transferPendingStats");
        if (!(rawPending instanceof Map)) {
            Map<String, Object> placeholder = new LinkedHashMap<String, Object>();
            placeholder.put("available", Boolean.FALSE);
            placeholder.put("source", "upstream_missing");
            result.put("transferPendingStats", placeholder);
        }
    }

    private static long nonNegative(Object value) {
        Long parsed = firstLong(value);
        return parsed == null ? 0L : Math.max(0L, parsed.longValue());
    }

    /**
     * 对页面会展示的统计值做同口径恒等式校验，避免投影延迟或字段拼接错误被静默展示。
     * 商品的 pending/failed 集合可能重叠，因此只校验各项不超过搜图关联商品总数，
     * 不错误地要求三项相加等于总商品数。
     */
    @SuppressWarnings("unchecked")
    static void validateOverviewConsistency(Map<String, Object> result) {
        List<String> issues = new ArrayList<String>();
        Long totalImages = firstLong(result.get("totalImages"));
        Long successImages = firstLong(result.get("successImages"));
        Long pendingImages = firstLong(result.get("pendingImages"));
        Long failedImages = firstLong(result.get("failedImages"));
        if (totalImages != null && successImages != null && pendingImages != null && failedImages != null
                && totalImages.longValue() != successImages + pendingImages + failedImages) {
            issues.add("图片总数 != 已同步 + 待同步 + 失败");
        }

        Object rawTransfer = result.get("transferImageStats");
        if (totalImages != null && rawTransfer instanceof Map) {
            Map<String, Object> transfer = (Map<String, Object>) rawTransfer;
            long sourceTotal = valueOrZero(transfer.get("normalImages"))
                    + valueOrZero(transfer.get("moveImages"))
                    + valueOrZero(transfer.get("oneClickTransferImages"))
                    + valueOrZero(transfer.get("batchTransferImages"))
                    + valueOrZero(transfer.get("autoTransferImages"));
            sourceTotal += valueOrZero(transfer.get("manualPublishImages"));
            if (sourceTotal != totalImages.longValue()) {
                issues.add("图片来源分类合计 != 总图片数");
            }
        }

        Long totalUsers = firstLong(result.get("totalUsers"));
        Long completedUsers = firstLong(result.get("completedUsers"));
        Long remainingUsers = firstLong(result.get("remainingUsers"));
        if (totalUsers != null && completedUsers != null && remainingUsers != null
                && totalUsers.longValue() != completedUsers + remainingUsers) {
            issues.add("用户总数 != 已完成用户 + 剩余用户");
        }

        Long imageSearchProducts = firstLong(result.get("imageSearchProducts"));
        if (imageSearchProducts != null) {
            for (String key : new String[]{"successProducts", "pendingProducts", "failedProducts"}) {
                Long value = firstLong(result.get(key));
                if (value != null && value.longValue() > imageSearchProducts.longValue()) {
                    issues.add(key + " > 搜图关联商品数");
                }
            }
        }

        Long totalWatermark = firstLong(result.get("totalWatermark"));
        Long currentWatermark = firstLong(result.get("currentWatermark"));
        if (totalWatermark != null && currentWatermark != null
                && currentWatermark.longValue() > totalWatermark.longValue()) {
            issues.add("当前水位 > 总水位");
        }
        Long afterWatermarkImages = firstLong(result.get("afterWatermarkImages"));
        if (pendingImages != null && afterWatermarkImages != null
                && WATERMARK_MODE.equals(result.get("watermarkMode"))
                && pendingImages.longValue() != afterWatermarkImages.longValue()) {
            issues.add("真实待同步数量 != 待同步图片数");
        }
        result.put("statsConsistent", issues.isEmpty());
        result.put("statsConsistencyIssues", issues);
    }

    private static long valueOrZero(Object value) {
        Long parsed = firstLong(value);
        return parsed == null ? 0L : parsed.longValue();
    }

    /**
     * 把 {@code /stats/overview} 缺的「Qdrant 向量数」与「水位」两组字段补齐。
     *
     * <p><b>修的是什么（甲方需求第 8 条「未统计内容」）：</b>管理端「同步状态」页有 4 个格子
     * 长期没有真实数字：</p>
     * <ul>
     *   <li>{@code Qdrant向量} —— 一直显示 {@code -}；</li>
     *   <li>水位行里的 {@code Qdrant有效向量} —— 一直显示 {@code -}；</li>
     *   <li>{@code 总水位} —— 恒 0（只有离线全量扫描才写这个字段）；</li>
     *   <li>{@code 水位后还没扫描的数量} —— 恒 0。</li>
     * </ul>
     *
     * <p><b>为什么在 Java 侧补而不是改 Python：</b>上游 Python 源码
     * （{@code tu/vector-service/app/search_stat_repo.py::_overview_from_summary}）
     * <b>本来就会</b>返回 {@code totalWatermark} / {@code currentWatermark} /
     * {@code qdrantVectorCount} / {@code qdrantValidVectorCount} /
     * {@code afterWatermarkImages}（= {@code watermarkIndexGap}），
     * 但线上运行的是镜像 {@code local/vector-service:stats-es-3a25b85}，
     * 该版本走的是另一条汇总路径（{@code statsSource=search_stat}），这几个键整个不出现在响应里
     * ——实测响应里连 key 都没有。换镜像属于向量服务侧的发布，不在本次管理端改动范围内；
     * 而补齐所需的原始事实在同一个服务上**已经暴露**（{@code /stats/canonical} 就带
     * {@code qdrantVectorCount} / {@code qdrantValidVectorCount} /
     * {@code historicalBackfill.sourceMaxIndexId}），所以 Java 只做一次有界只读调用即可补齐，
     * <b>完全复用上游口径</b>，不新增统计口径、不编造数字。</p>
     *
     * <p><b>补齐口径（与上游逐行一致）：</b></p>
     * <pre>
     * currentWatermark   = summary.last_index_id           （Java 侧已有 lastId）
     * totalWatermark     = max(currentWatermark, sourceMaxIndexId)
     * watermarkIndexGap  = max(0, totalWatermark - currentWatermark)
     * afterWatermarkImages = pendingImages                 （真实待同步关联数）
     * qdrantVectorCount      = canonical.qdrantVectorCount
     * qdrantValidVectorCount = canonical.qdrantValidVectorCount
     * syncGapImages     = max(0, uniqueContentCount - qdrantValidVectorCount)
     * orphanVectorCount = max(0, qdrantValidVectorCount - uniqueContentCount)
     * </pre>
     *
     * <p><b>只补缺、不覆盖：</b>任何 Python 已经返回的键都原样保留，Python 恢复返回后
     * 本方法自动变成空操作（除 {@code afterWatermarkImages}：Python 现版本恒返回 0，
     * 与上游口径矛盾，这里按上游口径覆盖并标注来源）。</p>
     *
     * <p><b>失败绝不拖垮页面：</b>调用失败只写 {@code qdrantStatsError}（前端已有对应
     * warning 提示条），其余统计数字照常返回。</p>
     */
    void mergeCanonicalRuntimeStats(Long serviceId, Map<String, Object> result) {
        mergeCanonicalRuntimeStats(serviceId, result, null);
    }

    /**
     * 同上，但允许传入"已并行预取的 canonical 结果"。
     *
     * <p>【2026-10-31 新增｜性能】{@code /stats/canonical} 与 {@code /stats/overview} 互不依赖，
     * 概览取数时先用 {@link #prefetchCanonicalAsync} 并行发起，这里只取结果，省掉串行的 0.73s。</p>
     *
     * @param serviceId            搜图服务配置 ID
     * @param result               概览结果（就地补齐）
     * @param prefetchedCanonical  并行预取的 canonical；为 null 时按老路径同步读取（单测/降级）
     */
    void mergeCanonicalRuntimeStats(Long serviceId, Map<String, Object> result,
                                    CompletableFuture<Map<String, Object>> prefetchedCanonical) {
        if (result == null) {
            return;
        }
        // 新版 Python /stats/overview 已从同一份 runtime 快照返回这些字段。
        // 字段齐全时不再串行请求 /stats/canonical（后者还会实时访问 Qdrant），
        // 既缩短页面首屏耗时，也避免同一屏混用两个采样时刻的数据。
        if (hasMeaningfulValue(result.get("qdrantVectorCount"))
                && hasMeaningfulValue(result.get("qdrantValidVectorCount"))
                && hasMeaningfulValue(result.get("totalWatermark"))
                && hasMeaningfulValue(result.get("currentWatermark"))
                && hasMeaningfulValue(result.get("afterWatermarkImages"))) {
            // 上游字段齐全：并行预取的结果用不上，取消掉以免白占一个线程/Qdrant 查询
            if (prefetchedCanonical != null) {
                prefetchedCanonical.cancel(true);
            }
            result.put("qdrantCountSource", "stats_overview_runtime_snapshot");
            return;
        }
        Map<String, Object> canonical;
        try {
            canonical = prefetchedCanonical != null
                    ? awaitCanonical(prefetchedCanonical)
                    : loadCanonicalStats(serviceId);
        } catch (RuntimeException e) {
            log.warn("读取 /stats/canonical 补齐 Qdrant 向量数与水位失败（其余统计不受影响）: serviceId={}",
                    serviceId, e);
            result.put("qdrantStatsError", describeError(e));
            return;
        }
        if (canonical == null || canonical.isEmpty()) {
            return;
        }
        applyCanonicalRuntimeStats(result, canonical);
    }

    /**
     * 并行预取 {@code /stats/canonical}（不阻塞调用线程）。
     *
     * @param configId 搜图服务配置 ID
     * @return 预取句柄；执行器不可用（单测环境）时返回 null，调用方回落到同步读取
     */
    private CompletableFuture<Map<String, Object>> prefetchCanonicalAsync(Long configId) {
        Executor executor = this.imageSearchStatsExecutor;
        if (executor == null) {
            return null;
        }
        CompletableFuture<Map<String, Object>> future = new CompletableFuture<Map<String, Object>>();
        try {
            executor.execute(() -> {
                try {
                    future.complete(loadCanonicalStats(configId));
                } catch (Throwable t) {
                    // 失败通过 future 传给调用方：与同步读取的异常口径一致（只写 qdrantStatsError）
                    future.completeExceptionally(t);
                }
            });
        } catch (Throwable t) {
            // 提交被拒绝（线程池关闭等）：装作没预取，调用方回落同步路径
            log.warn("提交 canonical 预取任务失败，回落同步读取: {}", t.getMessage());
            return null;
        }
        return future;
    }

    /**
     * 等待并行预取结果（超时/异常都转成 {@link IllegalStateException}，由上层降级处理）。
     *
     * @param future 预取句柄
     * @return canonical 结果
     */
    private Map<String, Object> awaitCanonical(CompletableFuture<Map<String, Object>> future) {
        try {
            return future.get(CANONICAL_WAIT_TIMEOUT_MS, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("等待 /stats/canonical 预取结果被中断", e);
        } catch (Exception e) {
            throw new IllegalStateException("读取 /stats/canonical 预取结果失败: " + e.getMessage(), e);
        }
    }

    /**
     * 纯函数部分：把 {@code /stats/canonical} 的字段按上游口径并入 overview 结果。
     * 与网络读取分离，便于单元测试直接断言口径。
     */
    static void applyCanonicalRuntimeStats(Map<String, Object> result, Map<String, Object> canonical) {
        if (result == null || canonical == null || canonical.isEmpty()) {
            return;
        }

        // 1) Qdrant 向量数（原来整格显示 "-"）
        boolean qdrantFilled = putIfBlank(result, "qdrantVectorCount", canonical.get("qdrantVectorCount"))
                | putIfBlank(result, "qdrantValidVectorCount", canonical.get("qdrantValidVectorCount"));
        if (qdrantFilled) {
            result.put("qdrantCountSource", "stats_canonical_qdrant_live");
            putIfBlank(result, "qdrantCollection", canonical.get("collection"));
            result.put("qdrantStatsError", null);
        }

        // 2) 水位（原来「总水位」恒 0、「水位后还没扫描的数量」恒 0）
        Long currentWatermark = firstLong(result.get("lastId"), result.get("currentWatermark"));
        Long sourceMaxIndexId = nestedLong(canonical, "historicalBackfill", "sourceMaxIndexId");
        if (currentWatermark != null || sourceMaxIndexId != null) {
            long current = currentWatermark == null ? 0L : currentWatermark.longValue();
            long total = Math.max(current, sourceMaxIndexId == null ? 0L : sourceMaxIndexId.longValue());
            long gap = Math.max(0L, total - current);
            putIfBlank(result, "currentWatermark", current);
            putIfBlank(result, "totalWatermark", total);
            putIfBlank(result, "watermarkIndexGap", gap);
            // index_id 会跳号或被删除，max(id) 相减只能作为诊断值，不能冒充条数。
            // 页面上的“待同步数量”必须使用状态统计得到的 pendingImages。
            Long pendingImages = firstLong(result.get("pendingImages"));
            if (pendingImages != null) {
                result.put("afterWatermarkImages", pendingImages);
                result.put("watermarkPendingImages", pendingImages);
            }
            result.put("watermarkMode", WATERMARK_MODE);
            result.put("watermarkSource", "pendingImages; watermarkIndexGap is diagnostic only");
        }

        // 3) 向量缺口/孤儿向量（上游口径：基准是 uniqueContentCount）
        Long uniqueContent = firstLong(result.get("uniqueContentCount"));
        Long validVectors = firstLong(result.get("qdrantValidVectorCount"));
        if (uniqueContent != null && validVectors != null) {
            putIfBlank(result, "syncGapImages", Math.max(0L, uniqueContent.longValue() - validVectors.longValue()));
            putIfBlank(result, "orphanVectorCount", Math.max(0L, validVectors.longValue() - uniqueContent.longValue()));
        }
    }

    /**
     * 读取（并缓存）{@code /stats/canonical}：同一服务的只读接口，返回
     * Qdrant 真实点数与历史回填水位。超时按 {@code /stats/overview} 同一档（≥15s）。
     */
    private Map<String, Object> loadCanonicalStats(Long serviceId) {
        ImageSearchServiceConfig config = requireServiceConfig(serviceId);
        Long cacheKey = config.getId();
        long now = System.currentTimeMillis();
        CachedCanonicalStats cached = cacheKey == null ? null : canonicalCache.get(cacheKey);
        if (cached != null && now - cached.loadedAt < CANONICAL_CACHE_TTL_MS) {
            return cached.payload;
        }
        String url = buildVectorEndpointUrl(config, "/stats/canonical", new ArrayList<Object>());
        try {
            int readTimeoutMs = Math.max(config.getTimeoutMs() == null ? 0 : config.getTimeoutMs(), 15000);
            String body = httpGet(url, readTimeoutMs);
            Map<String, Object> payload = objectMapper.readValue(
                    body,
                    new TypeReference<Map<String, Object>>() { }
            );
            if (cacheKey != null) {
                canonicalCache.put(cacheKey, new CachedCanonicalStats(payload, now));
            }
            return payload;
        } catch (Exception e) {
            throw new IllegalStateException("读取 " + url + " 失败: " + e.getMessage(), e);
        }
    }

    @Override
    public Map<String, Object> refresh(Long serviceId, String mode) {
        ImageSearchServiceConfig config = requireServiceConfig(serviceId);
        String normalizedMode = normalizeRefreshMode(mode);
        String statsUrl = buildVectorEndpointUrl(
                config,
                "/stats/refresh",
                remoteParams("mode", normalizedMode)
        );
        try {
            String body = httpPost(
                    statsUrl,
                    Math.max(config.getTimeoutMs() == null ? 0 : config.getTimeoutMs(), 120000)
            );
            Map<String, Object> result = objectMapper.readValue(
                    body,
                    new TypeReference<Map<String, Object>>() { }
            );
            requireSearchStatSource("/stats/refresh", result);
            result.put("serviceId", config.getId());
            result.put("serviceName", config.getServiceName());
            result.put("mode", normalizedMode);
            result.put("statsUrl", statsUrl);
            // 【2026-10-31 新增】用户点「重新读取统计」的语义就是"我要看最新数字"，
            // 必须把 SWR 缓存整体失效，否则页面还会显示刚被缓存下来的旧值（最长 30s）。
            evictStatsCache("手动刷新统计");
            return result;
        } catch (Exception e) {
            throw new IllegalStateException("刷新搜图统计失败: " + e.getMessage(), e);
        }
    }

    @Override
    public Map<String, Object> userStats(
            Long serviceId,
            Integer page,
            Integer size,
            String keyword,
            String status,
            String dateType,
            String startDate,
            String endDate
    ) {
        // 【2026-10-31 新增｜性能】与概览同一套 SWR 缓存口径：用户首页（page=1&size=20）
        // 冷查实测 3.5~3.7s，缓存后翻页/刷新都是秒回；「关键词→用户 ID」的 MySQL 解析也一并被缓存。
        // 注意 key 必须包含所有会影响上游结果的维度，否则会把别人的筛选结果串给当前请求。
        ImageSearchServiceConfig config = requireServiceConfig(serviceId);
        String normalizedDateType = normalizeDateType(dateType);
        String cacheKey = userStatsCacheKey(config.getId(), safePage(page), safeSize(size), keyword,
                status, normalizedDateType, startDate, endDate);
        return cachedOrLoad(cacheKey, () -> loadUserStatsFresh(
                config, page, size, keyword, status, normalizedDateType, startDate, endDate));
    }

    /**
     * 用户统计的"真取数"路径（缓存未命中 / 后台重建时执行）。
     *
     * <p>逻辑与改造前完全一致：关键词 → 用户 ID 解析（MySQL 有界查询）→ 转发 Python
     * {@code /stats/users} → 补齐昵称/账号。这里只是把"解析配置"提到外层，避免重复查库。</p>
     *
     * @param config    已解析的搜图服务配置
     * @param page      页码（未做安全化处理，沿用原实现）
     * @param size      页大小（未做安全化处理，沿用原实现）
     * @param keyword   关键词（昵称/账号/用户 ID）
     * @param status    状态筛选：completed / pending / failed，可为空
     * @param dateType  已归一化的时间范围
     * @param startDate 自定义开始日期（可空）
     * @param endDate   自定义结束日期（可空）
     * @return 分页结果（records/total/page/size + 身份信息）
     */
    private Map<String, Object> loadUserStatsFresh(
            ImageSearchServiceConfig config,
            Integer page,
            Integer size,
            String keyword,
            String status,
            String dateType,
            String startDate,
            String endDate
    ) {
        List<Long> ownerUserIds = null;
        if (StringUtils.hasText(keyword)) {
            ownerUserIds = resolveUserIdsForIdentityQuery(keyword);
            if (ownerUserIds.isEmpty()) {
                return pageResult(new ArrayList<Map<String, Object>>(), 0L, safePage(page), safeSize(size));
            }
        }
        Map<String, Object> result = fetchRemoteStatsMap(config, "/stats/users", remoteParams(
                "page", safePage(page),
                "size", safeSize(size),
                "keyword", keyword,
                "ownerUserIds", joinUserIds(ownerUserIds),
                "status", status,
                "dateType", dateType,
                "startDate", startDate,
                "endDate", endDate
        ));
        enrichUserIdentities(result);
        return result;
    }

    @Override
    public Map<String, Object> seedGap(Long serviceId, Integer sample) {
        int normalizedSample = sample == null ? 2000 : sample;
        if (normalizedSample < 100 || normalizedSample > 20000) {
            throw new IllegalArgumentException("抽样行数必须在 100 到 20000 之间");
        }
        // 转发 Python /stats/seed-gap（有界抽样，不扫全表；口径见 MySqlRepo.seed_gap_sample）。
        return fetchRemoteStatsMap(
                serviceId,
                "/stats/seed-gap",
                remoteParams("sample", normalizedSample)
        );
    }

    @Override
    public Map<String, Object> imageItems(
            Long serviceId,
            Integer page,
            Integer size,
            Long userId,
            String status,
            String keyword,
            String transferSourceType,
            String nickname,
            String dateType,
            String startDate,
            String endDate
    ) {
        List<Long> ownerUserIds = null;
        if (StringUtils.hasText(nickname)) {
            ownerUserIds = resolveUserIdsForIdentityQuery(nickname);
            if (userId != null) {
                if (!ownerUserIds.contains(userId)) {
                    return pageResult(new ArrayList<Map<String, Object>>(), 0L, safePage(page), safeSize(size));
                }
                ownerUserIds = Collections.singletonList(userId);
            }
            if (ownerUserIds.isEmpty()) {
                return pageResult(new ArrayList<Map<String, Object>>(), 0L, safePage(page), safeSize(size));
            }
        }
        Map<String, Object> result = fetchRemoteStatsMap(serviceId, "/stats/images", remoteParams(
                "page", safePage(page),
                "size", safeSize(size),
                "userId", userId,
                "ownerUserIds", joinUserIds(ownerUserIds),
                "status", status,
                "keyword", keyword,
                "transferSourceType", transferSourceType,
                "nickname", nickname,
                "dateType", normalizeDateType(dateType),
                "startDate", startDate,
                "endDate", endDate
        ));
        enrichUserIdentities(result);
        enrichImageSizes(result);
        enrichProductNames(result);
        return result;
    }

    /**
     * 给当前页的图片明细补上「同步向量时的图片大小」与「是否被大小优化缩略」。
     *
     * <p><b>为什么在 Java 侧补而不是塞进 ES：</b>这些值是 Python worker 取图/解码时实测的
     * 事实（{@code image_search_image_fact.image_bytes/image_width/image_height/embed_*}），
     * 而 {@code search_stat} 的映射是 {@code dynamic: strict}，往文档里加字段要先改线上
     * mapping 并回填历史文档。这里按当前页（≤100 行）用 {@code index_id}（唯一键）批量读
     * MySQL，与既有的 {@link #enrichUserIdentities} 完全同一个模式：
     * 有界、只读、缺列/缺表自动降级，不改变 ES 投影链路，也不影响分页总数。</p>
     *
     * <p>口径：{@code sizeOptimized=true} 表示这张图原图超过 IMAGE_MAX_EMBED_PIXELS
     * （默认 4,000,000 ≈ 2000×2000）已被等比缩略；{@code false} 表示原图直接向量化；
     * 字段缺失（历史行/迁移未执行）时为 {@code null}，前端显示"—"。</p>
     */
    @SuppressWarnings("unchecked")
    void enrichImageSizes(Map<String, Object> page) {
        if (page == null || !(page.get("records") instanceof List)) {
            return;
        }
        List<Object> records = (List<Object>) page.get("records");
        Set<Long> indexIds = new LinkedHashSet<Long>();
        for (Object value : records) {
            if (!(value instanceof Map)) {
                continue;
            }
            Object raw = ((Map<String, Object>) value).get("indexId");
            if (raw instanceof Number) {
                long id = ((Number) raw).longValue();
                if (id > 0L) {
                    indexIds.add(id);
                }
            } else if (raw != null) {
                try {
                    long id = Long.parseLong(String.valueOf(raw).trim());
                    if (id > 0L) {
                        indexIds.add(id);
                    }
                } catch (NumberFormatException ignored) {
                    // 忽略非法 indexId
                }
            }
        }
        if (indexIds.isEmpty()) {
            return;
        }
        String factTable = imageSearchClientConfig.associationTableName();
        if (!StringUtils.hasText(factTable)) {
            return;
        }
        try {
            Map<Long, ImageSizeMetricsSupport.Metrics> metrics =
                    imageSizeMetricsSupport.loadByIndexIds(factTable, indexIds);
            if (metrics.isEmpty()) {
                return;
            }
            for (Object value : records) {
                if (!(value instanceof Map)) {
                    continue;
                }
                Map<String, Object> record = (Map<String, Object>) value;
                Object raw = record.get("indexId");
                if (raw == null) {
                    continue;
                }
                Long indexId;
                try {
                    indexId = Long.valueOf(String.valueOf(raw).trim());
                } catch (NumberFormatException ignored) {
                    continue;
                }
                ImageSizeMetricsSupport.Metrics rowMetrics = metrics.get(indexId);
                if (rowMetrics != null) {
                    imageSizeMetricsSupport.applyToRecord(record, rowMetrics);
                }
            }
        } catch (RuntimeException e) {
            log.warn("补图片大小字段失败（不影响其余列）: indexCount={}", indexIds.size(), e);
        }
    }

    List<Long> resolveUserIdsForIdentityQuery(String keyword) {
        if (!StringUtils.hasText(keyword)) {
            return new ArrayList<Long>();
        }
        String normalizedKeyword = keyword.trim();
        Set<Long> resolvedUserIds = new LinkedHashSet<Long>();
        try {
            long exactUserId = Long.parseLong(normalizedKeyword);
            if (exactUserId > 0L) {
                return Collections.singletonList(exactUserId);
            }
        } catch (NumberFormatException ignored) {
            // Non-numeric input is resolved by nickname/account below.
        }

        int remainingLimit = MAX_IDENTITY_FILTER_USER_IDS;
        if (remainingLimit <= 0) {
            return new ArrayList<Long>(resolvedUserIds);
        }
        String prefixLike = normalizedKeyword + "%";
        String containsLike = "%" + normalizedKeyword + "%";
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id FROM sys_user "
                        + "WHERE username = ? OR nickname = ? OR username LIKE ? OR nickname LIKE ? "
                        + "ORDER BY CASE "
                        + "WHEN username = ? THEN 0 "
                        + "WHEN nickname = ? THEN 1 "
                        + "WHEN username LIKE ? THEN 2 ELSE 3 END, id "
                        + "LIMIT ?",
                normalizedKeyword, normalizedKeyword, prefixLike, containsLike,
                normalizedKeyword, normalizedKeyword, prefixLike, remainingLimit
        );
        for (Map<String, Object> row : rows) {
            Object value = row.get("id");
            if (value != null) {
                long userId = longValue(value);
                if (userId > 0L) {
                    resolvedUserIds.add(userId);
                }
            }
        }
        return new ArrayList<Long>(resolvedUserIds);
    }

    String joinUserIds(List<Long> ownerUserIds) {
        if (ownerUserIds == null || ownerUserIds.isEmpty()) {
            return null;
        }
        StringBuilder result = new StringBuilder();
        for (Long ownerUserId : ownerUserIds) {
            if (ownerUserId == null) {
                continue;
            }
            if (result.length() > 0) {
                result.append(',');
            }
            result.append(ownerUserId.longValue());
        }
        return result.length() == 0 ? null : result.toString();
    }

    @SuppressWarnings("unchecked")
    void enrichUserIdentities(Map<String, Object> page) {
        if (page == null || !(page.get("records") instanceof List)) {
            return;
        }
        List<Object> records = (List<Object>) page.get("records");
        Set<Long> ownerUserIds = new LinkedHashSet<Long>();
        for (Object value : records) {
            if (value instanceof Map) {
                Object ownerUserId = ((Map<String, Object>) value).get("ownerUserId");
                if (ownerUserId != null) {
                    ownerUserIds.add(longValue(ownerUserId));
                }
            }
        }
        if (ownerUserIds.isEmpty()) {
            return;
        }
        String placeholders = String.join(",", Collections.nCopies(ownerUserIds.size(), "?"));
        List<Map<String, Object>> identities = jdbcTemplate.queryForList(
                "SELECT id, nickname, username FROM sys_user WHERE id IN (" + placeholders + ")",
                ownerUserIds.toArray()
        );
        Map<Long, Map<String, Object>> byId = new HashMap<Long, Map<String, Object>>();
        for (Map<String, Object> identity : identities) {
            Object id = identity.get("id");
            if (id != null) {
                byId.put(longValue(id), identity);
            }
        }
        for (Object value : records) {
            if (!(value instanceof Map)) {
                continue;
            }
            Map<String, Object> record = (Map<String, Object>) value;
            Object ownerUserId = record.get("ownerUserId");
            if (ownerUserId == null) {
                continue;
            }
            Map<String, Object> identity = byId.get(longValue(ownerUserId));
            if (identity != null) {
                record.put("nickname", identity.get("nickname"));
                record.put("username", identity.get("username"));
            }
        }
    }

    @Override
    public Map<String, Object> productStats(
            Long userId,
            Integer page,
            Integer size,
            String status,
            String keyword
    ) {
        if (userId == null || userId <= 0L) {
            throw new IllegalArgumentException("userId 非法");
        }
        // 与总览/用户统计共用同一套"只读 search_stat、失败即报错"的代理逻辑：
        // 这里不做任何 MySQL 聚合，也不做静默降级。
        // 显式声明为 (Long) 以匹配"按 serviceId 解析配置"的重载（另一个重载收的是已解析配置），
        // 否则传 null 时两个重载都匹配、编译期报 ambiguous。
        return fetchRemoteStatsMap((Long) null, "/stats/products", remoteParams(
                "userId", userId,
                "page", safePage(page),
                "size", safeSize(size),
                "status", status,
                "keyword", keyword
        ));
    }

    @Override
    public Map<String, Object> singleOwnerStats(Long ownerUserId) {
        if (ownerUserId == null || ownerUserId <= 0L) {
            throw new IllegalArgumentException("ownerUserId 非法");
        }
        // 同上：显式 (Long) 走"按 serviceId 解析配置"的重载，避免重载歧义。
        Map<String, Object> result = fetchRemoteStatsMap((Long) null, "/stats/users", remoteParams(
                "ownerUserIds", ownerUserId,
                "page", 1,
                "size", 1
        ));
        Object records = result.get("records");
        if (!(records instanceof List) || ((List<?>) records).isEmpty()) {
            // 该卖家在 search_stat 里一行都没有：返回全 0 记录是**真实结果**（不是降级），
            // 调用方会拿自己的商品总数交叉校验，真实存在商品却为 0 时由调用方报错。
            Map<String, Object> empty = new HashMap<String, Object>();
            empty.put("ownerUserId", ownerUserId);
            empty.put("imageSearchProducts", 0);
            empty.put("successProducts", 0);
            empty.put("pendingProducts", 0);
            empty.put("failedProducts", 0);
            empty.put("totalImages", 0);
            empty.put("statsSource", result.get("statsSource"));
            return empty;
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> record = (Map<String, Object>) ((List<?>) records).get(0);
        return record;
    }

    @Override
    public Map<String, Object> workerStats(Long serviceId) {
        return fetchRemoteStatsMap(serviceId, "/stats/workers", new ArrayList<Object>());
    }

    @Override
    public Map<String, Object> workerHistory(Long serviceId, Integer hours) {
        int normalizedHours = hours == null ? 24 : hours;
        if (normalizedHours < 1 || normalizedHours > 720) {
            throw new IllegalArgumentException("历史范围必须在 1 到 720 小时之间");
        }
        return fetchRemoteStatsMap(
                serviceId,
                "/stats/workers/history",
                remoteParams("hours", normalizedHours)
        );
    }

    @Override
    public Map<String, Object> ownerHistory(Long serviceId, Long ownerUserId, Integer hours) {
        if (ownerUserId == null || ownerUserId <= 0L) {
            throw new IllegalArgumentException("ownerUserId 非法");
        }
        int normalizedHours = hours == null ? 24 : hours;
        if (normalizedHours < 1 || normalizedHours > 720) {
            throw new IllegalArgumentException("历史范围必须在 1 到 720 小时之间");
        }
        return fetchRemoteStatsMap(
                serviceId,
                "/stats/users/history",
                remoteParams("ownerUserId", ownerUserId, "hours", normalizedHours)
        );
    }

    @Override
    public Map<String, Object> retryFailed(Long serviceId, List<Integer> indexIds) {
        ImageSearchServiceConfig config = requireServiceConfig(serviceId);
        String url = buildVectorEndpointUrl(
                config,
                "/sync/retry-failed",
                new ArrayList<Object>()
        );
        try {
            List<Integer> safeIds = indexIds == null
                    ? new ArrayList<Integer>()
                    : indexIds.stream().filter(id -> id != null && id > 0).collect(
                            java.util.stream.Collectors.toList());
            Map<String, Object> payload = new java.util.LinkedHashMap<>();
            payload.put("index_ids", safeIds);
            String requestBody = objectMapper.writeValueAsString(payload);
            int timeoutMs = Math.max(
                    config.getTimeoutMs() == null ? 0 : config.getTimeoutMs(),
                    60000
            );
            String body = httpPostJson(url, requestBody, timeoutMs);
            Map<String, Object> result = objectMapper.readValue(
                    body,
                    new TypeReference<Map<String, Object>>() { }
            );
            result.put("serviceId", config.getId());
            result.put("serviceName", config.getServiceName());
            result.put("remoteUrl", url);
            // 【2026-10-31 新增】失败重试会改变状态分布（failed → pending），页面必须立刻看到新值，
            // 否则会以为"点了没反应"。因此同样整体失效统计缓存。
            evictStatsCache("失败重试");
            return result;
        } catch (Exception e) {
            throw new IllegalStateException("搜图失败重试失败: " + e.getMessage(), e);
        }
    }

    /**
     * 预热管理端统计缓存（概览 + 用户首页）。
     *
     * <p>【2026-10-31 新增｜性能】{@link ImageSearchSyncStatsWarmupTask} 每 60 秒调一次：
     * 即使管理端无人访问，也把最常被请求的两个组合保持在新鲜期内，运营打开页面即秒开，
     * 而不是站在那儿等 6~7 秒的冷查。</p>
     *
     * <p>关键点：</p>
     * <ul>
     *   <li>只触发<b>后台</b>重建（{@code cache.warmup}），不阻塞调度线程；单飞标记保证不会堆任务；</li>
     *   <li>key 必须与 {@link #overviewCacheKey} / {@link #userStatsCacheKey} 完全一致，
     *       否则预热的是"另一份 key"，真实请求仍然冷查；</li>
     *   <li>任何异常只记日志，绝不影响服务（预热是纯优化）。</li>
     * </ul>
     */
    @Override
    public void warmupStatsCache() {
        ImageSearchStatsSwrCache cache = this.statsSwrCache;
        if (cache == null) {
            return;
        }
        ImageSearchServiceConfig config;
        try {
            config = resolveServiceConfig(null);
        } catch (Exception e) {
            log.warn("预热搜图统计缓存：解析默认搜图服务配置失败，跳过本轮: {}", e.getMessage());
            return;
        }
        if (config == null) {
            return;
        }
        Long configId = config.getId();
        // 与管理端默认查询完全对齐：概览=total；用户列表=第 1 页 20 条、无关键词/状态、total
        cache.warmup(overviewCacheKey(configId, normalizeDateType("total"), null, null),
                () -> loadOverviewFresh(config, normalizeDateType("total"), null, null));
        cache.warmup(userStatsCacheKey(configId, 1, 20, null, null, normalizeDateType("total"), null, null),
                () -> loadUserStatsFresh(config, 1, 20, null, null, normalizeDateType("total"), null, null));
    }

    /**
     * 主动失效统计 SWR 缓存。
     *
     * @param reason 触发原因（只用于日志，便于线上排查"为什么这个时间点缓存被清"）
     */
    private void evictStatsCache(String reason) {
        ImageSearchStatsSwrCache cache = this.statsSwrCache;
        if (cache == null) {
            return;
        }
        try {
            cache.evictAll();
            log.info("搜图统计SWR缓存已失效, 原因={}", reason);
        } catch (Exception e) {
            log.warn("失效搜图统计SWR缓存失败（忽略）: {}", e.getMessage());
        }
    }

    private Map<String, Object> fetchRemoteStatsMap(
            Long serviceId,
            String endpoint,
            List<Object> params
    ) {
        return fetchRemoteStatsMap(requireServiceConfig(serviceId), endpoint, params);
    }

    /**
     * 转发 Python 统计接口（使用已解析好的配置，避免同一请求里重复查库）。
     *
     * @param config   搜图服务配置
     * @param endpoint Python 侧路径，如 {@code /stats/overview}
     * @param params   查询参数列表（k1,v1,k2,v2…）
     * @return 上游 JSON 解析结果（额外补上 statsServiceId/statsServiceName/statsRemoteUrl）
     */
    private Map<String, Object> fetchRemoteStatsMap(
            ImageSearchServiceConfig config,
            String endpoint,
            List<Object> params
    ) {
        String url = buildVectorEndpointUrl(config, endpoint, params);
        try {
            // /stats/images、/stats/products 都要在 ES 上做聚合，3000ms 的默认配置
            // 会把正常的大账号请求打成超时；这里给它们一个更大的下限。
            int minimumTimeoutMs = ("/stats/images".equals(endpoint) || "/stats/products".equals(endpoint))
                    ? 60000
                    : 15000;
            int readTimeoutMs = Math.max(
                    config.getTimeoutMs() == null ? 0 : config.getTimeoutMs(),
                    minimumTimeoutMs
            );
            String body = httpGet(url, readTimeoutMs);
            Map<String, Object> result = objectMapper.readValue(
                    body,
                    new TypeReference<Map<String, Object>>() { }
            );
            requireSearchStatSource(endpoint, result);
            result.put("statsServiceId", config.getId());
            result.put("statsServiceName", config.getServiceName());
            result.put("statsRemoteUrl", url);
            return result;
        } catch (Exception e) {
            throw new IllegalStateException("读取搜图统计失败: " + e.getMessage(), e);
        }
    }

    static void requireSearchStatSource(String endpoint, Map<String, Object> result) {
        Object sourceValue = result == null ? null : result.get("statsSource");
        String source = sourceValue == null ? "" : String.valueOf(sourceValue).trim().toLowerCase();
        if (!source.startsWith("search_stat")) {
            throw new IllegalStateException(
                    "搜图管理统计仅允许读取 search_stat，接口 " + endpoint
                            + " 返回了非法统计来源: " + (source.isEmpty() ? "missing" : source)
            );
        }
    }

    private ImageSearchServiceConfig requireServiceConfig(Long serviceId) {
        ImageSearchServiceConfig config = resolveServiceConfig(serviceId);
        if (config == null) {
            throw new IllegalStateException("未配置搜图服务");
        }
        return config;
    }

    private ImageSearchServiceConfig resolveServiceConfig(Long serviceId) {
        return endpointResolver.resolve(serviceId);
    }

    private String normalizeRefreshMode(String mode) {
        String normalized = StringUtils.hasText(mode) ? mode.trim().toLowerCase() : "stats";
        if (!"stats".equals(normalized) && !"incremental".equals(normalized)) {
            throw new IllegalArgumentException("不支持的刷新模式: " + mode);
        }
        return normalized;
    }

    private String normalizeDateType(String dateType) {
        return StringUtils.hasText(dateType) ? dateType.trim() : "total";
    }

    private int safePage(Integer page) {
        return page == null || page < 1 ? 1 : page;
    }

    private int safeSize(Integer size) {
        if (size == null || size < 1) {
            return 20;
        }
        return Math.min(size, 100);
    }

    private Map<String, Object> pageResult(
            List<Map<String, Object>> records,
            long total,
            int page,
            int size
    ) {
        Map<String, Object> result = new HashMap<String, Object>();
        result.put("records", records);
        result.put("total", total);
        result.put("page", page);
        result.put("size", size);
        result.put("statsSource", "search_stat");
        return result;
    }

    private long longValue(Object value) {
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        if (value == null) {
            return 0L;
        }
        return Long.parseLong(String.valueOf(value));
    }

    /** 可空长整型解析：null / 空串 / 非数字 → {@code null}（用于"只补缺"的判断）。 */
    private static Long firstLong(Object... candidates) {
        if (candidates == null) {
            return null;
        }
        for (Object candidate : candidates) {
            if (candidate instanceof Number) {
                return ((Number) candidate).longValue();
            }
            if (candidate == null) {
                continue;
            }
            String text = String.valueOf(candidate).trim();
            if (text.isEmpty()) {
                continue;
            }
            try {
                return Long.valueOf(text);
            } catch (NumberFormatException ignored) {
                // 非数字：继续看下一个候选
            }
        }
        return null;
    }

    /** 读嵌套 Map 里的长整型值（如 {@code canonical.historicalBackfill.sourceMaxIndexId}）。 */
    @SuppressWarnings("unchecked")
    private static Long nestedLong(Map<String, Object> root, String section, String key) {
        if (root == null || section == null || key == null) {
            return null;
        }
        Object node = root.get(section);
        if (!(node instanceof Map)) {
            return null;
        }
        Object value = ((Map<String, Object>) node).get(key);
        return firstLong(value);
    }

    /**
     * 「只补缺」写入：键不存在 / 为 null / 为空串 / 为非数字字符串时写入，
     * 已有有意义的值时原样保留（Python 恢复返回后本方法自动变成空操作）。
     *
     * @return 本次是否真的写入了值
     */
    private static boolean putIfBlank(Map<String, Object> target, String key, Object value) {
        if (target == null || key == null || value == null) {
            return false;
        }
        if (value instanceof String && !StringUtils.hasText((String) value)) {
            return false;
        }
        if (hasMeaningfulValue(target.get(key))) {
            return false;
        }
        target.put(key, value);
        return true;
    }

    private static boolean hasMeaningfulValue(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof String) {
            return StringUtils.hasText((String) value);
        }
        return true;
    }

    private static String describeError(Throwable e) {
        if (e == null) {
            return "unknown";
        }
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String message = root.getMessage();
        return message == null || message.trim().isEmpty()
                ? root.getClass().getSimpleName()
                : message.trim();
    }

    /** {@code /stats/canonical} 的短 TTL 缓存条目。 */
    private static final class CachedCanonicalStats {
        private final Map<String, Object> payload;
        private final long loadedAt;

        private CachedCanonicalStats(Map<String, Object> payload, long loadedAt) {
            this.payload = payload == null ? new HashMap<String, Object>() : payload;
            this.loadedAt = loadedAt;
        }
    }

    /**
     * 给当前页商品图片明细补「商品名」与「扩展名」。
     *
     * <p><b>修的是什么（甲方需求第 8/10 条）：</b>{@code /stats/images} 的 ES 文档里
     * <b>没有商品名</b>——实测每条记录 {@code productName} / {@code originalName} 都是
     * {@code null}（连 key 都不返回），前端 {@code getProductNameText} 只能退到
     * {@code productId}，于是「商品名」列显示的是**一串数字ID**，甲方看到的就是"商品名没统计"。
     * {@code ext}（扩展名）列同理恒空。</p>
     *
     * <p><b>口径：</b>商品名走 {@link ProductDisplayNameSupport}（description 首行优先），
     * 与「搜图同步统计」页的商品列表/明细同一个来源，避免两处名字不一致。
     * {@code ext} 直接由已返回的 {@code mimeType}（如 {@code jpg}）派生，
     * <b>不额外拉图、不额外取数</b>。</p>
     *
     * <p>有界：只按当前页（≤100 行）的 productId 做一次 {@code IN} 查询；
     * 失败只打 warn，商品名留空由前端回退，不影响其余列。</p>
     */
    @SuppressWarnings("unchecked")
    void enrichProductNames(Map<String, Object> page) {
        if (page == null || !(page.get("records") instanceof List)) {
            return;
        }
        List<Object> records = (List<Object>) page.get("records");
        Set<Long> productIds = new LinkedHashSet<Long>();
        for (Object value : records) {
            if (!(value instanceof Map)) {
                continue;
            }
            Map<String, Object> record = (Map<String, Object>) value;
            Long productId = firstLong(record.get("productId"));
            if (productId != null && productId > 0L) {
                productIds.add(productId);
            }
        }
        Map<Long, ProductDisplayNameSupport.Resolved> names = productIds.isEmpty()
                ? Collections.<Long, ProductDisplayNameSupport.Resolved>emptyMap()
                : loadProductNames(productIds);
        for (Object value : records) {
            if (!(value instanceof Map)) {
                continue;
            }
            Map<String, Object> record = (Map<String, Object>) value;
            Long productId = firstLong(record.get("productId"));
            ProductDisplayNameSupport.Resolved resolved = productId == null ? null : names.get(productId);
            if (resolved != null && !resolved.isEmpty()
                    && !StringUtils.hasText(asString(record.get("productName")))) {
                record.put("productName", resolved.getName());
                record.put("productNameSource", resolved.getSource());
            }
            putExtIfBlank(record);
        }
    }

    /**
     * 扩展名兜底：{@code ext} 缺失时用已返回的 {@code mimeType}（如 {@code jpg}）派生。
     * 不下载图片、不查库。
     */
    private static void putExtIfBlank(Map<String, Object> record) {
        if (record == null || StringUtils.hasText(asString(record.get("ext")))) {
            return;
        }
        String ext = normalizeExtension(asString(record.get("mimeType")));
        if (ext == null) {
            // mimeType 也没有时，从已经返回的图片地址后缀兜底（同样是零额外取数）
            ext = extensionOfUrl(asString(record.get("imageUrl")), asString(record.get("ossKey")));
        }
        if (ext != null) {
            record.put("ext", ext);
            record.put("extSource", "mime_type");
        }
    }

    private static String normalizeExtension(String mimeType) {
        if (!StringUtils.hasText(mimeType)) {
            return null;
        }
        String value = mimeType.trim().toLowerCase();
        if (value.startsWith("image/")) {
            value = value.substring("image/".length());
        }
        if (value.contains("/")) {
            return null;
        }
        int semicolon = value.indexOf(';');
        if (semicolon >= 0) {
            value = value.substring(0, semicolon).trim();
        }
        if (value.isEmpty() || !value.matches("[a-z0-9]{1,10}")) {
            return null;
        }
        return value;
    }

    private static String extensionOfUrl(String... urls) {
        if (urls == null) {
            return null;
        }
        for (String url : urls) {
            if (!StringUtils.hasText(url)) {
                continue;
            }
            String path = url.trim();
            int query = path.indexOf('?');
            if (query >= 0) {
                path = path.substring(0, query);
            }
            int dot = path.lastIndexOf('.');
            if (dot < 0 || dot == path.length() - 1) {
                continue;
            }
            String ext = normalizeExtension(path.substring(dot + 1));
            if (ext != null) {
                return ext;
            }
        }
        return null;
    }

    private static String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    /** 按当前页 productId 批量读商品名（{@code sys_product.description/name}），有界只读。 */
    private Map<Long, ProductDisplayNameSupport.Resolved> loadProductNames(Set<Long> productIds) {
        Map<Long, ProductDisplayNameSupport.Resolved> result =
                new LinkedHashMap<Long, ProductDisplayNameSupport.Resolved>();
        if (productIds == null || productIds.isEmpty()) {
            return result;
        }
        String placeholders = String.join(",", Collections.nCopies(productIds.size(), "?"));
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    "SELECT id, description, name FROM sys_product WHERE id IN (" + placeholders + ")",
                    productIds.toArray());
            for (Map<String, Object> row : rows) {
                Long id = firstLong(row.get("id"));
                if (id == null) {
                    continue;
                }
                result.put(id, ProductDisplayNameSupport.resolve(
                        asString(row.get("description")),
                        asString(row.get("name"))));
            }
        } catch (RuntimeException e) {
            log.warn("补商品名失败（商品名留空由前端回退，不影响其余列）: productCount={}", productIds.size(), e);
        }
        return result;
    }

    private String buildVectorEndpointUrl(
            ImageSearchServiceConfig config,
            String endpoint,
            List<Object> params
    ) {
        String base = buildVectorStatsBaseUrl(config);
        String normalizedEndpoint = endpoint.startsWith("/") ? endpoint : "/" + endpoint;
        return appendQuery(base + normalizedEndpoint, params);
    }

    private String buildVectorStatsBaseUrl(ImageSearchServiceConfig config) {
        String baseUrl = trimTrailingSlash(config.getBaseUrl());
        String path = config.getSearchProductsPath();
        if (!StringUtils.hasText(path)) {
            return baseUrl;
        }
        String normalized = path.startsWith("/") ? path : "/" + path;
        if (normalized.endsWith("/search/products")) {
            normalized = normalized.substring(0, normalized.length() - "/search/products".length());
        } else if (normalized.endsWith("/search")) {
            normalized = normalized.substring(0, normalized.length() - "/search".length());
        }
        return baseUrl + trimTrailingSlash(normalized);
    }

    private String appendQuery(String url, List<Object> params) {
        if (params == null || params.isEmpty()) {
            return url;
        }
        StringBuilder result = new StringBuilder(url);
        boolean first = !url.contains("?");
        for (int i = 0; i + 1 < params.size(); i += 2) {
            Object key = params.get(i);
            Object value = params.get(i + 1);
            if (key == null || value == null || !StringUtils.hasText(String.valueOf(value))) {
                continue;
            }
            result.append(first ? "?" : "&");
            first = false;
            result.append(encodeQuery(String.valueOf(key)))
                    .append("=")
                    .append(encodeQuery(String.valueOf(value)));
        }
        return result.toString();
    }

    private String encodeQuery(String value) {
        try {
            return URLEncoder.encode(value, StandardCharsets.UTF_8.name());
        } catch (Exception e) {
            throw new IllegalStateException("URL参数编码失败", e);
        }
    }

    private List<Object> remoteParams(Object... values) {
        List<Object> result = new ArrayList<Object>();
        if (values != null) {
            for (Object value : values) {
                result.add(value);
            }
        }
        return result;
    }

    private String trimTrailingSlash(String value) {
        if (value == null) {
            return "";
        }
        String result = value.trim();
        while (result.endsWith("/") && result.length() > 1) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }

    private String httpGet(String url, Integer timeoutMs) throws Exception {
        HttpURLConnection connection = openConnection(url, timeoutMs, "GET");
        int code = connection.getResponseCode();
        String body = readAll(code >= 200 && code < 300
                ? connection.getInputStream()
                : connection.getErrorStream());
        connection.disconnect();
        if (code < 200 || code >= 300) {
            throw new IllegalStateException("HTTP " + code + ": " + body);
        }
        return body;
    }

    private String httpPost(String url, Integer timeoutMs) throws Exception {
        HttpURLConnection connection = openConnection(url, timeoutMs, "POST");
        connection.setDoOutput(true);
        connection.setFixedLengthStreamingMode(0);
        connection.connect();
        int code = connection.getResponseCode();
        String body = readAll(code >= 200 && code < 300
                ? connection.getInputStream()
                : connection.getErrorStream());
        connection.disconnect();
        if (code < 200 || code >= 300) {
            throw new IllegalStateException("HTTP " + code + ": " + body);
        }
        return body;
    }

    private String httpPostJson(String url, String jsonBody, Integer timeoutMs) throws Exception {
        HttpURLConnection connection = openConnection(url, timeoutMs, "POST");
        byte[] payload = jsonBody == null ? new byte[0] : jsonBody.getBytes(StandardCharsets.UTF_8);
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        connection.setFixedLengthStreamingMode(payload.length);
        connection.connect();
        if (payload.length > 0) {
            try (java.io.OutputStream output = connection.getOutputStream()) {
                output.write(payload);
                output.flush();
            }
        }
        int code = connection.getResponseCode();
        String body = readAll(code >= 200 && code < 300
                ? connection.getInputStream()
                : connection.getErrorStream());
        connection.disconnect();
        if (code < 200 || code >= 300) {
            throw new IllegalStateException("HTTP " + code + ": " + body);
        }
        return body;
    }

    private HttpURLConnection openConnection(String url, Integer timeoutMs, String method) throws Exception {
        int timeout = timeoutMs == null || timeoutMs < 1000 ? 3000 : timeoutMs;
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(timeout);
        connection.setReadTimeout(timeout);
        applyManagementToken(connection);
        return connection;
    }

    private void applyManagementToken(HttpURLConnection connection) {
        if (connection != null && StringUtils.hasText(imageSearchClientConfig.getManagementToken())) {
            connection.setRequestProperty(
                    "X-Image-Search-Admin-Token",
                    imageSearchClientConfig.getManagementToken().trim()
            );
        }
    }

    private String readAll(InputStream inputStream) throws Exception {
        if (inputStream == null) {
            return "";
        }
        StringBuilder body = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(inputStream, StandardCharsets.UTF_8)
        )) {
            String line;
            while ((line = reader.readLine()) != null) {
                body.append(line);
            }
        }
        return body.toString();
    }
}
