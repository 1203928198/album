package com.example.ht.shop.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.example.ht.newdata.entity.SystemConfig;
import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.shop.entity.ShopInfo;
import com.example.ht.shop.mapper.ShopInfoMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 需求11.1-26：链接店铺（相册网址）访客按钮登录模式自定义配置。
 *
 * <p>覆盖点：3 键一次查完、缺配置 / 非法 mode / 非法 JSON / 查询异常全部降级为内置默认且不抛出、
 * 路径必须以 / 开头（否则丢弃回退默认）、appId 空白回退内置默认、未配置 action 回退首页。</p>
 */
class ShopLinkButtonLoginConfigServiceTest {

    private SystemConfigService systemConfigService;
    private ShopInfoMapper shopInfoMapper;
    private ShopLinkButtonLoginConfigService service;

    @BeforeEach
    void setUp() {
        systemConfigService = mock(SystemConfigService.class);
        shopInfoMapper = mock(ShopInfoMapper.class);
        service = new ShopLinkButtonLoginConfigService(systemConfigService, shopInfoMapper);
    }

    private static SystemConfig config(String key, String value) {
        SystemConfig config = new SystemConfig();
        config.setConfigKey(key);
        config.setConfigValue(value);
        return config;
    }

    private void stubConfigs(SystemConfig... configs) {
        when(systemConfigService.list(any(Wrapper.class)))
                .thenReturn(new ArrayList<>(Arrays.asList(configs)));
    }

    /** 构造店铺行；三个店铺级字段都允许为空，以覆盖“跟随平台默认”的存量场景。 */
    private static ShopInfo shop(Long id, Integer mode, String appId, String paths) {
        ShopInfo shop = new ShopInfo();
        shop.setId(id);
        shop.setButtonLoginMode(mode);
        shop.setButtonJumpAppId(appId);
        shop.setButtonJumpPaths(paths);
        return shop;
    }

    @Test
    void getConfig_未配置任何项_返回内置默认值且只查一次库() {
        when(systemConfigService.list(any(Wrapper.class))).thenReturn(Collections.emptyList());

        ShopLinkButtonLoginConfigService.ShopLinkButtonLoginConfig config = service.getConfig();

        assertEquals(1, config.getButtonLoginMode());
        assertFalse(config.isJumpToMiniProgramMode());
        assertEquals("wxb8285f5b15969d7b", config.getButtonJumpAppId());
        assertEquals("/pages/ShoppingCart/ShoppingCartFull", config.jumpPath("cart"));
        assertEquals("/subpages/order/order", config.jumpPath("orders"));
        assertEquals("/subpages/mailbox/subscriberList", config.jumpPath("subscribe"));
        assertEquals("/subpages/shop/addProduct/addProduct", config.jumpPath("publish"));
        assertEquals("/subpages/shop/batchProduct/batchProduct", config.jumpPath("batch_manage"));
        assertEquals("/subpages/shop/batchShare/batchShare", config.jumpPath("batch_share"));
        assertEquals("/subpages/shop/batchTransfer/batchTransfer", config.jumpPath("batch_transfer"));
        assertEquals("/subpages/shop/myProductList/myProductList", config.jumpPath("category_manage"));
        assertEquals("/pages/index/index", config.jumpPath("follow"));
        assertEquals("/pages/index/index", config.jumpPath("unfollow"));
        // 需求11.1-26 补充的 5 个按钮：必须各有自己的落点，不能再兜底到首页
        assertEquals("/subpages/order/confirm", config.jumpPath("buy"));
        assertEquals("/subpages/mine/address/address-list", config.jumpPath("address"));
        assertEquals("/subpages/mailbox/chatList", config.jumpPath("chat"));
        assertEquals("/pages/mine/mine", config.jumpPath("collect"));
        assertEquals("/subpages/shop/autoTransfer/autoTransfer", config.jumpPath("transfer"));
        // 需求 8：自动转存 / 商品详情 / 时间组必须是独立 action，不能互相复用
        assertEquals("/subpages/shop/autoTransfer/autoTransfer", config.jumpPath("auto_transfer"));
        assertEquals("/subpages/shop/productDetail/productDetail", config.jumpPath("product_detail"));
        assertEquals("/subpages/user/dateProducts", config.jumpPath("time_group"));
        // 未配置的 action 也必须有兜底路径，不能返回 null 让前端 navigateTo 崩
        assertEquals("/pages/index/index", config.jumpPath("unknown_action"));
        assertEquals("/pages/index/index", config.jumpPath(null));
        // 3 个键必须一次查完，不能退化成 3 次 by-key 查询
        verify(systemConfigService, times(1)).list(any(Wrapper.class));
    }

