package com.example.ht.service.impl;

import com.example.ht.dto.DashboardStatisticsDTO;
import com.example.ht.mapper.DashboardStatisticsMapper;
import com.example.ht.service.DashboardStatisticsService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

/**
 * 首页统计服务实现类
 * 聚合多个数据源，生成首页统计数据
 *
 * <p>性能优化：<ul>
 *   <li>短 TTL（60s）内存缓存：避免每次打开首页都重复执行多条大表聚合；</li>
 *   <li>指标并行查询（固定 6 线程守护池）：首次缓存缺失时降低首屏等待；</li>
 *   <li>safeGet* 保留（个别指标异常不致整体失败），但异常不再静默吞掉——记日志。</li>
 * </ul>
 *
 * @author ht
 * @since 2025-01-01
 */
@Slf4j
@Service
public class DashboardStatisticsServiceImpl implements DashboardStatisticsService {

    /** 首页统计缓存 TTL：60 秒 */
    private static final long CACHE_TTL_MILLIS = 60_000L;

    /** 指标并行查询线程池（守护线程，避免阻塞应用关闭） */
    private static final ExecutorService STATS_POOL = Executors.newFixedThreadPool(6, r -> {
        Thread t = new Thread(r, "dashboard-stats-pool");
        t.setDaemon(true);
        return t;
    });

    @Autowired
    private DashboardStatisticsMapper dashboardStatisticsMapper;

    /** 简单内存缓存条目 */
    private static final class CacheEntry {
        final long timestamp = System.currentTimeMillis();
        final DashboardStatisticsDTO dto;

        CacheEntry(DashboardStatisticsDTO dto) {
            this.dto = dto;
        }

        boolean fresh() {
            return System.currentTimeMillis() - timestamp < CACHE_TTL_MILLIS;
        }
    }

    private volatile CacheEntry cacheEntry;

    /**
     * 获取首页统计数据（60s 缓存 + 并行查询）
     *
     * @return 首页统计数据DTO
     */
    @Override
    public DashboardStatisticsDTO getDashboardStatistics() {
        CacheEntry entry = cacheEntry;
        if (entry != null && entry.fresh()) {
            return entry.dto;
        }
        synchronized (this) {
            entry = cacheEntry;
            if (entry != null && entry.fresh()) {
                return entry.dto;
            }
            DashboardStatisticsDTO dto = computeStatistics();
            cacheEntry = new CacheEntry(dto);
            return dto;
        }
    }

