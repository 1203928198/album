package com.example.ht.user.controller;

import com.example.ht.common.Result;
import com.example.ht.product.service.ProductCategoryEsService;
import com.example.ht.product.service.ProductEsService;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.shopstat.es.ShopStatViewElasticsearchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.PreDestroy;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 店铺数据统计控制器（小程序端「我的 → 其他 → 店铺统计」）。
 *
 * <p><b>口径：全部为「当前登录用户本人」视角</b>，不是全站数据。用户身份取自
 * {@link SecurityUserUtil#currentUserIdOrNull()}，接口不接受 userId 入参，天然无越权风险。</p>
 *
 * <p><b>数据来源：全部读 ES，不查 MySQL</b>
 * <ul>
 *   <li>聚合统计（今日上新 / 全部数量 / 人气值 / 人气基数 / 今日动态 / 我的粉丝）来自
 *       ES 预聚合索引 {@code shop_stat_view}（{@code _id = userId} 单点直查）；</li>
 *   <li>商品总数 / 全部未删除商品数、新品 / 更新数、分类商品数来自 ES {@code products}；</li>
 *   <li>分类名来自 ES {@code product_category}。</li>
 * </ul>
 * </p>
 *
 * <p><b>无降级</b>：ES 查无 / 未启用 / 故障 / 超时时，对应部分一律标记为不可用
 * （{@code shopStatAvailable=false} / {@code productEsAvailable=false} / {@code categoryAvailable=false}），
 * 由前端把相关数字显示为「-」或在卡片内提示，<b>不回查 MySQL</b>。接口始终返回 {@code degraded=false}。</p>
 *
 * <p>接口全部只读，不写任何数据，也不触发任何同步。</p>
 *
 * @author ht
 * @since 2026-09-19
 */
@Slf4j
@RestController
@RequestMapping("/user/seller/shop-stats")
@RequiredArgsConstructor
@Tag(name = "店铺数据统计", description = "小程序端「我的 → 店铺统计」只读统计（登录用户本人视角）")
public class ShopDataStatsController {

    /**
     * 概览缓存有效期：10 秒。过期后先返回旧值，后台异步刷新（stale-while-revalidate）。
     *
     * <p>从 60 秒调小的原因：统计各指标已由 shop_stat / user_follow 的 Canal binlog 链路
     * 秒级同步到 ES，缓存只需削掉页面高频刷新的尖峰，不应再让用户等 1 分钟才看到变化。</p>
     *
     * <p>需要「即时」的场景（小程序下拉刷新 / 手动刷新）用 {@code refresh=true} 跳过本缓存
     * 同步重建，见 {@link #rebuildOverview(Long)}。</p>
     */
    private static final long CACHE_TTL_MILLIS = 10_000L;
    /** 分类列表最多返回条数（Top5）。 */
    private static final int CATEGORY_LIMIT = 5;
    /** 新品 / 更新的 6 个统计窗口 key。 */
    private static final String[] FRESHNESS_KEYS = {
            "newToday", "new7d", "new30d", "updatedToday", "updated7d", "updated30d"
    };

    private final ShopStatViewElasticsearchService shopStatViewEsService;
    private final ProductEsService productEsService;
    private final ProductCategoryEsService productCategoryEsService;

    /** 概览缓存：key=userId。 */
    private final ConcurrentHashMap<Long, CacheEntry> overviewCache = new ConcurrentHashMap<>();
    /** 单飞标记：同一个用户同一时刻只允许一个后台刷新任务，防止缓存击穿。 */
    private final ConcurrentHashMap<Long, AtomicBoolean> refreshing = new ConcurrentHashMap<>();
    /** 后台刷新执行器（守护线程，随应用关闭）。 */
    private final ExecutorService refreshExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "shop-data-stats-refresh");
        t.setDaemon(true);
        return t;
    });

    @PreDestroy
    public void shutdown() {
        refreshExecutor.shutdownNow();
    }

    /**
     * 店铺统计概览：聚合统计 + 新品/更新 + 人气检查 + 分类商品数。
     *
     * @param refresh true=跳过错峰缓存、同步重建（小程序下拉刷新 / 手动刷新使用）
     */
    @GetMapping("/overview")
    @Operation(summary = "店铺统计概览（登录用户本人）",
            description = "返回 ES 聚合统计（上新/一共/人气）、新品与更新商品数、粉丝数、分类商品数。"
                    + "ES 未就绪时 esAvailable=false，前端应将相关数字显示为「-」而不是 0。"
                    + "refresh=true 时跳过错峰缓存并同步重建。")
    public Result<Map<String, Object>> overview(
            @RequestParam(value = "refresh", required = false, defaultValue = "false") boolean refresh) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        try {
            if (refresh) {
                return Result.success(rebuildOverview(userId));
            }
            return Result.success(getOverview(userId));
        } catch (Exception e) {
            log.error("[shop-data-stats] 概览查询失败, userId={}, refresh={}", userId, refresh, e);
            return Result.error(500, "获取统计数据失败");
        }
    }

    /**
     * 强制重建概览并回写缓存（{@code refresh=true} 入口）。
     *
     * <p>与 {@link #getOverview(Long)} 的区别：不走 stale-while-revalidate，直接同步重建。
     * 后台已有 10 秒缓存，若刷新时仍先返回旧值再异步刷新，用户下拉一次看到的还是旧数字、
     * 需要再刷一次才能看到最新——秒级同步会在页面上被完全掩盖。</p>
     *
     * <p>并发取舍：此处不加单飞锁，极端并发（同一用户同时多个刷新请求）会重复构建。
     * 构建成本 = 1 次 ES 单点查询 + 商品总数/新品聚合 + 分类聚合（+ 降级时的小表索引查询），
     * 且刷新是低频的用户主动动作，因此不引入额外锁复杂度。</p>
     */
    private Map<String, Object> rebuildOverview(Long userId) {
        Map<String, Object> fresh = buildOverview(userId);
        overviewCache.put(userId, new CacheEntry(fresh, System.currentTimeMillis() + CACHE_TTL_MILLIS));
        return fresh;
    }

    // ==================== 概览：缓存 + 单飞 ====================

    private Map<String, Object> getOverview(Long userId) {
        long now = System.currentTimeMillis();
        CacheEntry entry = overviewCache.get(userId);
        if (entry != null) {
            if (entry.isFresh(now)) {
                return entry.data;
            }
            // 过期：先返回旧值，后台单线程刷新（stale-while-revalidate）
            triggerRefresh(userId);
            return entry.data;
        }
        Map<String, Object> data = buildOverview(userId);
        overviewCache.put(userId, new CacheEntry(data, now + CACHE_TTL_MILLIS));
        return data;
    }

    private void triggerRefresh(Long userId) {
        AtomicBoolean lock = refreshing.computeIfAbsent(userId, k -> new AtomicBoolean(false));
        if (!lock.compareAndSet(false, true)) {
            return;
        }
        try {
            refreshExecutor.submit(() -> {
                try {
                    Map<String, Object> fresh = buildOverview(userId);
                    overviewCache.put(userId, new CacheEntry(fresh, System.currentTimeMillis() + CACHE_TTL_MILLIS));
                } catch (Exception e) {
                    log.warn("[shop-data-stats] 后台刷新概览失败, userId={}", userId, e);
                } finally {
                    refreshing.remove(userId);
                }
            });
        } catch (Exception e) {
            // 执行器已关闭等异常：立即释放单飞标记，避免该用户后续永远走旧值
            refreshing.remove(userId);
            log.warn("[shop-data-stats] 提交后台刷新失败, userId={}", userId, e);
        }
    }

    // ==================== 概览：组装 ====================

    private Map<String, Object> buildOverview(Long userId) {
        Map<String, Object> data = new LinkedHashMap<>();
        List<String> warnings = new ArrayList<>();
        data.put("userId", userId);

        // ==================== 1）店铺概览 5 项 + 我的粉丝 ====================
        // 只读 ES（shop_stat_view 单点直查）；未命中（查无 / 故障 / 超时 / 索引不存在）
        // 一律视为不可用，不降级查 MySQL，前端将相关数字显示为「-」。
        ShopStatViewElasticsearchService.ShopStatRead read = shopStatViewEsService.getUserStatWithStatus(userId);
        Map<String, Object> stat = read.getData() == null ? new LinkedHashMap<>() : read.getData();
        long newProductNum = toLong(stat.get("newProductNum"));
        long productTotal = toLong(stat.get("productTotal"));
        long dynamicNum = toLong(stat.get("dynamicNum"));
        long popularity = toLong(stat.get("popularity"));
        long popularityBase = toLong(stat.get("popularityBase"));
        long fansCount = toLong(stat.get("fansCount"));
        boolean shopStatAvailable = read.isHit();

        // ==================== 2）商品总数（上架） ====================
        Long esProductTotal = productEsService.countMyProductsExact(userId);
        long productTotalEs = esProductTotal == null ? 0L : esProductTotal;

        // ==================== 3）新品 / 更新（6 个窗口） ====================
        Map<String, Long> freshness = productEsService.countNewAndUpdated(userId);
        boolean freshnessAvailable = freshness != null;
        if (!freshnessAvailable) {
            freshness = emptyFreshness();
        }

        // ==================== 4）分类商品数 ====================
        Map<Long, Long> categoryCountMap = productEsService.countProductsByCategoryIdTerms(userId);
        boolean categoryAvailable = categoryCountMap != null;
        if (!categoryAvailable) {
            // 卡片由前端按 categoryAvailable=false 显示「暂不可用」，不降级查库
            categoryCountMap = Collections.emptyMap();
        }

        // ==================== 可用性判定（只反映 ES 数据是否可取到） ====================
        boolean productEsAvailable = esProductTotal != null && freshnessAvailable;
        boolean esAvailable = shopStatAvailable || productEsAvailable;

        if (!shopStatAvailable) {
            warnings.add("统计数据暂不可用，请稍后下拉刷新");
        }
        if (!productEsAvailable) {
            warnings.add("商品数据暂不可用，请稍后下拉刷新");
        }

        // ==================== 全部数量：ES 商品索引（createUserId + deleted=0） ====================
        // 原为直查 MySQL sys_product（esSyncStatsMapper.countProductsByUser），现改为只读 ES，口径一致（含下架，排除已删除）。
        Long esProductTotalAll = productEsService.countMyProductsAllStatusExact(userId);
        long productTotalAll = esProductTotalAll == null ? 0L : esProductTotalAll;

        Map<String, Object> overview = new LinkedHashMap<>();
        overview.put("newProductNum", newProductNum);
        overview.put("productTotal", productTotal);
        overview.put("productTotalAll", productTotalAll);
        overview.put("productTotalEs", productTotalEs);
        overview.put("dynamicNum", dynamicNum);
        overview.put("popularity", popularity);
        overview.put("popularityBase", popularityBase);
        overview.put("displayPopularity", popularity + popularityBase);
        overview.put("fansCount", fansCount);

        // ==================== 5）分类分布（Top5 + 未归类） ====================
        List<Map<String, Object>> categories = new ArrayList<>();
        int nameMissing = 0;
        if (categoryAvailable) {
            Map<Long, String> categoryNames = productCategoryEsService.getCategoryNamesByIds(categoryCountMap.keySet());
            // 「未归类」的分母必须是「全部已归类商品数」，不能只累加 Top N ——
            // 否则 Top N 之外的已归类商品会被错误算进「未归类」（N 越小偏差越大）
            long classifiedTotal = 0L;
            for (Long count : categoryCountMap.values()) {
                classifiedTotal += count == null ? 0L : count;
            }
            for (Map.Entry<Long, Long> e : categoryCountMap.entrySet()) {
                if (!categoryNames.containsKey(e.getKey())) {
                    nameMissing++;
                }
                if (categories.size() >= CATEGORY_LIMIT) {
                    continue;
                }
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", e.getKey());
                item.put("name", categoryNameOf(categoryNames, e.getKey()));
                item.put("productCount", e.getValue());
                categories.add(item);
            }
            if (nameMissing > 0) {
                warnings.add("有 " + nameMissing + " 个分类暂无法获取名称（分类可能已被删除）");
            }
            // 未归类：ES 实测总数 - 已归类总数（可能为负，按 0 处理）
            long unclassified = Math.max(productTotalEs - classifiedTotal, 0L);
            if (unclassified > 0 && categories.size() < CATEGORY_LIMIT) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", 0L);
                item.put("name", "未归类");
                item.put("productCount", unclassified);
                categories.add(item);
            }
        }

        data.put("esAvailable", esAvailable);
        data.put("shopStatAvailable", shopStatAvailable);
        data.put("productEsAvailable", productEsAvailable);
        data.put("categoryAvailable", categoryAvailable);
        data.put("degraded", false);
        data.put("syncTime", LocalDateTime.now().toString());
        data.put("overview", overview);
        data.put("freshness", freshness);
        data.put("categories", categories);
        data.put("warnings", warnings);

        // 注意：日志中的「全部数量 = newProductNum、今日上新 = dynamicNum」与首页 /user/statistics 保持同一映射
        log.info("[shop-data-stats] overview userId={} esAvailable={} shopStatAvailable={} productEsAvailable={} 全部数量={} 今日上新={} 商品总数(预聚合/实测)={}/{} 新品(今日/7d/30d)={}/{}/{} 更新(今日/7d/30d)={}/{}/{} 粉丝={} 分类可用={} 分类名缺失={}",
                userId, esAvailable, shopStatAvailable, productEsAvailable, newProductNum, dynamicNum, productTotal, productTotalEs,
                freshness.get("newToday"), freshness.get("new7d"), freshness.get("new30d"),
                freshness.get("updatedToday"), freshness.get("updated7d"), freshness.get("updated30d"),
                fansCount, categoryAvailable, nameMissing);
        return data;
    }

    private Map<String, Long> emptyFreshness() {
        Map<String, Long> result = new LinkedHashMap<>();
        for (String key : FRESHNESS_KEYS) {
            result.put(key, 0L);
        }
        return result;
    }

    /**
     * 分类名兜底：ES 分类索引里查不到名称时（索引未同步 / 分类已删除）给出可读的占位名。
     *
     * <p>页面上不暴露内部 ID（对店铺用户无意义），缺失数量已在 warnings 中提示，排障看后端日志。</p>
     */
    private String categoryNameOf(Map<Long, String> categoryNames, Long categoryId) {
        if (categoryId == null) {
            return null;
        }
        String name = categoryNames == null ? null : categoryNames.get(categoryId);
        return (name == null || name.trim().isEmpty()) ? "未命名分类" : name;
    }

    private long toLong(Object value) {
        if (value == null) {
            return 0L;
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (Exception e) {
            return 0L;
        }
    }

    /** 概览缓存条目。 */
    private static class CacheEntry {
        private final Map<String, Object> data;
        private final long expireAt;

        private CacheEntry(Map<String, Object> data, long expireAt) {
            this.data = data;
            this.expireAt = expireAt;
        }

        private boolean isFresh(long now) {
            return now < expireAt;
        }
    }
}
