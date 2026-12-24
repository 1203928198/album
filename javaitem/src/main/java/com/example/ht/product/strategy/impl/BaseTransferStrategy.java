// BaseTransferStrategy.java
package com.example.ht.product.strategy.impl;

import com.example.ht.textregex.TextRegexConfigService;
import cn.hutool.json.JSONUtil;
import com.example.ht.customertag.mapper.CustomerTagMemberMapper;
import com.example.ht.product.context.TransferContext;
import com.example.ht.product.dto.MultiPriceRuleDTO;
import com.example.ht.product.entity.Product;
import com.example.ht.product.strategy.TransferStrategy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.example.ht.product.util.PriceRuleUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@Slf4j
@Component("baseTransferStrategy")
public class BaseTransferStrategy implements TransferStrategy {
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private TextRegexConfigService textRegexConfigService;

    private java.util.List<java.util.regex.Pattern> textPatterns(String group, java.util.List<java.util.regex.Pattern> defaults) {
        return textRegexConfigService == null ? defaults : textRegexConfigService.patterns(group, defaults);
    }

    private final CustomerTagMemberMapper customerTagMemberMapper;

    @org.springframework.beans.factory.annotation.Autowired
    public BaseTransferStrategy(CustomerTagMemberMapper customerTagMemberMapper) {
        this.customerTagMemberMapper = customerTagMemberMapper;
    }

    public BaseTransferStrategy(CustomerTagMemberMapper customerTagMemberMapper, TextRegexConfigService textRegexConfigService) {
        this.customerTagMemberMapper = customerTagMemberMapper;
        this.textRegexConfigService = textRegexConfigService;
    }

    /**
     * 
     * 去掉好友文案价格
     * 匹配价格 pattern
     * removeOfficialPrice
     */
    public static final List<Pattern> removeOfficialPricePatterns = Arrays.asList(
        // 货币符号在前：💰200, ¥200, $200.50
        Pattern.compile("[\\x{1F4B0}\\x{00A5}\\x{FFE5}\\$\\x{20AC}\\x{00A3}]\\s*(\\d+(?:\\.\\d{1,2})?)", Pattern.UNICODE_CHARACTER_CLASS),

        // 货币符号在后：200💰, 200元, 200块
        Pattern.compile("(\\d+(?:\\.\\d{1,2})?)\\s*[\\x{1F4B0}\\x{00A5}\\x{FFE5}\\$\\x{20AC}\\x{00A3}]", Pattern.UNICODE_CHARACTER_CLASS),

        // 文字单位在后：200元, 200块钱, 200人民币
        Pattern.compile("(\\d+(?:\\.\\d{1,2})?)\\s*(?:元|块|人民币|RMB)", Pattern.UNICODE_CHARACTER_CLASS),

        // 文字单位在前：元200, 价格200
        Pattern.compile("(?:元|块|价格|售价|现价)[：:]\\s*(\\d+(?:\\.\\d{1,2})?)", Pattern.UNICODE_CHARACTER_CLASS),

        // 价格关键词：价格200, 售价200.5
        Pattern.compile("(?:价格|售价|现价|活动价|促销价)[：:]\\s*(\\d+(?:\\.\\d{1,2})?)", Pattern.UNICODE_CHARACTER_CLASS)
    );

    @Override
    public Product applyTransferStrategy(Product sourceProduct, Product targetProduct, TransferContext context) {
        boolean skipNormalPriceRules = false;
        MultiPriceRuleDTO multiPriceRule = parseMultiPriceRule(context == null ? null : context.getMultiPriceRules());
        if (multiPriceRule != null) {
            skipNormalPriceRules = applyMultiPriceRule(targetProduct, sourceProduct, multiPriceRule);
        }

        if (!skipNormalPriceRules && context.getPriceRules() != null) {
            processProductPrices(sourceProduct, targetProduct, context.getPriceRules());
        }

        if (context.getTextRules() != null) {
            if (StringUtils.hasText(sourceProduct.getName())) {
                targetProduct.setName(processDescription(sourceProduct.getName(), context.getTextRules()));
            }
            if (StringUtils.hasText(sourceProduct.getDescription())) {
                String newDescription = processDescription(sourceProduct.getDescription(), context.getTextRules());
                if (shouldRemoveOfficialPriceFromDescription(context, multiPriceRule)) {
                    newDescription = removeOfficialPriceFromDescription(newDescription);
                }
                targetProduct.setDescription(newDescription);
            }
        } else if (StringUtils.hasText(sourceProduct.getDescription())
                && shouldRemoveOfficialPriceFromDescription(context, multiPriceRule)) {
            targetProduct.setDescription(removeOfficialPriceFromDescription(sourceProduct.getDescription()));
        }

        if (context.getCategoryRules() != null) {
            String newCategory = processCategory(sourceProduct.getCategoryList(), context.getCategoryRules());
            targetProduct.setCategoryList(newCategory);
        }

        if (StringUtils.hasText(sourceProduct.getSpecList()) && context.getSpecRules() != null) {
            String newSpec = processSpec(sourceProduct.getSpecList(), context.getSpecRules());
            targetProduct.setSpecList(newSpec);
        }

        if (context.getVisibilityRules() != null) {
            applyVisibilityRules(targetProduct, context.getVisibilityRules());
        }

        applyInventoryRules(targetProduct, context == null ? null : context.getOtherConfig());
        if (shouldSyncOtherPricesToSalePrice(context, multiPriceRule)) {
            syncOtherPricesToSalePriceWithVisibility(sourceProduct, targetProduct, context);
        }

        return targetProduct;
    }

