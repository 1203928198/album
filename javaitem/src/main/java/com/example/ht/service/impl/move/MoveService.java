package com.example.ht.service.impl.move;

import com.example.ht.textregex.TextRegexConfigService;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.ai.service.ImageRecognitionService;
import com.example.ht.config.ElasticsearchConfig;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.dto.moveProducts.MoveMessage;
import com.example.ht.dto.moveProducts.MoveRequest;
import com.example.ht.dto.moveProducts.Product;
import com.example.ht.entity.SysProduct;
import com.example.ht.mapper.SysProductMapper;
import com.example.ht.product.document.ProductDocument;
import com.example.ht.product.entity.ProductCategory;
import com.example.ht.product.entity.ProductDocIndex;
import com.example.ht.product.mapper.ProductCategoryMapper;
import com.example.ht.product.mapper.ProductDocIndexMapper;
import com.example.ht.product.service.ProductEsService;
import com.example.ht.shopstat.event.ShopStatUserRebuildEvent;
import com.example.ht.imagesearch.service.ImageSearchSyncTaskPublisher;
import com.example.ht.user.dto.ProductSettingsDTO;
import com.example.ht.user.service.UserSettingsService;
import com.example.ht.websocket.MoveWebSocketHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
public class MoveService extends ServiceImpl<SysProductMapper, SysProduct> {
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private TextRegexConfigService textRegexConfigService;

    private java.util.List<java.util.regex.Pattern> textPatterns(String group, java.util.List<java.util.regex.Pattern> defaults) {
        return textRegexConfigService == null ? defaults : textRegexConfigService.patterns(group, defaults);
    }

    private static final int UPSERT_TRANSACTION_BATCH_SIZE = 200;

    private final MoveWebSocketHandler webSocketHandler;
    private final ProductCategoryMapper productCategoryMapper;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final ExecutorService executor = new ThreadPoolExecutor(
            4,
            8,
            60L,
            TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(500),
            new ThreadPoolExecutor.CallerRunsPolicy()
    );
    @Autowired
    private UserSettingsService userSettingsService;
    @Autowired(required = false)
    private ImageRecognitionService imageRecognitionService;
    @Autowired(required = false)
    private ProductEsService productEsService;
    @Autowired
    private ElasticsearchConfig elasticsearchConfig;

    private static final int BATCH_SIZE = 100;
    private static final List<Pattern> CONTACT_PATTERNS = Arrays.asList(
            Pattern.compile("(?i)(?:微\\s*信\\s*号?|w\\s*x|v\\s*x|weixin|wechat)\\s*(?:[:：=\\-—_\\s]*)\\s*([a-z][a-z0-9_-]{5,19})"),
            Pattern.compile("(?i)(?:电\\s*话|手\\s*机\\s*号?|联\\s*系\\s*电\\s*话|联\\s*系\\s*我|phone|tel|call|whatsapp)\\s*(?:[:：=\\-—_\\s]*)\\s*((?:\\+?86[-\\s]?)?1[3-9]\\d{9})"),
            Pattern.compile("(?i)(?:Q\\s*Q\\s*号?|Q\\s*Q|q\\s*q|企\\s*鹅)\\s*(?:[:：=\\-—_\\s]*)\\s*([1-9]\\d{4,11})")
    );

    public MoveService(MoveWebSocketHandler webSocketHandler,
                       ProductCategoryMapper productCategoryMapper) {
        this.webSocketHandler = webSocketHandler;
        this.productCategoryMapper = productCategoryMapper;
    }

    // ==================== 搬家任务 ====================

