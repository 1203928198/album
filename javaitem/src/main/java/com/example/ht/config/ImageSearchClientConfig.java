package com.example.ht.config;

import lombok.Data;
import javax.annotation.PostConstruct;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.Locale;

@Data
@Configuration
@ConfigurationProperties(prefix = "image-search")
public class ImageSearchClientConfig {
    private String baseUrl;
    /**
     * Optional runtime override for service URLs stored in MySQL.
     *
     * <p>Database service records commonly use a server-local address such as
     * {@code http://127.0.0.1:18000}. That address is valid for a Java process
     * deployed on the same server, but points at the developer workstation when
     * the backend is run locally. Keeping this override separate from
     * {@link #baseUrl} preserves database-driven routing in production while
     * allowing the dev profile to use an externally reachable endpoint.</p>
     */
    private String baseUrlOverride = "";
    private String searchProductsPath = "/search/products";
    private String searchEmbeddingsPath = "/search/embeddings";
    private Integer topKImages = 200;
    private Integer topKProductsMax = 200;
    /** Java -> Python API 专用连接池配置。 */
    private Integer httpConnectTimeoutMs = 1500;
    private Integer httpReadTimeoutMs = 6000;
    private Integer httpWriteTimeoutMs = 6000;
    /**
     * 单次上游调用的总超时（含连接/写入/读取）。
     *
     * <p>需求8（2026-09-23）从 10000 调整为 8000，与「前端遮罩上限 8s + 超时后立即重试一次」对齐：
     * 实测稳态一次搜图 0.3~0.6s，8s 有 13 倍余量；而空闲后的冷启动首次可达 21~40s，
     * 旧值 10s 只会让用户白等 10s 再吃一个"服务不可用"。压到 8s 后，
     * 第一次超时即触发 {@code VectorImageSearchClient} 的重试，而重试几乎必然命中已预热的
     * 缓存（实测紧随其后的请求 0.28~0.66s），把"必然失败"变成"约 8.5s 成功"。</p>
     */
    private Integer httpCallTimeoutMs = 8000;
    private Integer httpConnectionPoolSize = 16;
    private Integer httpKeepAliveSeconds = 90;
    private Integer httpMaxRequests = 64;
    private Integer httpMaxRequestsPerHost = 16;
    private Boolean canonicalEnabled = false;
    /**
     * 默认 true（甲方 2026-09-20 批准）：新商品/新文档变更时发布 image_search_sync_task。
     * 这是"新商品入向量"的 normal online path；设为 false 则没有任何组件为新商品建任务。
     * 需要停时用环境变量 IMAGE_SEARCH_SYNC_TASK_PUBLISH_ENABLED=false 覆盖。
     */
    private Boolean syncTaskPublishEnabled = true;
    /**
     * 同步任务表 {@code image_search_sync_task} 的表名后缀，<b>默认空字符串</b>。
     *
     * <p><b>为什么需要</b>：这张表是 Java 与 Python worker 之间的持久化任务队列，
     * 两端必须读写<b>同一张表</b>。worker 侧统一按环境变量 {@code IMAGE_SEARCH_TABLE_SUFFIX}
     * 给表名加后缀（见 worker 的 {@code app/table_namespace.py} 与
     * {@code /opt/booss-image-edge-test/.env}），测试环境为 {@code _test}，
     * 即实际表 {@code image_search_sync_task_test}；而 Java 侧原先硬编码无后缀表名，
     * 结果任务写进没人消费的表（P0 故障）。</p>
     *
     * <p><b>默认空</b>：生产环境不配置该项时拼出的表名与改动前逐字符一致，行为零变化；
     * 测试环境在外置配置里设 {@code IMAGE_SEARCH_TABLE_SUFFIX=_test}。</p>
     *
     * <p><b>作用于</b> {@code image_search_sync_task}（见 {@link #syncTaskTableName()}）
     * 与关联/向量结果表（见 {@link #associationTableName()}）；其它 {@code image_search_*}
     * 表在生产上本来就没有后缀，一律不加，避免打挂线上。</p>
     */
    private String tableSuffix = "";
    private Boolean productRebuildTaskEnabled = false;
    private Boolean productRebuildWorkerEnabled = false;
    private String managementToken;
    private Integer associationBatchSize = 300;
    private Integer associationEmbeddingBatchSize = 100;
    private Integer associationOwnerBatchSize = 500;
    private Integer associationQueryRowLimit = 2000;
    private Integer associationRequestRowLimit = 10000;
    private Integer associationTargetProductMax = 500;
    private String associationTable = "image_search_image_fact";
    private Integer searchCandidateMax = 500;
    private Integer productRebuildBatchSize = 50;
    private Integer productRebuildMaxRetries = 8;
    private Integer productRebuildLeaseSeconds = 300;
    /**
     * 商品文档索引补漏巡检开关，<b>默认关闭</b>。
     *
     * <p>为什么要它：{@code sys_product_doc_index} 的写入方之一（外部商品同步进程
     * ht-sync-products）不写这张表，它创建的商品（source_type=4，
     * 一键转发/自动同步）名下永远没有索引行，管理端「同步状态→商品图片明细」
     * 就看不到这些新上架商品。本服务无法改那个进程，只能在消费侧兜底补漏。</p>
     *
     * <p>开着的时候巡检会<b>只补不删</b>地补写索引行（见
     * {@code ProductDocIndexGapSweeper}）。默认关闭是为了避免在未确认的部署上
     * 自动批量写数据。</p>
     */
    private Boolean productIndexSweeperEnabled = false;
    /** 巡检每轮最多处理的商品数（默认 200，上限 2000）。 */
    private Integer productIndexSweeperBatchSize = 200;
    /**
     * 巡检只处理最近多少小时内创建的商品（默认 72）。
     *
     * <p>历史积压（09-20 重导以来的 3 万余条）属于数据修复范围，
     * 由该窗口控制是否需要一并覆盖。</p>
     */
    private Integer productIndexSweeperLookbackHours = 72;
    /** 巡检只处理 id ≥ 该值的商品（默认 0 = 不限），用于灰度/样本验证。 */
    private Long productIndexSweeperMinProductId = 0L;
    /** mysql: existing query, shadow: MySQL result plus ES comparison, es: ES with MySQL fallback. */
    private String associationStore = "mysql";
    /** mysql: sys_product, shadow: MySQL result plus product-index comparison, es: product index only (fail closed). */
    private String productStore = "mysql";
    private Boolean elasticsearchProjectionEnabled = false;
    private Boolean elasticsearchWorkerEnabled = false;
    private Boolean elasticsearchFallbackEnabled = true;
    private String elasticsearchUrl = "http://127.0.0.1:19200";
    /** Elasticsearch Basic Auth 用户名（ES 启用安全认证时必填）。 */
    private String elasticsearchUsername = "";
    /** Elasticsearch Basic Auth 密码（ES 启用安全认证时必填）。 */
    private String elasticsearchPassword = "";
    private String elasticsearchCaCertificatePath;
    private String elasticsearchAssociationAlias = "booss-image-associations-test";
    private String elasticsearchProductAlias = "products";
    private Integer elasticsearchProductCountCacheSeconds = 60;
    private Integer elasticsearchConnectTimeoutMs = 500;
    private Integer elasticsearchReadTimeoutMs = 1500;
    private Integer elasticsearchConnectionPoolSize = 16;
    private Integer elasticsearchKeepAliveSeconds = 60;
    private Integer elasticsearchMaxRequests = 64;
    private Integer elasticsearchMaxRequestsPerHost = 16;
    private Integer elasticsearchShadowSamplePercent = 0;
    private Integer elasticsearchTaskBatchSize = 200;
    private Integer elasticsearchTaskMaxRetries = 8;
    private Integer elasticsearchTaskLeaseSeconds = 120;
    private Integer elasticsearchTaskRetentionDays = 14;
    private Integer elasticsearchBackfillBatchSize = 1000;
    private String elasticsearchTaskTable = "image_search_es_projection_task";
    private Boolean elasticsearchReconcileEnabled = false;
    private Integer elasticsearchReconcileLookbackMinutes = 10;
    private Integer elasticsearchReconcileBatchSize = 10000;