    @Test
    void getConfig_模式2且配置齐全_按配置返回并覆盖内置路径() {
        stubConfigs(
                config(ShopLinkButtonLoginConfigService.KEY_BUTTON_LOGIN_MODE, "2"),
                config(ShopLinkButtonLoginConfigService.KEY_BUTTON_JUMP_APPID, "wx0000000000000001"),
                config(ShopLinkButtonLoginConfigService.KEY_BUTTON_JUMP_PATHS,
                        "{\"cart\":\"/pages/Cart/Cart\",\"orders\":\"/pages/Order/Order\"}"));

        ShopLinkButtonLoginConfigService.ShopLinkButtonLoginConfig config = service.getConfig();

        assertEquals(2, config.getButtonLoginMode());
        assertTrue(config.isJumpToMiniProgramMode());
        assertEquals("wx0000000000000001", config.getButtonJumpAppId());
        assertEquals("/pages/Cart/Cart", config.jumpPath("cart"));
        assertEquals("/pages/Order/Order", config.jumpPath("orders"));
        // JSON 里没配的项仍然保留内置默认
        assertEquals("/subpages/shop/batchShare/batchShare", config.jumpPath("batch_share"));
        assertEquals("/pages/index/index", config.jumpPath("follow"));
    }

    @Test
    void getConfig_模式值非1非2_一律按需要登录处理() {
        for (String invalidMode : new String[]{"3", "0", "-1", "abc", "", "   "}) {
            stubConfigs(config(ShopLinkButtonLoginConfigService.KEY_BUTTON_LOGIN_MODE, invalidMode));
            assertEquals(1, service.getConfig().getButtonLoginMode(), "非法 mode 应降级为1: " + invalidMode);
        }
    }

    @Test
    void getConfig_模式带首尾空白_仍能识别() {
        stubConfigs(config(ShopLinkButtonLoginConfigService.KEY_BUTTON_LOGIN_MODE, "  2  "));
        assertEquals(2, service.getConfig().getButtonLoginMode());
    }

    @Test
    void getConfig_路径配置为非法JSON_回退内置默认路径表() {
        for (String invalidJson : new String[]{"not-json", "{\"cart\":", "[\"cart\"]", "\"cart\"", "123"}) {
            stubConfigs(
                    config(ShopLinkButtonLoginConfigService.KEY_BUTTON_LOGIN_MODE, "2"),
                    config(ShopLinkButtonLoginConfigService.KEY_BUTTON_JUMP_PATHS, invalidJson));
            ShopLinkButtonLoginConfigService.ShopLinkButtonLoginConfig config = service.getConfig();
            assertEquals("/pages/ShoppingCart/ShoppingCartFull", config.jumpPath("cart"),
                    "非法 JSON 应回退内置默认: " + invalidJson);
        }
    }

