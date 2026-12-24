package com.example.ht.imagesearch.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.example.ht.config.ImageSearchClientConfig;
import com.example.ht.imagesearch.es.ShopProductElasticsearchClient;
import com.example.ht.imagesearch.mapper.ImageSearchServiceConfigMapper;
import com.example.ht.imagesearch.service.ImageSearchServiceEndpointResolver;
import com.example.ht.imagesearch.support.ImageSizeMetricsSupport;
import com.example.ht.imagesearch.support.ProductDisplayNameSupport;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;

/**
 * 管理端搜图统计「未统计字段」补齐的口径测试（甲方需求第 8/10 条）。
 *
 * <p>覆盖两件事：</p>
 * <ol>
 *   <li>{@code /sync/overview} 的 Qdrant 向量数与水位补齐 —— 口径必须与 Python
 *       {@code search_stat_repo._overview_from_summary} 逐行一致；</li>
 *   <li>{@code /sync/images} 的商品名/扩展名补齐 —— 商品名走 description 单一来源，
 *       扩展名只从已返回的 mimeType 派生（零额外取数）。</li>
 * </ol>
 */
class ImageSearchSyncStatsUncountedFieldsTest {

    // ------------------------------------------------------------------
    // 一、overview：Qdrant 向量数 + 水位
    // ------------------------------------------------------------------

    @Test
    void fillsQdrantCountsAndWatermarksFromCanonicalRuntime() {
        Map<String, Object> overview = new LinkedHashMap<String, Object>();
        // 现网 /stats/overview 的真实形态：lastId 有、其余键整个不存在
        overview.put("lastId", 118124138L);
        overview.put("uniqueContentCount", 11256L);
        overview.put("afterWatermarkImages", 0);
        overview.put("watermarkPendingImages", 0);

        Map<String, Object> historicalBackfill = new LinkedHashMap<String, Object>();
        historicalBackfill.put("sourceMaxIndexId", 118203772L);
        historicalBackfill.put("currentIndexId", 41649112L);
        Map<String, Object> canonical = new LinkedHashMap<String, Object>();
        canonical.put("qdrantVectorCount", 19530L);
        canonical.put("qdrantValidVectorCount", 19530L);
        canonical.put("collection", "booss_test_product_image_embeddings_v1_f16_m24q_20260830");
        canonical.put("historicalBackfill", historicalBackfill);

        ImageSearchSyncStatsServiceImpl.applyCanonicalRuntimeStats(overview, canonical);

        // Qdrant 向量数：原来整格显示 "-"
        assertEquals(19530L, overview.get("qdrantVectorCount"));
        assertEquals(19530L, overview.get("qdrantValidVectorCount"));
        assertEquals("stats_canonical_qdrant_live", overview.get("qdrantCountSource"));
        assertNull(overview.get("qdrantStatsError"));

        // 水位：current = last_index_id，total = max(current, sourceMaxIndexId)
        assertEquals(118124138L, overview.get("currentWatermark"));
        assertEquals(118203772L, overview.get("totalWatermark"));
        assertEquals(79634L, overview.get("watermarkIndexGap"));
        // ID 会跳号，水位差只用于诊断；页面数量使用真实 pendingImages。
        assertEquals(0L, ((Number) overview.get("afterWatermarkImages")).longValue());
        assertEquals(0L, ((Number) overview.get("watermarkPendingImages")).longValue());
        assertEquals("pending_association_count", overview.get("watermarkMode"));

        // 上游口径：syncGap 基准是 uniqueContentCount，超出部分是孤儿向量
        assertEquals(0L, overview.get("syncGapImages"));
        assertEquals(8274L, overview.get("orphanVectorCount"));
    }