    public void startMoving(String sessionId, MoveRequest request) {
        normalizeProductOnlyMode(request);
        Long userId = request.getUserId();
        List<Product> products = request.getProducts();
        executor.submit(() -> {
            int total = products.size();
            try {
                log.info("开始批量搬家任务, sessionId={}, 共{}件商品", sessionId, total);
                sendWsMessage(sessionId, new MoveMessage("start", "开始搬家，共" + total + " 件商品", 0, total, null));
                ProductSettingsDTO productSettings = userSettingsService.getProductSettings(userId);
                ProductSettingsDTO priceSettings = userSettingsService.getPriceSettings(userId);
//                boolean hideContactWay = productSettings != null && Boolean.TRUE.equals(productSettings.getHideContactWay());
                boolean hideContactWay = Boolean.TRUE.equals(request.getHideContact());
                boolean hideContactImage = Boolean.TRUE.equals(request.getHideContactImage());
                // 这里先不改，实际上后面处理的时候，已经按照request中的参数处理了
                boolean hideDescPrice = isHideDescPriceEnabled(priceSettings);
                boolean autoFillPrice = isAutoFillPriceEnabled(priceSettings);
                sync(request, products, userId, hideContactWay, hideContactImage, hideDescPrice, autoFillPrice);
                if (total > 0) {
                    publishShopStatRebuildAfterMove(userId);
                }
                sendWsMessage(sessionId, new MoveMessage("success", "搬家完成，共搬运 " + total + " 件商品", total, total, null));
                log.info("搬家任务完成, sessionId={}", sessionId);
            } catch (Exception e) {
                log.error("搬家任务异常, sessionId={}", sessionId, e);
                sendWsMessage(sessionId, new MoveMessage("error", "搬家失败: " + e.getMessage(), 0, total, null));
            }
        });
    }

    private void normalizeProductOnlyMode(MoveRequest request) {
        if (request == null || !"productOnly".equals(request.getCategoryMode())) {
            return;
        }
        request.setCategories(null);
        request.setCustomCategoryIds(null);
        request.setCustomCategoryNames(null);
        request.setTagId(null);
        request.setTagName(null);
    }

    private void sendWsMessage(String sessionId, MoveMessage message) {
        try {
            webSocketHandler.sendMessage(sessionId, objectMapper.writeValueAsString(message));
        } catch (Exception e) {
            log.error("WebSocket 发送消息失败, sessionId={}", sessionId, e);
        }
    }

    // ==================== 数据库同步 ====================

    private void sync(MoveRequest request, List<Product> products, Long userId, Boolean hideContactWay,Boolean effectiveHideContactImage,
                      Boolean hideDescPrice, Boolean autoFillPrice) {
        List<MoveRequest.CategoryItem> categories = request.getCategories();

        if ("custom".equals(request.getCategoryMode())
                && (request.getCustomCategoryIds() == null || request.getCustomCategoryIds().isEmpty())) {
            try {
                log.info("自定义分类模式，未选择分类，按无分类同步（共{}件）", products.size());
                Map<String, Long> urlToDocId = batchCreateDocIds(products, userId);
                List<SysProduct> list = new ArrayList<>(products.size());
                for (Product product : products) {
                    list.add(buildSysProductWithDocIds(
                            applyProductSettings(product, hideDescPrice, autoFillPrice),
                            new LinkedHashMap<>(), new LinkedHashMap<>(), userId, hideContactWay, effectiveHideContactImage, urlToDocId));
                }
                upsertBatch(list, userId);
                log.info("无分类同步完成，共{}件", products.size());
                return;
            } catch (Exception e) {
                log.error("无分类同步失败", e);
                throw new RuntimeException(e);
            }
        }
        if ("custom".equals(request.getCategoryMode())) {
            try {
                Map<String, Long> urlToDocId = batchCreateDocIds(products, userId);
                List<SysProduct> list = new ArrayList<>(products.size());
                Map<String, Long> categoryKeyToId = new HashMap<>();
                Map<Long, Long> customTagIdToDbId = new LinkedHashMap<>();
                Map<Long, String> customTagIdToName = new LinkedHashMap<>();
                for (int i = 0; i < request.getCustomCategoryIds().size(); i++) {
                    Long id = request.getCustomCategoryIds().get(i);
                    String name = i < request.getCustomCategoryNames().size() ? request.getCustomCategoryNames().get(i) : null;
                    if (name != null) {
                        categoryKeyToId.put(name, id);
                    }
                    customTagIdToDbId.put(id, id);
                    customTagIdToName.put(id, name != null ? name : "");
                }
                for (Product product : products) {
                    Product overridden = product.copy();
                    List<Map<String, Object>> customTags = new ArrayList<>();
                    for (Long catId : request.getCustomCategoryIds()) {
                        Map<String, Object> tag = new LinkedHashMap<>();
                        tag.put("tagId", catId);
                        customTags.add(tag);
                    }
                    overridden.setTags(customTags);
                    list.add(buildSysProductWithDocIds(
                            applyProductSettings(overridden, hideDescPrice, autoFillPrice),
                            customTagIdToDbId, customTagIdToName, userId, hideContactWay, effectiveHideContactImage, urlToDocId));
                }
                upsertBatch(list, userId);
                return;
            } catch (Exception e) {
                log.error("自定义分类同步失败", e);
                throw new RuntimeException(e);
            }
        }
        try {
            Map<String, Long> urlToDocId = batchCreateDocIds(products, userId);
            List<SysProduct> list = new ArrayList<>(products.size());
            for (Product product : products) {
                list.add(buildSysProductWithDocIds(
                        applyProductSettings(product, hideDescPrice, autoFillPrice),
                        new LinkedHashMap<>(), new LinkedHashMap<>(), userId, hideContactWay, effectiveHideContactImage, urlToDocId));
            }
            upsertBatch(list, userId);
        } catch (Exception e) {
            log.error("同步失败", e);
            throw new RuntimeException(e);
        }
    }

