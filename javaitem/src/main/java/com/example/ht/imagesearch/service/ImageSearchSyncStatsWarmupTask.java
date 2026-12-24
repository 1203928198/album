package com.example.ht.imagesearch.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * 管理端搜图统计缓存预热任务。
 *
 * <p>【2026-10-31 新增｜管理端 image-search-service 页面很慢】</p>
 *
 * <p><b>解决什么：</b>概览接口的"真取数"要对 ES 的 {@code search_stat}（实测 424 万文档）
 * 做 20 个实时聚合，冷查 5.8~7.3 秒；用户列表首页冷查 3.5~3.7 秒。虽然
 * {@code ImageSearchStatsSwrCache} 能把"第二次之后"的请求变成秒回，但<b>第一次打开页面</b>
 * 仍要等一次冷查。本任务在后台按固定间隔把最常用的两个组合（概览 total + 用户首页第 1 页）
 * 保持在新鲜期内，使运营打开页面时直接命中缓存。</p>
 *
 * <p><b>为什么不会拖垮 ES：</b></p>
 * <ul>
 *   <li>只触发<b>后台</b>异步重建（{@code ImageSearchSyncStatsService#warmupStatsCache}），
 *       调度线程立即返回，不会占住 Spring 的单线程调度器；</li>
 *   <li>缓存层用 Redis SETNX 单飞：上一轮还没跑完时本轮直接跳过，不会堆任务；</li>
 *   <li>默认间隔 60 秒（≈ 每次冷查 6 秒 → 占空比约 10%），可用
 *       {@code image-search.stats-cache.warmup-enabled=false} 一键关闭，
 *       或用 {@code image-search.stats-cache.warmup-interval-seconds} 调整。</li>
 * </ul>
 *
 * <p><b>与 {@link ImageSearchSyncStatsAutoRefreshTask} 的区别：</b>那个任务是让 Python 去刷新
 * {@code search_stat} 的滚动汇总（写侧）；本任务只是把"已经算好的统计"提前拉进缓存（读侧），
 * 不改变任何数据。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImageSearchSyncStatsWarmupTask {

    /** 预热开关：默认开启；若测试/生产 ES 压力敏感，可置 false 关闭（页面退化为"首次打开慢一次"）。 */
    @Value("${image-search.stats-cache.warmup-enabled:true}")
    private boolean warmupEnabled;

    /** 预热间隔（秒）：默认 60，与缓存新鲜期（30s）配合，保证随时有可用的新鲜缓存。 */
    @Value("${image-search.stats-cache.warmup-interval-seconds:60}")
    private long warmupIntervalSeconds;

    /** 启动后首个预热延迟（秒）：默认 10，避开应用启动瞬间的其它初始化任务争抢资源。 */
    @Value("${image-search.stats-cache.warmup-initial-delay-seconds:10}")
    private long warmupInitialDelaySeconds;

    /** 告警日志节流：预热失败不必每轮都刷日志。 */
    private static final long WARN_THROTTLE_MS = 5 * 60_000L;

    private final ImageSearchSyncStatsService syncStatsService;

    /** 下一次允许预热的时间戳（毫秒）；首次按"启动时间 + 初始延迟"计算。 */
    private volatile long nextRunAtMillis = 0L;
    private volatile long lastWarnAtMillis = 0L;

    /**
     * 心跳调度（固定 1 秒），实际预热按 {@code warmup-interval-seconds} 节流。
     *
     * <p>用 1 秒心跳 + 自算间隔，是为了让"改配置后无需重启"成为可能
     * （与项目里其它热更任务同一写法：{@code ImageSearchSyncStatsAutoRefreshTask}）。</p>
     */
    @Scheduled(fixedDelay = 1000)
    public void scheduledWarmupTick() {
        if (!warmupEnabled) {
            nextRunAtMillis = 0L;
            return;
        }
        long now = System.currentTimeMillis();
        if (nextRunAtMillis == 0L) {
            // 首次进入：按初始延迟排期（避免应用刚起来就与其它初始化任务抢资源）
            nextRunAtMillis = now + Math.max(0L, warmupInitialDelaySeconds) * 1000L;
            return;
        }
        if (now < nextRunAtMillis) {
            return;
        }
        // 先排下一轮再干活：即使本轮内部抛异常，也不会变成"每秒重试"
        nextRunAtMillis = now + Math.max(10L, warmupIntervalSeconds) * 1000L;
        try {
            syncStatsService.warmupStatsCache();
        } catch (Exception e) {
            warnThrottled("预热搜图统计缓存失败，将按间隔重试: " + e.getMessage());
        }
    }

    private void warnThrottled(String message) {
        long now = System.currentTimeMillis();
        if (now - lastWarnAtMillis < WARN_THROTTLE_MS) {
            return;
        }
        lastWarnAtMillis = now;
        log.warn(message);
    }
}
