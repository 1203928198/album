package com.example.ht.shop.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.example.ht.newdata.entity.SystemConfig;
import com.example.ht.newdata.service.SystemConfigService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 需求11：管理端可动态配置「相册网址链接」默认 标题/描述/关键字/图标。
 *
 * <p>覆盖点：4 键一次查完、缺配置/异常不抛 500、超长截断、商家优先 + 商家为空回退默认值、
 * 默认值也没有则 null、全角空格视为空。</p>
 */
class ShopLinkDefaultConfigServiceTest {

    private SystemConfigService systemConfigService;
    private ShopLinkDefaultConfigService service;

    @BeforeEach
    void setUp() {
        systemConfigService = mock(SystemConfigService.class);
        service = new ShopLinkDefaultConfigService(systemConfigService);
    }

    private static SystemConfig config(String key, String value) {
        SystemConfig config = new SystemConfig();
        config.setConfigKey(key);
        config.setConfigValue(value);
        return config;
    }

    @Test
    void getDefaults_管理端配置齐全_返回4个默认值且只查一次库() {
        when(systemConfigService.list(any(Wrapper.class))).thenReturn(new ArrayList<>(Arrays.asList(
                config(ShopLinkDefaultConfigService.KEY_DEFAULT_TITLE, "默认标题"),
                config(ShopLinkDefaultConfigService.KEY_DEFAULT_ICON, "https://cdn.example.com/icon.png"),
                config(ShopLinkDefaultConfigService.KEY_DEFAULT_KEYWORDS, "默认,关键词"),
                config(ShopLinkDefaultConfigService.KEY_DEFAULT_DESCRIPTION, "默认描述"))));

        ShopLinkDefaultConfigService.ShopLinkDefaults defaults = service.getDefaults();

        assertEquals("默认标题", defaults.getTitle());
        assertEquals("https://cdn.example.com/icon.png", defaults.getIcon());
        assertEquals("默认,关键词", defaults.getKeywords());
        assertEquals("默认描述", defaults.getDescription());
        assertFalse(defaults.isEmpty());
        // 4 个键必须一次查完，不能退化成 4 次 by-key 查询
        verify(systemConfigService, times(1)).list(any(Wrapper.class));
    }

    @Test
    void getDefaults_未配置任何默认值_返回全null不抛异常() {
        when(systemConfigService.list(any(Wrapper.class))).thenReturn(Collections.emptyList());

        ShopLinkDefaultConfigService.ShopLinkDefaults defaults = service.getDefaults();

        assertTrue(defaults.isEmpty());
        assertNull(defaults.getTitle());
        assertNull(defaults.getIcon());
        assertNull(defaults.getKeywords());
        assertNull(defaults.getDescription());
    }

    @Test
    void getDefaults_配置查询抛异常_降级为全null不向上抛出_接口不会500() {
        when(systemConfigService.list(any(Wrapper.class))).thenThrow(new RuntimeException("Unknown column / DB down"));

        ShopLinkDefaultConfigService.ShopLinkDefaults defaults = service.getDefaults();

        assertTrue(defaults.isEmpty());
        assertNull(defaults.getTitle());
    }

    @Test
    void getDefaults_默认值超长_按商家侧上限截断() {
        when(systemConfigService.list(any(Wrapper.class))).thenReturn(new ArrayList<>(Arrays.asList(
                config(ShopLinkDefaultConfigService.KEY_DEFAULT_TITLE, repeat('T', 80)),
                config(ShopLinkDefaultConfigService.KEY_DEFAULT_ICON, repeat('I', 600)),
                config(ShopLinkDefaultConfigService.KEY_DEFAULT_KEYWORDS, repeat('K', 150)),
                config(ShopLinkDefaultConfigService.KEY_DEFAULT_DESCRIPTION, repeat('D', 300)))));

        ShopLinkDefaultConfigService.ShopLinkDefaults defaults = service.getDefaults();

        assertEquals(60, defaults.getTitle().length());
        assertEquals(500, defaults.getIcon().length());
        assertEquals(100, defaults.getKeywords().length());
        assertEquals(200, defaults.getDescription().length());
    }

    @Test
    void getDefaults_空白配置值视为未配置() {
        when(systemConfigService.list(any(Wrapper.class))).thenReturn(new ArrayList<>(Arrays.asList(
                config(ShopLinkDefaultConfigService.KEY_DEFAULT_TITLE, "   "),
                config(ShopLinkDefaultConfigService.KEY_DEFAULT_KEYWORDS, "\u3000\u3000"),
                config(ShopLinkDefaultConfigService.KEY_DEFAULT_ICON, ""))));

        ShopLinkDefaultConfigService.ShopLinkDefaults defaults = service.getDefaults();

        assertNull(defaults.getTitle());
        assertNull(defaults.getKeywords());
        assertNull(defaults.getIcon());
    }

    @Test
    void effective_商家填了用商家的_商家为空回退默认值_默认值也没有则null() {
        ShopLinkDefaultConfigService.ShopLinkDefaults defaults =
                ShopLinkDefaultConfigService.ShopLinkDefaults.of("默认标题", "默认图标", "默认关键词", "默认描述");

        assertEquals("商家标题", defaults.effectiveTitle("商家标题"));
        assertEquals("默认标题", defaults.effectiveTitle(null));
        assertEquals("默认标题", defaults.effectiveTitle(""));
        assertEquals("默认标题", defaults.effectiveTitle("   "));
        assertEquals("默认标题", defaults.effectiveTitle("\u3000"));
        assertEquals("默认图标", defaults.effectiveIcon(" "));
        assertEquals("默认关键词", defaults.effectiveKeywords(null));
        assertEquals("默认描述", defaults.effectiveDescription(null));

        // 管理端也没配默认值 → null（不能造出空串）
        ShopLinkDefaultConfigService.ShopLinkDefaults empty =
                ShopLinkDefaultConfigService.ShopLinkDefaults.empty();
        assertNull(empty.effectiveTitle(null));
        assertNull(empty.effectiveTitle(""));
        assertNull(empty.effectiveIcon(null));
        assertNull(empty.effectiveKeywords(null));
        assertNull(empty.effectiveDescription(""));
    }

    @Test
    void effective_商家值首尾空白会被去掉() {
        ShopLinkDefaultConfigService.ShopLinkDefaults defaults =
                ShopLinkDefaultConfigService.ShopLinkDefaults.of("默认标题", null, null, null);

        assertEquals("商家标题", defaults.effectiveTitle("  商家标题  "));
    }

    @Test
    void trimToNull_半角与全角空格都视为空() {
        assertNull(ShopLinkDefaultConfigService.trimToNull(null));
        assertNull(ShopLinkDefaultConfigService.trimToNull(""));
        assertNull(ShopLinkDefaultConfigService.trimToNull("   "));
        assertNull(ShopLinkDefaultConfigService.trimToNull("\u3000\u3000"));
        assertEquals("abc", ShopLinkDefaultConfigService.trimToNull("  abc  "));
    }

    private static String repeat(char ch, int count) {
        StringBuilder builder = new StringBuilder(count);
        for (int i = 0; i < count; i++) {
            builder.append(ch);
        }
        return builder.toString();
    }
}
