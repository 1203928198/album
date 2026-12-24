package com.example.ht.product.util;

import cn.hutool.json.JSONUtil;
import com.example.ht.product.dto.MultiPriceRuleDTO;
import com.example.ht.product.entity.Product;
import com.example.ht.product.entity.ProductSpec;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class PriceRuleUtils {
    private PriceRuleUtils() {}

    public static MultiPriceRuleDTO parseMultiPriceRule(Object raw) {
        if (raw == null) {
            return null;
        }
        try {
            if (raw instanceof MultiPriceRuleDTO) {
                return (MultiPriceRuleDTO) raw;
            }
            String json;
            if (raw instanceof String) {
                json = ((String) raw).trim();
            } else {
                json = JSONUtil.toJsonStr(raw);
            }
            if (!StringUtils.hasText(json) || "{}".equals(json) || "\"{}\"".equals(json)) {
                return null;
            }
            return JSONUtil.toBean(json, MultiPriceRuleDTO.class);
        } catch (Exception ignored) {
            return null;
        }
    }

    public static boolean applyMultiPriceRule(Product targetProduct, Product sourceProduct, MultiPriceRuleDTO rule) {
        if (targetProduct == null || sourceProduct == null || rule == null) {
            return false;
        }

        if ("keep".equals(rule.getPriceMode())) {
            return true;
        }

        if ("remove".equals(rule.getPriceMode())) {
            if (Boolean.TRUE.equals(rule.getRemoveOriginalPrice())) {
                clearAllPrices(targetProduct);
            }
            return true;
        }

        if (!"change".equals(rule.getPriceMode())) {
            return false;
        }

        if ("uniform".equals(rule.getPriceType()) && rule.getAmount() != null) {
            applyUniformToAllPrices(targetProduct, rule.getAmount(), rule.getRoundToTwo());
            return true;
        }

        if (rule.getMultiPriceConfig() != null
                && rule.getMultiPriceConfig().getCalculations() != null
                && ("multi".equals(rule.getPriceType()) || "fixed".equals(rule.getPriceType()) || "ratio".equals(rule.getPriceType()))) {
            applyMultiPriceConfig(targetProduct, sourceProduct, rule);
            return true;
        }

        if ("fixed".equals(rule.getPriceType()) || "ratio".equals(rule.getPriceType())) {
            applyDeltaToAllPrices(targetProduct, rule);
            return true;
        }

        return false;
    }

    public static boolean applyMultiPriceRuleToSpec(ProductSpec sourceSpec, ProductSpec targetSpec, MultiPriceRuleDTO rule) {
        if (sourceSpec == null || targetSpec == null || rule == null) {
            return false;
        }

        if ("keep".equals(rule.getPriceMode())) {
            return true;
        }

        if ("remove".equals(rule.getPriceMode())) {
            if (Boolean.TRUE.equals(rule.getRemoveOriginalPrice())) {
                targetSpec.setPrice(null);
                targetSpec.setPrice1(null);
                targetSpec.setPrice2(null);
                targetSpec.setPrice3(null);
                targetSpec.setPrice4(null);
            }
            return true;
        }

        if (!"change".equals(rule.getPriceMode())) {
            return false;
        }

        if ("uniform".equals(rule.getPriceType()) && rule.getAmount() != null) {
            BigDecimal v = applyDecimalRule(rule.getAmount(), rule.getRoundToTwo());
            targetSpec.setPrice(v);
            targetSpec.setPrice1(v);
            targetSpec.setPrice2(v);
            targetSpec.setPrice3(v);
            targetSpec.setPrice4(v);
            return true;
        }

        if (rule.getMultiPriceConfig() != null
                && rule.getMultiPriceConfig().getCalculations() != null
                && ("multi".equals(rule.getPriceType()) || "fixed".equals(rule.getPriceType()) || "ratio".equals(rule.getPriceType()))) {
            String basePrice = rule.getMultiPriceConfig().getBasePrice();
            String calcType = rule.getMultiPriceConfig().getCalcType();
            boolean ratio = "ratio".equals(calcType) || (!StringUtils.hasText(calcType) && "ratio".equals(rule.getPriceType()));
            for (MultiPriceRuleDTO.PriceCalculationDTO calc : rule.getMultiPriceConfig().getCalculations()) {
                if (calc == null || calc.getAmount() == null || !StringUtils.hasText(calc.getPriceType())) {
                    continue;
                }
                BigDecimal base;
                if ("所有价".equals(basePrice)) {
                    base = resolveSpecPriceByLabel(sourceSpec, calc.getPriceType());
                } else {
                    base = resolveBaseSpecPrice(sourceSpec, rule);
                }
                if (base == null) {
                    continue;
                }
                BigDecimal delta = calc.getAmount();
                if (ratio) {
                    delta = base.multiply(delta).divide(new BigDecimal("100"), 8, RoundingMode.HALF_UP);
                }
                BigDecimal v;
                if ("add".equals(calc.getOperation())) {
                    v = base.add(delta);
                } else if ("subtract".equals(calc.getOperation())) {
                    v = base.subtract(delta);
                    if (v.compareTo(BigDecimal.ZERO) < 0) {
                        v = BigDecimal.ZERO;
                    }
                } else {
                    v = base;
                }
                v = applyDecimalRule(v, rule.getRoundToTwo());
                setSpecPriceByLabel(targetSpec, calc.getPriceType(), v);
            }
            return true;
        }

        if ("fixed".equals(rule.getPriceType()) || "ratio".equals(rule.getPriceType())) {
            applyDeltaToSpec(targetSpec, rule.getPriceType(), rule.getAmount(), rule.getPriceMethod(), rule.getRoundToTwo());
            return true;
        }

        return false;
    }

    public static BigDecimal applyDecimalRule(BigDecimal price, Boolean roundToTwoDecimal) {
        if (price == null) {
            return null;
        }
        boolean keep2 = roundToTwoDecimal == null || Boolean.TRUE.equals(roundToTwoDecimal);
        if (keep2) {
            return price.setScale(2, RoundingMode.HALF_UP);
        }
        return price.setScale(0, RoundingMode.DOWN);
    }

    public static BigDecimal applyMarkup(BigDecimal price, String markupType, BigDecimal markupValue, String priceMethod) {
        if (price == null || markupType == null || "none".equals(markupType)) {
            return price;
        }
        if (markupValue == null) {
            markupValue = BigDecimal.ZERO;
        }
        switch (markupType) {
            case "fixed":
                if ("subtract".equals(priceMethod)) {
                    BigDecimal result = price.subtract(markupValue.abs());
                    return result.compareTo(BigDecimal.ZERO) > 0 ? result : BigDecimal.ZERO;
                }
                return price.add(markupValue);
            case "ratio":
                BigDecimal ratio = markupValue.abs().divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP);
                BigDecimal delta = price.multiply(ratio);
                if ("subtract".equals(priceMethod)) {
                    BigDecimal result = price.subtract(delta);
                    return result.compareTo(BigDecimal.ZERO) > 0 ? result : BigDecimal.ZERO;
                }
                return price.add(delta);
            case "subtract":
                BigDecimal result = price.subtract(markupValue);
                return result.compareTo(BigDecimal.ZERO) > 0 ? result : BigDecimal.ZERO;
            case "uniform":
                return markupValue.compareTo(BigDecimal.ZERO) > 0 ? markupValue : price;
            default:
                return price;
        }
    }

    private static void clearAllPrices(Product product) {
        if (product == null) {
            return;
        }
        product.setPrice("");
        product.setPriceNum(BigDecimal.ZERO);
        product.setPrice1("");
        product.setPrice1Num(BigDecimal.ZERO);
        product.setPrice2("");
        product.setPrice2Num(BigDecimal.ZERO);
        product.setPrice3("");
        product.setPrice3Num(BigDecimal.ZERO);
        product.setPrice4("");
        product.setPrice4Num(BigDecimal.ZERO);
    }

    private static void applyUniformToAllPrices(Product product, BigDecimal amount, Boolean roundToTwoDecimal) {
        if (product == null || amount == null) {
            return;
        }
        BigDecimal v = applyDecimalRule(amount, roundToTwoDecimal);
        String s = v.toPlainString();
        product.setPrice(s);
        product.setPriceNum(calculateNumericPrice(s));
        product.setPrice1(s);
        product.setPrice1Num(calculateNumericPrice(s));
        product.setPrice2(s);
        product.setPrice2Num(calculateNumericPrice(s));
        product.setPrice3(s);
        product.setPrice3Num(calculateNumericPrice(s));
        product.setPrice4(s);
        product.setPrice4Num(calculateNumericPrice(s));
    }

    private static void applyDeltaToAllPrices(Product product, MultiPriceRuleDTO rule) {
        if (product == null || rule == null) {
            return;
        }
        String markupType = rule.getPriceType();
        BigDecimal amount = rule.getAmount();
        if (amount == null) {
            return;
        }
        String method = rule.getPriceMethod();
        applyDeltaToProductPrice(product, "price", markupType, amount, method, rule.getRoundToTwo());
        applyDeltaToProductPrice(product, "price1", markupType, amount, method, rule.getRoundToTwo());
        applyDeltaToProductPrice(product, "price2", markupType, amount, method, rule.getRoundToTwo());
        applyDeltaToProductPrice(product, "price3", markupType, amount, method, rule.getRoundToTwo());
        applyDeltaToProductPrice(product, "price4", markupType, amount, method, rule.getRoundToTwo());
    }

    private static void applyDeltaToProductPrice(Product product, String field, String markupType, BigDecimal amount, String method, Boolean roundToTwoDecimal) {
        String originalPrice = getProductPriceField(product, field);
        if (!StringUtils.hasText(originalPrice)) {
            return;
        }
        try {
            BigDecimal parsed = new BigDecimal(originalPrice.trim());
            String normalizedMarkupType = "fixed".equals(markupType) ? "fixed" : "ratio".equals(markupType) ? "ratio" : "none";
            BigDecimal newPrice = applyMarkup(parsed, normalizedMarkupType, amount, method);
            newPrice = applyDecimalRule(newPrice, roundToTwoDecimal);
            String newStr = newPrice.toPlainString();
            setProductPriceField(product, field, newStr);
            setProductPriceNumField(product, field, calculateNumericPrice(newStr));
        } catch (Exception ignored) {
        }
    }

    private static void applyMultiPriceConfig(Product targetProduct, Product sourceProduct, MultiPriceRuleDTO rule) {
        if (rule.getMultiPriceConfig() == null || rule.getMultiPriceConfig().getCalculations() == null) {
            return;
        }
        String basePrice = rule.getMultiPriceConfig().getBasePrice();
        String calcType = rule.getMultiPriceConfig().getCalcType();
        boolean ratio = "ratio".equals(calcType) || (!StringUtils.hasText(calcType) && "ratio".equals(rule.getPriceType()));
        for (MultiPriceRuleDTO.PriceCalculationDTO calc : rule.getMultiPriceConfig().getCalculations()) {
            if (calc == null || calc.getAmount() == null || !StringUtils.hasText(calc.getPriceType())) {
                continue;
            }
            BigDecimal base;
            if ("所有价".equals(basePrice)) {
                base = resolveProductPriceByLabel(sourceProduct, calc.getPriceType());
            } else {
                base = resolveBasePrice(sourceProduct, rule);
            }
            if (base == null) {
                continue;
            }
            BigDecimal delta = calc.getAmount();
            if (ratio) {
                delta = base.multiply(delta).divide(new BigDecimal("100"), 8, RoundingMode.HALF_UP);
            }
            BigDecimal v;
            if ("add".equals(calc.getOperation())) {
                v = base.add(delta);
            } else if ("subtract".equals(calc.getOperation())) {
                v = base.subtract(delta);
                if (v.compareTo(BigDecimal.ZERO) < 0) {
                    v = BigDecimal.ZERO;
                }
            } else {
                v = base;
            }
            v = applyDecimalRule(v, rule.getRoundToTwo());
            setProductPriceByLabel(targetProduct, calc.getPriceType(), v);
        }
    }

    private static BigDecimal resolveBasePrice(Product sourceProduct, MultiPriceRuleDTO rule) {
        if (sourceProduct == null || rule == null || rule.getMultiPriceConfig() == null) {
            return null;
        }
        String basePrice = rule.getMultiPriceConfig().getBasePrice();
        if (!StringUtils.hasText(basePrice) || "最低价".equals(basePrice)) {
            BigDecimal min = null;
            BigDecimal[] nums = {sourceProduct.getPriceNum(), sourceProduct.getPrice1Num(), sourceProduct.getPrice2Num(), sourceProduct.getPrice3Num(), sourceProduct.getPrice4Num()};
            for (BigDecimal n : nums) {
                if (n == null || n.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }
                if (min == null || n.compareTo(min) < 0) {
                    min = n;
                }
            }
            return min;
        }
        if ("售价".equals(basePrice)) return sourceProduct.getPriceNum();
        if ("拿货价".equals(basePrice)) return sourceProduct.getPrice1Num();
        if ("批发价".equals(basePrice)) return sourceProduct.getPrice2Num();
        if ("打包价".equals(basePrice)) return sourceProduct.getPrice3Num();
        if ("代发价".equals(basePrice)) return sourceProduct.getPrice4Num();
        return sourceProduct.getPriceNum();
    }

    private static BigDecimal resolveBaseSpecPrice(ProductSpec sourceSpec, MultiPriceRuleDTO rule) {
        if (sourceSpec == null || rule == null || rule.getMultiPriceConfig() == null) {
            return null;
        }
        String basePrice = rule.getMultiPriceConfig().getBasePrice();
        if (!StringUtils.hasText(basePrice) || "最低价".equals(basePrice)) {
            BigDecimal min = null;
            BigDecimal[] nums = {sourceSpec.getPrice(), sourceSpec.getPrice1(), sourceSpec.getPrice2(), sourceSpec.getPrice3(), sourceSpec.getPrice4()};
            for (BigDecimal n : nums) {
                if (n == null || n.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }
                if (min == null || n.compareTo(min) < 0) {
                    min = n;
                }
            }
            return min;
        }
        if ("售价".equals(basePrice)) return sourceSpec.getPrice();
        if ("拿货价".equals(basePrice)) return sourceSpec.getPrice1();
        if ("批发价".equals(basePrice)) return sourceSpec.getPrice2();
        if ("打包价".equals(basePrice)) return sourceSpec.getPrice3();
        if ("代发价".equals(basePrice)) return sourceSpec.getPrice4();
        return sourceSpec.getPrice();
    }

    private static BigDecimal resolveProductPriceByLabel(Product product, String label) {
        if (product == null || !StringUtils.hasText(label)) {
            return null;
        }
        if ("售价".equals(label)) return product.getPriceNum();
        if ("拿货价".equals(label)) return product.getPrice1Num();
        if ("批发价".equals(label)) return product.getPrice2Num();
        if ("打包价".equals(label)) return product.getPrice3Num();
        if ("代发价".equals(label)) return product.getPrice4Num();
        return null;
    }

    private static BigDecimal resolveSpecPriceByLabel(ProductSpec spec, String label) {
        if (spec == null || !StringUtils.hasText(label)) {
            return null;
        }
        if ("售价".equals(label)) return spec.getPrice();
        if ("拿货价".equals(label)) return spec.getPrice1();
        if ("批发价".equals(label)) return spec.getPrice2();
        if ("打包价".equals(label)) return spec.getPrice3();
        if ("代发价".equals(label)) return spec.getPrice4();
        return null;
    }

    private static void setProductPriceByLabel(Product product, String label, BigDecimal value) {
        if (product == null || value == null || !StringUtils.hasText(label)) {
            return;
        }
        String s = value.toPlainString();
        if ("售价".equals(label)) {
            product.setPrice(s);
            product.setPriceNum(value);
        } else if ("拿货价".equals(label)) {
            product.setPrice1(s);
            product.setPrice1Num(value);
        } else if ("批发价".equals(label)) {
            product.setPrice2(s);
            product.setPrice2Num(value);
        } else if ("打包价".equals(label)) {
            product.setPrice3(s);
            product.setPrice3Num(value);
        } else if ("代发价".equals(label)) {
            product.setPrice4(s);
            product.setPrice4Num(value);
        }
    }

    private static void setSpecPriceByLabel(ProductSpec spec, String label, BigDecimal value) {
        if (spec == null || value == null || !StringUtils.hasText(label)) {
            return;
        }
        if ("售价".equals(label)) {
            spec.setPrice(value);
        } else if ("拿货价".equals(label)) {
            spec.setPrice1(value);
        } else if ("批发价".equals(label)) {
            spec.setPrice2(value);
        } else if ("打包价".equals(label)) {
            spec.setPrice3(value);
        } else if ("代发价".equals(label)) {
            spec.setPrice4(value);
        }
    }

    private static void applyDeltaToSpec(ProductSpec spec, String priceType, BigDecimal amount, String method, Boolean roundToTwoDecimal) {
        if (spec == null || amount == null) {
            return;
        }
        spec.setPrice(applyDelta(spec.getPrice(), priceType, amount, method, roundToTwoDecimal));
        spec.setPrice1(applyDelta(spec.getPrice1(), priceType, amount, method, roundToTwoDecimal));
        spec.setPrice2(applyDelta(spec.getPrice2(), priceType, amount, method, roundToTwoDecimal));
        spec.setPrice3(applyDelta(spec.getPrice3(), priceType, amount, method, roundToTwoDecimal));
        spec.setPrice4(applyDelta(spec.getPrice4(), priceType, amount, method, roundToTwoDecimal));
    }

    private static BigDecimal applyDelta(BigDecimal original, String priceType, BigDecimal amount, String method, Boolean roundToTwoDecimal) {
        if (original == null) {
            return null;
        }
        BigDecimal v = applyMarkup(original, priceType, amount, method);
        return applyDecimalRule(v, roundToTwoDecimal);
    }

    private static BigDecimal calculateNumericPrice(String priceStr) {
        if (!StringUtils.hasText(priceStr)) {
            return BigDecimal.ZERO;
        }
        try {
            if (priceStr.contains("~")) {
                String[] parts = priceStr.split("~");
                if (parts.length > 0) {
                    return new BigDecimal(parts[0].trim());
                }
            }
            return new BigDecimal(priceStr.trim());
        } catch (Exception ignored) {
            return BigDecimal.ZERO;
        }
    }

    private static String getProductPriceField(Product product, String field) {
        if (product == null || !StringUtils.hasText(field)) {
            return null;
        }
        if ("price".equals(field)) return product.getPrice();
        if ("price1".equals(field)) return product.getPrice1();
        if ("price2".equals(field)) return product.getPrice2();
        if ("price3".equals(field)) return product.getPrice3();
        if ("price4".equals(field)) return product.getPrice4();
        return null;
    }

    private static void setProductPriceField(Product product, String field, String value) {
        if (product == null || !StringUtils.hasText(field)) {
            return;
        }
        if ("price".equals(field)) product.setPrice(value);
        else if ("price1".equals(field)) product.setPrice1(value);
        else if ("price2".equals(field)) product.setPrice2(value);
        else if ("price3".equals(field)) product.setPrice3(value);
        else if ("price4".equals(field)) product.setPrice4(value);
    }

    private static void setProductPriceNumField(Product product, String field, BigDecimal value) {
        if (product == null || !StringUtils.hasText(field)) {
            return;
        }
        if ("price".equals(field)) product.setPriceNum(value);
        else if ("price1".equals(field)) product.setPrice1Num(value);
        else if ("price2".equals(field)) product.setPrice2Num(value);
        else if ("price3".equals(field)) product.setPrice3Num(value);
        else if ("price4".equals(field)) product.setPrice4Num(value);
    }
}
