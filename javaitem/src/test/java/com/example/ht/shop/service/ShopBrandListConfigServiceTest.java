package com.example.ht.shop.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.example.ht.newdata.entity.SystemConfig;
import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.publicapi.dto.PublicShopBrandDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 需求11.1-28：链接店铺（相册网址）品牌筛选列表自定义配置（system_config.shop_brand_list）。
 *
 * <p>覆盖点：两种 JSON 写法、空白项过滤、按 sort 升序、配置缺失 / 非法 JSON / 查询异常
 * 全部返回空数组且不抛出（公开访客接口绝不 500）。</p>
 */
class ShopBrandListConfigServiceTest {

    private SystemConfigService systemConfigService;
    private ShopBrandListConfigService service;

    @BeforeEach
    void setUp() {
        systemConfigService = mock(SystemConfigService.class);
        service = new ShopBrandListConfigService(systemConfigService);
    }

    private static SystemConfig config(String key, String value) {
        SystemConfig config = new SystemConfig();
        config.setConfigKey(key);
        config.setConfigValue(value);
        return config;
    }

    private void stubConfig(String value) {
        when(systemConfigService.list(any(Wrapper.class)))
                .thenReturn(new ArrayList<>(Collections.singletonList(
                        config(ShopBrandListConfigService.KEY_SHOP_BRAND_LIST, value))));
    }

    private static List<String> names(List<PublicShopBrandDTO> brands) {
        List<String> out = new ArrayList<>(brands.size());
        for (PublicShopBrandDTO brand : brands) {
            out.add(brand.getName());
        }
        return out;
    }

    private static List<Integer> sorts(List<PublicShopBrandDTO> brands) {
        List<Integer> out = new ArrayList<>(brands.size());
        for (PublicShopBrandDTO brand : brands) {
            out.add(brand.getSort());
        }
        return out;
    }

    @Test
    void getBrands_字符串数组写法_按数组下标生成sort() {
        stubConfig("[\"PUMA/彪马\",\"Mizuno/美津浓\"]");

        List<PublicShopBrandDTO> brands = service.getBrands();

        assertEquals(Arrays.asList("PUMA/彪马", "Mizuno/美津浓"), names(brands));
        assertEquals(Arrays.asList(0, 1), sorts(brands));
        // 只查一次库，不做 N+1
        verify(systemConfigService, times(1)).list(any(Wrapper.class));
    }

    @Test
    void getBrands_对象数组写法_按配置sort升序() {
        stubConfig("[{\"name\":\"Nike/耐克\",\"sort\":5},"
                + "{\"name\":\"Adidas/阿迪\",\"sort\":1},"
                + "{\"name\":\"PUMA/彪马\",\"sort\":3}]");

        List<PublicShopBrandDTO> brands = service.getBrands();

        assertEquals(Arrays.asList("Adidas/阿迪", "PUMA/彪马", "Nike/耐克"), names(brands));
        assertEquals(Arrays.asList(1, 3, 5), sorts(brands));
    }

    @Test
    void getBrands_对象缺sort_回退下标且排序稳定() {
        stubConfig("[{\"name\":\"B品牌\"},{\"name\":\"A品牌\"}]");

        List<PublicShopBrandDTO> brands = service.getBrands();

        // 都没写 sort → 按下标 0/1，排序稳定，保持配置顺序
        assertEquals(Arrays.asList("B品牌", "A品牌"), names(brands));
        assertEquals(Arrays.asList(0, 1), sorts(brands));
    }

    @Test
    void getBrands_两种写法混用且sort相同_保持配置顺序() {
        stubConfig("[\"甲\",{\"name\":\"乙\",\"sort\":0},{\"name\":\"丙\",\"sort\":0}]");

        assertEquals(Arrays.asList("甲", "乙", "丙"), names(service.getBrands()));
    }

    @Test
    void getBrands_过滤空白项与非法条目() {
        stubConfig("[\"  PUMA/彪马  \",\"\",\"   \",\"\u3000\","
                + "{\"name\":\"  \"},{\"nope\":\"x\"},123,true,null,[\"nested\"]]");

        List<PublicShopBrandDTO> brands = service.getBrands();

        assertEquals(Collections.singletonList("PUMA/彪马"), names(brands));
        assertEquals(Collections.singletonList(0), sorts(brands));
    }

    @Test
    void getBrands_对象name带首尾空白_已trim() {
        stubConfig("[{\"name\":\"  Mizuno/美津浓 \",\"sort\":2}]");

        assertEquals(Collections.singletonList("Mizuno/美津浓"), names(service.getBrands()));
    }

    @Test
    void getBrands_sort为数字字符串_能解析() {
        stubConfig("[{\"name\":\"甲\",\"sort\":\"2\"},{\"name\":\"乙\",\"sort\":\"1\"}]");

        assertEquals(Arrays.asList("乙", "甲"), names(service.getBrands()));
    }

    @Test
    void getBrands_sort非法_回退下标不抛() {
        stubConfig("[{\"name\":\"甲\",\"sort\":\"abc\"},{\"name\":\"乙\"}]");

        List<PublicShopBrandDTO> brands = service.getBrands();

        assertEquals(Arrays.asList("甲", "乙"), names(brands));
        assertEquals(Arrays.asList(0, 1), sorts(brands));
    }

    @Test
    void getBrands_配置缺失_返回空数组() {
        when(systemConfigService.list(any(Wrapper.class))).thenReturn(Collections.emptyList());
        assertTrue(service.getBrands().isEmpty());

        when(systemConfigService.list(any(Wrapper.class))).thenReturn(null);
        assertTrue(service.getBrands().isEmpty());

        // 键存在但值为 null / 空串 / 纯空白 → 同样空数组
        for (String blank : new String[]{null, "", "   ", "\u3000\u3000"}) {
            stubConfig(blank);
            assertTrue(service.getBrands().isEmpty(), "空白配置应返回空数组: " + blank);
        }
    }

    @Test
    void getBrands_配置为空数组_返回空数组() {
        stubConfig("[]");
        assertTrue(service.getBrands().isEmpty());
    }

    @Test
    void getBrands_非法JSON_返回空数组不抛出() {
        for (String invalidJson : new String[]{"not-json", "[", "[}", "{\"a\":1}", "\"x\"", "123", "[\"a\","}) {
            stubConfig(invalidJson);
            assertTrue(service.getBrands().isEmpty(), "非法 JSON 应返回空数组: " + invalidJson);
        }
    }

    @Test
    void getBrands_查询抛异常_返回空数组不向上抛出_接口不会500() {
        when(systemConfigService.list(any(Wrapper.class)))
                .thenThrow(new RuntimeException("Unknown column / DB down"));

        List<PublicShopBrandDTO> brands = service.getBrands();

        assertNotNull(brands);
        assertTrue(brands.isEmpty());
    }

    @Test
    void parseBrands_返回的列表不可变() {
        stubConfig("[\"甲\",\"乙\"]");
        List<PublicShopBrandDTO> brands = service.getBrands();
        try {
            brands.add(new PublicShopBrandDTO("丙", 9));
            throw new AssertionError("返回的品牌列表必须不可变");
        } catch (UnsupportedOperationException expected) {
            // 预期：不可变
        }
    }
}
