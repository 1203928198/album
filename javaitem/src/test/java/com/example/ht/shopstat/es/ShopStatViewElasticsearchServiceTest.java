package com.example.ht.shopstat.es;

import com.example.ht.config.ImageSearchClientConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link ShopStatViewElasticsearchService} 单元测试。
 *
 * <p>注：本测试不依赖真实 ES（构造器注入的 ObjectMapper 即可实例化），
 * 仅验证 enabled 开关与默认值兜底等纯逻辑；真实 ES 交互见联调验证。</p>
 */
class ShopStatViewElasticsearchServiceTest {

    private ImageSearchClientConfig config;
    private ShopStatViewElasticsearchService service;

    @BeforeEach
    void setUp() {
        config = new ImageSearchClientConfig();
        config.setElasticsearchUrl("http://127.0.0.1:19200");
        service = new ShopStatViewElasticsearchService(config, new ObjectMapper());
    }

    @Test
    void disabledByDefault_returnsDefaultStatAndSkipsWrite() {
        // 默认 sync-enabled=false → isEnabled()=false
        assertFalse(service.isEnabled());
        Map<String, Object> stat = service.getUserStat(100L);
        // 红线：未启用也返回完整默认数据（全 0），不再是空 Map
        assertEquals(0L, stat.get("fansCount"));
        assertEquals(0L, stat.get("productTotal"));
        assertEquals(0L, stat.get("popularity"));
    }

    @Test
    void indexNameUsesConfiguredValue() {
        config.setShopStatViewIndex("shop_stat_view");
        assertEquals("shop_stat_view", service.indexName());
    }

    @Test
    void enabledFlagToggles() {
        config.setShopStatViewSyncEnabled(true);
        assertTrue(service.isEnabled());
        config.setShopStatViewSyncEnabled(false);
        assertFalse(service.isEnabled());
    }

    @Test
    void nullUserId_safeNoOp() {
        config.setShopStatViewSyncEnabled(true);
        // 不抛异常
        service.upsertUserStat(null, 1L, 1L, 1L, 1L, 1L, 1L, 1L);
        service.deleteUserStat(null);
        Map<String, Object> stat = service.getUserStat(null);
        // userId 为 null 时仍返回完整默认结构
        assertTrue(stat.containsKey("fansCount"));
        assertTrue(stat.containsKey("productTotal"));
    }
}