    public Map<String, Long> batchCreateDocIds(List<Product> products, Long userId) {
        List<SysDocService.OosImageItem> allItems = new ArrayList<>();
        for (Product product : products) {
            String videoUrl = product.getVideoUrl() == null ? "" : product.getVideoUrl().trim();
            List<String> sourceImgs = product.getImgs() == null ? Collections.emptyList() : product.getImgs();
            boolean singleVideoProduct = StringUtils.hasText(videoUrl) && sourceImgs.size() <= 1;
            if (StringUtils.hasText(videoUrl)) {
                allItems.add(new SysDocService.OosImageItem(videoUrl, null, extractExt(videoUrl), null));
            }
            if (!singleVideoProduct && product.getImgs() != null) {
                for (String imgUrl : product.getImgs()) {
                    allItems.add(new SysDocService.OosImageItem(imgUrl, null, extractExt(imgUrl), null));
                }
            }
        }
        if (allItems.isEmpty()) {
            return Collections.emptyMap();
        }
        return sysDocService.batchCreateOosImageDocs(userId, 4, allItems);
    }

    public SysProduct buildSysProductWithDocIds(Product product, Map<Long, Long> tagIdToDbId, Map<Long, String> tagIdToName, Long userId, Boolean hideContactWay, Boolean effectiveHideContactImage, Map<String, Long> urlToDocId) throws Exception {
        SysProduct sp = new SysProduct();
        sp.setName("");
        sp.setDescription(product.getTitle());
        sp.setCreateUserId(userId);
        sp.setStatus(1);
        sp.setDeleted(0);
        sp.setProductOldId(product.getId());
        sp.setSourceType(1);
        List<String> imgs = new ArrayList<>();
        if (hideContactWay) {
            sp.setDescription(stripContactInfo(product.getTitle()));
        }
        String videoUrl = product.getVideoUrl() == null ? "" : product.getVideoUrl().trim();
        List<String> sourceImgs = product.getImgs() == null ? Collections.emptyList() : product.getImgs();
        boolean singleVideoProduct = StringUtils.hasText(videoUrl) && sourceImgs.size() <= 1;
        if (StringUtils.hasText(videoUrl)) {
            imgs.add(videoUrl);
        }
        if (!singleVideoProduct && product.getImgs() != null) {
            imgs.addAll(product.getImgs());
        }
        if (effectiveHideContactImage) {
            imgs = filterContactImages(imgs);
        }
        List<Long> docIds = new ArrayList<>();
        for (String imgUrl : imgs) {
            Long docId = urlToDocId != null ? urlToDocId.get(normalizeKey(imgUrl)) : null;
            if (docId != null) {
                docIds.add(docId);
            }
        }
        String imgsJson = objectMapper.writeValueAsString(imgs);
        String docIdsJson = objectMapper.writeValueAsString(docIds);
        sp.setImageList(imgsJson);
        sp.setDetailList(imgsJson);
        sp.setImageDocIds(docIdsJson);
        sp.setDetailDocIds(docIdsJson);
        sp.setMainImage(imgs.isEmpty() ? null : imgs.get(0));
        sp.setPrice(product.getPrice());
        sp.setPrice1(product.getPurchasePrice());
        sp.setPrice2(product.getWholesalePrice());
        sp.setPrice3(product.getBundlePrice());
        sp.setPrice4(product.getDropshipPrice());
        sp.setPriceNum(parseBigDecimal(product.getPrice()));
        sp.setPrice1Num(parseBigDecimal(product.getPurchasePrice()));
        sp.setPrice2Num(parseBigDecimal(product.getWholesalePrice()));
        sp.setPrice3Num(parseBigDecimal(product.getBundlePrice()));
        sp.setPrice4Num(parseBigDecimal(product.getDropshipPrice()));

        List<Map<String, Object>> categoryList = new ArrayList<>();
        Long firstCategoryId = null;
        if (product.getTags() != null) {
            for (Map<String, Object> tag : product.getTags()) {
                Object tagIdObj = tag.get("tagId");
                if (tagIdObj == null) continue;
                Long tagId = Long.valueOf(tagIdObj.toString());
                Long dbId = tagIdToDbId.get(tagId);
                if (dbId == null) continue;
                String tagName = tagIdToName.getOrDefault(tagId, tag.getOrDefault("tagName", "").toString());
                Map<String, Object> entry = new LinkedHashMap<>();
                entry.put("id", dbId);
                entry.put("tagName", tagName);
                categoryList.add(entry);
                if (firstCategoryId == null) firstCategoryId = dbId;
            }
        }
        sp.setCategoryList(objectMapper.writeValueAsString(categoryList));
        sp.setCategoryId(firstCategoryId);

        if (product.getInventory() != null && product.getInventory() > 0) {
            sp.setInventory(product.getInventory());
        }

        if (product.getTimeStamp() != null && product.getTimeStamp() > 0) {
            sp.setCreateTime(Instant.ofEpochMilli(product.getTimeStamp())
                    .atZone(ZoneId.systemDefault())
                    .toLocalDateTime());
        }
        return sp;
    }

