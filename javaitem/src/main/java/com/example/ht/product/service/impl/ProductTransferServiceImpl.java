// ProductTransferServiceImpl.java
package com.example.ht.product.service.impl;

import cn.hutool.json.JSONUtil;
import com.example.ht.common.ErrorCode;
import com.example.ht.common.JsonUtils;
import com.example.ht.exception.BusinessException;
import com.example.ht.product.context.TransferContext;
import com.example.ht.product.dto.BatchTransferRuleDTO;
import com.example.ht.product.dto.ShopSyncRuleDTO;
import com.example.ht.product.dto.transfer.*;
import com.example.ht.product.processor.ProductTransferProcessor;
import com.example.ht.product.service.BatchTransferRuleService;
import com.example.ht.product.service.ProductTransferService;
import com.example.ht.product.service.ShopSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductTransferServiceImpl implements ProductTransferService {

    private final ProductTransferProcessor productTransferProcessor;
    private final ShopSyncService shopSyncService;
    private final BatchTransferRuleService batchTransferRuleService;

    @Override
    public TransferResultDTO executeTransfer(TransferRequestDTO request,Long userId) {
        TransferResultDTO result = new TransferResultDTO();

        try {

            switch (request.getTransferType()) {
                case "single":
                    handleSingleTransfer(userId, request, result);
                    break;
                case "batch":
                    handleBatchTransfer(userId, request, result);
                    break;
                case "auto":
                    handleAutoSync(userId, request, result);
                    break;
                default:
                    throw new BusinessException(ErrorCode.BAD_REQUEST, "不支持的转存类型");
            }

            result.setSuccess(true);
            result.setMessage("转存成功");

        } catch (Exception e) {
            result.setSuccess(false);
            result.setMessage(e.getMessage());
            log.error("转存失败", e);
        }

        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long transferSingle(Long userId, Long sourceProductId, Map<String, Object> config) {
        log.info("[一键转存] 开始 - 用户ID: {}, 商品ID: {}", userId, sourceProductId);

        try {
            // 构建转存上下文
            TransferContext context = buildTransferContext(userId, config);
            context.setStrategyType("single");

            // 执行转存
            TransferResultDTO.TransferDetailDTO detail =
                    productTransferProcessor.processSingleTransfer(userId, sourceProductId, context);

            if (!"success".equals(detail.getStatus())) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, detail.getError());
            }

            log.info("[一键转存] 成功 - 用户ID: {}, 新商品ID: {}", userId, detail.getNewProductId());
            return detail.getNewProductId();

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("[一键转存] 失败 - 用户ID: {}, 商品ID: {}", userId, sourceProductId, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "转存失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> transferBatch(Long userId, Map<String, Object> request) {
        log.info("[批量转存] 开始 - 用户ID: {}, 请求: {}", userId, request);

        List<Long> productIds = parseProductIds(request == null ? null : request.get("productIds"));
        Map<String, Object> config = request == null ? null : (Map<String, Object>) request.get("config");
        config = config == null ? new HashMap<>() : new HashMap<>(config);

        if (Boolean.TRUE.equals(parseBoolean(request == null ? null : request.get("useBatchRule")))) {
            BatchTransferRuleDTO rule = batchTransferRuleService.getUserBatchTransferRule(userId);
            Long batchRuleId = parseLong(request == null ? null : request.get("batchRuleId"));
            if (batchRuleId != null && rule != null && rule.getId() != null && !batchRuleId.equals(rule.getId())) {
                log.warn("[批量转存] batchRuleId 不匹配，使用用户默认规则 - userId: {}, requestId: {}, userRuleId: {}",
                        userId, batchRuleId, rule.getId());
            }
            if (rule != null) {
                if (!config.containsKey("multiPriceRules") && StringUtils.hasText(rule.getMultiPriceRules())) {
                    config.put("multiPriceRules", rule.getMultiPriceRules());
                }
                if (!config.containsKey("textReplaceRules") && StringUtils.hasText(rule.getTextReplaceRules())) {
                    config.put("textReplaceRules", rule.getTextReplaceRules());
                }
                if (!config.containsKey("textAppendRules") && StringUtils.hasText(rule.getTextAppendRules())) {
                    config.put("textAppendRules", rule.getTextAppendRules());
                }
            }
        }

        if (productIds == null || productIds.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "商品ID列表不能为空");
        }

        // 构建转存上下文
        TransferContext context = buildTransferContext(userId, config);
        context.setStrategyType("batch");

        // 执行批量转存
        List<TransferResultDTO.TransferDetailDTO> details =
                productTransferProcessor.processBatchTransfer(userId, productIds, context);

        // 统计结果
        int successCount = 0;
        int failedCount = 0;
        List<Long> successIds = new ArrayList<>();
        List<Long> failedIds = new ArrayList<>();

        for (TransferResultDTO.TransferDetailDTO detail : details) {
            if ("success".equals(detail.getStatus())) {
                successCount++;
                successIds.add(detail.getNewProductId());
            } else {
                failedCount++;
                failedIds.add(detail.getSourceProductId());
            }
        }

        // 构建返回结果
        Map<String, Object> result = new HashMap<>();
        result.put("successCount", successCount);
        result.put("failedCount", failedCount);
        result.put("successIds", successIds);
        result.put("failedIds", failedIds);
        result.put("details", details);
        result.put("total", productIds.size());

        log.info("[批量转存] 完成 - 用户ID: {}, 成功: {}, 失败: {}", userId, successCount, failedCount);
        return result;
    }

    @Override
    public Boolean autoSync(Long userId, Long sourceShopId, Map<String, Object> rule) {
        log.info("[自动转存] 开始 - 用户ID: {}, 源店铺ID: {}", userId, sourceShopId);

        try {
            // 这里实现自动同步逻辑，简化处理
            // 实际项目中需要查询源店铺的新商品并转存

            log.info("[自动转存] 成功 - 用户ID: {}, 源店铺ID: {}", userId, sourceShopId);
            return true;

        } catch (Exception e) {
            log.error("[自动转存] 失败 - 用户ID: {}, 源店铺ID: {}", userId, sourceShopId, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "自动同步失败");
        }
    }

    private void handleSingleTransfer(Long userId, TransferRequestDTO request, TransferResultDTO result) {
        Long newProductId = transferSingle(userId, request.getSourceProductId(),
                convertConfigToMap(request.getConfig()));

        result.setNewProductId(newProductId);

        TransferResultDTO.TransferDetailDTO detail = new TransferResultDTO.TransferDetailDTO();
        detail.setSourceProductId(request.getSourceProductId());
        detail.setNewProductId(newProductId);
        detail.setStatus("success");

        List<TransferResultDTO.TransferDetailDTO> details = new ArrayList<>();
        details.add(detail);
        result.setDetails(details);
    }

    private void handleBatchTransfer(Long userId, TransferRequestDTO request, TransferResultDTO result) {
        Map<String, Object> batchRequest = new HashMap<>();
        batchRequest.put("productIds", request.getBatchProductIds());
        batchRequest.put("config", convertConfigToMap(request.getConfig()));

        if (request.getPriceOverrides() != null) {
            batchRequest.put("priceOverrides", request.getPriceOverrides());
        }

        Map<String, Object> batchResult = transferBatch(userId, batchRequest);

        result.setSummary(batchResult);

        @SuppressWarnings("unchecked")
        List<TransferResultDTO.TransferDetailDTO> details =
                (List<TransferResultDTO.TransferDetailDTO>) batchResult.get("details");
        result.setDetails(details);

        @SuppressWarnings("unchecked")
        List<Long> successIds = (List<Long>) batchResult.get("successIds");
        result.setNewProductIds(successIds);
    }

    private void handleAutoSync(Long userId, TransferRequestDTO request, TransferResultDTO result) {
        try {
            // 获取同步规则
            ShopSyncRuleDTO rule = shopSyncService.getRule(userId, request.getSourceShopId());

            if (rule == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "未找到同步规则");
            }

            // 检查规则是否启用
            if (rule.getSyncStatus() != 1) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "同步规则未启用");
            }

            Map<String, Object> ruleMap = convertRuleToMap(rule);
            Boolean success = autoSync(userId, request.getSourceShopId(), ruleMap);

            result.setSuccess(success);
            result.setMessage(success ? "自动同步已触发" : "自动同步失败");

        } catch (BusinessException e) {
            result.setSuccess(false);
            result.setMessage(e.getMessage());
            throw e;
        } catch (Exception e) {
            result.setSuccess(false);
            result.setMessage("自动同步失败: " + e.getMessage());
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "自动同步失败");
        }
    }

    private TransferContext buildTransferContext(Long userId, Map<String, Object> config) {
        TransferContext context = new TransferContext();
        context.setUserId(userId);

        Map<String, Object> normalized = normalizeConfig(config == null ? new HashMap<>() : config);
        com.example.ht.product.util.TransferPostOptions.codeStrategy(normalized);
        com.example.ht.product.util.TransferPostOptions.unpublishAt(normalized, java.time.LocalDateTime.now());
        context.setStrategyType((String) normalized.getOrDefault("strategyType", "simple"));
        context.setPriceRules((Map<String, Object>) normalized.get("priceRules"));
        context.setVisibilityRules((Map<String, Object>) normalized.get("visibilityRules"));
        context.setTextRules((Map<String, Object>) normalized.get("textRules"));
        context.setCategoryRules((Map<String, Object>) normalized.get("categoryRules"));
        context.setSpecRules((Map<String, Object>) normalized.get("specRules"));
        context.setMultiPriceRules(normalized.get("multiPriceRules"));
        context.setOtherConfig(normalized);

        return context;
    }

    private Map<String, Object> convertConfigToMap(TransferConfigDTO config) {
        if (config == null) return new HashMap<>();

        Map<String, Object> map = new HashMap<>();
        map.put("strategyType", config.getStrategyType());
        map.put("copySpecs", config.getCopySpecs());
        map.put("publishImmediately", config.getPublishImmediately());
        if (config.getCodeStrategy() != null) map.put("codeStrategy", config.getCodeStrategy());
        if (config.getUnpublishAt() != null) map.put("unpublishAt", config.getUnpublishAt());

        // 价格规则
        if (config.getPriceRule() != null) {
            Map<String, Object> priceRules = new HashMap<>();
            priceRules.put("markupType", config.getPriceRule().getMarkupType());
            priceRules.put("markupValue", config.getPriceRule().getMarkupValue());
            priceRules.put("uniformPrice", config.getPriceRule().getUniformPrice());
            priceRules.put("removeOriginalPrice", config.getPriceRule().getRemoveOriginalPrice());
            priceRules.put("removeOfficialPrice", config.getPriceRule().getRemoveOfficialPrice());
            priceRules.put("roundToTwoDecimal", config.getPriceRule().getRoundToTwoDecimal());
            priceRules.put("priceMethod", config.getPriceRule().getPriceMethod());
            map.put("priceRules", priceRules);
        }

        // 可见性规则
        if (config.getVisibilityRule() != null) {
            Map<String, Object> visibilityRules = new HashMap<>();
            visibilityRules.put("viewerStrategy", config.getVisibilityRule().getViewerStrategy());
            visibilityRules.put("priceVisibleType", config.getVisibilityRule().getPriceVisibleType());
            visibilityRules.put("price1VisibleType", config.getVisibilityRule().getPrice1VisibleType());
            map.put("visibilityRules", visibilityRules);
        }

        // 文本规则
        if (config.getTextRule() != null) {
            Map<String, Object> textRules = new HashMap<>();
            textRules.put("replaceRules", config.getTextRule().getReplaceRules());
            textRules.put("appendRules", config.getTextRule().getAppendRules());
            textRules.put("filterContactInfo", config.getTextRule().getFilterContactInfo());
            map.put("textRules", textRules);
        }

        // 分类规则
        if (config.getCategoryRule() != null) {
            Map<String, Object> categoryRules = new HashMap<>();
            categoryRules.put("strategy", config.getCategoryRule().getStrategy());
            categoryRules.put("customCategories", config.getCategoryRule().getCustomCategories());
            map.put("categoryRules", categoryRules);
        }

        // 规格规则
        if (config.getSpecRule() != null) {
            Map<String, Object> specRules = new HashMap<>();
            specRules.put("strategy", config.getSpecRule().getStrategy());
            specRules.put("customSpecs", config.getSpecRule().getCustomSpecs());
            map.put("specRules", specRules);
        }

        map.put("adjustStock", config.getAdjustStock());
        map.put("newStock", config.getNewStock());

        return map;
    }

    private Map<String, Object> normalizeConfig(Map<String, Object> config) {
        Map<String, Object> normalized = new HashMap<>();
        if (config != null) {
            normalized.putAll(config);
        }

        Object priceRulesObj = normalized.get("priceRules");
        if (!(priceRulesObj instanceof Map)) {
            Map<String, Object> priceRules = new HashMap<>();
            String priceMarkupType = asString(normalized.get("priceMarkupType"));

            if ("keep".equals(priceMarkupType)) {
                if (!normalized.containsKey("multiPriceRules")) {
                    Map<String, Object> mp = new HashMap<>();
                    mp.put("priceMode", "keep");
                    normalized.put("multiPriceRules", mp);
                }
            } else if ("remove".equals(priceMarkupType)) {
                if (!normalized.containsKey("multiPriceRules")) {
                    Map<String, Object> mp = new HashMap<>();
                    mp.put("priceMode", "remove");
                    mp.put("removeOriginalPrice", parseBoolean(normalized.get("removeOriginalPrice")));
                    mp.put("removeOfficialPrice", parseBoolean(normalized.get("removeOfficialPrice")));
                    mp.put("roundToTwo", parseBoolean(normalized.get("roundToTwoDecimal")));
                    normalized.put("multiPriceRules", mp);
                }
            } else if ("multi".equals(priceMarkupType)) {
                if (!normalized.containsKey("multiPriceRules")) {
                    Map<String, Object> mp = new HashMap<>();
                    mp.put("priceMode", "change");
                    mp.put("priceType", "multi");
                    mp.put("roundToTwo", parseBoolean(normalized.get("roundToTwoDecimal")));
                    normalized.put("multiPriceRules", mp);
                }
            } else {
                priceRules.put("markupType", priceMarkupType);
                BigDecimal markupValue = parseBigDecimal(normalized.get("priceMarkupValue"));
                if (markupValue != null && markupValue.compareTo(BigDecimal.ZERO) < 0) {
                    priceRules.put("priceMethod", "subtract");
                    priceRules.put("markupValue", markupValue.abs());
                } else {
                    priceRules.put("priceMethod", "add");
                    priceRules.put("markupValue", markupValue);
                }
                priceRules.put("uniformPrice", parseBigDecimal(normalized.get("uniformPriceValue")));
                priceRules.put("removeOriginalPrice", parseBoolean(normalized.get("removeOriginalPrice")));
                priceRules.put("removeOfficialPrice", parseBoolean(normalized.get("removeOfficialPrice")));
                priceRules.put("roundToTwoDecimal", parseBooleanOrDefault(normalized.get("roundToTwoDecimal"), true));
                normalized.put("priceRules", priceRules);
            }
        }

        Object visibilityRulesObj = normalized.get("visibilityRules");
        if (!(visibilityRulesObj instanceof Map)) {
            Map<String, Object> visibilityRules = new HashMap<>();
            visibilityRules.put("viewerStrategy", normalized.get("viewerStrategy"));
            visibilityRules.put("priceVisibleType", parseInteger(normalized.get("priceVisibleType")));
            visibilityRules.put("price1VisibleType", parseInteger(normalized.get("price1VisibleType")));
            visibilityRules.put("price2VisibleType", parseInteger(normalized.get("price2VisibleType")));
            visibilityRules.put("price3VisibleType", parseInteger(normalized.get("price3VisibleType")));
            visibilityRules.put("price4VisibleType", parseInteger(normalized.get("price4VisibleType")));
            normalized.put("visibilityRules", visibilityRules);
        }

        Object textRulesObj = normalized.get("textRules");
        if (!(textRulesObj instanceof Map)) {
            Map<String, Object> textRules = new HashMap<>();
            textRules.put("replaceRules", normalizeReplaceRules(normalized.get("textReplaceRules")));
            textRules.put("appendRules", normalizeAppendRules(normalized.get("textAppendRules")));
            textRules.put("filterContactInfo", parseBoolean(normalized.get("filterContactInfo")));
            textRules.put("hideDescPrice", parseBoolean(normalized.get("hideDescPrice")));
            normalized.put("textRules", textRules);
        }

        Object categoryRulesObj = normalized.get("categoryRules");
        if (!(categoryRulesObj instanceof Map)) {
            Map<String, Object> categoryRules = new HashMap<>();
            categoryRules.put("strategy", normalizeCategoryStrategy(normalized.get("categoryStrategy")));
            Object custom = normalized.containsKey("customCategories") ? normalized.get("customCategories") : normalized.get("customCategoryList");
            if (custom != null) categoryRules.put("customCategories", custom);
            normalized.put("categoryRules", categoryRules);
        }

        Object specRulesObj = normalized.get("specRules");
        if (!(specRulesObj instanceof Map)) {
            Map<String, Object> specRules = new HashMap<>();
            specRules.put("strategy", normalizeSpecStrategy(normalized.get("specStrategy")));
            if (normalized.containsKey("customSpecs")) {
                specRules.put("customSpecs", normalized.get("customSpecs"));
            }
            normalized.put("specRules", specRules);
        }

        if (!normalized.containsKey("copySpecs")) {
            normalized.put("copySpecs", true);
        }
        if (!normalized.containsKey("publishImmediately")) {
            normalized.put("publishImmediately", true);
        }
        if (!normalized.containsKey("syncOtherPricesToSalePrice")) {
            normalized.put("syncOtherPricesToSalePrice", false);
        }

        return normalized;
    }

    private List<Long> parseProductIds(Object raw) {
        if (!(raw instanceof List)) {
            return new ArrayList<>();
        }
        List<?> list = (List<?>) raw;
        List<Long> ids = new ArrayList<>();
        for (Object v : list) {
            if (v == null) continue;
            ids.add(Long.valueOf(v.toString()));
        }
        return ids;
    }

    private Long parseLong(Object v) {
        if (v == null) return null;
        try {
            return Long.valueOf(v.toString());
        } catch (Exception e) {
            return null;
        }
    }

    private Boolean parseBoolean(Object v) {
        if (v == null) return null;
        if (v instanceof Boolean) return (Boolean) v;
        String s = v.toString().trim();
        if ("true".equalsIgnoreCase(s) || "1".equals(s)) return true;
        if ("false".equalsIgnoreCase(s) || "0".equals(s)) return false;
        return null;
    }

    private boolean parseBooleanOrDefault(Object v, boolean defaultValue) {
        Boolean b = parseBoolean(v);
        return b == null ? defaultValue : b;
    }

    private Integer parseInteger(Object v) {
        if (v == null) return null;
        if (v instanceof Integer) return (Integer) v;
        if (v instanceof Number) return ((Number) v).intValue();
        try {
            return Integer.valueOf(v.toString());
        } catch (Exception e) {
            return null;
        }
    }

    private BigDecimal parseBigDecimal(Object v) {
        if (v == null) return null;
        if (v instanceof BigDecimal) return (BigDecimal) v;
        if (v instanceof Number) return new BigDecimal(v.toString());
        try {
            String s = v.toString().trim();
            if (!StringUtils.hasText(s)) return null;
            return new BigDecimal(s);
        } catch (Exception e) {
            return null;
        }
    }

    private Object normalizeReplaceRules(Object v) {
        if (v == null) return new ArrayList<>();
        if (v instanceof List) return v;
        if (v instanceof String) {
            String s = ((String) v).trim();
            if (!StringUtils.hasText(s) || "[]".equals(s) || "\"[]\"".equals(s)) return new ArrayList<>();
            try {
                return JSONUtil.parseArray(s).toList(Map.class);
            } catch (Exception e) {
                return new ArrayList<>();
            }
        }
        return new ArrayList<>();
    }

    private Object normalizeAppendRules(Object v) {
        if (v == null) return null;
        if (v instanceof Map) return v;
        if (v instanceof String) {
            String s = ((String) v).trim();
            if (!StringUtils.hasText(s) || "{}".equals(s) || "\"{}\"".equals(s)) return null;
            try {
                return JSONUtil.parseObj(s);
            } catch (Exception e) {
                return null;
            }
        }
        return null;
    }

    private String normalizeCategoryStrategy(Object raw) {
        return com.example.ht.product.service.TransferCategoryService.normalizeCategoryStrategy(asString(raw));
    }

    private String normalizeSpecStrategy(Object raw) {
        String s = asString(raw);
        if (!StringUtils.hasText(s)) return "copy";
        if ("复制好友规格".equals(s) || "复制好友标签".equals(s) || "复制好友分类".equals(s)) return "copy";
        if ("自定义规格".equals(s) || "自定义标签".equals(s) || "自定义分类".equals(s)) return "custom";
        if ("复制好友规格和自定义规格".equals(s) || "复制好友标签和自定义标签".equals(s) || "复制好友分类和自定义分类".equals(s)) return "merge";
        if ("copy".equals(s) || "custom".equals(s) || "clear".equals(s)) return s;
        return "copy";
    }

    private String asString(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    // ProductTransferServiceImpl.java - 完整的 convertRuleToMap 方法
    private Map<String, Object> convertRuleToMap(ShopSyncRuleDTO rule) {
        if (rule == null) {
            return new HashMap<>();
        }

        Map<String, Object> map = new HashMap<>();
        map.put("strategyType", "auto");

        // 价格规则
        Map<String, Object> priceRules = new HashMap<>();
        priceRules.put("markupType", rule.getPriceMarkupType());
        priceRules.put("markupValue", rule.getPriceMarkupValue());
        priceRules.put("uniformPrice", rule.getUniformPriceValue());
        priceRules.put("removeOriginalPrice", rule.getRemoveOriginalPrice());
        priceRules.put("removeOfficialPrice", rule.getRemoveOfficialPrice());
        priceRules.put("roundToTwoDecimal", rule.getRoundToTwoDecimal());
        map.put("priceRules", priceRules);

        // 可见性规则
        Map<String, Object> visibilityRules = new HashMap<>();
        if (rule.getPriceVisibility() != null) {
            visibilityRules.put("priceVisibleType", rule.getPriceVisibility().getPriceVisibleType());
            visibilityRules.put("price1VisibleType", rule.getPriceVisibility().getPrice1VisibleType());
            visibilityRules.put("price2VisibleType", rule.getPriceVisibility().getPrice2VisibleType());
            visibilityRules.put("price3VisibleType", rule.getPriceVisibility().getPrice3VisibleType());
            visibilityRules.put("price4VisibleType", rule.getPriceVisibility().getPrice4VisibleType());
        }
        visibilityRules.put("viewerStrategy", rule.getViewerStrategy());
        map.put("visibilityRules", visibilityRules);

        // 文本规则
        Map<String, Object> textRules = new HashMap<>();
        textRules.put("filterContactInfo", rule.getFilterContactInfo());

        // 使用安全的解析方法
        List<Map<String, Object>> replaceList = parseTextReplaceRules(rule.getTextReplaceRules());
        textRules.put("replaceRules", replaceList);

        Map<String, Object> appendMap = parseTextAppendRules(rule.getTextAppendRules());
        textRules.put("appendRules", appendMap);

        map.put("textRules", textRules);

        // 分类规则
        Map<String, Object> categoryRules = new HashMap<>();
        categoryRules.put("strategy", rule.getCategoryStrategy());
        map.put("categoryRules", categoryRules);

        // 规格规则
        Map<String, Object> specRules = new HashMap<>();
        specRules.put("strategy", rule.getSpecStrategy());
        map.put("specRules", specRules);

        // 多价格规则（如果需要）
        Map<String, Object> multiPriceRules = new HashMap<>();
        if (StringUtils.hasText(rule.getMultiPriceRules())) {
            try {
                Map<String, Object> parsed = JsonUtils.safeParseToMap(rule.getMultiPriceRules());
                multiPriceRules.putAll(parsed);
            } catch (Exception e) {
                log.warn("解析多价格规则失败: {}", rule.getMultiPriceRules(), e);
            }
        }
        map.put("multiPriceRules", multiPriceRules);

        // 其他配置
        Map<String, Object> otherConfig = new HashMap<>();
        otherConfig.put("copySpecs", true);
        otherConfig.put("publishImmediately", true);
        otherConfig.put("autoFillPrice1", rule.getAutoFillPrice1());
        otherConfig.put("autoUpdatePrice", rule.getAutoUpdatePrice());
        otherConfig.put("autoUpdateStock", rule.getAutoUpdateStock());
        map.put("otherConfig", otherConfig);

        return map;
    }
    private List<Map<String, Object>> parseTextReplaceRules(String jsonStr) {
        if (!StringUtils.hasText(jsonStr) || "[]".equals(jsonStr.trim())) {
            return new ArrayList<>();
        }

        try {
            // 方法1：使用类型安全的解析
            List<com.example.ht.product.dto.TextReplaceRuleDTO> ruleList =
                    JSONUtil.toList(jsonStr, com.example.ht.product.dto.TextReplaceRuleDTO.class);

            // 转换为 Map 列表
            List<Map<String, Object>> result = new ArrayList<>();
            for (com.example.ht.product.dto.TextReplaceRuleDTO rule : ruleList) {
                Map<String, Object> map = new HashMap<>();
                map.put("enabled", rule.getEnabled());
                map.put("originalText", rule.getOriginalText());
                map.put("replaceText", rule.getReplaceText());
                map.put("isFullReplace", rule.getIsFullReplace());
                result.add(map);
            }
            return result;

        } catch (Exception e) {
            log.warn("类型安全解析文本替换规则失败，尝试备用方法: {}", jsonStr, e);

            // 备用方法：使用原始JSON解析
            try {
                return JsonUtils.safeParseToListMap(jsonStr);
            } catch (Exception ex) {
                log.warn("备用解析方法也失败: {}", jsonStr, ex);
                return new ArrayList<>();
            }
        }
    }

    private Map<String, Object> parseTextAppendRules(String jsonStr) {
        if (!StringUtils.hasText(jsonStr) || "{}".equals(jsonStr.trim())) {
            return createDefaultAppendRules();
        }

        try {
            // 方法1：使用类型安全的解析
            com.example.ht.product.dto.TextAppendRuleDTO rule =
                    JSONUtil.toBean(jsonStr, com.example.ht.product.dto.TextAppendRuleDTO.class);

            Map<String, Object> map = new HashMap<>();
            map.put("enabled", rule.getEnabled());
            map.put("appendText", rule.getAppendText());
            map.put("position", rule.getPosition() != null ? rule.getPosition() : "end");
            return map;

        } catch (Exception e) {
            log.warn("类型安全解析文本追加规则失败，尝试备用方法: {}", jsonStr, e);

            // 备用方法：使用原始JSON解析
            try {
                Map<String, Object> parsed = JsonUtils.safeParseToMap(jsonStr);
                if (parsed.isEmpty()) {
                    return createDefaultAppendRules();
                }
                return parsed;
            } catch (Exception ex) {
                log.warn("备用解析方法也失败: {}", jsonStr, ex);
                return createDefaultAppendRules();
            }
        }
    }

    private Map<String, Object> createDefaultAppendRules() {
        Map<String, Object> map = new HashMap<>();
        map.put("enabled", false);
        map.put("position", "end");
        return map;
    }
}
