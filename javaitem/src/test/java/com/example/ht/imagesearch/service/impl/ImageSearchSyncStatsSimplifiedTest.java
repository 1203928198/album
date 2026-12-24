package com.example.ht.imagesearch.service.impl;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 管理端「同步状态」页 12 项简易统计的口径测试。
 *
 * <p>甲方需求原文：「统计简易优化 总待同步 已同步 同步失败 一键转存待同步 批量转存待同步
 * 自动转存 搬家待同步 总用户 已完成用户 剩余用户 进度 最后同步时间；修正全部统计项数据」。</p>
 *
 * <p>本测试锁三件事，都是「页面看起来不对」的真实来源：</p>
 * <ol>
 *   <li><b>进度口径</b>：必须是用户完成率（已完成用户/总用户），不能是上游图片级
 *       {@code progressPercent}，否则会出现「剩余用户 0、进度 87%」；</li>
 *   <li><b>用户三项自洽</b>：上游 cardinality 与 filter 两次聚合在投影延迟时会给出
 *       「总用户 100 / 已完成 90 / 剩余 12」，页面必须按已完成重算剩余；</li>
 *   <li><b>取不到 ≠ 0</b>：旧镜像不返回 {@code transferPendingStats} 时补
 *       {@code available=false} 空壳，前端显示 {@code -}，不能把「取不到」渲染成「待同步 0 张」。</li>
 * </ol>
 */
class ImageSearchSyncStatsSimplifiedTest {

    @Test
    void progressIsUserCompletionRateAndUserTotalsStayConsistent() {
        Map<String, Object> overview = new LinkedHashMap<String, Object>();
        overview.put("pendingImages", 548000L);
        overview.put("successImages", 6200000L);
        overview.put("failedImages", 1200L);
        overview.put("totalUsers", 100L);
        overview.put("completedUsers", 90L);
        // 上游投影延迟时的真实形态：剩余用户是另一路聚合算出来的 12
        overview.put("remainingUsers", 12L);
        // 上游图片级进度：故意给一个和用户完成率不同的值
        overview.put("progressPercent", 87.5d);

        ImageSearchSyncStatsServiceImpl.applySimplifiedStats(overview);

        assertEquals(100L, overview.get("totalUsers"));
        assertEquals(90L, overview.get("completedUsers"));
        // 以「已完成」为锚点重算，页面不会再出现 90 + 12 != 100
        assertEquals(10L, overview.get("remainingUsers"));
        // 用户完成率 90/100，而不是图片级 87.5
        assertEquals(90.0d, overview.get("userProgressPercent"));
        // 上游字段原样保留，其他页面继续用
        assertEquals(87.5d, overview.get("progressPercent"));
    }

    @Test
    void emptyInstallationReportsFullProgressInsteadOfNaN() {
        Map<String, Object> overview = new LinkedHashMap<String, Object>();
        overview.put("totalUsers", 0L);
        overview.put("completedUsers", 0L);
        overview.put("remainingUsers", 0L);

        ImageSearchSyncStatsServiceImpl.applySimplifiedStats(overview);

        assertEquals(100.0d, overview.get("userProgressPercent"));
        assertEquals(0L, overview.get("remainingUsers"));
    }

    @Test
    void missingUpstreamUserStatsStayNullInsteadOfFakeZero() {
        Map<String, Object> overview = new LinkedHashMap<String, Object>();
        overview.put("pendingImages", 10L);

        ImageSearchSyncStatsServiceImpl.applySimplifiedStats(overview);

        // 总用户取不到时不能编造 0% 或 100%
        assertNull(overview.get("userProgressPercent"));
    }

    @Test
    void negativeCountsAreClampedAndCompletedNeverExceedsTotal() {
        Map<String, Object> overview = new LinkedHashMap<String, Object>();
        overview.put("pendingImages", -5L);
        overview.put("successImages", "-1");
        overview.put("failedImages", null);
        overview.put("totalUsers", 3L);
        // 上游异常：已完成用户大于总用户
        overview.put("completedUsers", 5L);

        ImageSearchSyncStatsServiceImpl.applySimplifiedStats(overview);

        assertEquals(0L, overview.get("pendingImages"));
        assertEquals(0L, overview.get("successImages"));
        assertEquals(0L, overview.get("failedImages"));
        assertEquals(3L, overview.get("completedUsers"));
        assertEquals(0L, overview.get("remainingUsers"));
        assertEquals(100.0d, overview.get("userProgressPercent"));
    }

    @Test
    void keepsPerSourcePendingStatsWhenUpstreamProvidesThem() {
        Map<String, Object> overview = new LinkedHashMap<String, Object>();
        Map<String, Object> pending = new LinkedHashMap<String, Object>();
        pending.put("available", Boolean.TRUE);
        pending.put("oneClickPendingImages", 11L);
        pending.put("batchPendingImages", 22L);
        pending.put("autoPendingImages", 33L);
        pending.put("movePendingImages", 44L);
        overview.put("transferPendingStats", pending);

        ImageSearchSyncStatsServiceImpl.applySimplifiedStats(overview);

        Map<?, ?> kept = (Map<?, ?>) overview.get("transferPendingStats");
        assertEquals(Boolean.TRUE, kept.get("available"));
        assertEquals(11L, kept.get("oneClickPendingImages"));
        assertEquals(44L, kept.get("movePendingImages"));
    }

    @Test
    void marksPerSourcePendingUnavailableWhenUpstreamImageIsOld() {
        Map<String, Object> overview = new LinkedHashMap<String, Object>();

        ImageSearchSyncStatsServiceImpl.applySimplifiedStats(overview);

        Map<?, ?> placeholder = (Map<?, ?>) overview.get("transferPendingStats");
        assertTrue(placeholder != null);
        assertFalse((Boolean) placeholder.get("available"));
        assertEquals("upstream_missing", placeholder.get("source"));
    }
}