    @Test
    void neverOverwritesValuesTheStatsServiceAlreadyReturned() {
        Map<String, Object> overview = new LinkedHashMap<String, Object>();
        overview.put("lastId", 500L);
        overview.put("qdrantVectorCount", 111L);
        overview.put("qdrantValidVectorCount", 222L);
        overview.put("totalWatermark", 999L);
        overview.put("currentWatermark", 888L);
        overview.put("syncGapImages", 7L);

        Map<String, Object> historicalBackfill = new LinkedHashMap<String, Object>();
        historicalBackfill.put("sourceMaxIndexId", 1000L);
        Map<String, Object> canonical = new LinkedHashMap<String, Object>();
        canonical.put("qdrantVectorCount", 11111L);
        canonical.put("qdrantValidVectorCount", 22222L);
        canonical.put("historicalBackfill", historicalBackfill);

        ImageSearchSyncStatsServiceImpl.applyCanonicalRuntimeStats(overview, canonical);

        // Python 一旦恢复返回这些键，本方法必须变成空操作（只补缺、不覆盖）
        assertEquals(111L, overview.get("qdrantVectorCount"));
        assertEquals(222L, overview.get("qdrantValidVectorCount"));
        assertEquals(999L, overview.get("totalWatermark"));
        assertEquals(888L, overview.get("currentWatermark"));
        assertEquals(7L, overview.get("syncGapImages"));
    }

    @Test
    void toleratesMissingCanonicalPayload() {
        Map<String, Object> overview = new LinkedHashMap<String, Object>();
        overview.put("lastId", 42L);
        ImageSearchSyncStatsServiceImpl.applyCanonicalRuntimeStats(overview, new HashMap<String, Object>());
        // 没有任何可补的值时不得写入 null / 编造 0
        assertNull(overview.get("qdrantVectorCount"));
        assertNull(overview.get("totalWatermark"));
        assertEquals(42L, overview.get("lastId"));
    }

    @Test
    void validatesEveryDisplayedOverviewDimensionWithoutAssumingProductSetsAreDisjoint() {
        Map<String, Object> overview = new LinkedHashMap<String, Object>();
        overview.put("totalImages", 10L);
        overview.put("successImages", 7L);
        overview.put("pendingImages", 2L);
        overview.put("failedImages", 1L);
        overview.put("totalUsers", 3L);
        overview.put("completedUsers", 1L);
        overview.put("remainingUsers", 2L);
        overview.put("imageSearchProducts", 5L);
        overview.put("successProducts", 3L);
        overview.put("pendingProducts", 2L);
        overview.put("failedProducts", 1L); // 可与 pending 重叠，不能直接求和
        overview.put("totalWatermark", 100L);
        overview.put("currentWatermark", 90L);
        Map<String, Object> transfer = new LinkedHashMap<String, Object>();
        transfer.put("normalImages", 3L);
        transfer.put("moveImages", 2L);
        transfer.put("oneClickTransferImages", 1L);
        transfer.put("batchTransferImages", 1L);
        transfer.put("autoTransferImages", 3L);
        overview.put("transferImageStats", transfer);

        ImageSearchSyncStatsServiceImpl.validateOverviewConsistency(overview);

        assertEquals(Boolean.TRUE, overview.get("statsConsistent"));
        assertEquals(new ArrayList<String>(), overview.get("statsConsistencyIssues"));

        transfer.put("moveImages", 1L);
        overview.put("remainingUsers", 1L);
        ImageSearchSyncStatsServiceImpl.validateOverviewConsistency(overview);
        assertEquals(Boolean.FALSE, overview.get("statsConsistent"));
        assertEquals(Arrays.asList(
                "图片来源分类合计 != 总图片数",
                "用户总数 != 已完成用户 + 剩余用户"
        ), overview.get("statsConsistencyIssues"));
    }

    // ------------------------------------------------------------------
    // 二、images：商品名（description 口径）+ 扩展名
    // ------------------------------------------------------------------

    @Test
    void fillsProductNameFromDescriptionAndExtensionFromMimeType() {
        Map<String, Object> page = new LinkedHashMap<String, Object>();
        List<Map<String, Object>> records = new ArrayList<Map<String, Object>>();
        Map<String, Object> first = new LinkedHashMap<String, Object>();
        first.put("indexId", 1L);
        first.put("productId", 746215L);
        first.put("productName", null);
        first.put("mimeType", "jpg");
        records.add(first);
        Map<String, Object> second = new LinkedHashMap<String, Object>();
        second.put("indexId", 2L);
        second.put("productId", 760630L);
        second.put("productName", "");
        second.put("mimeType", "image/png");
        records.add(second);
        page.put("records", records);

        JdbcTemplate jdbcTemplate = new JdbcTemplate() {
            @Override
            public List<Map<String, Object>> queryForList(String sql, Object... args) {
                if (!sql.contains("FROM sys_product")) {
                    return new ArrayList<Map<String, Object>>();
                }
                Map<String, Object> row746215 = new LinkedHashMap<String, Object>();
                row746215.put("id", 746215L);
                row746215.put("description", "🔺新品合集 聚焦高端🔺\n第二行不该出现在商品名里");
                row746215.put("name", "");
                Map<String, Object> row760630 = new LinkedHashMap<String, Object>();
                row760630.put("id", 760630L);
                row760630.put("description", "💰185");
                row760630.put("name", "不该用到的name");
                return Arrays.asList(row746215, row760630);
            }
        };

        service(jdbcTemplate).enrichProductNames(page);

        // 商品名取 description 首行（甲方需求第 10 条）
        assertEquals("🔺新品合集 聚焦高端🔺", first.get("productName"));
        assertEquals(ProductDisplayNameSupport.SOURCE_DESCRIPTION, first.get("productNameSource"));
        assertEquals("💰185", second.get("productName"));
        // 扩展名由已返回的 mimeType 派生，不额外取数
        assertEquals("jpg", first.get("ext"));
        assertEquals("png", second.get("ext"));
    }