    public SysProduct buildSysProductWithDocIds(Product product,
                                                Map<Long, Long> tagIdToDbId,
                                                Map<Long, String> tagIdToName,
                                                Long userId,
                                                Boolean hideContactWay,
                                                Boolean effectiveHideContactImage,
                                                Map<String, Long> urlToDocId,
                                                String autoUpdateConfigJson) throws Exception {
        SysProduct sp = buildSysProductWithDocIds(product, tagIdToDbId, tagIdToName, userId, hideContactWay,effectiveHideContactImage, urlToDocId);
        if (StringUtils.hasText(autoUpdateConfigJson)) {
            sp.setAutoUpdateConfig(autoUpdateConfigJson);
        }
        return sp;
    }

    public SysProduct buildSysProduct(Product product, Map<Long, Long> tagIdToDbId, Map<Long, String> tagIdToName, Long userId, Boolean hideContactWay,Boolean hideContactImage) throws Exception {
        String videoUrl = product.getVideoUrl() == null ? "" : product.getVideoUrl().trim();
        List<String> sourceImgs = product.getImgs() == null ? Collections.emptyList() : product.getImgs();
        boolean singleVideoProduct = StringUtils.hasText(videoUrl) && sourceImgs.size() <= 1;
        List<SysDocService.OosImageItem> items = new ArrayList<>();
        if (StringUtils.hasText(videoUrl)) {
            items.add(new SysDocService.OosImageItem(videoUrl, null, extractExt(videoUrl), null));
        }
        if (!singleVideoProduct && product.getImgs() != null) {
            for (String imgUrl : product.getImgs()) {
                items.add(new SysDocService.OosImageItem(imgUrl, null, extractExt(imgUrl), null));
            }
        }
        Map<String, Long> urlToDocId = sysDocService.batchCreateOosImageDocs(userId, 4, items);
        return buildSysProductWithDocIds(product, tagIdToDbId, tagIdToName, userId, hideContactWay, hideContactImage, urlToDocId);
    }

    private Product applyProductSettings(Product product, Boolean hideDescPrice, Boolean autoFillPrice) {
        if (product == null) {
            return null;
        }
        Product copy = product.copy();
        if (Boolean.TRUE.equals(autoFillPrice) && !StringUtils.hasText(copy.getPrice())) {
            BigDecimal extractedPrice = extractPriceFromText(copy.getTitle());
            if (extractedPrice != null && extractedPrice.compareTo(BigDecimal.ZERO) > 0) {
                copy.setPrice(extractedPrice.stripTrailingZeros().toPlainString());
            }
        }
        if (Boolean.TRUE.equals(hideDescPrice)) {
            copy.setTitle(filterDescriptionPrice(copy.getTitle()));
        }
        return copy;
    }

    private List<String> filterContactImages(List<String> imageUrls) {
        if (imageUrls == null || imageUrls.isEmpty()) {
            return imageUrls == null ? new ArrayList<>() : imageUrls;
        }
        List<String> filtered = new ArrayList<>(imageUrls.size());
        for (String imageUrl : imageUrls) {
            if (!StringUtils.hasText(imageUrl) || isContactImage(imageUrl)) {
                continue;
            }
            filtered.add(imageUrl);
        }
        return filtered;
    }