    @Override
    public String processPrice(String originalPrice, Map<String, Object> priceRule) {
        if (originalPrice == null || priceRule == null) {
            return originalPrice;
        }

        try {
            String markupType = (String) priceRule.getOrDefault("markupType", "none");
            BigDecimal markupValue = getBigDecimal(priceRule.get("markupValue"));

            // 判断是否为范围价格
            boolean isRange = originalPrice.contains("~") || originalPrice.contains("-");

            if (isRange) {
                return processRangePrice(originalPrice, markupType, markupValue);
            } else {
                return processSinglePrice(originalPrice, markupType, markupValue);
            }
        } catch (Exception e) {
            log.error("处理价格失败: {}", originalPrice, e);
            return originalPrice;
        }
    }

    private String processSinglePrice(String singlePriceStr, String markupType, BigDecimal markupValue) {
        try {
            BigDecimal price = new BigDecimal(singlePriceStr.trim());
            BigDecimal newPrice = applyMarkup(price, markupType, markupValue, null);
            newPrice = applyDecimalRule(newPrice, null);

            return newPrice.toPlainString();
        } catch (Exception e) {
            return singlePriceStr;
        }
    }

    private String processRangePrice(String rangePriceStr, String markupType, BigDecimal markupValue) {
        try {
            String[] parts = rangePriceStr.split("[~\\-]");
            if (parts.length >= 2) {
                BigDecimal minPrice = new BigDecimal(parts[0].trim());
                BigDecimal maxPrice = new BigDecimal(parts[1].trim());

                BigDecimal newMinPrice = applyMarkup(minPrice, markupType, markupValue, null);
                BigDecimal newMaxPrice = applyMarkup(maxPrice, markupType, markupValue, null);
                newMinPrice = applyDecimalRule(newMinPrice, null);
                newMaxPrice = applyDecimalRule(newMaxPrice, null);

                return newMinPrice.toPlainString() + "~" + newMaxPrice.toPlainString();
            }
            return rangePriceStr;
        } catch (Exception e) {
            return rangePriceStr;
        }
    }