    @Test
    void keepsExistingProductNameWhenStatsServiceAlreadyProvidesOne() {
        Map<String, Object> page = new LinkedHashMap<String, Object>();
        List<Map<String, Object>> records = new ArrayList<Map<String, Object>>();
        Map<String, Object> record = new LinkedHashMap<String, Object>();
        record.put("productId", 1L);
        record.put("productName", "ES 已给的商品名");
        records.add(record);
        page.put("records", records);

        JdbcTemplate jdbcTemplate = new JdbcTemplate() {
            @Override
            public List<Map<String, Object>> queryForList(String sql, Object... args) {
                Map<String, Object> row = new LinkedHashMap<String, Object>();
                row.put("id", 1L);
                row.put("description", "MySQL 里的描述");
                row.put("name", "");
                return Arrays.asList(row);
            }
        };

        service(jdbcTemplate).enrichProductNames(page);

        assertEquals("ES 已给的商品名", record.get("productName"));
    }

    @Test
    void productNameFallsBackToNameOnlyWhenDescriptionIsEmpty() {
        assertEquals("兜底name", ProductDisplayNameSupport.displayName("   ", "兜底name"));
        assertEquals(ProductDisplayNameSupport.SOURCE_NAME,
                ProductDisplayNameSupport.resolve(null, "兜底name").getSource());
        assertNull(ProductDisplayNameSupport.displayName(null, ""));
        // 超长描述首行截断，避免撑破列宽
        String longLine = new String(new char[200]).replace('\0', 'x');
        String resolved = ProductDisplayNameSupport.displayName(longLine, null);
        assertEquals(ProductDisplayNameSupport.MAX_LENGTH + 1, resolved.length());
    }

    // ------------------------------------------------------------------
    // 三、离线回放：把线上真实响应原文喂进改动后的代码路径，打印改前/改后
    //     （fixtures 见 src/test/resources/statgap/，采集脚本只做只读 GET/SELECT）
    // ------------------------------------------------------------------

    @Test
    void replaysCapturedProductionPayloadsAndPrintsBeforeAfter() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        Map<String, Object> overview = readJsonResource(mapper, "statgap/ov_before.json");
        Map<String, Object> canonical = readJsonResource(mapper, "statgap/canonical.json");
        Map<String, Object> images = readJsonResource(mapper, "statgap/images_es.json");
        List<Map<String, Object>> productRows = readProductRows("statgap/sys_product_rows.tsv");

        System.out.println("==== [未统计字段补齐] /sync/overview 改前 -> 改后（真实线上数据离线回放） ====");
        String[] watched = {"qdrantVectorCount", "qdrantValidVectorCount", "totalWatermark",
                "currentWatermark", "afterWatermarkImages", "watermarkPendingImages",
                "syncGapImages", "orphanVectorCount"};
        StringBuilder before = new StringBuilder();
        for (String key : watched) {
            before.append(key).append('=').append(display(overview.get(key))).append(' ');
        }
        System.out.println("改前: " + before);
        ImageSearchSyncStatsServiceImpl.applyCanonicalRuntimeStats(overview, canonical);
        StringBuilder after = new StringBuilder();
        for (String key : watched) {
            after.append(key).append('=').append(display(overview.get(key))).append(' ');
        }
        System.out.println("改后: " + after);