    @Test
    void getConfig_路径不以斜杠开头_丢弃该条并回退内置默认() {
        stubConfigs(
                config(ShopLinkButtonLoginConfigService.KEY_BUTTON_LOGIN_MODE, "2"),
                config(ShopLinkButtonLoginConfigService.KEY_BUTTON_JUMP_PATHS,
                        "{\"cart\":\"pages/Cart/Cart\",\"orders\":\"  /pages/Order/Order  \","
                                + "\"publish\":\"\",\"batch_share\":null}"));

        ShopLinkButtonLoginConfigService.ShopLinkButtonLoginConfig config = service.getConfig();

        // 不以 / 开头 → 丢弃 → 回退内置默认
        assertEquals("/pages/ShoppingCart/ShoppingCartFull", config.jumpPath("cart"));
        // 合法但带首尾空白 → trim 后生效
        assertEquals("/pages/Order/Order", config.jumpPath("orders"));
        // 空串 / null → 不覆盖，保留内置默认
        assertEquals("/subpages/shop/addProduct/addProduct", config.jumpPath("publish"));
        assertEquals("/subpages/shop/batchShare/batchShare", config.jumpPath("batch_share"));
    }

    @Test
    void getConfig_appId为空白_回退内置默认appId() {
        for (String blankAppId : new String[]{"", "   ", "\u3000\u3000"}) {
            stubConfigs(config(ShopLinkButtonLoginConfigService.KEY_BUTTON_JUMP_APPID, blankAppId));
            assertEquals("wxb8285f5b15969d7b", service.getConfig().getButtonJumpAppId());
        }
    }

    @Test
    void getConfig_配置查询抛异常_降级为内置默认不向上抛出_接口不会500() {
        when(systemConfigService.list(any(Wrapper.class)))
                .thenThrow(new RuntimeException("Unknown column / DB down"));

        ShopLinkButtonLoginConfigService.ShopLinkButtonLoginConfig config = service.getConfig();

        assertEquals(1, config.getButtonLoginMode());
        assertEquals("wxb8285f5b15969d7b", config.getButtonJumpAppId());
        assertEquals("/pages/ShoppingCart/ShoppingCartFull", config.jumpPath("cart"));
    }

    @Test
    void getConfig_配置表返回null_降级为内置默认() {
        when(systemConfigService.list(any(Wrapper.class))).thenReturn(null);

        ShopLinkButtonLoginConfigService.ShopLinkButtonLoginConfig config = service.getConfig();

        assertEquals(1, config.getButtonLoginMode());
        assertEquals("wxb8285f5b15969d7b", config.getButtonJumpAppId());
        assertEquals(18, config.getButtonJumpPaths().size());
    }

    @Test
    void builtInJumpPaths_不可修改且覆盖18个按钮() {
        Map<String, String> paths = ShopLinkButtonLoginConfigService.builtInJumpPaths();

        assertEquals(18, paths.size());
        assertEquals("/pages/ShoppingCart/ShoppingCartFull", paths.get("cart"));
        assertEquals("/pages/index/index", paths.get("follow"));
        assertEquals("/pages/index/index", paths.get("unfollow"));
        // 补充的 5 个按钮
        assertEquals("/subpages/order/confirm", paths.get("buy"));
        assertEquals("/subpages/mine/address/address-list", paths.get("address"));
        assertEquals("/subpages/mailbox/chatList", paths.get("chat"));
        assertEquals("/pages/mine/mine", paths.get("collect"));
        assertEquals("/subpages/shop/autoTransfer/autoTransfer", paths.get("transfer"));
        assertEquals("/subpages/shop/autoTransfer/autoTransfer", paths.get("auto_transfer"));
        assertEquals("/subpages/shop/productDetail/productDetail", paths.get("product_detail"));
        assertEquals("/subpages/user/dateProducts", paths.get("time_group"));
        try {
            paths.put("cart", "/hacked");
            throw new AssertionError("内置默认路径表必须不可修改");
        } catch (UnsupportedOperationException expected) {
            // 预期：不可变
        }
    }

