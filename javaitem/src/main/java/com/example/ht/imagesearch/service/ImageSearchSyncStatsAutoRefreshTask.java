package com.example.ht.imagesearch.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * 搜图同步统计"自动刷新"轻任务（需求 9-1）。
 *
 * <p>由热更开关 {@code sync_stats_auto_refresh_enabled}（默认 false）与间隔
 * {@code sync_stats_auto_refresh_interval_ms}（默认 300000ms）驱动：
 * 开关为 true 时按热更间隔定时触发 {@link ImageSearchSyncStatsService#refresh}，
 * 向 Python {@code /stats/refresh?mode=incremental} 发起增量刷新。
 *
 * <p>默认关闭、保持现状：历史行为由 Python 侧自行周期刷新 search_stat 统计，
 * 本任务仅为管理端"开启 Java 侧自动定时刷新"提供接线，避免臆造 Python 侧逻辑；
 * 若将来确认 Python 已自周期刷新，管理端可保持该开关关闭即可。
 *
 * <p>失败不中断，按配置间隔重试；warn 限频 5 分钟一次，避免持续刷日志。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImageSearchSyncStatsAutoRefreshTask {

    /** 周期刷新模式：incremental 增量（手动全量请调用既有 POST /admin/image-search-services/sync/refresh?mode=stats） */
    private static final String REFRESH_MODE = "incremental";

    private static final long WARN_THROTTLE_MS = 5 * 60_000L;

    private final SyncHotConfigService syncHotConfigService;
    private final ImageSearchSyncStatsService syncStatsService;

    /** 下一轮自动刷新允许的最早时间戳 */
    private volatile long nextRunAtMillis = 0L;
    private volatile long lastWarnAtMillis = 0L;

    /** 心跳调度（固定 1s），实际触发按热更间隔节流，改库即时生效 */
    @Scheduled(fixedDelay = 1000)
    public void scheduledAutoRefreshTick() {
        if (!syncHotConfigService.isSyncStatsAutoRefreshEnabled()) {
            nextRunAtMillis = 0L;
            return;
        }
        long intervalMs = Math.max(10_000L, syncHotConfigService.getSyncStatsAutoRefreshIntervalMs());
        long now = System.currentTimeMillis();
        if (now < nextRunAtMillis) {
            return;
        }
        nextRunAtMillis = now + intervalMs;
        try {
            // serviceId=null 表示使用默认搜图服务配置；失败信息在异常中携带，勿刷屏
            syncStatsService.refresh(null, REFRESH_MODE);
        } catch (Exception e) {
            warnThrottled("搜图统计自动刷新失败，将按配置间隔重试: " + e.getMessage());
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