        System.out.println("==== [商品名/扩展名补齐] /sync/images 改前 -> 改后 ====");
        List<Map<String, Object>> records = new ArrayList<Map<String, Object>>();
        for (Object item : (List<?>) images.get("records")) {
            if (item instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> record = (Map<String, Object>) item;
                records.add(record);
            }
        }
        List<String> beforeNames = new ArrayList<String>();
        List<String> beforeExts = new ArrayList<String>();
        for (Map<String, Object> record : records) {
            beforeNames.add(display(record.get("productName")));
            beforeExts.add(display(record.get("ext")));
        }
        new ImageSearchSyncStatsServiceImpl(new StaticRowsJdbcTemplate(productRows), null, null,
                mapper, null, null, null).enrichProductNames(images);
        for (int i = 0; i < records.size(); i++) {
            Map<String, Object> record = records.get(i);
            System.out.println("记录[" + i + "] productId=" + record.get("productId")
                    + " indexId=" + record.get("indexId")
                    + " | productName " + beforeNames.get(i) + " -> " + display(record.get("productName"))
                    + " (source=" + record.get("productNameSource") + ")"
                    + " | ext " + beforeExts.get(i) + " -> " + display(record.get("ext")));
        }

        // 断言：真实 payload 上的补齐结果必须与线上数据一致，避免回放退化成"只打印"
        assertEquals(19530L, ((Number) overview.get("qdrantVectorCount")).longValue());
        assertEquals(((Number) overview.get("lastId")).longValue(), overview.get("currentWatermark"));
        long sourceMax = ((Number) ((Map<?, ?>) canonical.get("historicalBackfill"))
                .get("sourceMaxIndexId")).longValue();
        assertEquals(sourceMax, ((Number) overview.get("totalWatermark")).longValue());
        assertEquals("🔺新品合集 聚焦高端🔺", records.get(0).get("productName"));
        assertEquals("jpg", records.get(0).get("ext"));
    }

    private ImageSearchSyncStatsServiceImpl service(JdbcTemplate jdbcTemplate) {
        return new ImageSearchSyncStatsServiceImpl(
                jdbcTemplate,
                mock(ImageSearchServiceConfigMapper.class),
                mock(ImageSearchServiceEndpointResolver.class),
                new ObjectMapper(),
                mock(ImageSearchClientConfig.class),
                mock(ShopProductElasticsearchClient.class),
                mock(ImageSizeMetricsSupport.class)
        );
    }

    private static String display(Object value) {
        return value == null ? "MISSING/null" : String.valueOf(value);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> readJsonResource(ObjectMapper mapper, String name) throws Exception {
        try (java.io.InputStream in = ImageSearchSyncStatsUncountedFieldsTest.class
                .getClassLoader().getResourceAsStream(name)) {
            if (in == null) {
                throw new IllegalStateException("缺少测试资源: " + name);
            }
            return mapper.readValue(in, Map.class);
        }
    }

    /** 采集脚本用 {@code mysql -N -B} 取回的真实行；批处理模式把换行转义成了字面 {@code \n}。 */
    private static List<Map<String, Object>> readProductRows(String name) throws Exception {
        List<Map<String, Object>> rows = new ArrayList<Map<String, Object>>();
        try (java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.InputStreamReader(
                ImageSearchSyncStatsUncountedFieldsTest.class.getClassLoader().getResourceAsStream(name),
                java.nio.charset.StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) {
                    continue;
                }
                String[] parts = line.split("\t", -1);
                Map<String, Object> row = new LinkedHashMap<String, Object>();
                row.put("id", parts.length > 0 ? parts[0].trim() : null);
                row.put("name", parts.length > 1 ? parts[1] : "");
                row.put("description", parts.length > 2
                        ? parts[2].replace("\\n", "\n").replace("\\t", "\t") : "");
                rows.add(row);
            }
        }
        return rows;
    }

    /** 用采集回来的真实 sys_product 行替换 JdbcTemplate 查询（测试期不连数据库）。 */
    private static final class StaticRowsJdbcTemplate extends JdbcTemplate {

        private final List<Map<String, Object>> rows;

        private StaticRowsJdbcTemplate(List<Map<String, Object>> rows) {
            this.rows = rows;
        }

        @Override
        public List<Map<String, Object>> queryForList(String sql, Object... args) {
            if (sql != null && sql.contains("FROM sys_product")) {
                return rows;
            }
            return new ArrayList<Map<String, Object>>();
        }
    }
}