    private BigDecimal applyMarkup(BigDecimal price, String markupType, BigDecimal markupValue, String priceMethod) {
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
            case "uniform":
                return markupValue.compareTo(BigDecimal.ZERO) > 0 ? markupValue : price;
            case "subtract":
                BigDecimal result = price.subtract(markupValue);
                return result.compareTo(BigDecimal.ZERO) > 0 ? result : BigDecimal.ZERO;
            default:
                return price;
        }
    }

    @Override
    public String processDescription(String description, Map<String, Object> textRules) {
        if (description == null || textRules == null) {
            return description;
        }

        String result = description;

        // 文本替换
        if (textRules.get("replaceRules") instanceof List) {
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> replaceRules = (List<Map<String, Object>>) textRules.get("replaceRules");
            for (Map<String, Object> rule : replaceRules) {
                if (Boolean.TRUE.equals(rule.get("enabled"))) {
                    String original = (String) rule.get("originalText");
                    String replacement = (String) rule.get("replaceText");
                    if (original != null && replacement != null) {
                        // 全文替换：originalText为'.*'或'全文替换'或标记了isFullReplace
                        if (".*".equals(original) || "全文替换".equals(original)
                                || Boolean.TRUE.equals(rule.get("isFullReplace"))) {
                            result = replacement;
                            break;
                        } else {
                            result = result.replace(original, replacement);
                        }
                    }
                }
            }
        }

        // 文本追加
        Map<String, Object> appendRules = (Map<String, Object>) textRules.get("appendRules");
        if (appendRules != null && Boolean.TRUE.equals(appendRules.get("enabled"))) {
            String appendText = (String) appendRules.get("appendText");
            String position = (String) appendRules.getOrDefault("position", "end");
            if (appendText != null) {
                if ("begin".equals(position)) {
                    result = appendText + result;
                } else {
                    result = result + appendText;
                }
            }
        }

        // 过滤联系方式
        if (Boolean.TRUE.equals(textRules.get("filterContactInfo"))) {
            result = filterContactInfo(result);
        }

        // 屏蔽描述中的价格信息
        if (Boolean.TRUE.equals(textRules.get("hideDescPrice"))) {
            result = filterDescriptionPrice(result);
        }

        return result;
    }

    /**
     * 从描述文案中提取价格（用于自动填写售价）
     * @param description 商品描述
     * @return 提取到的价格，如果没有则返回null
     */
    public BigDecimal extractPriceFromDescription(String description) {
        if (!StringUtils.hasText(description)) {
            return null;
        }
        // 匹配多种价格格式：¥199、售价199、价格199元、￥199.00、RMB 199等
        java.util.regex.Pattern[] patterns = {
            java.util.regex.Pattern.compile("[¥￥]\\s*(\\d+\\.?\\d{0,2})"),
            java.util.regex.Pattern.compile("(?:售价|零售价|标价|定价|现价|特价|促销价)[：:＝=\\s]*[¥￥]?\\s*(\\d+\\.?\\d{0,2})"),
            java.util.regex.Pattern.compile("(\\d+\\.?\\d{0,2})\\s*[元块]"),
            java.util.regex.Pattern.compile("(?i)RMB\\s*(\\d+\\.?\\d{0,2})")
        };
        java.util.List<java.util.regex.Pattern> configured = textPatterns("priceExtract", java.util.Arrays.asList(patterns));
        try {
            for (java.util.regex.Pattern p : configured) {
                java.util.regex.Matcher m = p.matcher(description);
                if (m.find()) {
                    String priceStr = m.group(1);
                    BigDecimal price = new BigDecimal(priceStr);
                    if (price.compareTo(BigDecimal.ZERO) > 0) {
                        return price;
                    }
                }
            }
        } catch (Exception e) {
            log.warn("从描述提取价格失败: {}", e.getMessage());
        }
        return null;
    }

    /**
     * 屏蔽描述中的价格信息
     */
    private String filterDescriptionPrice(String text) {
        if (text == null) return "";
        // 保留本路径原有价格格式与替换方式。
        java.util.List<java.util.regex.Pattern> defaults = java.util.Arrays.asList(
                java.util.regex.Pattern.compile("[¥￥]\\s*\\d+\\.?\\d{0,2}"),
                java.util.regex.Pattern.compile("(?:售价|零售价|标价|定价|现价|特价|促销价|价格|单价|批发价|拿货价|代发价|打包价)[：:＝=\\s]*[¥￥]?\\s*\\d+\\.?\\d{0,2}\\s*[元块]?"),
                java.util.regex.Pattern.compile("\\d+\\.?\\d{0,2}\\s*[元块]"),
                java.util.regex.Pattern.compile("(?i)RMB\\s*\\d+\\.?\\d{0,2}"));
        for (java.util.regex.Pattern pattern : textPatterns("priceMask", defaults)) {
            text = pattern.matcher(text).replaceAll("***");
        }

        return text;
    }

    @Override
    public String processCategory(String originalCategory, Map<String, Object> categoryRules) {
        if (categoryRules == null) {
            return originalCategory;
        }

        String strategy = asString(categoryRules.get("strategy"));
        if (!StringUtils.hasText(strategy) || "copy".equals(strategy)) {
            return originalCategory;
        }

        if ("clear".equals(strategy)) {
            return "[]";
        }

        if ("custom".equals(strategy)) {
            Object custom = categoryRules.get("customCategories");
            if (custom == null) {
                return "[]";
            }
            if (custom instanceof String) {
                return (String) custom;
            }
            return JSONUtil.toJsonStr(custom);
        }

        if ("merge".equals(strategy)) {
            Object custom = categoryRules.get("customCategories");
            if (custom == null) {
                return originalCategory;
            }
            List<Object> merged = new ArrayList<>();
            try {
                List<Object> original = JSONUtil.parseArray(originalCategory).toList(Object.class);
                merged.addAll(original);
            } catch (Exception ignored) {
            }
            try {
                if (custom instanceof String) {
                    merged.addAll(JSONUtil.parseArray((String) custom).toList(Object.class));
                } else if (custom instanceof List) {
                    merged.addAll((List<?>) custom);
                } else {
                    merged.add(custom);
                }
            } catch (Exception ignored) {
            }
            return JSONUtil.toJsonStr(merged);
        }

        return originalCategory;
    }

    @Override
    public String processSpec(String originalSpec, Map<String, Object> specRules) {
        if (!StringUtils.hasText(originalSpec) || specRules == null) {
            return originalSpec;
        }

        String strategy = asString(specRules.get("strategy"));
        if (!StringUtils.hasText(strategy) || "copy".equals(strategy)) {
            return originalSpec;
        }
        if ("clear".equals(strategy)) {
            return "[]";
        }
        if ("custom".equals(strategy)) {
            Object custom = specRules.get("customSpecs");
            if (custom == null) {
                return "[]";
            }
            if (custom instanceof String) {
                return (String) custom;
            }
            return JSONUtil.toJsonStr(custom);
        }
        return originalSpec;
    }

    private void processProductPrices(Product sourceProduct, Product targetProduct, Map<String, Object> priceRules) {
        if (priceRules == null) {
            return;
        }

        if (Boolean.TRUE.equals(asBoolean(priceRules.get("removeOriginalPrice")))) {
            clearAllPrices(targetProduct);
            return;
        }

        BigDecimal uniformPrice = getBigDecimal(priceRules.get("uniformPrice"));
        if (uniformPrice == null) {
            uniformPrice = getBigDecimal(priceRules.get("uniformPriceValue"));
        }
        String priceMethod = asString(priceRules.get("priceMethod"));

        String markupType = asString(priceRules.getOrDefault("markupType", "none"));
        BigDecimal markupValue = getBigDecimal(priceRules.get("markupValue"));
        if (markupValue == null) {
            markupValue = getBigDecimal(priceRules.get("markupValue"));
        }
        if (!StringUtils.hasText(priceMethod) && markupValue != null && markupValue.compareTo(BigDecimal.ZERO) < 0) {
            priceMethod = "subtract";
            markupValue = markupValue.abs();
        }
        Map<String, Object> normalized = new HashMap<>(priceRules);
        normalized.put("markupType", markupType);
        normalized.put("markupValue", markupValue);
        if (uniformPrice != null) {
            normalized.put("uniformPrice", uniformPrice);
        }
        normalized.put("priceMethod", priceMethod);

        boolean keepTwoDecimals = asBooleanOrDefault(priceRules.get("roundToTwoDecimal"), true);

        // 只处理主售价，不复制源商品的其他价格(price1-4)
        String sourcePrice = sourceProduct.getPrice();
        if (!StringUtils.hasText(sourcePrice) && sourceProduct.getPriceNum() != null) {
            sourcePrice = sourceProduct.getPriceNum().toPlainString();
        }
        if (StringUtils.hasText(sourcePrice)) {
            String newPrice = processPriceWithOptions(sourcePrice, normalized, keepTwoDecimals);
            targetProduct.setPrice(newPrice);
            targetProduct.setPriceNum(calculateNumericPrice(newPrice));
        }
    }

    private void applyVisibilityRules(Product product, Map<String, Object> visibilityRules) {
        if (visibilityRules.get("viewerStrategy") != null) {
            product.setViewer(com.example.ht.product.util.ProductVisibility.normalize(visibilityRules.get("viewerStrategy").toString()));
        }

        Integer[] visibilityTypes = {
                (Integer) visibilityRules.get("priceVisibleType"),
                (Integer) visibilityRules.get("price1VisibleType"),
                (Integer) visibilityRules.get("price2VisibleType"),
                (Integer) visibilityRules.get("price3VisibleType"),
                (Integer) visibilityRules.get("price4VisibleType")
        };

        try {
            String[] typeFields = {"priceType", "price1Type", "price2Type", "price3Type", "price4Type"};
            for (int i = 0; i < typeFields.length; i++) {
                if (visibilityTypes[i] != null) {
                    java.lang.reflect.Method setMethod = Product.class.getMethod(
                            "set" + typeFields[i].substring(0, 1).toUpperCase() + typeFields[i].substring(1),
                            Integer.class
                    );
                    setMethod.invoke(product, visibilityTypes[i]);
                }
            }
        } catch (Exception e) {
            log.warn("设置可见性类型失败", e);
        }
    }

    private String filterContactInfo(String text) {
        if (text == null) return "";
        // 保留本路径原有联系方式格式与替换方式。
        java.util.List<java.util.regex.Pattern> defaults = java.util.Arrays.asList(
                java.util.regex.Pattern.compile("1[3-9]\\d[\\s-]?\\d{4}[\\s-]?\\d{4}"),
                java.util.regex.Pattern.compile("0\\d{2,3}[\\s-]?\\d{7,8}"),
                java.util.regex.Pattern.compile("(?i)(微信号?|wx号?|v信|vx|weixin)[：:＝=\\s]*[a-zA-Z0-9_-]{5,20}"),
                java.util.regex.Pattern.compile("(?i)(QQ号?|qq号?)[：:＝=\\s]*\\d{5,12}"),
                java.util.regex.Pattern.compile("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}"),
                java.util.regex.Pattern.compile("(?i)(扫码|二维码|加我)[：:].*?(\\n|$)"),
                java.util.regex.Pattern.compile("(?i)(联系方式|联系电话|咨询电话|客服电话)[：:＝=\\s]*\\S+"));
        for (java.util.regex.Pattern pattern : textPatterns("contactMask", defaults)) {
            // 原有二维码提示整段删除，其余规则沿用屏蔽替换符。
            text = pattern.matcher(text).replaceAll(pattern == defaults.get(5) ? "" : "***");
        }

        return text;
    }

    private BigDecimal calculateNumericPrice(String priceStr) {
        if (priceStr == null || priceStr.trim().isEmpty()) {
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
        } catch (Exception e) {
            log.warn("计算数值价格失败: {}", priceStr, e);
            return BigDecimal.ZERO;
        }
    }

    private String processPriceWithOptions(String originalPrice, Map<String, Object> priceRule, boolean keepTwoDecimals) {
        if (originalPrice == null || priceRule == null) {
            return originalPrice;
        }
        String markupType = asString(priceRule.getOrDefault("markupType", "none"));
        BigDecimal markupValue = getBigDecimal(priceRule.get("markupValue"));
        String priceMethod = asString(priceRule.get("priceMethod"));

        if ("uniform".equals(markupType)) {
            BigDecimal uniformPrice = getBigDecimal(priceRule.get("uniformPrice"));
            if (uniformPrice == null) {
                uniformPrice = markupValue;
            }
            if (uniformPrice != null && uniformPrice.compareTo(BigDecimal.ZERO) > 0) {
                return applyDecimalRule(uniformPrice, keepTwoDecimals).toPlainString();
            }
        }

        boolean isRange = originalPrice.contains("~") || originalPrice.contains("-");
        try {
            if (isRange) {
                String[] parts = originalPrice.split("[~\\-]");
                if (parts.length >= 2) {
                    BigDecimal minPrice = new BigDecimal(parts[0].trim());
                    BigDecimal maxPrice = new BigDecimal(parts[1].trim());
                    BigDecimal newMin = applyDecimalRule(applyMarkup(minPrice, markupType, markupValue, priceMethod), keepTwoDecimals);
                    BigDecimal newMax = applyDecimalRule(applyMarkup(maxPrice, markupType, markupValue, priceMethod), keepTwoDecimals);
                    return newMin.toPlainString() + "~" + newMax.toPlainString();
                }
                return originalPrice;
            }
            BigDecimal price = new BigDecimal(originalPrice.trim());
            BigDecimal newPrice = applyMarkup(price, markupType, markupValue, priceMethod);
            return applyDecimalRule(newPrice, keepTwoDecimals).toPlainString();
        } catch (Exception e) {
            return originalPrice;
        }
    }

    private BigDecimal applyDecimalRule(BigDecimal price, Boolean keepTwoDecimals) {
        return PriceRuleUtils.applyDecimalRule(price, keepTwoDecimals);
    }

    private MultiPriceRuleDTO parseMultiPriceRule(Object raw) {
        return PriceRuleUtils.parseMultiPriceRule(raw);
    }

    private boolean applyMultiPriceRule(Product targetProduct, Product sourceProduct, MultiPriceRuleDTO rule) {
        return PriceRuleUtils.applyMultiPriceRule(targetProduct, sourceProduct, rule);
    }

    private void applyUniformToAllPrices(Product product, BigDecimal amount, Boolean roundToTwo) {
        if (product == null || amount == null) {
            return;
        }
        BigDecimal v = applyDecimalRule(amount, roundToTwo);
        product.setPrice(v.toPlainString());
        product.setPriceNum(calculateNumericPrice(product.getPrice()));
        product.setPrice1(v.toPlainString());
        product.setPrice1Num(calculateNumericPrice(product.getPrice1()));
        product.setPrice2(v.toPlainString());
        product.setPrice2Num(calculateNumericPrice(product.getPrice2()));
        product.setPrice3(v.toPlainString());
        product.setPrice3Num(calculateNumericPrice(product.getPrice3()));
        product.setPrice4(v.toPlainString());
        product.setPrice4Num(calculateNumericPrice(product.getPrice4()));
    }

    private void applyDeltaToAllPrices(Product product, MultiPriceRuleDTO rule) {
        if (product == null || rule == null) {
            return;
        }
        String markupType = rule.getPriceType();
        BigDecimal amount = rule.getAmount();
        if (amount == null) {
            return;
        }
        String method = rule.getPriceMethod();
        applyDeltaToPriceField(product, "price", markupType, amount, method, rule.getRoundToTwo());
        applyDeltaToPriceField(product, "price1", markupType, amount, method, rule.getRoundToTwo());
        applyDeltaToPriceField(product, "price2", markupType, amount, method, rule.getRoundToTwo());
        applyDeltaToPriceField(product, "price3", markupType, amount, method, rule.getRoundToTwo());
        applyDeltaToPriceField(product, "price4", markupType, amount, method, rule.getRoundToTwo());
    }

    private void applyDeltaToPriceField(Product product, String field, String markupType, BigDecimal amount, String method, Boolean roundToTwo) {
        try {
            String getter = "get" + field.substring(0, 1).toUpperCase() + field.substring(1);
            String setter = "set" + field.substring(0, 1).toUpperCase() + field.substring(1);
            String numSetter = "set" + field.substring(0, 1).toUpperCase() + field.substring(1) + "Num";
            java.lang.reflect.Method getMethod = Product.class.getMethod(getter);
            java.lang.reflect.Method setMethod = Product.class.getMethod(setter, String.class);
            java.lang.reflect.Method setNumMethod = Product.class.getMethod(numSetter, BigDecimal.class);

            String originalPrice = (String) getMethod.invoke(product);
            if (!StringUtils.hasText(originalPrice)) {
                return;
            }

            String normalizedMarkupType = "fixed".equals(markupType) ? "fixed" : "ratio".equals(markupType) ? "ratio" : "none";
            BigDecimal parsed = new BigDecimal(originalPrice.trim());
            BigDecimal newPrice = applyMarkup(parsed, normalizedMarkupType, amount, method);
            newPrice = applyDecimalRule(newPrice, roundToTwo);
            String newStr = newPrice.toPlainString();
            setMethod.invoke(product, newStr);
            setNumMethod.invoke(product, calculateNumericPrice(newStr));
        } catch (Exception ignored) {
        }
    }

    private void applyMultiPriceConfig(Product targetProduct, Product sourceProduct, MultiPriceRuleDTO rule) {
        BigDecimal base = resolveBasePrice(sourceProduct, rule);
        if (base == null) {
            return;
        }
        if (rule.getMultiPriceConfig() == null || rule.getMultiPriceConfig().getCalculations() == null) {
            return;
        }
        for (MultiPriceRuleDTO.PriceCalculationDTO calc : rule.getMultiPriceConfig().getCalculations()) {
            if (calc == null || calc.getAmount() == null || !StringUtils.hasText(calc.getPriceType())) {
                continue;
            }
            BigDecimal v;
            if ("add".equals(calc.getOperation())) {
                v = base.add(calc.getAmount());
            } else if ("subtract".equals(calc.getOperation())) {
                v = base.subtract(calc.getAmount());
                if (v.compareTo(BigDecimal.ZERO) < 0) {
                    v = BigDecimal.ZERO;
                }
            } else {
                v = base;
            }
            v = applyDecimalRule(v, rule.getRoundToTwo());
            setPriceByLabel(targetProduct, calc.getPriceType(), v);
        }
    }

    private BigDecimal resolveBasePrice(Product sourceProduct, MultiPriceRuleDTO rule) {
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

    private void setPriceByLabel(Product product, String label, BigDecimal value) {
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

    private boolean shouldRemoveOfficialPriceFromDescription(TransferContext context, MultiPriceRuleDTO multiPriceRule) {
        if (multiPriceRule != null && Boolean.TRUE.equals(multiPriceRule.getRemoveOfficialPrice())) {
            return true;
        }
        if (context != null && context.getPriceRules() != null && Boolean.TRUE.equals(asBoolean(context.getPriceRules().get("removeOfficialPrice")))) {
            return true;
        }
        if (context != null && context.getOtherConfig() != null && Boolean.TRUE.equals(asBoolean(context.getOtherConfig().get("removeOfficialPrice")))) {
            return true;
        }
        return false;
    }

    private String removeOfficialPriceFromDescription(String description) {
        if (!StringUtils.hasText(description)) {
            return description;
        }
        String[] lines = description.split("\\r?\\n");
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            if (!StringUtils.hasText(line)) {
                continue;
            }

            for (Pattern pattern : textPatterns("priceMask", removeOfficialPricePatterns)) {
                line = pattern.matcher(line).replaceAll("");
            }

            sb.append(line).append("\n");
        }
        String result = sb.toString().trim();
        return result.isEmpty() ? "" : result;
    }

    private void clearAllPrices(Product product) {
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

    private void applyInventoryRules(Product product, Map<String, Object> otherConfig) {
        if (product == null || otherConfig == null) {
            return;
        }

        if (Boolean.TRUE.equals(asBoolean(otherConfig.get("adjustStock")))) {
            Integer newStock = asInteger(otherConfig.get("newStock"));
            if (newStock != null) {
                product.setInventory(Math.max(newStock, 0));
                return;
            }
        }

        Integer defaultInventory = asInteger(otherConfig.get("defaultInventory"));
        Integer inventoryAdjustment = asInteger(otherConfig.get("inventoryAdjustment"));
        Integer current = product.getInventory();

        if ((current == null || current == 0) && defaultInventory != null) {
            product.setInventory(Math.max(defaultInventory, 0));
            return;
        }
        if (current != null && inventoryAdjustment != null && inventoryAdjustment != 0) {
            int newInventory = current + inventoryAdjustment;
            product.setInventory(Math.max(newInventory, 0));
        }
    }

    private void syncOtherPricesToSalePriceWithVisibility(Product sourceProduct, Product targetProduct, TransferContext context) {
        if (sourceProduct == null || targetProduct == null || context == null) {
            return;
        }
        if (context.getOtherConfig() == null || !asBooleanOrDefault(context.getOtherConfig().get("syncOtherPricesToSalePrice"), false)) {
            return;
        }

        Long currentUserId = context.getUserId();

        String salePriceStr = targetProduct.getPrice();
        BigDecimal saleNum = targetProduct.getPriceNum();
        boolean hasSalePrice = StringUtils.hasText(salePriceStr);
        if (hasSalePrice && (saleNum == null || saleNum.compareTo(BigDecimal.ZERO) == 0)) {
            saleNum = calculateNumericPrice(salePriceStr);
            targetProduct.setPriceNum(saleNum);
        }

        boolean keepPrice1 = isPartialVisibleToUser(sourceProduct.getPrice1Type(), sourceProduct.getPrice1Users(), currentUserId);
        boolean keepPrice2 = isPartialVisibleToUser(sourceProduct.getPrice2Type(), sourceProduct.getPrice2Users(), currentUserId);
        boolean keepPrice3 = isPartialVisibleToUser(sourceProduct.getPrice3Type(), sourceProduct.getPrice3Users(), currentUserId);
        boolean keepPrice4 = isPartialVisibleToUser(sourceProduct.getPrice4Type(), sourceProduct.getPrice4Users(), currentUserId);

        if (keepPrice1) {
            if (!StringUtils.hasText(targetProduct.getPrice1()) && StringUtils.hasText(sourceProduct.getPrice1())) {
                targetProduct.setPrice1(sourceProduct.getPrice1());
            }
            BigDecimal n = targetProduct.getPrice1Num();
            if (n == null || n.compareTo(BigDecimal.ZERO) == 0) {
                BigDecimal sourceNum = sourceProduct.getPrice1Num();
                targetProduct.setPrice1Num(sourceNum != null && sourceNum.compareTo(BigDecimal.ZERO) > 0
                        ? sourceNum
                        : calculateNumericPrice(targetProduct.getPrice1()));
            }
        } else {
            if (!hasSalePrice) {
                targetProduct.setPrice1("");
                targetProduct.setPrice1Num(BigDecimal.ZERO);
            } else {
                targetProduct.setPrice1(salePriceStr);
                targetProduct.setPrice1Num(saleNum);
            }
        }

        if (keepPrice2) {
            if (!StringUtils.hasText(targetProduct.getPrice2()) && StringUtils.hasText(sourceProduct.getPrice2())) {
                targetProduct.setPrice2(sourceProduct.getPrice2());
            }
            BigDecimal n = targetProduct.getPrice2Num();
            if (n == null || n.compareTo(BigDecimal.ZERO) == 0) {
                BigDecimal sourceNum = sourceProduct.getPrice2Num();
                targetProduct.setPrice2Num(sourceNum != null && sourceNum.compareTo(BigDecimal.ZERO) > 0
                        ? sourceNum
                        : calculateNumericPrice(targetProduct.getPrice2()));
            }
        } else {
            if (!hasSalePrice) {
                targetProduct.setPrice2("");
                targetProduct.setPrice2Num(BigDecimal.ZERO);
            } else {
                targetProduct.setPrice2(salePriceStr);
                targetProduct.setPrice2Num(saleNum);
            }
        }

        if (keepPrice3) {
            if (!StringUtils.hasText(targetProduct.getPrice3()) && StringUtils.hasText(sourceProduct.getPrice3())) {
                targetProduct.setPrice3(sourceProduct.getPrice3());
            }
            BigDecimal n = targetProduct.getPrice3Num();
            if (n == null || n.compareTo(BigDecimal.ZERO) == 0) {
                BigDecimal sourceNum = sourceProduct.getPrice3Num();
                targetProduct.setPrice3Num(sourceNum != null && sourceNum.compareTo(BigDecimal.ZERO) > 0
                        ? sourceNum
                        : calculateNumericPrice(targetProduct.getPrice3()));
            }
        } else {
            if (!hasSalePrice) {
                targetProduct.setPrice3("");
                targetProduct.setPrice3Num(BigDecimal.ZERO);
            } else {
                targetProduct.setPrice3(salePriceStr);
                targetProduct.setPrice3Num(saleNum);
            }
        }

        if (keepPrice4) {
            if (!StringUtils.hasText(targetProduct.getPrice4()) && StringUtils.hasText(sourceProduct.getPrice4())) {
                targetProduct.setPrice4(sourceProduct.getPrice4());
            }
            BigDecimal n = targetProduct.getPrice4Num();
            if (n == null || n.compareTo(BigDecimal.ZERO) == 0) {
                BigDecimal sourceNum = sourceProduct.getPrice4Num();
                targetProduct.setPrice4Num(sourceNum != null && sourceNum.compareTo(BigDecimal.ZERO) > 0
                        ? sourceNum
                        : calculateNumericPrice(targetProduct.getPrice4()));
            }
        } else {
            if (!hasSalePrice) {
                targetProduct.setPrice4("");
                targetProduct.setPrice4Num(BigDecimal.ZERO);
            } else {
                targetProduct.setPrice4(salePriceStr);
                targetProduct.setPrice4Num(saleNum);
            }
        }
    }

    private boolean isPartialVisibleToUser(Integer priceType, String priceUsersJson, Long currentUserId) {
        if (currentUserId == null) {
            return false;
        }
        if (priceType == null || priceType != 3) {
            return false;
        }
        if (!StringUtils.hasText(priceUsersJson)) {
            return false;
        }
        try {
            List<Long> tagIds = JSONUtil.toList(priceUsersJson, Long.class);
            if (tagIds == null || tagIds.isEmpty()) {
                return false;
            }
            return customerTagMemberMapper.countCustomerInTags(currentUserId, tagIds) > 0;
        } catch (Exception e) {
            return false;
        }
    }

    private boolean shouldSyncOtherPricesToSalePrice(TransferContext context, MultiPriceRuleDTO multiPriceRule) {
        if (context == null || context.getOtherConfig() == null) {
            return false;
        }
        if (!asBooleanOrDefault(context.getOtherConfig().get("syncOtherPricesToSalePrice"), false)) {
            return false;
        }
        if (multiPriceRule == null) {
            return true;
        }
        if ("change".equals(multiPriceRule.getPriceMode()) && "multi".equals(multiPriceRule.getPriceType())) {
            return false;
        }
        return true;
    }

    private BigDecimal getBigDecimal(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal) {
            return (BigDecimal) value;
        }
        if (value instanceof Number) {
            return new BigDecimal(value.toString());
        }
        try {
            String s = value.toString().trim();
            if (!StringUtils.hasText(s)) {
                return null;
            }
            return new BigDecimal(s);
        } catch (Exception e) {
            return null;
        }
    }

    private String asString(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    private Boolean asBoolean(Object v) {
        if (v == null) return null;
        if (v instanceof Boolean) return (Boolean) v;
        String s = String.valueOf(v).trim();
        if ("true".equalsIgnoreCase(s) || "1".equals(s)) return true;
        if ("false".equalsIgnoreCase(s) || "0".equals(s)) return false;
        return null;
    }

    private boolean asBooleanOrDefault(Object v, boolean defaultValue) {
        Boolean b = asBoolean(v);
        return b == null ? defaultValue : b;
    }

    private Integer asInteger(Object v) {
        if (v == null) return null;
        if (v instanceof Integer) return (Integer) v;
        if (v instanceof Number) return ((Number) v).intValue();
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (Exception e) {
            return null;
        }
    }
}
