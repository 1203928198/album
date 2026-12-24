package com.example.ht.imagesearch.service;

import com.example.ht.config.ImageSearchClientConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ImageSearchSyncTaskPublisherTest {

    private JdbcTemplate jdbcTemplate;
    private ImageSearchClientConfig config;
    private ImageSearchSyncTaskPublisher publisher;

    @BeforeEach
    void setUp() {
        jdbcTemplate = mock(JdbcTemplate.class);
        config = new ImageSearchClientConfig();
        config.setSyncTaskPublishEnabled(true);
        publisher = new ImageSearchSyncTaskPublisher(jdbcTemplate, config);
    }

    @Test
    void shouldCoalesceRepeatedIndexMutationsIntoOnePendingTask() {
        publisher.enqueueByProductIds(Arrays.asList(9L, 9L, null, 10L));

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object> firstArg = ArgumentCaptor.forClass(Object.class);
        ArgumentCaptor<Object> secondArg = ArgumentCaptor.forClass(Object.class);
        verify(jdbcTemplate).update(sqlCaptor.capture(), firstArg.capture(), secondArg.capture());

        String sql = sqlCaptor.getValue();
        assertTrue(sql.contains("CONCAT('index:', pdi.id)"));
        assertTrue(sql.contains("ON DUPLICATE KEY UPDATE"));
        assertTrue(sql.contains("event_version=image_search_sync_task.event_version+1"));
        assertTrue(sql.contains("THEN image_search_sync_task.lease_token ELSE NULL"));
        assertTrue(sql.contains("THEN 1 ELSE 0"));
        assertEquals(Arrays.asList(9L, 10L), Arrays.asList(firstArg.getValue(), secondArg.getValue()));
    }

    @Test
    void shouldNotTouchQueueWhenFeatureFlagIsDisabled() {
        config.setSyncTaskPublishEnabled(false);

        publisher.enqueueByProductIds(Collections.singletonList(9L));

        verify(jdbcTemplate, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void shouldResolveDocReferencesBeforePublishingStableIndexTasks() {
        publisher.enqueueByDocIds(Arrays.asList(6L, 6L, 7L));

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object> firstArg = ArgumentCaptor.forClass(Object.class);
        ArgumentCaptor<Object> secondArg = ArgumentCaptor.forClass(Object.class);
        verify(jdbcTemplate).update(sqlCaptor.capture(), firstArg.capture(), secondArg.capture());
        assertTrue(sqlCaptor.getValue().contains(
                "FROM sys_product_doc_index pdi JOIN sys_doc d ON d.id = pdi.doc_id WHERE pdi.doc_id IN (?,?)"),
                sqlCaptor.getValue());
        assertTrue(sqlCaptor.getValue().contains("ON DUPLICATE KEY UPDATE"));
        assertEquals(Arrays.asList(6L, 7L), Arrays.asList(firstArg.getValue(), secondArg.getValue()));
    }

    @Test
    void shouldResolveDocReferencesBeforePhysicalDelete() {
        publisher.enqueueBeforeDocDelete(Arrays.asList(6L, 6L, 7L));

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).update(sqlCaptor.capture(), org.mockito.ArgumentMatchers.eq(6L), org.mockito.ArgumentMatchers.eq(7L));
        assertTrue(sqlCaptor.getValue().contains(
                "FROM sys_product_doc_index pdi JOIN sys_doc d ON d.id = pdi.doc_id WHERE pdi.doc_id IN (?,?)"),
                sqlCaptor.getValue());
    }

    /**
     * 死任务不再被反复重新激活：两条 INSERT 的 SELECT 端必须做 {@code sys_doc} 存在性校验。
     *
     * <p>缺陷（2026-09-24 诊断）：doc 行已被物理删除而 {@code sys_product_doc_index} 行还在时，
     * 每次业务侧再触发发布都会把这条"永远跑不出结果"的任务从终态 reset 回 {@code status=0}
     * （{@code ON DUPLICATE KEY UPDATE} 的既有语义），worker 领了它只标记完成、不产向量 ——
     * 形成死任务被反复激活的活锁。</p>
     *
     * <p>口径与 Python 侧 {@code enqueue_pending_index_tasks} 一致：只做存在性 JOIN，
     * 不过滤 {@code d.deleted}（软删的 doc 仍要发布任务，让 worker 把图片摘出索引）。</p>
     *
     * <p>同时锁定"既有调用点行为不变"：{@code event_version} 自增、租约/重试的 CASE 分支
     * 与发布表名都不因为本次改动而变化。</p>
     */
    @Test
    void bothTaskInsertsGuardOnDocExistence() {
        publisher.enqueueByProductIds(Collections.singletonList(9L));
        publisher.enqueueByDocIds(Collections.singletonList(7L));

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate, org.mockito.Mockito.times(2)).update(sqlCaptor.capture(), any(Object.class));

        for (String sql : sqlCaptor.getAllValues()) {
            assertTrue(sql.contains("FROM sys_product_doc_index pdi JOIN sys_doc d ON d.id = pdi.doc_id"),
                    "SELECT 端必须 JOIN sys_doc 校验 doc 存在性: " + sql);
            // 存在性 JOIN 必须是 INNER JOIN（EXISTS 语义），不能退化成 LEFT JOIN。
            assertTrue(sql.contains("JOIN sys_doc d ON d.id = pdi.doc_id"), sql);
            assertTrue(!sql.contains("LEFT JOIN sys_doc"), sql);
            // 软删的 doc 仍要发布任务 -> 不得追加 d.deleted 过滤（与 Python 口径逐字一致）。
            assertTrue(!sql.contains("d.deleted"), sql);
            // event_version 语义与既有调用点行为不变。
            assertTrue(sql.contains("event_version=image_search_sync_task.event_version+1"), sql);
            assertTrue(sql.contains("ON DUPLICATE KEY UPDATE"), sql);
            assertTrue(sql.contains("status=CASE WHEN "), sql);
            // ⚠️ RHS 必须带表限定：JOIN sys_doc 之后 SELECT 端是多表，而 sys_doc 也有
            // status 列 —— 未限定的 status 会让整条语句报 ERROR 1052
            // (Column 'status' in field list is ambiguous)，发布器整体失效。
            assertTrue(!sql.contains("WHEN status=1 "), sql);
            assertTrue(sql.contains(
                    "WHEN image_search_sync_task.status=1 AND image_search_sync_task.lease_until IS NOT NULL"), sql);
        }
    }

    @Test
    void shouldPublishToIndependentEsProjectionQueueWhenEnabled() {
        config.setSyncTaskPublishEnabled(false);
        config.setElasticsearchProjectionEnabled(true);

        publisher.enqueueByProductIds(Arrays.asList(9L, 9L, 10L));

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object> operationCaptor = ArgumentCaptor.forClass(Object.class);
        ArgumentCaptor<Object> firstIdCaptor = ArgumentCaptor.forClass(Object.class);
        ArgumentCaptor<Object> secondIdCaptor = ArgumentCaptor.forClass(Object.class);
        verify(jdbcTemplate).update(
                sqlCaptor.capture(),
                operationCaptor.capture(),
                firstIdCaptor.capture(),
                secondIdCaptor.capture()
        );
        assertTrue(sqlCaptor.getValue().contains("INSERT INTO image_search_es_projection_task"));
        assertTrue(sqlCaptor.getValue().contains("event_version=image_search_es_projection_task.event_version+1"));
        assertEquals(
                Arrays.asList("UPSERT", 9L, 10L),
                Arrays.asList(operationCaptor.getValue(), firstIdCaptor.getValue(), secondIdCaptor.getValue())
        );
    }

    @Test
    void shouldNotRollbackBusinessMutationWhenEsProjectionQueueIsUnavailable() {
        config.setSyncTaskPublishEnabled(false);
        config.setElasticsearchProjectionEnabled(true);
        when(jdbcTemplate.update(contains("image_search_es_projection_task"), any(), any()))
                .thenThrow(new IllegalStateException("projection table unavailable"));

        assertDoesNotThrow(() -> publisher.enqueueByProductIds(Collections.singletonList(9L)));
    }

    /** 默认（生产）行为：表名不带后缀，与改动前的硬编码完全一致。 */
    @Test
    void shouldPublishIntoUnsuffixedTableByDefault() {
        config.validateFeatureFlags();

        publisher.enqueueByProductIds(Collections.singletonList(9L));

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).update(sqlCaptor.capture(), any(Object.class));
        assertTrue(sqlCaptor.getValue().startsWith("INSERT INTO image_search_sync_task("), sqlCaptor.getValue());
    }

    /**
     * P0：worker 侧用 IMAGE_SEARCH_TABLE_SUFFIX=_test 消费 image_search_sync_task_test，
     * Java 必须写同一张表，否则任务无人消费。
     */
    @Test
    void shouldPublishIntoTableWithConfiguredSuffix() {
        config.setTableSuffix("_test");
        config.validateFeatureFlags();

        publisher.enqueueByProductIds(Collections.singletonList(9L));
        publisher.enqueueByDocIds(Collections.singletonList(7L));

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate, org.mockito.Mockito.times(2)).update(sqlCaptor.capture(), any(Object.class));
        for (String sql : sqlCaptor.getAllValues()) {
            assertTrue(sql.startsWith("INSERT INTO image_search_sync_task_test("), sql);
            assertTrue(sql.contains("FROM sys_product_doc_index pdi"), sql);
        }
    }
}
