package com.example.ht.imagesearch.service.impl;

import com.example.ht.config.ImageSearchClientConfig;
import com.example.ht.imagesearch.es.ShopProductElasticsearchClient;
import com.example.ht.imagesearch.mapper.ImageSearchServiceConfigMapper;
import com.example.ht.imagesearch.service.ImageSearchServiceEndpointResolver;
import com.example.ht.imagesearch.support.ImageSizeMetricsSupport;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 「图片大小优化」在管理端「商品图片明细」里的可见性单测
 * （甲方需求：「目前每个图片同步向量大小是多少kb」）。
 *
 * <p>覆盖三件事：
 * <ol>
 *   <li>已采集行 → 补上 imageBytes/imageWidth/.../sizeOptimized/imageSizeLabel；</li>
 *   <li>超预算被缩略 vs 原图直接向量化两种标签口径；</li>
 *   <li>列未迁移（探测返回 0）时**不发任何查询、不写任何字段**，接口不报错。</li>
 * </ol>
 */
class ImageSearchSyncStatsImageSizeTest {

    private static final String FACT_TABLE = "image_search_image_fact_test";

    @Test
    void enrichesCurrentPageWithMeasuredImageSize() {
        List<String> queries = new ArrayList<String>();
        JdbcTemplate jdbcTemplate = factJdbcTemplate(queries, 6, Arrays.asList(
                // 4000×3000 = 12M 像素 > 4,000,000 预算 → 已被大小优化缩略
                metricsRow(42L, 236_000L, 4000, 3000, 2000, 1500, 4_000_000),
                // 800×600 未超预算 → 原图直接向量化
                metricsRow(43L, 90_000L, 800, 600, null, null, 4_000_000)
        ));

        Map<String, Object> page = pageWith(42L, 43L, 99L);
        service(jdbcTemplate).enrichImageSizes(page);

        Map<String, Object> first = recordAt(page, 0);
        assertEquals(236_000L, first.get("imageBytes"));
        assertEquals(4000, first.get("imageWidth"));
        assertEquals(3000, first.get("imageHeight"));
        assertEquals(12_000_000L, first.get("imagePixels"));
        assertEquals(2000, first.get("embedWidth"));
        assertEquals(1500, first.get("embedHeight"));
        assertEquals(4_000_000, first.get("embedMaxPixels"));
        assertEquals(Boolean.TRUE, first.get("sizeOptimized"));
        assertEquals("已缩略（大小优化生效）", first.get("sizeOptimizedLabel"));
        assertEquals("4000×3000 · 230.5 KB", first.get("imageSizeLabel"));

        Map<String, Object> second = recordAt(page, 1);
        assertEquals(Boolean.FALSE, second.get("sizeOptimized"));
        assertEquals("原图直接向量化", second.get("sizeOptimizedLabel"));
        assertEquals("800×600 · 87.9 KB", second.get("imageSizeLabel"));

        // 当前页没有 fact 行的图片：不写字段（前端显示"—"），不用 0/false 冒充
        Map<String, Object> third = recordAt(page, 2);
        assertNull(third.get("sizeOptimized"));
        assertNull(third.get("imageSizeLabel"));

        // queries[0] = 列探测；queries[1] = 按当前页 indexId 的有界批量读
        assertEquals(2, queries.size());
        assertFalse(queries.get(1).contains("SELECT *"));
        assertEquals("SELECT index_id, image_bytes AS image_bytes",
                queries.get(1).substring(0, "SELECT index_id, image_bytes AS image_bytes".length()));
        assertTrue(queries.get(1).contains("index_id IN (?,?,?)"));
    }

    @Test
    void skipsEverythingWhenMetricColumnsAreMissing() {
        List<String> queries = new ArrayList<String>();
        JdbcTemplate jdbcTemplate = factJdbcTemplate(queries, 0, new ArrayList<Map<String, Object>>());

        Map<String, Object> page = pageWith(42L);
        service(jdbcTemplate).enrichImageSizes(page);

        Map<String, Object> record = recordAt(page, 0);
        assertNull(record.get("imageBytes"));
        assertNull(record.get("sizeOptimized"));
        // 只发生了列探测，没有查 fact 表
        assertEquals(1, queries.size());
        assertFalse(queries.get(0).contains(FACT_TABLE + " WHERE"));
    }

    // ------------------------------------------------------------------

    private ImageSearchSyncStatsServiceImpl service(JdbcTemplate jdbcTemplate) {
        ImageSearchClientConfig config = mock(ImageSearchClientConfig.class);
        when(config.associationTableName()).thenReturn(FACT_TABLE);
        return new ImageSearchSyncStatsServiceImpl(
                jdbcTemplate,
                mock(ImageSearchServiceConfigMapper.class),
                mock(ImageSearchServiceEndpointResolver.class),
                new ObjectMapper(),
                config,
                mock(ShopProductElasticsearchClient.class),
                new ImageSizeMetricsSupport(jdbcTemplate)
        );
    }

    /**
     * 假的 JdbcTemplate：第一次 COUNT 探测返回 {@code columnCount}（6=列齐全，0=未迁移），
     * 之后返回传入的 fact 行。
     */
    private JdbcTemplate factJdbcTemplate(List<String> queries, int columnCount,
                                          List<Map<String, Object>> factRows) {
        return new JdbcTemplate() {
            @Override
            @SuppressWarnings("unchecked")
            public <T> T queryForObject(String sql, Class<T> requiredType, Object... args) {
                queries.add(sql);
                return (T) Integer.valueOf(columnCount);
            }

            @Override
            public List<Map<String, Object>> queryForList(String sql, Object... args) {
                queries.add(sql);
                return factRows;
            }
        };
    }

    private Map<String, Object> metricsRow(Long indexId, Long bytes, Integer width, Integer height,
                                           Integer embedWidth, Integer embedHeight, Integer maxPixels) {
        Map<String, Object> row = new LinkedHashMap<String, Object>();
        row.put("index_id", indexId);
        row.put("image_bytes", bytes);
        row.put("image_width", width);
        row.put("image_height", height);
        row.put("embed_width", embedWidth);
        row.put("embed_height", embedHeight);
        row.put("embed_max_pixels", maxPixels);
        return row;
    }

    private Map<String, Object> pageWith(Long... indexIds) {
        List<Map<String, Object>> records = new ArrayList<Map<String, Object>>();
        for (Long indexId : indexIds) {
            Map<String, Object> record = new HashMap<String, Object>();
            record.put("indexId", indexId);
            records.add(record);
        }
        Map<String, Object> page = new HashMap<String, Object>();
        page.put("records", records);
        return page;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> recordAt(Map<String, Object> page, int index) {
        return ((List<Map<String, Object>>) page.get("records")).get(index);
    }
}
