package com.example.ht.shop.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.newdata.entity.SystemConfig;
import com.example.ht.newdata.service.SystemConfigService;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 相册网址链接默认值配置服务（需求11）。
 *
 * <p>管理端在 {@code system_config} 表按固定键配置「相册网址」的默认标题/关键字/描述/图标，
 * 商家自己填了就用商家的；商家为空（null / 空串 / 纯空白）时回退管理端默认值；默认值也没有则为 null。</p>
 *
 * <p>配置键（与前端 / 管理端约定的契约，不可随意改名）：</p>
 * <ul>
 *   <li>{@link #KEY_DEFAULT_TITLE} = shop_link_default_title（≤60）</li>
 *   <li>{@link #KEY_DEFAULT_KEYWORDS} = shop_link_default_keywords（≤100）</li>
 *   <li>{@link #KEY_DEFAULT_DESCRIPTION} = shop_link_default_description（≤200）</li>
 *   <li>{@link #KEY_DEFAULT_ICON} = shop_link_default_icon（≤500）</li>
 * </ul>
 *
 * <p>设计要点：</p>
 * <ol>
 *   <li>4 个键<b>一次查询</b>取回（{@code config_key IN (...)}），不做 N+1 次 by-key 读取；</li>
 *   <li>任何异常（配置表缺失/连接异常/SQL 报错）都在本类内兜住并打 warn，返回全 null 默认值，
 *       <b>绝不因为"默认值没配"导致上层接口 500</b>；</li>
 *   <li>超长默认值选择「截断 + warn 日志」而不是「忽略」：管理端配置一眼可见生效结果，
 *       避免"配了但整个默认值被静默丢弃"引发新的"无生效"投诉；</li>
 *   <li>空白判断使用 {@link StringUtils#trimWhitespace(String)}，全角空格（U+3000）同样视为空。</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ShopLinkDefaultConfigService {

    /** 默认标题配置键（≤60 字符）。 */
    public static final String KEY_DEFAULT_TITLE = "shop_link_default_title";
    /** 默认关键词配置键（≤100 字符）。 */
    public static final String KEY_DEFAULT_KEYWORDS = "shop_link_default_keywords";
    /** 默认描述配置键（≤200 字符）。 */
    public static final String KEY_DEFAULT_DESCRIPTION = "shop_link_default_description";
    /** 默认图标配置键（≤500 字符，URL 或 docId）。 */
    public static final String KEY_DEFAULT_ICON = "shop_link_default_icon";

    /** 长度上限：与商家侧 {@code POST /shop/update} 校验保持一致。 */
    public static final int MAX_TITLE_LENGTH = 60;
    public static final int MAX_KEYWORDS_LENGTH = 100;
    public static final int MAX_DESCRIPTION_LENGTH = 200;
    public static final int MAX_ICON_LENGTH = 500;

    private static final List<String> DEFAULT_KEYS = Collections.unmodifiableList(Arrays.asList(
            KEY_DEFAULT_TITLE, KEY_DEFAULT_KEYWORDS, KEY_DEFAULT_DESCRIPTION, KEY_DEFAULT_ICON));

    private final SystemConfigService systemConfigService;

    /**
     * 读取管理端配置的 4 个默认值（一次查询）。
     *
     * @return 永不为 null；缺配置/异常时为全 null 的默认值对象
     */
    public ShopLinkDefaults getDefaults() {
        Map<String, String> rawValues = loadRawValues();
        if (rawValues.isEmpty()) {
            // "管理端一个默认值都没配"是长期正常态，用 debug 记录避免高频 warn 刷日志
            log.debug("相册网址默认配置为空，4 个键均未配置: keys={}", DEFAULT_KEYS);
            return ShopLinkDefaults.empty();
        }
        ShopLinkDefaults defaults = ShopLinkDefaults.of(
                truncate(KEY_DEFAULT_TITLE, trimToNull(rawValues.get(KEY_DEFAULT_TITLE)), MAX_TITLE_LENGTH),
                truncate(KEY_DEFAULT_ICON, trimToNull(rawValues.get(KEY_DEFAULT_ICON)), MAX_ICON_LENGTH),
                truncate(KEY_DEFAULT_KEYWORDS, trimToNull(rawValues.get(KEY_DEFAULT_KEYWORDS)), MAX_KEYWORDS_LENGTH),
                truncate(KEY_DEFAULT_DESCRIPTION, trimToNull(rawValues.get(KEY_DEFAULT_DESCRIPTION)), MAX_DESCRIPTION_LENGTH));
        log.debug("相册网址默认配置读取完成: title={}, icon={}, keywords={}, description={}",
                defaults.getTitle() != null, defaults.getIcon() != null,
                defaults.getKeywords() != null, defaults.getDescription() != null);
        return defaults;
    }

    /** 商家值为空时取默认值，否则取商家值。 */
    public static String effective(String merchantValue, String defaultValue) {
        String normalizedMerchantValue = trimToNull(merchantValue);
        return normalizedMerchantValue != null ? normalizedMerchantValue : defaultValue;
    }

    /** 空白（含全角空格）转 null，非空则去除首尾空白。 */
    public static String trimToNull(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = StringUtils.trimWhitespace(raw);
        return (trimmed == null || trimmed.isEmpty()) ? null : trimmed;
    }

    /**
     * 一次查询取回 4 个键的原始值；任何异常都降级为「无默认值」。
     */
    private Map<String, String> loadRawValues() {
        try {
            List<SystemConfig> configs = systemConfigService.list(
                    new LambdaQueryWrapper<SystemConfig>().in(SystemConfig::getConfigKey, DEFAULT_KEYS));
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
            log.warn("读取相册网址默认配置失败，按无默认值处理: keys={}, error={}", DEFAULT_KEYS, e.toString());
            return Collections.emptyMap();
        }
    }

    private String truncate(String configKey, String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        log.warn("相册网址默认配置超长已截断: key={}, maxLength={}, actualLength={}", configKey, maxLength, value.length());
        return value.substring(0, maxLength);
    }

    /**
     * 相册网址 4 个默认值（不可变）。全部为 null 表示管理端未配置任何默认值。
     */
    @Getter
    public static class ShopLinkDefaults {

        private final String title;
        private final String icon;
        private final String keywords;
        private final String description;

        private ShopLinkDefaults(String title, String icon, String keywords, String description) {
            this.title = title;
            this.icon = icon;
            this.keywords = keywords;
            this.description = description;
        }

        public static ShopLinkDefaults empty() {
            return new ShopLinkDefaults(null, null, null, null);
        }

        public static ShopLinkDefaults of(String title, String icon, String keywords, String description) {
            return new ShopLinkDefaults(title, icon, keywords, description);
        }

        /** 4 个默认值是否都为空（可用于跳过无意义的回退处理）。 */
        public boolean isEmpty() {
            return title == null && icon == null && keywords == null && description == null;
        }

        /** 生效标题：商家优先，商家为空回退默认值。 */
        public String effectiveTitle(String merchantValue) {
            return effective(merchantValue, title);
        }

        /** 生效图标：商家优先，商家为空回退默认值。 */
        public String effectiveIcon(String merchantValue) {
            return effective(merchantValue, icon);
        }

        /** 生效关键词：商家优先，商家为空回退默认值。 */
        public String effectiveKeywords(String merchantValue) {
            return effective(merchantValue, keywords);
        }

        /** 生效描述：商家优先，商家为空回退默认值。 */
        public String effectiveDescription(String merchantValue) {
            return effective(merchantValue, description);
        }
    }
}
