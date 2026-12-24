package com.example.ht.product.util;

import cn.hutool.core.util.StrUtil;
import com.example.ht.product.entity.Product;
import com.example.ht.product.entity.ProductSpec;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class CartPriceUtils {
    private CartPriceUtils() {}

    public static String getActivePriceKey(String displayPriceLabel) {
        String label = displayPriceLabel == null ? "" : String.valueOf(displayPriceLabel);
        switch (label) {
            case "售价":
                return "price";
            case "拿货价":
                return "price1";
            case "批发价":
                return "price2";
            case "打包价":
                return "price3";
            case "代发价":
                return "price4";
            default:
                return "price";
        }
    }

    public static BigDecimal getSpecPrice(ProductSpec spec, String priceKey) {
        if (spec == null) {
            return null;
        }
        if ("price1".equals(priceKey)) {
            return spec.getPrice1();
        }
        if ("price2".equals(priceKey)) {
            return spec.getPrice2();
        }
        if ("price3".equals(priceKey)) {
            return spec.getPrice3();
        }
        if ("price4".equals(priceKey)) {
            return spec.getPrice4();
        }
        return spec.getPrice();
    }

    public static BigDecimal resolveUnitPrice(Product product, ProductSpec spec, String priceKey) {
        BigDecimal fromSpec = getSpecPrice(spec, priceKey);
        if (fromSpec != null && fromSpec.compareTo(BigDecimal.ZERO) > 0) {
            return fromSpec;
        }
        if (product != null && product.getDisplayPriceNum() != null && product.getDisplayPriceNum().compareTo(BigDecimal.ZERO) > 0) {
            return product.getDisplayPriceNum();
        }
        String display = product != null ? product.getDisplayPrice() : null;
        if (display != null && display.trim().matches("[0-9]+(\\.[0-9]+)?")) {
            BigDecimal value = new BigDecimal(display.trim());
            if (value.signum() > 0) return value;
        }
        BigDecimal fallbackSpec = spec != null ? spec.getPrice() : null;
        if (fallbackSpec != null && fallbackSpec.compareTo(BigDecimal.ZERO) > 0) {
            return fallbackSpec;
        }
        if (product != null && product.getPriceNum() != null && product.getPriceNum().compareTo(BigDecimal.ZERO) > 0) {
            return product.getPriceNum();
        }
        return BigDecimal.ZERO;
    }

    public static Integer resolveStock(Product product, ProductSpec spec, boolean hasSpec) {
        if (hasSpec) {
            return spec != null && spec.getStock() != null ? spec.getStock() : 0;
        }
        Integer inv = product != null ? product.getInventory() : null;
        return inv == null ? 999999 : inv;
    }

    public static ProductSpec matchCartSpec(List<ProductSpec> productSpecs, String cartProductSpec) {
        if (productSpecs == null || productSpecs.isEmpty() || StrUtil.isBlank(cartProductSpec)) {
            return null;
        }

        String normalizedKey = normalizeSpecKey(cartProductSpec);
        if (StrUtil.isNotBlank(normalizedKey)) {
            for (ProductSpec spec : productSpecs) {
                if (Objects.equals(spec.getSpecKey(), normalizedKey)) {
                    return spec;
                }
            }
        }

        List<String> values = extractSpecValues(cartProductSpec);
        if (values.size() == 1) {
            for (ProductSpec spec : productSpecs) {
                if ((Objects.equals(spec.getSpecValue(), values.get(0)) && StrUtil.isBlank(spec.getSubSpecValue()))
                        || (Objects.equals(spec.getSubSpecValue(), values.get(0)) && StrUtil.isBlank(spec.getSpecValue()))) return spec;
            }
        }
        if (values.size() == 2) {
            String v1 = values.get(0);
            String v2 = values.get(1);
            for (ProductSpec spec : productSpecs) {
                if (Objects.equals(spec.getSpecValue(), v1) && Objects.equals(spec.getSubSpecValue(), v2)) {
                    return spec;
                }
                if (Objects.equals(spec.getSpecValue(), v2) && Objects.equals(spec.getSubSpecValue(), v1)) {
                    return spec;
                }
            }
        }

        return null;
    }

    public static String normalizeSpecKey(String cartProductSpec) {
        if (StrUtil.isBlank(cartProductSpec)) {
            return null;
        }
        Map<String, String> kvs = parseSpecPairs(cartProductSpec);
        if (kvs.isEmpty()) {
            return null;
        }

        String ruleValue = firstNonBlank(kvs.get("规则"), kvs.get("规格"));
        String colorValue = kvs.get("颜色");
        if (StrUtil.isNotBlank(ruleValue) && StrUtil.isNotBlank(colorValue)) {
            return "规则:" + ruleValue + "," + "颜色:" + colorValue;
        }

        List<String> parts = new ArrayList<>();
        for (Map.Entry<String, String> entry : kvs.entrySet()) {
            String k = entry.getKey();
            String v = entry.getValue();
            if ("规格".equals(k)) {
                k = "规则";
            }
            parts.add(k + ":" + v);
        }
        return String.join(",", parts);
    }

    private static Map<String, String> parseSpecPairs(String cartProductSpec) {
        Map<String, String> map = new LinkedHashMap<>();
        String[] pairs = cartProductSpec.split("\\|");
        for (String pair : pairs) {
            if (StrUtil.isBlank(pair)) {
                continue;
            }
            String[] kv = pair.split(":");
            if (kv.length != 2) {
                continue;
            }
            String k = kv[0].trim();
            String v = kv[1].trim();
            if (StrUtil.isBlank(k) || StrUtil.isBlank(v)) {
                continue;
            }
            map.put(k, v);
        }
        return map;
    }

    private static List<String> extractSpecValues(String cartProductSpec) {
        List<String> values = new ArrayList<>();
        if (!cartProductSpec.contains(":")) {
            for (String part : cartProductSpec.split("/")) {
                if (StrUtil.isNotBlank(part)) values.add(part.trim());
            }
            return values;
        }
        String[] pairs = cartProductSpec.split("\\|");
        for (String pair : pairs) {
            if (StrUtil.isBlank(pair)) {
                continue;
            }
            String[] kv = pair.split(":");
            if (kv.length != 2) {
                continue;
            }
            String v = kv[1].trim();
            if (StrUtil.isNotBlank(v)) {
                values.add(v);
            }
        }
        return values;
    }

    private static String firstNonBlank(String a, String b) {
        if (StrUtil.isNotBlank(a)) {
            return a;
        }
        return StrUtil.isNotBlank(b) ? b : null;
    }
}
