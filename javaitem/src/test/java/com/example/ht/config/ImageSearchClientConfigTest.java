package com.example.ht.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ImageSearchClientConfigTest {

    @Test
    void disabledFeaturesAreValidByDefault() {
        assertDoesNotThrow(new ImageSearchClientConfig()::validateFeatureFlags);
    }

    @Test
    void esClientUsesPooledAndConcurrentDefaults() {
        ImageSearchClientConfig config = new ImageSearchClientConfig();

        assertEquals(16, config.getElasticsearchConnectionPoolSize());
        assertEquals(60, config.getElasticsearchKeepAliveSeconds());
        assertEquals(64, config.getElasticsearchMaxRequests());
        assertEquals(16, config.getElasticsearchMaxRequestsPerHost());
    }

    @Test
    void pythonApiClientUsesIndependentPooledDefaults() {
        ImageSearchClientConfig config = new ImageSearchClientConfig();

        assertEquals(1500, config.getHttpConnectTimeoutMs());
        assertEquals(6000, config.getHttpReadTimeoutMs());
        assertEquals(6000, config.getHttpWriteTimeoutMs());
        // 2026-09-23 需求8：总超时默认值 10000 → 8000（与前端遮罩上限 8s 对齐）。
        // 运行期真正说了算的是 DB image_search_service_config.timeout_ms（见 ImageSearchRestTemplateProvider）。
        assertEquals(8000, config.getHttpCallTimeoutMs());
        assertEquals(16, config.getHttpConnectionPoolSize());
        assertEquals(90, config.getHttpKeepAliveSeconds());
        assertEquals(64, config.getHttpMaxRequests());
        assertEquals(16, config.getHttpMaxRequestsPerHost());
    }

    @Test
    void canonicalSearchRequiresSyncTaskPublishing() {
        ImageSearchClientConfig config = new ImageSearchClientConfig();
        // syncTaskPublishEnabled 默认已改为 true（06966519），本用例验证"关掉发布后不许开 canonical"。
        config.setSyncTaskPublishEnabled(false);
        config.setCanonicalEnabled(true);

        assertThrows(IllegalStateException.class, config::validateFeatureFlags);
    }

    @Test
    void productRebuildWorkerRequiresBothPublishers() {
        ImageSearchClientConfig config = new ImageSearchClientConfig();
        // 同上：显式关掉发布，才能验证"worker 依赖发布开关"这条约束。
        config.setSyncTaskPublishEnabled(false);
        config.setProductRebuildWorkerEnabled(true);

        assertThrows(IllegalStateException.class, config::validateFeatureFlags);

        config.setProductRebuildTaskEnabled(true);
        assertThrows(IllegalStateException.class, config::validateFeatureFlags);

        config.setSyncTaskPublishEnabled(true);
        assertDoesNotThrow(config::validateFeatureFlags);
    }

    @Test
    void esReadModesRequireProjection() {
        ImageSearchClientConfig config = new ImageSearchClientConfig();
        config.setAssociationStore("es");

        assertThrows(IllegalStateException.class, config::validateFeatureFlags);

        config.setElasticsearchProjectionEnabled(true);
        assertDoesNotThrow(config::validateFeatureFlags);
    }

    @Test
    void esWorkerCannotStartWithoutProjection() {
        ImageSearchClientConfig config = new ImageSearchClientConfig();
        config.setElasticsearchWorkerEnabled(true);

        assertThrows(IllegalStateException.class, config::validateFeatureFlags);
    }

    @Test
    void invalidAssociationStoreIsRejected() {
        ImageSearchClientConfig config = new ImageSearchClientConfig();
        config.setAssociationStore("unknown");

        assertThrows(IllegalStateException.class, config::validateFeatureFlags);
    }

    @Test
    void productStoreSupportsSafeCutoverModes() {
        ImageSearchClientConfig config = new ImageSearchClientConfig();
        config.setProductStore("shadow");
        assertDoesNotThrow(config::validateFeatureFlags);

        config.setProductStore("es");
        assertDoesNotThrow(config::validateFeatureFlags);

        config.setProductStore("unknown");
        assertThrows(IllegalStateException.class, config::validateFeatureFlags);
    }

    @Test
    void shopProductAliasMustBeAValidElasticsearchAlias() {
        ImageSearchClientConfig config = new ImageSearchClientConfig();
        config.setElasticsearchProductAlias("products");
        assertDoesNotThrow(config::validateFeatureFlags);

        config.setElasticsearchProductAlias("shop product");
        assertThrows(IllegalStateException.class, config::validateFeatureFlags);
    }

    @Test
    void esCredentialsMustBePairedAndUseHttps() {
        ImageSearchClientConfig config = new ImageSearchClientConfig();
        config.setElasticsearchUsername("image-search");

        assertThrows(IllegalStateException.class, config::validateFeatureFlags);

        config.setElasticsearchPassword("secret");
        assertThrows(IllegalStateException.class, config::validateFeatureFlags);

        config.setElasticsearchUrl("https://localhost:19200");
        assertDoesNotThrow(config::validateFeatureFlags);
    }

    @Test
    void esCaCertificateRequiresHttps() {
        ImageSearchClientConfig config = new ImageSearchClientConfig();
        config.setElasticsearchCaCertificatePath("/run/secrets/es-ca.crt");

        assertThrows(IllegalStateException.class, config::validateFeatureFlags);

        config.setElasticsearchUrl("https://localhost:19200");
        assertDoesNotThrow(config::validateFeatureFlags);
    }

    @Test
    void configurableSqlTablesAcceptOnlySimpleIdentifiers() {
        ImageSearchClientConfig config = new ImageSearchClientConfig();
        config.setAssociationTable("image_search_image_fact_test");
        config.setElasticsearchTaskTable("image_search_es_projection_task_test");
        assertDoesNotThrow(config::validateFeatureFlags);

        config.setAssociationTable("image_search_image_fact; DROP TABLE sys_product");
        assertThrows(IllegalStateException.class, config::validateFeatureFlags);

        config.setAssociationTable("image_search_image_fact_test");
        config.setElasticsearchTaskTable("projection-task");
        assertThrows(IllegalStateException.class, config::validateFeatureFlags);
    }

    /**
     * P0：Java 发布的同步任务必须落进 worker 实际消费的那张表。
     * 默认后缀为空 → 表名与硬编码完全一致（生产行为不变）；测试环境设 _test → 加后缀。
     */
    @Test
    void syncTaskTableDefaultsToUnsuffixedTableName() {
        ImageSearchClientConfig config = new ImageSearchClientConfig();
        config.validateFeatureFlags();

        assertEquals("", config.getTableSuffix());
        assertEquals("image_search_sync_task", config.syncTaskTableName());
    }

    @Test
    void syncTaskTableAppendsConfiguredSuffix() {
        ImageSearchClientConfig config = new ImageSearchClientConfig();
        config.setTableSuffix("_test");
        config.validateFeatureFlags();

        assertEquals("image_search_sync_task_test", config.syncTaskTableName());
    }

    /** 后缀只作用于同步任务表：其它表在生产上本来无后缀，不能被牵连。 */
    @Test
    void tableSuffixDoesNotLeakIntoOtherImageSearchTables() {
        ImageSearchClientConfig config = new ImageSearchClientConfig();
        config.setTableSuffix("_test");
        config.validateFeatureFlags();

        assertEquals("image_search_image_fact", config.getAssociationTable());
        assertEquals("image_search_es_projection_task", config.getElasticsearchTaskTable());
    }

    @Test
    void tableSuffixRejectsNonIdentifierValues() {
        ImageSearchClientConfig config = new ImageSearchClientConfig();
        config.setTableSuffix("_test; DROP TABLE sys_product");
        assertThrows(IllegalStateException.class, config::validateFeatureFlags);

        config.setTableSuffix(" TEST");
        assertThrows(IllegalStateException.class, config::validateFeatureFlags);

        config.setTableSuffix("_test");
        assertDoesNotThrow(config::validateFeatureFlags);
    }
}