    /** shop_stat_view 首页统计 ES 索引名（与搜图 association 索引完全隔离，独立配置）。 */
    private String shopStatViewIndex = "shop_stat_view";
    /** shop_stat_view 是否启用同步（默认关闭，开启后监听 shop_stat 变更同步到 ES）。 */
    private Boolean shopStatViewSyncEnabled = false;

    /**
     * {@code image_search_sync_task} 的实际表名 = 基础表名 + 后缀（默认空后缀）。
     *
     * <p>全项目只有这一处拼接同步任务表名；SQL 里不要再去写死 {@code image_search_sync_task}。
     * 后缀为空时返回值与硬编码表名完全一致。</p>
     */
    public String syncTaskTableName() {
        return "image_search_sync_task" + (tableSuffix == null ? "" : tableSuffix);
    }

    /**
     * {@code image-search.association-table} 的<b>实际表名</b> = 基础表名 + 后缀。
     *
     * <p>与 {@link #syncTaskTableName()} 同一规则、同一后缀：worker 侧按
     * {@code IMAGE_SEARCH_TABLE_SUFFIX} 给 {@code image_search_*} 表统一加后缀，
     * Java 侧必须读写同一张表；否则 Java 查的是一张已经停更的表 —— 实测
     * {@code image_search_image_fact} 最后一行停在 2026-08-24 22:28，
     * 而 worker 实际写入的 {@code image_search_image_fact_test} 一直在更新，
     * 于是管理端「同步状态」页的"已同步商品数/已同步图片数"是 4 周前的旧数
     * （已同步商品 1,336 vs 实际 840,040），新上架商品永远显示"待向量同步"。</p>
     *
     * <p>默认空后缀时返回值与被替换掉的硬编码表名逐字符一致，生产行为零变化。</p>
     */
    public String associationTableName() {
        return associationTable + (tableSuffix == null ? "" : tableSuffix);
    }