    public boolean isContactImage(String imageUrl) {
        if (!StringUtils.hasText(imageUrl) || imageRecognitionService == null) {
            return false;
        }
        try {
            String text = imageRecognitionService.recognizeText(imageUrl);
            return containsContactInfo(text, true);
        } catch (Exception e) {
            log.debug("OCR识别图片联系方式失败, imageUrl={}, error={}", imageUrl, e.getMessage());
            return false;
        }
    }

    private String stripContactInfo(String text) {
        if (!StringUtils.hasText(text)) {
            return "";
        }
        String result = text;
        for (Pattern pattern : textPatterns("contactMask", CONTACT_PATTERNS)) {
            result = pattern.matcher(result).replaceAll("");
        }
        return result.replaceAll("\\s{2,}", " ").trim();
    }

    private boolean containsContactInfo(String text) {
        return containsContactInfo(text, false);
    }

    private boolean containsContactInfo(String text, boolean normalizeForOcr) {
        if (!StringUtils.hasText(text)) {
            return false;
        }
        String candidate = normalizeForOcr ? normalizeContactText(text) : text;
        for (Pattern pattern : CONTACT_PATTERNS) {
            if (pattern.matcher(candidate).find()) {
                return true;
            }
        }
        return false;
    }

    private String normalizeContactText(String text) {
        if (!StringUtils.hasText(text)) {
            return "";
        }
        return text
                .replace('\u3000', ' ')
                .replaceAll("\\s+", " ")
                .trim();
    }

    private boolean isHideDescPriceEnabled(ProductSettingsDTO priceSettings) {
        return priceSettings != null
                && (Boolean.TRUE.equals(priceSettings.getHideDescPrice())
                || Boolean.TRUE.equals(priceSettings.getPriceShielding()));
    }

    private boolean isAutoFillPriceEnabled(ProductSettingsDTO priceSettings) {
        return priceSettings != null
                && (Boolean.TRUE.equals(priceSettings.getAutoFillPrice())
                || Boolean.TRUE.equals(priceSettings.getPriceExtraction()));
    }

    private BigDecimal extractPriceFromText(String text) {
        if (!StringUtils.hasText(text)) {
            return null;
        }
        Pattern[] pricePatterns = {
                Pattern.compile("[￥¥]\\s*(\\d+\\.?\\d{0,2})"),
                Pattern.compile("(?:售价|零售价|标价|定价|现价|特价|促销价)[：:\\s]*[￥¥]?\\s*(\\d+\\.?\\d{0,2})"),
                Pattern.compile("(\\d+\\.?\\d{0,2})\\s*[元块]"),
                Pattern.compile("(?i)RMB\\s*(\\d+\\.?\\d{0,2})")
        };
        java.util.List<java.util.regex.Pattern> configured = textPatterns("priceExtract", java.util.Arrays.asList(pricePatterns));
        try {
            for (Pattern pattern : configured) {
                Matcher matcher = pattern.matcher(text);
                if (matcher.find()) {
                    BigDecimal price = new BigDecimal(matcher.group(1));
                    if (price.compareTo(BigDecimal.ZERO) > 0) {
                        return price;
                    }
                }
            }
        } catch (Exception e) {
            log.warn("单次搬家从文案提取价格失败: {}", e.getMessage());
        }
        return null;
    }

    private String filterDescriptionPrice(String text) {
        if (text == null) {
            return "";
        }
        String result = text;
        java.util.List<java.util.regex.Pattern> defaults = java.util.Arrays.asList(
                java.util.regex.Pattern.compile("[￥¥]\\s*\\d+\\.?\\d{0,2}"),
                java.util.regex.Pattern.compile("(?:售价|零售价|标价|定价|现价|特价|促销价)[：:\\s]*[￥¥]?\\s*\\d+\\.?\\d{0,2}"),
                java.util.regex.Pattern.compile("\\d+\\.?\\d{0,2}\\s*[元块]"),
                java.util.regex.Pattern.compile("(?i)RMB\\s*\\d+\\.?\\d{0,2}"));
        for (java.util.regex.Pattern pattern : textPatterns("priceMask", defaults)) {
            result = pattern.matcher(result).replaceAll("***");
        }

        return result;
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private String normalizeKey(String key) {
        if (!StringUtils.hasText(key)) {
            return key;
        }
        String normalized = key.trim().replace("\\", "/");
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        return normalized;
    }

    private static String extractExt(String fileName) {
        if (!StringUtils.hasText(fileName)) {
            return null;
        }
        int dotIndex = fileName.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == fileName.length() - 1) {
            return null;
        }
        return fileName.substring(dotIndex + 1).toLowerCase();
    }

