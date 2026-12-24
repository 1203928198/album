package com.example.ht.imagesearch.service.impl;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 「待处理」计数的回归测试（甲方 2026-09-30 反馈：待同步商品的待处理恒为 0，看起来"没统计"）。
 *
 * <p>旧口径 {@code 向量 − 已同步 − 失败} 把"还没有产出向量、{@code image_search_image_fact}
 * 里还没有行"的图片排除在外，而队列里绝大多数正是这种图片。于是同一行数据同时出现
 * "状态=待向量同步" 与 "待处理=0" 的自相矛盾。</p>
 */
class AdminSyncProductPendingImagesTest {

    @Test
    void countsCandidatesThatHaveNoFactRowYet() {
        // 线上实例：商品 1722519 有 16 张候选图、尚未产出任何向量（旧口径算出来是 0）
        assertEquals(16, AdminImageSearchSyncProductServiceImpl
                .resolvePendingImages(16, 0, 0, 0));
    }

    @Test
    void fullySyncedProductHasNothingPending() {
        assertEquals(0, AdminImageSearchSyncProductServiceImpl
                .resolvePendingImages(16, 16, 16, 0));
    }

    @Test
    void partialProgressCountsOnlyTheRemainder() {
        // 16 张候选：10 张成功、2 张失败 → 还剩 4 张没完成
        assertEquals(4, AdminImageSearchSyncProductServiceImpl
                .resolvePendingImages(16, 16, 10, 2));
    }

    @Test
    void allFailedHasNothingPending() {
        assertEquals(0, AdminImageSearchSyncProductServiceImpl
                .resolvePendingImages(5, 5, 0, 5));
    }

    @Test
    void neverReturnsNegativeNumbers() {
        // 历史遗留数据可能让"已完成"超过候选图，也必须夹到 0
        assertEquals(0, AdminImageSearchSyncProductServiceImpl
                .resolvePendingImages(1, 0, 3, 1));
        assertEquals(0, AdminImageSearchSyncProductServiceImpl
                .resolvePendingImages(2, 2, 2, 2));
    }

    @Test
    void usesVectorRowsWhenTheyExceedCandidates() {
        // 候选图 2 张但 fact 里有 5 行（重复/历史行）：以 5 为基数，1 张已同步 → 还剩 4 张
        assertEquals(4, AdminImageSearchSyncProductServiceImpl
                .resolvePendingImages(2, 5, 1, 0));
    }

    @Test
    void treatsUnavailableCountsAsZero() {
        assertEquals(0, AdminImageSearchSyncProductServiceImpl
                .resolvePendingImages(null, null, null, null));
        assertEquals(0, AdminImageSearchSyncProductServiceImpl
                .resolvePendingImages(null, null, 0, 0));
        assertEquals(7, AdminImageSearchSyncProductServiceImpl
                .resolvePendingImages(7, null, null, null));
    }

    /**
     * 本次修复的核心约束：状态机判「待向量同步(pending)」的商品，待处理**必须大于 0**。
     *
     * <p>用反射调用私有的 {@code resolveSyncState}，把"状态"和"计数"两个口径绑在同一个用例里 ——
     * 这正是甲方看到的矛盾（状态说待同步、待处理却是 0）的回归防线。</p>
     */
    @Test
    void pendingStateAlwaysHasANonZeroPendingCount() throws Exception {
        Method resolveState = AdminImageSearchSyncProductServiceImpl.class
                .getDeclaredMethod("resolveSyncState", Integer.class, Integer.class, Integer.class, Integer.class);
        resolveState.setAccessible(true);
        // 状态机不碰任何依赖，构造一个"只有方法本身可用"的实例即可（避免在测试里起 Spring/DB）
        AdminImageSearchSyncProductServiceImpl service =
                new AdminImageSearchSyncProductServiceImpl(null, null, null, null, null);

        Object state = resolveState.invoke(service, 16, 0, 0, 0);
        assertEquals("pending", state, "有候选图但没有任何 fact 行 → 待向量同步");
        assertTrue(AdminImageSearchSyncProductServiceImpl
                .resolvePendingImages(16, 0, 0, 0) > 0, "状态是待同步时待处理不得为 0");
        assertNotEquals(0, AdminImageSearchSyncProductServiceImpl
                .resolvePendingImages(16, 0, 0, 0));
    }
}
