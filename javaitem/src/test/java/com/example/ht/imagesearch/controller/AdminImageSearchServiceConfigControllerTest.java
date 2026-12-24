package com.example.ht.imagesearch.controller;

import com.example.ht.common.Result;
import com.example.ht.imagesearch.service.ImageSearchServiceConfigService;
import com.example.ht.imagesearch.service.ImageSearchSyncStatsService;
import com.example.ht.imagesearch.es.ImageSearchEsBackfillService;
import com.example.ht.security.PermissionService;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

class AdminImageSearchServiceConfigControllerTest {

    /**
     * 「待同步 fact 行没有任务行」的抽样接口（2026-09-30，甲方"下发任务未修复"的可观测口径）：
     * 正常转发 Python `/stats/seed-gap`，失败时沿用同一套稳定错误契约。
     */
    @Test
    void seedGapProxyDelegatesAndFailsWithTheStableErrorContract() {
        ImageSearchSyncStatsService stats = mock(ImageSearchSyncStatsService.class);
        // Java 8 没有 Map.of（该 API 是 Java 9+），原来写的 Map.of(...) 会让 test-compile
        // 直接失败、整个测试类从来没被编译过。用 HashMap 保持 JDK 8 可编译。
        Map<String, Object> seedGapPayload = new java.util.HashMap<>();
        seedGapPayload.put("missingTask", 49639);
        seedGapPayload.put("missingTaskRatio", 0.993);
        when(stats.seedGap(null, 2000)).thenReturn(seedGapPayload);
        when(stats.seedGap(null, 500)).thenThrow(new IllegalStateException("remote unavailable"));
        AdminImageSearchServiceConfigController controller = new AdminImageSearchServiceConfigController(
                mock(ImageSearchServiceConfigService.class),
                stats,
                mock(ImageSearchEsBackfillService.class),
                mock(PermissionService.class)
        );

        Result<Map<String, Object>> ok = controller.seedGap(null, 2000);
        assertEquals(true, ok.getSuccess());
        assertEquals(49639, ok.getData().get("missingTask"));

        Result<Map<String, Object>> failed = controller.seedGap(null, 500);
        assertFalse(failed.getSuccess());
        assertEquals(400, failed.getCode());
        assertEquals("获取下发缺口抽样失败: remote unavailable", failed.getMessage());
    }

    @Test
    void statsProxyFailuresUseOneStableErrorContract() {
        ImageSearchSyncStatsService stats = mock(ImageSearchSyncStatsService.class);
        when(stats.overview(null, "total", null, null)).thenThrow(new IllegalStateException("remote unavailable"));
        when(stats.userStats(null, 1, 20, null, null, "total", null, null)).thenThrow(new IllegalStateException("remote unavailable"));
        when(stats.imageItems(null, 1, 20, null, null, null, null, null, "total", null, null)).thenThrow(new IllegalStateException("remote unavailable"));
        AdminImageSearchServiceConfigController controller = new AdminImageSearchServiceConfigController(
                mock(ImageSearchServiceConfigService.class),
                stats,
                mock(ImageSearchEsBackfillService.class),
                mock(PermissionService.class)
        );

        for (Result<Map<String, Object>> result : new Result[]{
                controller.syncOverview(null, "total", null, null),
                controller.syncUsers(null, 1, 20, null, null, "total", null, null),
                controller.syncImages(null, 1, 20, null, null, null, null, null, "total", null, null)
        }) {
            assertFalse(result.getSuccess());
            assertEquals(400, result.getCode());
            assertEquals("获取统计失败: remote unavailable", result.getMessage());
        }
    }

    @Test
    void workerStatsProxyFailureUsesStableErrorContract() {        ImageSearchSyncStatsService stats = mock(ImageSearchSyncStatsService.class);
        when(stats.workerStats(null)).thenThrow(new IllegalStateException("remote unavailable"));
        AdminImageSearchServiceConfigController controller = new AdminImageSearchServiceConfigController(
                mock(ImageSearchServiceConfigService.class),
                stats,
                mock(ImageSearchEsBackfillService.class),
                mock(PermissionService.class)
        );

        Result<Map<String, Object>> result = controller.workerStats(null);

        assertFalse(result.getSuccess());
        assertEquals(400, result.getCode());
        assertEquals("获取 Worker 统计失败: remote unavailable", result.getMessage());
    }

    @Test
    void workerHistoryUsesRequestedHoursAndStableErrorContract() {
        ImageSearchSyncStatsService stats = mock(ImageSearchSyncStatsService.class);
        when(stats.workerHistory(null, 24)).thenReturn(java.util.Collections.singletonMap("hours", 24));
        when(stats.workerHistory(null, 25)).thenThrow(new IllegalStateException("remote unavailable"));
        AdminImageSearchServiceConfigController controller = new AdminImageSearchServiceConfigController(
                mock(ImageSearchServiceConfigService.class),
                stats,
                mock(ImageSearchEsBackfillService.class),
                mock(PermissionService.class)
        );

        Result<Map<String, Object>> success = controller.workerHistory(null, 24);
        Result<Map<String, Object>> failure = controller.workerHistory(null, 25);

        assertEquals(true, success.getSuccess());
        assertEquals(24, success.getData().get("hours"));
        assertFalse(failure.getSuccess());
        assertEquals(400, failure.getCode());
        assertEquals("获取 Worker 历史失败: remote unavailable", failure.getMessage());
        verify(stats).workerHistory(null, 24);
        verify(stats).workerHistory(null, 25);
    }

    @Test
    void legacyFullRebuildRoutesRemainExplicitlyDisabled() {
        PermissionService permissionService = mock(PermissionService.class);
        AdminImageSearchServiceConfigController controller = new AdminImageSearchServiceConfigController(
                mock(ImageSearchServiceConfigService.class),
                mock(ImageSearchSyncStatsService.class),
                mock(ImageSearchEsBackfillService.class),
                permissionService
        );

        Result<Map<String, Object>> start = controller.rebuildFactsDisabled();
        Result<Map<String, Object>> status = controller.rebuildFactsStatusDisabled("legacy-job");

        assertFalse(start.getSuccess());
        assertFalse(status.getSuccess());
        assertEquals(410, start.getCode());
        assertEquals(410, status.getCode());
        verify(permissionService, org.mockito.Mockito.times(2)).requireAdmin(null);
    }
}
