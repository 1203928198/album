package com.example.ht.shop.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.newdata.entity.SystemConfig;
import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.publicapi.dto.PublicShopBrandDTO;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * 链接店铺（需求11.1-28「风格2 网格 + 品牌侧栏」）品牌筛选列表配置服务。
 *
 * <p>管理端在 {@code system_config} 表按固定键 {@link #KEY_SHOP_BRAND_LIST} 维护品牌列表，
 * 访客侧接口 {@code GET /public/shop/{shopLink}/brands} 读它下发给前端做左侧品牌栏。
 * 数据后期由甲方往配置里直接加行，服务端不做白名单校验。</p>
 *
 * <p>配置值是一个 JSON 数组，<b>两种写法都要能读</b>：</p>
 * <ul>
 *   <li>纯字符串数组：{@code ["PUMA/彪马","Mizuno/美津浓"]} —— sort 取数组下标；</li>
 *   <li>对象数组：{@code [{"name":"PUMA/彪马","sort":0}]} —— sort 取配置值，缺失/非法回退下标。</li>
 * </ul>
 *
 * <p>设计要点（与 {@link ShopLinkDefaultConfigService} / {@link ShopLinkButtonLoginConfigService} 保持一致）：</p>
 * <ol>
 *   <li>只查 1 个键、1 次查询，不做 N+1；</li>
 *   <li>配置为空 / 非法 JSON / 顶层不是数组 / 查询异常 —— 一律返回<b>空数组</b>并打 warn，
 *       <b>绝不因为"配置没配好"让公开访客接口 500</b>；前端拿到空数组即整条品牌栏不渲染；</li>
 *   <li>过滤空白项（含全角空格）与非字符串/非对象项；</li>
 *   <li>按 {@code sort} 升序返回，排序是稳定的：{@code sort} 相同或缺失时保持配置里的先后顺序。</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ShopBrandListConfigService {

    /** 品牌筛选列表配置键：JSON 数组，两种写法都兼容。 */
    public static final String KEY_SHOP_BRAND_LIST = "shop_brand_list";

    private static final List<String> CONFIG_KEYS =
            Collections.singletonList(KEY_SHOP_BRAND_LIST);

    /** 仅用于解析品牌列表 JSON；解析失败按"未配置"处理，不向外抛。 */
    private static final ObjectMapper BRAND_JSON_MAPPER = new ObjectMapper();

    private final SystemConfigService systemConfigService;

    /**
     * 读取并解析品牌筛选列表。
     *
     * @return 永不为 null；缺配置 / 非法 JSON / 查询异常时为<b>空数组</b>
     */
    public List<PublicShopBrandDTO> getBrands() {
        return parseBrands(loadRawValue());
    }

    /**
     * 解析品牌列表 JSON。包内可见，便于单测直接覆盖各种非法输入。
     *
     * @param rawJson system_config 里 shop_brand_list 的原始值
     * @return 永不为 null 的不可变列表（已过滤空白项、已按 sort 升序）
     */
    List<PublicShopBrandDTO> parseBrands(String rawJson) {
        String json = trimToNull(rawJson);
        if (json == null) {
            // "管理端一个品牌都没配"是长期正常态，用 debug 记录避免高频 warn 刷日志
            log.debug("品牌筛选列表未配置，按空数组处理: key={}", KEY_SHOP_BRAND_LIST);
            return Collections.emptyList();
        }

        List<?> parsed;
        try {
            parsed = BRAND_JSON_MAPPER.readValue(json, List.class);
        } catch (Exception e) {
            log.warn("品牌筛选列表配置非法 JSON，按空数组处理: key={}, value={}", KEY_SHOP_BRAND_LIST, json);
            return Collections.emptyList();
        }
        if (parsed == null || parsed.isEmpty()) {
            return Collections.emptyList();
        }

        List<PublicShopBrandDTO> brands = new ArrayList<>(parsed.size());
        for (int index = 0; index < parsed.size(); index++) {
            Object item = parsed.get(index);
            String name;
            Integer sort;
            if (item instanceof Map) {
                Map<?, ?> map = (Map<?, ?>) item;
                Object rawName = map.get("name");
                name = trimToNull(rawName == null ? null : String.valueOf(rawName));
                sort = toInteger(map.get("sort"));
            } else if (item instanceof String) {
                name = trimToNull((String) item);
                sort = null;
            } else {
                // 数字 / 布尔 / 嵌套数组等非约定写法：跳过该项，不影响其它品牌
                log.warn("品牌筛选列表存在非法条目（既不是字符串也不是 {name,sort} 对象），已跳过: key={}, item={}",
                        KEY_SHOP_BRAND_LIST, item);
                continue;
            }
            if (name == null) {
                continue;
            }
            // sort 缺失/非法时回退数组下标：既让纯字符串写法有稳定的排序号，
            // 也让只有部分条目写了 sort 时其余条目仍能保持配置顺序。
            brands.add(new PublicShopBrandDTO(name, sort == null ? index : sort));
        }

        // List.sort 是稳定排序：sort 相同时保持配置里的先后顺序
        brands.sort(Comparator.comparing(PublicShopBrandDTO::getSort,
                Comparator.nullsLast(Comparator.naturalOrder())));
        return Collections.unmodifiableList(brands);
    }

    /** 对象写法里的 sort 取值：数字直接用，字符串尝试解析，非法一律 null（回退下标）。 */
    private Integer toInteger(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        String text = trimToNull(String.valueOf(value));
        if (text == null) {
            return null;
        }
        try {
            return Integer.valueOf(text);
        } catch (NumberFormatException e) {
            log.warn("品牌筛选列表 sort 非整数，已回退配置顺序: key={}, sort={}", KEY_SHOP_BRAND_LIST, text);
            return null;
        }
    }

    /**
     * 查询 1 个键的原始值；任何异常都降级为「未配置」。
     */
    private String loadRawValue() {
        try {
            List<SystemConfig> configs = systemConfigService.list(
                    new LambdaQueryWrapper<SystemConfig>().in(SystemConfig::getConfigKey, CONFIG_KEYS));
            if (configs == null || configs.isEmpty()) {
                return null;
            }
            for (SystemConfig config : configs) {
                if (config == null || config.getConfigKey() == null) {
                    continue;
                }
                if (KEY_SHOP_BRAND_LIST.equals(config.getConfigKey())) {
                    return config.getConfigValue();
                }
            }
            return null;
        } catch (Exception e) {
            log.warn("读取品牌筛选列表配置失败，按空数组处理: keys={}, error={}", CONFIG_KEYS, e.toString());
            return null;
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
}
