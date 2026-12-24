package com.example.ht.shop.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.newdata.entity.SystemConfig;
import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.shop.entity.ShopInfo;
import com.example.ht.shop.mapper.ShopInfoMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 相册网址（链接店铺）访客按钮「登录模式」配置服务（需求11.1-26）。
 *
 * <p>客户以访客身份打开相册网址链接时，页面上一批按钮（购物车 / 我的订单 / 订阅通知 /
 * 发布商品 / 批量管理 / 批量分享 / 批量转存 / 分类管理 / 关注，以及商品详情页的
 * 立即购买 / 收货地址 / 在线聊天 / 收藏 / 一键转存）需要登录才能操作。
 * 管理端可配置这些按钮的行为：</p>
 * <ul>
 *   <li>模式 1（默认）：需要登录 —— 访客点击时弹登录引导；</li>
 *   <li>模式 2：跳转小程序对应界面 —— 小程序端直接跳内置默认（或管理端自定义）路径。</li>
 * </ul>
 *
 * <p>配置键（与前端 / 管理端约定的契约，不可随意改名）：</p>
 * <ul>
 *   <li>{@link #KEY_BUTTON_LOGIN_MODE} = shop_link_button_login_mode（1 / 2，其它值按 1 处理）</li>
 *   <li>{@link #KEY_BUTTON_JUMP_APPID} = shop_link_button_jump_appid（目标小程序 appId，空则用内置默认）</li>
 *   <li>{@link #KEY_BUTTON_JUMP_PATHS} = shop_link_button_jump_paths（JSON 对象：action → 小程序路径）</li>
 * </ul>
 *
 * <p>需求 8 起支持店铺级覆盖：shop_info 的 button_login_mode / button_jump_app_id /
 * button_jump_paths 优先于平台 system_config；店铺列为 NULL（或模式为 0）时继续沿用平台默认。
 * 这样同一平台下 A、B 两个店铺可以各自选择模式1/模式2，互不影响。</p>
 *
 * <p>设计要点（与 {@link ShopLinkDefaultConfigService} 保持一致）：</p>
 * <ol>
 *   <li>3 个键<b>一次查询</b>取回（{@code config_key IN (...)}），不做 N+1 次 by-key 读取；</li>
 *   <li>任何异常（配置表缺失 / 连接异常 / SQL 报错）都在本类内兜住并打 warn，
 *       降级为内置默认值，<b>绝不因为"配置没配好"导致公开访客接口 500</b>；</li>
 *   <li>mode 非 1/2（含 null、空串、非数字）一律按 1 处理（= 老的"需要登录"行为）；</li>
 *   <li>paths 为空 / 非法 JSON / 非对象时使用内置默认路径表；合法 JSON 则在<b>内置默认表基础上覆盖</b>，
 *       单个路径不以 {@code /} 开头时丢弃该条并回退内置默认；</li>
 *   <li>appId 为空（null / 空串 / 纯空白）时回退 {@link #DEFAULT_JUMP_APP_ID}。</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ShopLinkButtonLoginConfigService {

    /** 登录模式配置键：1=需要登录（默认），2=跳转小程序对应界面。 */
    public static final String KEY_BUTTON_LOGIN_MODE = "shop_link_button_login_mode";
    /** 跳转小程序 appId 配置键；为空时使用 {@link #DEFAULT_JUMP_APP_ID}。 */
    public static final String KEY_BUTTON_JUMP_APPID = "shop_link_button_jump_appid";
    /** 跳转小程序路径表配置键：JSON 对象 action → 小程序路径。 */
    public static final String KEY_BUTTON_JUMP_PATHS = "shop_link_button_jump_paths";

    /** 模式1：需要登录（默认，访客点按钮弹登录引导）。 */
    public static final int MODE_LOGIN_REQUIRED = 1;
    /** 模式2：跳转小程序对应界面。 */
    public static final int MODE_JUMP_MINI_PROGRAM = 2;
    /**
     * 「关」：小程序端链接店铺配置页开关的第一档（不启用自定义）。
     * 与 {@link #MODE_LOGIN_REQUIRED} 的实际行为一致（平台内置默认就是需要登录＝现状），
     * 单独留一个取值只是为了如实记录店主在小程序里选的是"关"还是"1"。
     */
    public static final int MODE_OFF = 0;

    /** 跳转目标小程序 appId 的内置默认值（"我们自己这套小程序"）。 */
    public static final String DEFAULT_JUMP_APP_ID = "wxb8285f5b15969d7b";

    /** 兜底默认路径：未配置的 action 一律跳小程序首页。 */
    public static final String DEFAULT_JUMP_PATH = "/pages/index/index";

    /** 按钮标识常量（与前端 {@code ensureLoginForGuest(actionName)} 的实参一一对应）。 */
    public static final String ACTION_CART = "cart";
    public static final String ACTION_ORDERS = "orders";
    public static final String ACTION_SUBSCRIBE = "subscribe";
    public static final String ACTION_PUBLISH = "publish";
    public static final String ACTION_BATCH_MANAGE = "batch_manage";
    public static final String ACTION_BATCH_SHARE = "batch_share";
    public static final String ACTION_BATCH_TRANSFER = "batch_transfer";
    public static final String ACTION_CATEGORY_MANAGE = "category_manage";
    public static final String ACTION_FOLLOW = "follow";
    public static final String ACTION_UNFOLLOW = "unfollow";
    /** 需求11.1-26 补充：商品详情页/店铺页还有 5 个按钮原先不在任何路径表里（会兜底到首页）。 */
    public static final String ACTION_BUY = "buy";
    public static final String ACTION_ADDRESS = "address";
    public static final String ACTION_CHAT = "chat";
    public static final String ACTION_COLLECT = "collect";
    public static final String ACTION_TRANSFER = "transfer";
    /** 需求 8 补充：自动转存、商品详情、时间组原本复用其它 action，现拆成独立按钮口径。 */
    public static final String ACTION_AUTO_TRANSFER = "auto_transfer";
    public static final String ACTION_PRODUCT_DETAIL = "product_detail";
    public static final String ACTION_TIME_GROUP = "time_group";

    private static final List<String> CONFIG_KEYS = Collections.unmodifiableList(Arrays.asList(
            KEY_BUTTON_LOGIN_MODE, KEY_BUTTON_JUMP_APPID, KEY_BUTTON_JUMP_PATHS));

    /** 内置默认路径表（顺序固定，便于接口返回稳定、便于前端展示）。 */
    private static final Map<String, String> BUILT_IN_JUMP_PATHS;

    static {
        Map<String, String> paths = new LinkedHashMap<>(24);
        // 购物车用 ShoppingCartFull：pages/ShoppingCart/ShoppingCart 是 tabBar 页，
        // navigateTo 跳不过去（只能 switchTab）；ShoppingCartFull 是普通子页，
        // navigateTo 可直达，且与 App 自身"购物车"按钮的跳转目标一致。
        paths.put(ACTION_CART, "/pages/ShoppingCart/ShoppingCartFull");
        paths.put(ACTION_ORDERS, "/subpages/order/order");
        paths.put(ACTION_SUBSCRIBE, "/subpages/mailbox/subscriberList");
        paths.put(ACTION_PUBLISH, "/subpages/shop/addProduct/addProduct");
        paths.put(ACTION_BATCH_MANAGE, "/subpages/shop/batchProduct/batchProduct");
        paths.put(ACTION_BATCH_SHARE, "/subpages/shop/batchShare/batchShare");
        paths.put(ACTION_BATCH_TRANSFER, "/subpages/shop/batchTransfer/batchTransfer");
        paths.put(ACTION_CATEGORY_MANAGE, "/subpages/shop/myProductList/myProductList");
        paths.put(ACTION_FOLLOW, DEFAULT_JUMP_PATH);
        paths.put(ACTION_UNFOLLOW, DEFAULT_JUMP_PATH);
        // 需求11.1-26 补充：原先这 5 个 action 不在表里，会兜底到 /pages/index/index，
        // 客户点「立即购买 / 收货地址 / 在线聊天 / 收藏 / 转存」会被扔到首页。
        // 路径均已核对存在于小程序 pages.json，且不依赖入参即可打开（与前端
        // my-shop/utils/shopLinkButtonLogin.js、管理端 SHOP_LINK_BUTTON_ACTIONS 三处保持一致）。
        // 立即购买 → 确认订单页（与 SelectSpecDialog 的 buy 分支最终落点一致）
        paths.put(ACTION_BUY, "/subpages/order/confirm");
        // 收货地址 → 地址列表页（与商品详情页 handleCurrentAddressEdit 的跳转目标一致）
        paths.put(ACTION_ADDRESS, "/subpages/mine/address/address-list");
        // 在线聊天 → 聊天/消息列表页（具体会话页 messageDetail 需要 toUserId，静态路径带不了）
        paths.put(ACTION_CHAT, "/subpages/mailbox/chatList");
        // 收藏 → tabBar「我的」（App 内没有"我的收藏"列表页，且收藏本身需要登录）
        paths.put(ACTION_COLLECT, "/pages/mine/mine");
        // 一键转存 → 自动转存设置页（单个商品转存页 transferProduct 需要 transferId）
        paths.put(ACTION_TRANSFER, "/subpages/shop/autoTransfer/autoTransfer");
        // 需求 8：自动转存 / 商品详情 / 时间组各自独立，避免都兜底到首页。
        // 商品详情与时间组在运行时还会带具体商品 id / 日期参数覆盖该静态默认值。
        paths.put(ACTION_AUTO_TRANSFER, "/subpages/shop/autoTransfer/autoTransfer");
        paths.put(ACTION_PRODUCT_DETAIL, "/subpages/shop/productDetail/productDetail");
        paths.put(ACTION_TIME_GROUP, "/subpages/user/dateProducts");
        BUILT_IN_JUMP_PATHS = Collections.unmodifiableMap(paths);
    }

    /** 仅用于解析 paths 配置的 JSON；解析失败按"未配置"处理，不向外抛。 */
    private static final ObjectMapper PATH_JSON_MAPPER = new ObjectMapper();

    private final SystemConfigService systemConfigService;
    /** 店铺级覆盖配置读取；店铺行不存在或查询异常时由 getConfig 降级到平台默认。 */
    private final ShopInfoMapper shopInfoMapper;

    /**
     * 读取访客按钮登录模式配置（3 个键一次查询）。
     *
     * @return 永不为 null；缺配置 / 异常时返回内置默认值（mode=1、默认 appId、内置路径表）
     */
    public ShopLinkButtonLoginConfig getConfig() {
        Map<String, String> rawValues = loadRawValues();
        return ShopLinkButtonLoginConfig.of(
                parseMode(rawValues.get(KEY_BUTTON_LOGIN_MODE)),
                resolveAppId(rawValues.get(KEY_BUTTON_JUMP_APPID)),
                parseJumpPaths(rawValues.get(KEY_BUTTON_JUMP_PATHS)));
    }

    /**
     * 按店铺 id 读取实际生效配置（店铺覆盖 > 平台默认 > 内置默认）。
     *
     * <p>公开接口通常已经拿到 ShopInfo，优先调用 {@link #getConfig(ShopInfo)} 避免重复查库；
     * 本方法供只拿到 shopId 的调用方使用。店铺不存在或查询异常时按平台默认处理，绝不向上抛错。</p>
     *
     * @param shopId 店铺 id；null 等价于读取平台默认
     * @return 已合并的生效配置
     */
    public ShopLinkButtonLoginConfig getConfig(Long shopId) {
        if (shopId == null) {
            return getConfig();
        }
        try {
            return getConfig(shopInfoMapper.selectById(shopId));
        } catch (Exception e) {
            log.warn("读取店铺级访客按钮配置失败，降级为平台默认: shopId={}, error={}", shopId, e.toString());
            return getConfig();
        }
    }

    /**
     * 按店铺实体读取实际生效配置。
     *
     * <p>合并规则：</p>
     * <ol>
     *   <li>模式：店铺列为 1/2 时直接生效；NULL、0 或非法值沿用平台默认；</li>
     *   <li>appId：店铺值非空时生效，否则沿用平台值；</li>
     *   <li>路径：先取平台配置（平台再以内置表为底），再用店铺 JSON 覆盖单条 action。</li>
     * </ol>
     *
     * @param shop 当前店铺；null 时等价于读取平台默认
     * @return 已合并的生效配置
     */
    public ShopLinkButtonLoginConfig getConfig(ShopInfo shop) {
        Map<String, String> rawValues = loadRawValues();
        ShopLinkButtonLoginConfig platformConfig = ShopLinkButtonLoginConfig.of(
                parseMode(rawValues.get(KEY_BUTTON_LOGIN_MODE)),
                resolveAppId(rawValues.get(KEY_BUTTON_JUMP_APPID)),
                parseJumpPaths(rawValues.get(KEY_BUTTON_JUMP_PATHS)));
        if (shop == null) {
            return platformConfig;
        }

        // 店铺模式为 NULL/0 表示“跟随平台默认”，不能把 0 当成有效模式下发。
        int effectiveMode = resolveShopMode(shop.getButtonLoginMode(), platformConfig.getButtonLoginMode());
        String shopAppId = trimToNull(shop.getButtonJumpAppId());
        String effectiveAppId = shopAppId != null ? shopAppId : platformConfig.getButtonJumpAppId();
        Map<String, String> effectivePaths = overlayJumpPaths(
                platformConfig.getButtonJumpPaths(),
                trimToNull(shop.getButtonJumpPaths()),
                "shop_info.button_jump_paths");
        return ShopLinkButtonLoginConfig.of(effectiveMode, effectiveAppId, effectivePaths);
    }

    /** 内置默认路径表（不可变副本），未配置的 action 也在这里查到 {@link #DEFAULT_JUMP_PATH}。 */
    public static Map<String, String> builtInJumpPaths() {
        return BUILT_IN_JUMP_PATHS;
    }

    /** 单条路径的内置默认值：内置表里没有该 action 时返回 {@link #DEFAULT_JUMP_PATH}。 */
    public static String builtInJumpPath(String actionName) {
        String builtIn = BUILT_IN_JUMP_PATHS.get(actionName);
        return builtIn != null ? builtIn : DEFAULT_JUMP_PATH;
    }

    /**
     * 非 1 / 2 的 mode 一律按 1（需要登录）处理。
     *
     * <p>需求11.1-26 后补：小程序端链接店铺配置页的开关有「关 / 1 / 2」三档，
     * 「关」会把这个键写成 "0"（＝不启用自定义，沿用平台默认）。0 是预期内的取值，
     * 不作为非法配置打 warn，行为与 1（需要登录＝平台默认＝现状）一致。</p>
     */
    private int parseMode(String rawMode) {
        String mode = trimToNull(rawMode);
        if (mode == null) {
            return MODE_LOGIN_REQUIRED;
        }
        if (String.valueOf(MODE_JUMP_MINI_PROGRAM).equals(mode)) {
            return MODE_JUMP_MINI_PROGRAM;
        }
        if (String.valueOf(MODE_OFF).equals(mode)) {
            // 小程序端开关的「关」：不启用自定义 → 按平台默认（需要登录）处理
            return MODE_LOGIN_REQUIRED;
        }
        if (!String.valueOf(MODE_LOGIN_REQUIRED).equals(mode)) {
            log.warn("访客按钮登录模式配置非法，按需要登录处理: key={}, value={}", KEY_BUTTON_LOGIN_MODE, mode);
        }
        return MODE_LOGIN_REQUIRED;
    }

    /**
     * 解析店铺级模式：只有 1/2 才覆盖平台默认。
     * 0 是旧版小程序开关的“关”（跟随平台），NULL 表示从未配置，两者都必须回退到平台值。
     */
    private int resolveShopMode(Integer rawShopMode, int platformMode) {
        if (rawShopMode == null || rawShopMode == MODE_OFF) {
            return platformMode;
        }
        if (rawShopMode == MODE_LOGIN_REQUIRED || rawShopMode == MODE_JUMP_MINI_PROGRAM) {
            return rawShopMode;
        }
        log.warn("店铺级访客按钮登录模式非法，按平台默认处理: shopMode={}, platformMode={}",
                rawShopMode, platformMode);
        return platformMode;
    }

    /** appId 为空时回退内置默认值。 */
    private String resolveAppId(String rawAppId) {
        String appId = trimToNull(rawAppId);
        return appId != null ? appId : DEFAULT_JUMP_APP_ID;
    }

    /**
     * 解析 paths 配置：在内置默认表基础上覆盖管理端配置的合法项。
     *
     * <p>为空 / 非法 JSON / 非对象 → 直接返回内置默认表；单条路径不以 {@code /} 开头 → 丢弃该条并 warn。</p>
     */
    private Map<String, String> parseJumpPaths(String rawPaths) {
        return overlayJumpPaths(BUILT_IN_JUMP_PATHS, rawPaths, KEY_BUTTON_JUMP_PATHS);
    }

    /**
     * 在给定基础路径表上叠加一份 JSON 配置（平台默认和店铺覆盖共用同一套校验规则）。
     *
     * @param basePaths 基础路径表（内置默认或平台已合并路径）
     * @param rawPaths  JSON 对象字符串；空值表示不覆盖
     * @param sourceKey 日志用的配置来源，便于区分平台键和 shop_info 列
     * @return 不可变的合并后路径表
     */
    private Map<String, String> overlayJumpPaths(Map<String, String> basePaths, String rawPaths, String sourceKey) {
        Map<String, String> base = basePaths == null ? BUILT_IN_JUMP_PATHS : basePaths;
        Map<String, String> paths = new LinkedHashMap<>(base);
        String json = trimToNull(rawPaths);
        if (json == null) {
            log.debug("访客按钮跳转路径未配置，沿用基础路径表: source={}", sourceKey);
            return Collections.unmodifiableMap(paths);
        }

        Map<?, ?> parsed = parseJsonObject(json);
        if (parsed == null) {
            log.warn("访客按钮跳转路径配置非法 JSON，沿用基础路径表: source={}, value={}", sourceKey, json);
            return Collections.unmodifiableMap(paths);
        }

        for (Map.Entry<?, ?> entry : parsed.entrySet()) {
            if (entry.getKey() == null) {
                continue;
            }
            String action = String.valueOf(entry.getKey()).trim();
            if (action.isEmpty()) {
                continue;
            }
            String path = entry.getValue() == null ? null : trimToNull(String.valueOf(entry.getValue()));
            if (path == null) {
                // 空值 = 该条不覆盖，保留内置默认
                continue;
            }
            if (!path.startsWith("/")) {
                log.warn("访客按钮跳转路径校验失败（必须以 / 开头），已丢弃该条并保留基础值: source={}, action={}, path={}",
                        sourceKey, action, path);
                continue;
            }
            paths.put(action, path);
        }
        return Collections.unmodifiableMap(paths);
    }

    /** 解析成 JSON 对象；非对象 / 非法 JSON / 任何异常都返回 null。 */
    private Map<?, ?> parseJsonObject(String json) {
        try {
            Map<?, ?> parsed = PATH_JSON_MAPPER.readValue(json, Map.class);
            return parsed == null ? Collections.emptyMap() : parsed;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 一次查询取回 3 个键的原始值；任何异常都降级为「未配置」。
     */
    private Map<String, String> loadRawValues() {
        try {
            List<SystemConfig> configs = systemConfigService.list(
                    new LambdaQueryWrapper<SystemConfig>().in(SystemConfig::getConfigKey, CONFIG_KEYS));
            if (configs == null || configs.isEmpty()) {
                return Collections.emptyMap();
            }
            Map<String, String> values = new HashMap<>(8);
            for (SystemConfig config : configs) {
                if (config == null || config.getConfigKey() == null) {
                    continue;
                }
                values.put(config.getConfigKey(), config.getConfigValue());
            }
            return values;
        } catch (Exception e) {
            log.warn("读取访客按钮登录模式配置失败，按内置默认值处理: keys={}, error={}", CONFIG_KEYS, e.toString());
            return Collections.emptyMap();
        }
    }

    /** 空白（含全角空格）转 null，非空则去除首尾空白。 */
    private static String trimToNull(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = StringUtils.trimWhitespace(raw);
        return (trimmed == null || trimmed.isEmpty()) ? null : trimmed;
    }

    /**
     * 访客按钮登录模式配置（不可变）。任何字段都已有内置默认值，永不为 null。
     */
    @Getter
    public static class ShopLinkButtonLoginConfig {

        /** 1=需要登录，2=跳转小程序对应界面。 */
        private final int buttonLoginMode;
        /** 跳转目标小程序 appId（已回退内置默认值，不会为 null/空）。 */
        private final String buttonJumpAppId;
        /** action → 小程序路径（已合并内置默认，不可变，不会为 null）。 */
        private final Map<String, String> buttonJumpPaths;

        private ShopLinkButtonLoginConfig(int buttonLoginMode, String buttonJumpAppId,
                                         Map<String, String> buttonJumpPaths) {
            this.buttonLoginMode = buttonLoginMode;
            this.buttonJumpAppId = buttonJumpAppId;
            this.buttonJumpPaths = buttonJumpPaths;
        }

        /** 全内置默认值（管理端未配置 / 配置读取异常时使用）。 */
        public static ShopLinkButtonLoginConfig defaults() {
            return new ShopLinkButtonLoginConfig(MODE_LOGIN_REQUIRED, DEFAULT_JUMP_APP_ID, BUILT_IN_JUMP_PATHS);
        }

        public static ShopLinkButtonLoginConfig of(int buttonLoginMode, String buttonJumpAppId,
                                                   Map<String, String> buttonJumpPaths) {
            return new ShopLinkButtonLoginConfig(
                    buttonLoginMode,
                    buttonJumpAppId,
                    buttonJumpPaths == null ? BUILT_IN_JUMP_PATHS : buttonJumpPaths);
        }

        /** 是否走"跳转小程序"模式。 */
        public boolean isJumpToMiniProgramMode() {
            return buttonLoginMode == MODE_JUMP_MINI_PROGRAM;
        }

        /** 取某 action 的跳转路径；未配置该 action 时回退 {@link #DEFAULT_JUMP_PATH}。 */
        public String jumpPath(String actionName) {
            String path = actionName == null ? null : buttonJumpPaths.get(actionName);
            return path != null ? path : DEFAULT_JUMP_PATH;
        }
    }
}