    public Long getOrCreateCategory(Long userId, String categoryName, String categoryIcon, Long parentId, int level) {
        ProductCategory existing = productCategoryMapper.selectOne(
                new LambdaQueryWrapper<ProductCategory>()
                        .eq(ProductCategory::getUserId, userId)
                        .eq(ProductCategory::getCategoryName, categoryName)
                        .last("LIMIT 1")
        );
        if (existing != null) {
            return existing.getId();
        }
        ProductCategory cat = new ProductCategory();
        cat.setUserId(userId);
        cat.setParentId(parentId);
        cat.setCategoryName(categoryName);
        cat.setCategoryIcon(categoryIcon);
        cat.setSortOrder(0);
        cat.setStatus(1);
        cat.setLevel(level);
        productCategoryMapper.insert(cat);
        return cat.getId();
    }

    public Long getOrCreateCategoryCached(Long userId, String categoryName, String categoryIcon, Long parentId, int level, Map<String, Long> cache) {
        String cacheKey = userId + ":" + categoryName;
        Long cachedId = cache.get(cacheKey);
        if (cachedId != null) {
            return cachedId;
        }
        Long dbId = getOrCreateCategory(userId, categoryName, categoryIcon, parentId, level);
        cache.put(cacheKey, dbId);
        return dbId;
    }

    @Autowired
    private SysDocService sysDocService;
    @Autowired
    private ProductDocIndexMapper productDocIndexMapper;
    @Autowired
    private ApplicationEventPublisher eventPublisher;
    @Autowired
    private ImageSearchSyncTaskPublisher imageSearchSyncTaskPublisher;
    @Autowired
    private TransactionTemplate transactionTemplate;

    public void upsertBatch(List<SysProduct> sysProducts, Long userId) {
        if (sysProducts == null || sysProducts.isEmpty()) return;
        for (int from = 0; from < sysProducts.size(); from += UPSERT_TRANSACTION_BATCH_SIZE) {
            int to = Math.min(sysProducts.size(), from + UPSERT_TRANSACTION_BATCH_SIZE);
            List<SysProduct> batch = new ArrayList<>(sysProducts.subList(from, to));
            transactionTemplate.executeWithoutResult(status -> upsertBatchTransactional(batch, userId));
        }
    }


    public Set<String> findMigratedProductOldIds(List<String> productOldIds, Long userId) {
        Set<String> result = new HashSet<>();
        if (productOldIds == null || productOldIds.isEmpty()) return result;

        boolean esAvailable = elasticsearchConfig.isEnabled()
                && elasticsearchConfig.isProductEnabled()
                && productEsService != null;
        if (esAvailable) {
            try {
                Map<String, ProductDocument> migrated = productEsService.findMigratedProducts(productOldIds, userId);
                result.addAll(migrated.keySet());
            } catch (Exception e) {
                log.warn("ES查重失败，降级MySQL查重", e);
            }
        }

        List<String> esMissedIds = productOldIds.stream()
                .filter(id -> !result.contains(id))
                .collect(Collectors.toList());
        if (!esMissedIds.isEmpty()) {
            int QUERY_BATCH = 500;
            for (int i = 0; i < esMissedIds.size(); i += QUERY_BATCH) {
                int end = Math.min(i + QUERY_BATCH, esMissedIds.size());
                List<String> subIds = esMissedIds.subList(i, end);
                List<SysProduct> existing = list(
                        new LambdaQueryWrapper<SysProduct>()
                                .eq(SysProduct::getCreateUserId, userId)
                                .in(SysProduct::getProductOldId, subIds)
                                .select(SysProduct::getProductOldId)
                );
                for (SysProduct sp : existing) {
                    if (sp.getProductOldId() != null) {
                        result.add(sp.getProductOldId());
                    }
                }
            }
        }
        return result;
    }

    /**
     * 整次搬家成功完成后触发一次店铺统计精确重建。
     * 商品分批入库阶段不得调用，避免大批量搬家重复扫描商品表和刷新 Redis。
     */
    public void publishShopStatRebuildAfterMove(Long userId) {
        if (userId != null) {
            eventPublisher.publishEvent(new ShopStatUserRebuildEvent(userId));
        }
    }