    /**
     * 并行执行全部指标查询并组装 DTO
     */
    private DashboardStatisticsDTO computeStatistics() {
        try {
            // 今日时间范围
            LocalDateTime todayStart = LocalDateTime.of(LocalDate.now(), LocalTime.MIN);
            LocalDateTime todayEnd = LocalDateTime.of(LocalDate.now(), LocalTime.MAX);

            // 先全部提交到线程池，再统一 join，实现真正的并行
            CompletableFuture<BigDecimal> totalSalesF = submit(() -> safeGetBigDecimal(dashboardStatisticsMapper::selectTotalSales));
            CompletableFuture<Long> totalOrdersF = submit(() -> safeGetLong(dashboardStatisticsMapper::selectTotalOrders));
            CompletableFuture<BigDecimal> todaySalesF = submit(() -> safeGetBigDecimal(() -> dashboardStatisticsMapper.selectTodaySales(todayStart, todayEnd)));
            CompletableFuture<BigDecimal> avgOrderValueF = submit(() -> safeGetBigDecimal(dashboardStatisticsMapper::selectAvgOrderValue));
            CompletableFuture<Long> totalUsersF = submit(() -> safeGetLong(dashboardStatisticsMapper::selectTotalUsers));
            CompletableFuture<Long> newTransactedUsersF = submit(() -> safeGetLong(dashboardStatisticsMapper::selectNewTransactedUsers));
            CompletableFuture<Long> visitUsersF = submit(() -> safeGetLong(dashboardStatisticsMapper::selectVisitUsers));
            CompletableFuture<Long> visitCountF = submit(() -> safeGetLong(dashboardStatisticsMapper::selectVisitCount));
            CompletableFuture<Long> shareCountF = submit(() -> safeGetLong(dashboardStatisticsMapper::selectShareCount));
            CompletableFuture<BigDecimal> selfWithdrawF = submit(() -> safeGetBigDecimal(dashboardStatisticsMapper::selectSelfWithdrawAmount));
            CompletableFuture<BigDecimal> selfSettledF = submit(() -> safeGetBigDecimal(dashboardStatisticsMapper::selectSelfSettledAmount));
            CompletableFuture<BigDecimal> commissionWithdrawF = submit(() -> safeGetBigDecimal(dashboardStatisticsMapper::selectCommissionWithdrawAmount));
            CompletableFuture<BigDecimal> commissionSettledF = submit(() -> safeGetBigDecimal(dashboardStatisticsMapper::selectCommissionSettledAmount));
            CompletableFuture<Long> complaintCountF = submit(() -> safeGetLong(dashboardStatisticsMapper::selectComplaintCount));
            CompletableFuture<Long> judgedComplaintCountF = submit(() -> safeGetLong(dashboardStatisticsMapper::selectJudgedComplaintCount));

            DashboardStatisticsDTO statistics = DashboardStatisticsDTO.builder()
                    .totalSales(totalSalesF.join())
                    .totalOrders(totalOrdersF.join())
                    .todaySales(todaySalesF.join())
                    .avgOrderValue(avgOrderValueF.join())
                    .totalUsers(totalUsersF.join())
                    .newTransactedUsers(newTransactedUsersF.join())
                    .visitUsers(visitUsersF.join())
                    .visitCount(visitCountF.join())
                    .shareCount(shareCountF.join())
                    .selfWithdrawAmount(selfWithdrawF.join())
                    .selfSettledAmount(selfSettledF.join())
                    .commissionWithdrawAmount(commissionWithdrawF.join())
                    .commissionSettledAmount(commissionSettledF.join())
                    .complaintCount(complaintCountF.join())
                    .judgedComplaintCount(judgedComplaintCountF.join())
                    .build();

            log.info("首页统计数据获取成功：总销售额={}, 总订单数={}, 总用户数={}",
                    statistics.getTotalSales(),
                    statistics.getTotalOrders(),
                    statistics.getTotalUsers());
            return statistics;

        } catch (Exception e) {
            log.error("获取首页统计数据失败", e);
            return getDefaultStatistics();
        }
    }

    private <T> CompletableFuture<T> submit(Supplier<T> task) {
        return CompletableFuture.supplyAsync(task, STATS_POOL);
    }

    @Override
    public Long getVisitCountByType(Integer visitType, LocalDate statDate) {
        return safeGetLong(() -> dashboardStatisticsMapper.selectVisitCountByType(visitType, statDate));
    }

    /**
     * 安全获取BigDecimal值，异常时返回0
     *
     * @param supplier 数据提供者
     * @return BigDecimal值，异常时返回0
     */
    private BigDecimal safeGetBigDecimal(Supplier<BigDecimal> supplier) {
        try {
            BigDecimal result = supplier.get();
            return result != null ? result : BigDecimal.ZERO;
        } catch (Exception e) {
            log.warn("统计查询异常，返回默认值0: {}", e.getMessage());
            return BigDecimal.ZERO;
        }
    }

    /**
     * 安全获取Long值，异常时返回0
     *
     * @param supplier 数据提供者
     * @return Long值，异常时返回0
     */
    private Long safeGetLong(Supplier<Long> supplier) {
        try {
            Long result = supplier.get();
            return result != null ? result : 0L;
        } catch (Exception e) {
            log.warn("统计查询异常，返回默认值0: {}", e.getMessage());
            return 0L;
        }
    }

    /**
     * 获取默认统计数据（所有值为0）
     * 用于异常情况下的降级处理
     *
     * @return 默认统计数据
     */
    private DashboardStatisticsDTO getDefaultStatistics() {
        return DashboardStatisticsDTO.builder()
                .totalSales(BigDecimal.ZERO)
                .totalOrders(0L)
                .totalUsers(0L)
                .todaySales(BigDecimal.ZERO)
                .newTransactedUsers(0L)
                .visitUsers(0L)
                .visitCount(0L)
                .shareCount(0L)
                .avgOrderValue(BigDecimal.ZERO)
                .selfWithdrawAmount(BigDecimal.ZERO)
                .selfSettledAmount(BigDecimal.ZERO)
                .commissionWithdrawAmount(BigDecimal.ZERO)
                .commissionSettledAmount(BigDecimal.ZERO)
                .complaintCount(0L)
                .judgedComplaintCount(0L)
                .build();
    }
}