    @Test
    void shopLinkButtonLoginConfig_defaults_等于内置默认且路径不可修改() {
        ShopLinkButtonLoginConfigService.ShopLinkButtonLoginConfig config =
                ShopLinkButtonLoginConfigService.ShopLinkButtonLoginConfig.defaults();

        assertEquals(1, config.getButtonLoginMode());
        assertFalse(config.isJumpToMiniProgramMode());
        assertEquals("wxb8285f5b15969d7b", config.getButtonJumpAppId());
        assertSame(ShopLinkButtonLoginConfigService.builtInJumpPaths(), config.getButtonJumpPaths());
    }

    @Test
    void shopLinkButtonLoginConfig_paths为null时回退内置默认_不返回null() {
        ShopLinkButtonLoginConfigService.ShopLinkButtonLoginConfig config =
                ShopLinkButtonLoginConfigService.ShopLinkButtonLoginConfig.of(2, "wx1", null);

        assertNotNull(config.getButtonJumpPaths());
        assertEquals("/pages/index/index", config.jumpPath("nothing"));
    }

    @Test
    void getConfig_两个店铺独立配置_模式互不影响() {
        // 平台默认模式1；店铺A覆盖为2，店铺B未配置（NULL）继续跟随平台。
        stubConfigs(config(ShopLinkButtonLoginConfigService.KEY_BUTTON_LOGIN_MODE, "1"));

        ShopLinkButtonLoginConfigService.ShopLinkButtonLoginConfig shopA =
                service.getConfig(shop(101L, 2, null, null));
        ShopLinkButtonLoginConfigService.ShopLinkButtonLoginConfig shopB =
                service.getConfig(shop(102L, null, null, null));

        assertEquals(2, shopA.getButtonLoginMode());
        assertTrue(shopA.isJumpToMiniProgramMode());
        assertEquals(1, shopB.getButtonLoginMode());
        assertFalse(shopB.isJumpToMiniProgramMode());
    }

    @Test
    void getConfig_店铺模式为0或null_跟随平台默认() {
        stubConfigs(config(ShopLinkButtonLoginConfigService.KEY_BUTTON_LOGIN_MODE, "2"));

        assertEquals(2, service.getConfig(shop(101L, 0, null, null)).getButtonLoginMode());
        assertEquals(2, service.getConfig(shop(102L, null, null, null)).getButtonLoginMode());
    }

    @Test
    void getConfig_店铺appId和路径_覆盖平台默认的对应项() {
        stubConfigs(
                config(ShopLinkButtonLoginConfigService.KEY_BUTTON_LOGIN_MODE, "2"),
                config(ShopLinkButtonLoginConfigService.KEY_BUTTON_JUMP_APPID, "wx_platform"),
                config(ShopLinkButtonLoginConfigService.KEY_BUTTON_JUMP_PATHS,
                        "{\"cart\":\"/platform/cart\",\"orders\":\"/platform/orders\"}"));

        ShopLinkButtonLoginConfigService.ShopLinkButtonLoginConfig config = service.getConfig(
                shop(101L, 2, "wx_shop", "{\"cart\":\"/shop/cart\"}"));

        assertEquals("wx_shop", config.getButtonJumpAppId());
        assertEquals("/shop/cart", config.jumpPath("cart"));
        // 店铺只覆盖 cart，orders 继续用平台值；未配置的 action 继续用内置默认
        assertEquals("/platform/orders", config.jumpPath("orders"));
        assertEquals("/subpages/shop/batchShare/batchShare", config.jumpPath("batch_share"));
    }

    @Test
    void getConfig_按店铺id查询异常_降级平台默认不向上抛出() {
        stubConfigs(config(ShopLinkButtonLoginConfigService.KEY_BUTTON_LOGIN_MODE, "2"));
        when(shopInfoMapper.selectById(101L)).thenThrow(new RuntimeException("DB down"));

        ShopLinkButtonLoginConfigService.ShopLinkButtonLoginConfig config = service.getConfig(101L);

        assertEquals(2, config.getButtonLoginMode());
        assertEquals("/pages/ShoppingCart/ShoppingCartFull", config.jumpPath("cart"));
    }
}