    @PostConstruct
    public void validateFeatureFlags() {
        String store = associationStore == null ? "mysql" : associationStore.trim().toLowerCase();
        if (!"mysql".equals(store) && !"shadow".equals(store) && !"es".equals(store)) {
            throw new IllegalStateException("image-search.association-store must be mysql, shadow or es");
        }
        associationStore = store;
        String productSource = productStore == null
                ? "mysql"
                : productStore.trim().toLowerCase(Locale.ROOT);
        if (!"mysql".equals(productSource) && !"shadow".equals(productSource) && !"es".equals(productSource)) {
            throw new IllegalStateException("image-search.product-store must be mysql, shadow or es");
        }
        productStore = productSource;
        elasticsearchProductAlias = requireElasticsearchAlias(
                "image-search.elasticsearch-product-alias",
                elasticsearchProductAlias
        );
        tableSuffix = requireTableSuffix("image-search.table-suffix", tableSuffix);
        associationTable = requireSqlIdentifier("image-search.association-table", associationTable);
        elasticsearchTaskTable = requireSqlIdentifier(
                "image-search.elasticsearch-task-table",
                elasticsearchTaskTable
        );
        if (("shadow".equals(store) || "es".equals(store))
                && !Boolean.TRUE.equals(elasticsearchProjectionEnabled)) {
            throw new IllegalStateException(
                    "image-search.elasticsearch-projection-enabled must be true for shadow or es association store"
            );
        }
        if (Boolean.TRUE.equals(elasticsearchWorkerEnabled)
                && !Boolean.TRUE.equals(elasticsearchProjectionEnabled)) {
            throw new IllegalStateException(
                    "image-search.elasticsearch-projection-enabled must be true when ES worker is enabled"
            );
        }
        if (Boolean.TRUE.equals(productRebuildWorkerEnabled)
                && !Boolean.TRUE.equals(productRebuildTaskEnabled)) {
            throw new IllegalStateException(
                    "image-search.product-rebuild-task-enabled must be true when product rebuild worker is enabled"
            );
        }
        if ((Boolean.TRUE.equals(canonicalEnabled) || Boolean.TRUE.equals(productRebuildWorkerEnabled))
                && !Boolean.TRUE.equals(syncTaskPublishEnabled)) {
            throw new IllegalStateException(
                    "image-search.sync-task-publish-enabled must be true for canonical search or product rebuild worker"
            );
        }
        boolean usernameConfigured = hasText(elasticsearchUsername);
        boolean passwordConfigured = hasText(elasticsearchPassword);
        if (usernameConfigured != passwordConfigured) {
            throw new IllegalStateException(
                    "image-search.elasticsearch-username and elasticsearch-password must be configured together"
            );
        }
        boolean caConfigured = hasText(elasticsearchCaCertificatePath);
        if ((usernameConfigured || caConfigured) && !isHttps(elasticsearchUrl)) {
            throw new IllegalStateException(
                    "image-search.elasticsearch-url must use https when ES credentials or a CA certificate are configured"
            );
        }
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private boolean isHttps(String value) {
        return value != null && value.trim().toLowerCase(Locale.ROOT).startsWith("https://");
    }

    private String requireSqlIdentifier(String property, String value) {
        String identifier = value == null ? "" : value.trim();
        if (!identifier.matches("[A-Za-z][A-Za-z0-9_]*")) {
            throw new IllegalStateException(property + " must be a simple SQL identifier");
        }
        return identifier;
    }

    /**
     * 校验表名后缀：允许空串；非空时只允许小写字母/数字/下划线（与 worker 的
     * {@code IMAGE_SEARCH_TABLE_SUFFIX} 校验口径一致），最长 32。
     * 校验放这里是为了把"配置写错导致 SQL 拼接异常"挡在启动期，而不是留到运行期。
     */
    private String requireTableSuffix(String property, String value) {
        String suffix = value == null ? "" : value.trim();
        if (!suffix.matches("[a-z0-9_]{0,32}")) {
            throw new IllegalStateException(
                    property + " must be empty or contain only lowercase letters, digits or underscores (max 32)");
        }
        return suffix;
    }

    private String requireElasticsearchAlias(String property, String value) {
        String alias = value == null ? "" : value.trim();
        if (!alias.matches("[a-z0-9._-]+")) {
            throw new IllegalStateException(property + " must be a valid Elasticsearch alias");
        }
        return alias;
    }
}