    // 搬家源时间修复，仅初始化新增商品，已有商品仍沿用后续刷新语义。
    static void initializeNewProductTimes(SysProduct product) {
        if (product.getCreateTime() == null) {
            product.setCreateTime(LocalDateTime.now());
        }
        product.setUpdateTime(product.getCreateTime());
    }

    private void upsertBatchTransactional(List<SysProduct> sysProducts, Long userId) {
        List<String> existingIds = new ArrayList<>();
        for (SysProduct sp : sysProducts) {
            if (sp.getProductOldId() != null) existingIds.add(sp.getProductOldId());
        }

        Map<String, Long> descToId = new HashMap<>();
        boolean esAvailable = elasticsearchConfig.isEnabled()
                && elasticsearchConfig.isProductEnabled()
                && productEsService != null;
        if (esAvailable && !existingIds.isEmpty()) {
            try {
                Map<String, ProductDocument> migrated =
                        productEsService.findMigratedProducts(existingIds, userId);
                for (Map.Entry<String, ProductDocument> entry : migrated.entrySet()) {
                    descToId.put(entry.getKey(), entry.getValue().getId());
                }
            } catch (Exception e) {
                log.warn("ES查重失败，降级MySQL查重", e);
                esAvailable = false;
            }
        }

        List<String> esMissedIds = new ArrayList<>();
        for (String id : existingIds) {
            if (!descToId.containsKey(id)) {
                esMissedIds.add(id);
            }
        }

        int QUERY_BATCH = 500;
        if (!esMissedIds.isEmpty()) {
            for (int i = 0; i < esMissedIds.size(); i += QUERY_BATCH) {
                int end = Math.min(i + QUERY_BATCH, esMissedIds.size());
                List<String> subIds = esMissedIds.subList(i, end);
                List<SysProduct> existing = list(
                        new LambdaQueryWrapper<SysProduct>()
                                .eq(SysProduct::getCreateUserId, userId)
                                .in(SysProduct::getProductOldId, subIds)
                                .select(SysProduct::getId, SysProduct::getProductOldId)
                );
                for (SysProduct ex : existing) {
                    if (ex.getProductOldId() != null) descToId.put(ex.getProductOldId(), ex.getId());
                }
            }
        }

        List<SysProduct> toInsert = new ArrayList<>();
        List<SysProduct> toUpdate = new ArrayList<>();
        List<Long> existingProductIds = new ArrayList<>();
        for (SysProduct sp : sysProducts) {
            Long existingId = descToId.get(sp.getProductOldId());
            if (existingId != null) {
                sp.setId(existingId);
                toUpdate.add(sp);
                existingProductIds.add(existingId);
            } else {
                initializeNewProductTimes(sp);
                toInsert.add(sp);
            }
        }

        // 删除已有商品的文档索引（仅更新商品需要删除旧索引）
        if (!existingProductIds.isEmpty()) {
            imageSearchSyncTaskPublisher.enqueueBeforeProductIndexDelete(existingProductIds);
            for (int i = 0; i < existingProductIds.size(); i += QUERY_BATCH) {
                int end = Math.min(i + QUERY_BATCH, existingProductIds.size());
                productDocIndexMapper.delete(new LambdaQueryWrapper<ProductDocIndex>()
                        .in(ProductDocIndex::getProductId, existingProductIds.subList(i, end)));
            }
        }

        // 批量插入新商品（多值 INSERT，比 saveBatch 逐条 INSERT 更快）
        int UPSERT_BATCH = 100;
        if (!toInsert.isEmpty()) {
            for (int i = 0; i < toInsert.size(); i += UPSERT_BATCH) {
                int end = Math.min(i + UPSERT_BATCH, toInsert.size());
                List<SysProduct> subList = toInsert.subList(i, end);
                try {
                    baseMapper.insertBatchSomeColumn(subList);
                } catch (Exception e) {
                    // 多值INSERT失败（可能SQL超长），回退到 saveBatch
                    log.warn("批量插入商品失败，回退逐条插入, error={}", e.getMessage());
                    saveBatch(subList);
                }
            }
            // 插入后查询获取自增 id（insertBatchSomeColumn 不回填 id）
            List<String> newOldIds = new ArrayList<>(toInsert.size());
            Map<String, SysProduct> oldIdToInsert = new HashMap<>(toInsert.size() * 2);
            for (SysProduct sp : toInsert) {
                if (sp.getProductOldId() != null) {
                    newOldIds.add(sp.getProductOldId());
                    oldIdToInsert.put(sp.getProductOldId(), sp);
                }
            }
            if (!newOldIds.isEmpty()) {
                for (int i = 0; i < newOldIds.size(); i += QUERY_BATCH) {
                    int end = Math.min(i + QUERY_BATCH, newOldIds.size());
                    List<SysProduct> inserted = list(new LambdaQueryWrapper<SysProduct>()
                            .eq(SysProduct::getCreateUserId, userId)
                            .in(SysProduct::getProductOldId, newOldIds.subList(i, end))
                            .select(SysProduct::getId, SysProduct::getProductOldId));
                    for (SysProduct ins : inserted) {
                        if (ins.getProductOldId() != null) {
                            SysProduct target = oldIdToInsert.get(ins.getProductOldId());
                            if (target != null) {
                                target.setId(ins.getId());
                            }
                        }
                    }
                }
            }
        }
        // 批量更新已有商品
        if (!toUpdate.isEmpty()) {
            for (int i = 0; i < toUpdate.size(); i += UPSERT_BATCH) {
                int end = Math.min(i + UPSERT_BATCH, toUpdate.size());
                updateBatchById(toUpdate.subList(i, end));
            }

        }

        // 构建文档索引
        List<ProductDocIndex> allIndexes = new ArrayList<>();
        for (SysProduct sp : sysProducts) {
            if (sp == null || sp.getId() == null) {
                continue;
            }
            List<ProductDocIndex> list = buildIndexList(sp);
            if (!list.isEmpty()) {
                allIndexes.addAll(list);
            }
        }

        if (!allIndexes.isEmpty()) {
            allIndexes.sort(Comparator
                    .comparing(ProductDocIndex::getDocId, Comparator.nullsLast(Long::compareTo))
                    .thenComparing(ProductDocIndex::getProductId, Comparator.nullsLast(Long::compareTo))
                    .thenComparing(ProductDocIndex::getRole, Comparator.nullsLast(Integer::compareTo))
                    .thenComparing(ProductDocIndex::getSortNum, Comparator.nullsLast(Integer::compareTo)));
            int INDEX_BATCH = 500;
            for (int i = 0; i < allIndexes.size(); i += INDEX_BATCH) {
                int end = Math.min(i + INDEX_BATCH, allIndexes.size());
                productDocIndexMapper.insertBatch(allIndexes.subList(i, end));
            }
        }
        imageSearchSyncTaskPublisher.enqueueByProductIds(
                sysProducts.stream().map(SysProduct::getId).filter(Objects::nonNull).collect(java.util.stream.Collectors.toList())
        );
    }

