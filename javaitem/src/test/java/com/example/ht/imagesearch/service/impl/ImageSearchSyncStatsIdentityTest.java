package com.example.ht.imagesearch.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.example.ht.config.ImageSearchClientConfig;
import com.example.ht.imagesearch.es.ShopProductElasticsearchClient;
import com.example.ht.imagesearch.mapper.ImageSearchServiceConfigMapper;
import com.example.ht.imagesearch.service.ImageSearchServiceEndpointResolver;
import com.example.ht.imagesearch.support.ImageSizeMetricsSupport;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class ImageSearchSyncStatsIdentityTest {

    @Test
    void resolvesIdentityFiltersAndEnrichesOnePageInBatches() {
        List<String> identityQueries = new ArrayList<String>();
        List<Object[]> identityArgs = new ArrayList<Object[]>();
        JdbcTemplate jdbcTemplate = new JdbcTemplate() {
            @Override
            public List<Map<String, Object>> queryForList(String sql, Object... args) {
                assertFalse(sql.contains("image_search_image_fact"));
                assertFalse(sql.contains("COUNT("));
                if (sql.startsWith("SELECT id FROM sys_user")) {
                    identityQueries.add(sql);
                    identityArgs.add(args);
                    return Arrays.asList(row("id", 7L), row("id", 9L));
                }
                return Arrays.asList(
                        identity(7L, "昵称7", "account7"),
                        identity(9L, "昵称9", "account9")
                );
            }
        };
        ImageSearchSyncStatsServiceImpl service = service(jdbcTemplate);

        List<Long> ownerUserIds = service.resolveUserIdsForIdentityQuery("昵称");
        assertEquals(Arrays.asList(7L, 9L), ownerUserIds);
        assertEquals("7,9", service.joinUserIds(ownerUserIds));
        assertFalse(identityQueries.get(0).contains("CAST(id AS CHAR)"));
        assertTrue(identityQueries.get(0).contains("LIMIT ?"));
        assertEquals(200, identityArgs.get(0)[7]);

        List<Map<String, Object>> records = new ArrayList<Map<String, Object>>();
        records.add(row("ownerUserId", 7L));
        records.add(row("ownerUserId", 9L));
        Map<String, Object> page = new HashMap<String, Object>();
        page.put("records", records);
        service.enrichUserIdentities(page);

        assertEquals("昵称7", records.get(0).get("nickname"));
        assertEquals("account7", records.get(0).get("username"));
        assertEquals("昵称9", records.get(1).get("nickname"));
        assertEquals("account9", records.get(1).get("username"));
    }

    @Test
    void numericKeywordUsesExactUserIdWithoutIdentityLookup() {
        JdbcTemplate jdbcTemplate = new JdbcTemplate() {
            @Override
            public List<Map<String, Object>> queryForList(String sql, Object... args) {
                throw new AssertionError("numeric user ID must not execute identity lookup SQL");
            }
        };

        List<Long> ownerUserIds = service(jdbcTemplate).resolveUserIdsForIdentityQuery(" 7 ");

        assertEquals(Arrays.asList(7L), ownerUserIds);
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

    private Map<String, Object> row(String key, Object value) {
        Map<String, Object> row = new HashMap<String, Object>();
        row.put(key, value);
        return row;
    }

    private Map<String, Object> identity(Long id, String nickname, String username) {
        Map<String, Object> row = row("id", id);
        row.put("nickname", nickname);
        row.put("username", username);
        return row;
    }
}