    private static final int ROLE_MAIN = 1;
    private static final int ROLE_GALLERY = 2;
    private static final int ROLE_DETAIL = 3;

    private List<ProductDocIndex> buildIndexList(SysProduct product) {
        List<ProductDocIndex> list = new ArrayList<>();
        Integer status = product.getStatus() == null ? 0 : product.getStatus();

        List<Long> gallery = parseLongList(product.getImageDocIds());
        for (int i = 0; i < gallery.size(); i++) {
            Long docId = gallery.get(i);
            if (docId == null) continue;
            ProductDocIndex row = new ProductDocIndex();
            row.setProductId(product.getId());
            row.setDocId(docId);
            row.setRole(ROLE_GALLERY);
            row.setSortNum(i);
            row.setProductStatus(status);
            list.add(row);
        }

        List<Long> detail = parseLongList(product.getDetailDocIds());
        for (int i = 0; i < detail.size(); i++) {
            Long docId = detail.get(i);
            if (docId == null) continue;
            ProductDocIndex row = new ProductDocIndex();
            row.setProductId(product.getId());
            row.setDocId(docId);
            row.setRole(ROLE_DETAIL);
            row.setSortNum(i);
            row.setProductStatus(status);
            list.add(row);
        }

        return list;
    }

    private BigDecimal parseBigDecimal(String value) {
        if (value == null || value.trim().isEmpty()) return BigDecimal.ZERO;
        try {
            return new BigDecimal(value.replaceAll("[^\\d.]", ""));
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    private List<Long> parseLongList(String json) {
        if (!StringUtils.hasText(json) || "[]".equals(json.trim())) {
            return new ArrayList<>();
        }
        try {
            return JSONUtil.toList(JSONUtil.parseArray(json), Long.class);
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }
}
