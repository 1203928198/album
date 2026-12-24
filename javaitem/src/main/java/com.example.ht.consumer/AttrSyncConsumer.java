//
//package com.example.ht.consumer;
//
//import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
//import com.example.ht.config.ElasticsearchConfig;
//import com.example.ht.config.RabbitMQConfig;
//import com.example.ht.doc.service.SysDocService;
//import com.example.ht.dto.moveProducts.AttrSyncMessage;
//import com.example.ht.dto.moveProducts.MoveRequest;
//import com.example.ht.dto.moveProducts.Product;
//import com.example.ht.entity.SysProduct;
//import com.example.ht.mapper.SysProductMapper;
//import com.example.ht.product.entity.ProductDocIndex;
//import com.example.ht.product.mapper.ProductMapper;
//import com.example.ht.product.service.ProductDocIndexService;
//import com.example.ht.product.service.ProductEsService;
//import com.example.ht.service.BatchMoveService;
//import com.example.ht.service.impl.move.MoveService;
//import com.fasterxml.jackson.databind.ObjectMapper;
//import lombok.RequiredArgsConstructor;
//import lombok.extern.slf4j.Slf4j;
//import org.springframework.amqp.rabbit.annotation.RabbitListener;
//import org.springframework.data.redis.core.StringRedisTemplate;
//import org.springframework.stereotype.Component;
//
//import javax.annotation.PostConstruct;
//import java.math.BigDecimal;
//import java.time.Duration;
//import java.util.*;
//import java.util.stream.Collectors;
//
//@Slf4j
////@Component
////@RequiredArgsConstructor
//public class AttrSyncConsumer {
//
//    private static final String ATTR_SYNC_DONE_PREFIX = "move:attr:sync:done:";
//    private static final long ATTR_SYNC_DEDUP_TTL_MINUTES = 60L;
//
//    private final BatchMoveService batchMoveService;
//    private final MoveService moveService;
//    private final ProductMapper productMapper;
//
//    private final ProductEsService productEsService;
//    private final ProductDocIndexService productDocIndexService;
//    private final SysDocService sysDocService;
//    private final StringRedisTemplate stringRedisTemplate;
//    private final ObjectMapper objectMapper;
//    private final ElasticsearchConfig elasticsearchConfig;
//
//    @PostConstruct
//    public void init() {
//        log.info("[属性同步] AttrSyncConsumer 已注册，监听队列: {}", RabbitMQConfig.ATTR_SYNC_QUEUE);
//    }
//
//    @RabbitListener(queues = RabbitMQConfig.ATTR_SYNC_QUEUE, containerFactory = "attrSyncContainerFactory")
//    public void handleAttrSync(AttrSyncMessage message) {
//        if (message == null || message.getUserId() == null || message.getProductOldId() == null) {
//            log.warn("[属性同步] 忽略无效消息: {}", message);
//            return;
//        }
//        if (!tryAcquire(message.getMessageId())) {
//            log.debug("[属性同步] 重复消息已跳过，messageId={}", message.getMessageId());
//            return;
//        }
//        try {
//            doHandle(message);
//        } catch (Exception e) {
//            log.error("[属性同步] 消费失败，messageId={}, userId={}, productOldId={}",
//                    message.getMessageId(), message.getUserId(), message.getProductOldId(), e);
//            throw new RuntimeException(e);
//        }
//    }
//
//    private void doHandle(AttrSyncMessage message) throws Exception {
//        Long userId = message.getUserId();
//        String productOldId = message.getProductOldId();
//        String resourceUrl = message.getResourceUrl();
//
//        MoveRequest config = batchMoveService.selectConfig(resourceUrl, userId);
//        MoveRequest.AutoUpdateConfig autoConfig = config.getAutoUpdateConfig();
//        if (autoConfig == null || !anyEnabled(autoConfig)) {
//            log.info("[属性同步] 无同步配置或全部关闭，跳过，userId={}, productOldId={}", userId, productOldId);
//            return;
//        }
//
//        Product source = objectMapper.readValue(message.getSourceProductJson(), Product.class);
//        Product processed = batchMoveService.applyPriceAndRemarkConfig(source, config);
//        if (processed == null) {
//            log.warn("[属性同步] 源商品解析为空，跳过，messageId={}", message.getMessageId());
//            return;
//        }
//
//        Map<String, Long> urlToDocId = moveService.batchCreateDocIds(Collections.singletonList(processed), userId);
//        boolean effectiveHideContact = Boolean.TRUE.equals(config.getHideContact());
//        boolean effectiveHideContactImage = Boolean.TRUE.equals(config.getHideContactImage());
//        SysProduct processedBuildSysProduct = moveService.buildSysProductWithDocIds(
//                processed, Collections.emptyMap(), Collections.emptyMap(),
//                userId, effectiveHideContact, effectiveHideContactImage, urlToDocId);
//        String autoUpdateConfigJson = objectMapper.writeValueAsString(
//                config.getAutoUpdateConfig() == null ? new MoveRequest.AutoUpdateConfig() : config.getAutoUpdateConfig());
//        processedBuildSysProduct.setAutoUpdateConfig(autoUpdateConfigJson);
//        if (config.getCustomInventory() != null && !config.getCustomInventory().trim().isEmpty()) {
//            try {
//                processedBuildSysProduct.setInventory(Integer.parseInt(config.getCustomInventory().trim()));
//            } catch (NumberFormatException e) {
//                log.warn("[属性同步] 自定义库存格式异常, value={}", config.getCustomInventory());
//            }
//        } else if (autoConfig != null && Boolean.TRUE.equals(autoConfig.getInventory())
//                && processed.getInventory() != null && processed.getInventory() > 0) {
//            processedBuildSysProduct.setInventory(processed.getInventory());
//        }
//        log.info("[属性同步] 已构建SysProduct, userId={}, productOldId={}, name={}",
//                userId, productOldId, processedBuildSysProduct.getName());
//
//        com.example.ht.product.entity.Product target = productMapper.selectOne(
//                new LambdaQueryWrapper<com.example.ht.product.entity.Product>()
//                        .eq(com.example.ht.product.entity.Product::getCreateUserId, userId)
//                        .eq(com.example.ht.product.entity.Product::getProductOldId, productOldId)
//                        .last("LIMIT 1"));
//        if (target == null) {
//            log.warn("[属性同步] 未找到已有商品，跳过，userId={}, productOldId={}", userId, productOldId);
//            return;
//        }
//
//        boolean hasChange = applyAttributeUpdates(target, processed,processedBuildSysProduct, config, autoConfig, userId);
//        if (!hasChange) {
//            log.info("[属性同步] 无属性变化，跳过，userId={}, productOldId={}", userId, productOldId);
//            return;
//        }
//
//        productMapper.updateById(target);
//        rebuildDocIndex(target.getId());
//        log.info("[属性同步] 同步完成，userId={}, productOldId={}, productId={}", userId, productOldId, target.getId());
//    }
//
//    private boolean applyAttributeUpdates(com.example.ht.product.entity.Product target,
//                                          Product source,
//                                          SysProduct processedBuildSysProduct,
//                                          MoveRequest config,
//                                          MoveRequest.AutoUpdateConfig ac,
//                                          Long userId) throws Exception {
//        boolean changed = false;
//
//        if (Boolean.TRUE.equals(ac.getName())) {
//            String v = processedBuildSysProduct.getName() != null ? processedBuildSysProduct.getName() : processedTitle(source);
//            if (v != null && !v.equals(target.getName())) {
//                target.setName(v);
//                changed = true;
//            }
//        }
//
//        if (Boolean.TRUE.equals(ac.getDescription())) {
//            String v = processedBuildSysProduct.getDescription() != null ? processedBuildSysProduct.getDescription() : processedTitle(source);
//            if (v != null && !v.equals(target.getDescription())) {
//                target.setDescription(v);
//                changed = true;
//            }
//        }
//
//        if (Boolean.TRUE.equals(ac.getPrice())) {
//            changed |= applyPrice(target, source, processedBuildSysProduct);
//        }
//
//        if (Boolean.TRUE.equals(ac.getInventory())) {
//            Integer inv = processedBuildSysProduct.getInventory();
//            if (inv == null && source.getInventory() != null && source.getInventory() > 0) {
//                inv = source.getInventory();
//            }
//            if (inv != null && inv > 0 && !inv.equals(target.getInventory())) {
//                target.setInventory(inv);
//                changed = true;
//            }
//        }
//
//        if (Boolean.TRUE.equals(ac.getImageList())) {
//            changed |= applyImages(target, source, processedBuildSysProduct, userId);
//        }
//
//        if (Boolean.TRUE.equals(ac.getDetailList())) {
//            changed |= applyDetailImages(target, source, processedBuildSysProduct, userId);
//        }
//
//        if (Boolean.TRUE.equals(ac.getCategoryList())) {
//            changed |= applyCategory(target, source, processedBuildSysProduct);
//        }
//
//        if (Boolean.TRUE.equals(ac.getSpecList())) {
//            changed |= applySpecList(target, source, processedBuildSysProduct);
//        }
//
//        if (Boolean.TRUE.equals(ac.getWeight())) {
//            changed |= applyWeight(target, source, processedBuildSysProduct);
//        }
//
//        if (Boolean.TRUE.equals(ac.getBarcode())) {
//            String bc = processedBuildSysProduct.getBarcode() != null ? processedBuildSysProduct.getBarcode() : source.getBarcode();
//            if (bc != null && !bc.isEmpty() && !bc.equals(target.getBarcode())) {
//                target.setBarcode(bc);
//                changed = true;
//            }
//        }
//
//        if (Boolean.TRUE.equals(ac.getProductCode())) {
//            String pc = processedBuildSysProduct.getProductCode() != null ? processedBuildSysProduct.getProductCode() : source.getProductCode();
//            if (pc != null && !pc.isEmpty() && !pc.equals(target.getProductCode())) {
//                target.setProductCode(pc);
//                changed = true;
//            }
//        }
//
//        return changed;
//    }
//
//    private String processedTitle(Product source) {
//        return source.getTitle();
//    }
//
//    private boolean applyPrice(com.example.ht.product.entity.Product target, Product source, SysProduct sp) {
//        boolean changed = false;
//        String price = sp.getPrice() != null ? sp.getPrice() : source.getPrice();
//        BigDecimal priceNum = sp.getPriceNum() != null ? sp.getPriceNum() : parseBigDecimal(source.getPrice());
//        if (price != null && !price.equals(target.getPrice())) {
//            target.setPrice(price);
//            target.setPriceNum(priceNum);
//            changed = true;
//        }
//        String price1 = sp.getPrice1() != null ? sp.getPrice1() : source.getPurchasePrice();
//        BigDecimal price1Num = sp.getPrice1Num() != null ? sp.getPrice1Num() : parseBigDecimal(source.getPurchasePrice());
//        if (price1 != null && !price1.equals(target.getPrice1())) {
//            target.setPrice1(price1);
//            target.setPrice1Num(price1Num);
//            changed = true;
//        }
//        String price2 = sp.getPrice2() != null ? sp.getPrice2() : source.getWholesalePrice();
//        BigDecimal price2Num = sp.getPrice2Num() != null ? sp.getPrice2Num() : parseBigDecimal(source.getWholesalePrice());
//        if (price2 != null && !price2.equals(target.getPrice2())) {
//            target.setPrice2(price2);
//            target.setPrice2Num(price2Num);
//            changed = true;
//        }
//        String price3 = sp.getPrice3() != null ? sp.getPrice3() : source.getBundlePrice();
//        BigDecimal price3Num = sp.getPrice3Num() != null ? sp.getPrice3Num() : parseBigDecimal(source.getBundlePrice());
//        if (price3 != null && !price3.equals(target.getPrice3())) {
//            target.setPrice3(price3);
//            target.setPrice3Num(price3Num);
//            changed = true;
//        }
//        String price4 = sp.getPrice4() != null ? sp.getPrice4() : source.getDropshipPrice();
//        BigDecimal price4Num = sp.getPrice4Num() != null ? sp.getPrice4Num() : parseBigDecimal(source.getDropshipPrice());
//        if (price4 != null && !price4.equals(target.getPrice4())) {
//            target.setPrice4(price4);
//            target.setPrice4Num(price4Num);
//            changed = true;
//        }
//        return changed;
//    }
//
//    private boolean applyImages(com.example.ht.product.entity.Product target,
//                                Product source, SysProduct sp, Long userId) throws Exception {
//        String imageListJson = sp.getImageList();
//        String imageDocIdsJson = sp.getImageDocIds();
//        String mainImage = sp.getMainImage();
//        if (imageListJson == null || imageListJson.isEmpty()) {
//            List<String> imgs = source.getImgs();
//            if (imgs == null || imgs.isEmpty()) return false;
//            imageListJson = objectMapper.writeValueAsString(imgs);
//            mainImage = imgs.get(0);
//            List<Long> docIds = createDocIds(imgs, userId);
//            imageDocIdsJson = objectMapper.writeValueAsString(docIds);
//        }
//        if (imageListJson.equals(target.getImageList())) return false;
//
//        target.setMainImage(mainImage);
//        target.setImageList(imageListJson);
//        target.setImageDocIds(imageDocIdsJson);
//        return true;
//    }
//
//    private boolean applyDetailImages(com.example.ht.product.entity.Product target,
//                                      Product source, SysProduct sp, Long userId) throws Exception {
//        String detailListJson = sp.getDetailList();
//        String detailDocIdsJson = sp.getDetailDocIds();
//        if (detailListJson == null || detailListJson.isEmpty()) {
//            List<String> imgs = source.getImgs();
//            if (imgs == null || imgs.isEmpty()) return false;
//            detailListJson = objectMapper.writeValueAsString(imgs);
//            List<Long> docIds = createDocIds(imgs, userId);
//            detailDocIdsJson = objectMapper.writeValueAsString(docIds);
//        }
//        if (detailListJson.equals(target.getDetailList())) return false;
//
//        target.setDetailList(detailListJson);
//        target.setDetailDocIds(detailDocIdsJson);
//        return true;
//    }
//
//    private boolean applyCategory(com.example.ht.product.entity.Product target,
//                                  Product source, SysProduct sp) throws Exception {
//        String categoryListJson = sp.getCategoryList();
//        Long categoryId = sp.getCategoryId();
//        if (categoryListJson == null || categoryListJson.isEmpty()) {
//            if (source.getTags() == null || source.getTags().isEmpty()) return false;
//            List<Map<String, Object>> categoryList = new ArrayList<>();
//            Long firstId = null;
//            for (Map<String, Object> tag : source.getTags()) {
//                Object tagIdObj = tag.get("tagId");
//                if (tagIdObj == null) continue;
//                Long tagId = Long.valueOf(tagIdObj.toString());
//                Map<String, Object> entry = new LinkedHashMap<>();
//                entry.put("id", tagId);
//                entry.put("tagName", tag.getOrDefault("tagName", ""));
//                categoryList.add(entry);
//                if (firstId == null) firstId = tagId;
//            }
//            if (categoryList.isEmpty()) return false;
//            categoryListJson = objectMapper.writeValueAsString(categoryList);
//            categoryId = firstId;
//        }
//        if (categoryListJson.equals(target.getCategoryList())) return false;
//        target.setCategoryList(categoryListJson);
//        target.setCategoryId(categoryId);
//        return true;
//    }
//
//    private boolean applySpecList(com.example.ht.product.entity.Product target,
//                                  Product source, SysProduct sp) throws Exception {
//        String specListJson = sp.getSpecList();
//        if (specListJson == null || specListJson.isEmpty()) {
//            if (source.getSkus() == null || source.getSkus().isEmpty()) return false;
//            specListJson = objectMapper.writeValueAsString(source.getSkus());
//        }
//        if (specListJson.equals(target.getSpecList())) return false;
//        target.setSpecList(specListJson);
//        return true;
//    }
//
//    private boolean applyWeight(com.example.ht.product.entity.Product target, Product source, SysProduct sp) {
//        BigDecimal w = sp.getWeight();
//        if (w == null && source.getWeight() != null && !source.getWeight().isEmpty()) {
//            w = parseBigDecimal(source.getWeight());
//        }
//        if (w != null && w.compareTo(BigDecimal.ZERO) > 0 && !w.equals(target.getWeight())) {
//            target.setWeight(w);
//            return true;
//        }
//        return false;
//    }
//
//    private List<Long> createDocIds(List<String> imageUrls, Long userId) {
//        try {
//            List<SysDocService.OosImageItem> items = new ArrayList<>();
//            for (String url : imageUrls) {
//                items.add(new SysDocService.OosImageItem(url, null, extractExt(url), null));
//            }
//            Map<String, Long> urlToDocId = sysDocService.batchCreateOosImageDocs(userId, 4, items);
//            List<Long> docIds = new ArrayList<>();
//            for (String url : imageUrls) {
//                Long docId = urlToDocId.get(normalizeKey(url));
//                if (docId != null) docIds.add(docId);
//            }
//            return docIds;
//        } catch (Exception e) {
//            log.warn("[属性同步] 创建文档ID失败，userId={}", userId, e);
//            return Collections.emptyList();
//        }
//    }
//
//    private void rebuildDocIndex(Long productId) {
//        try {
//            com.example.ht.product.entity.Product entity = productMapper.selectById(productId);
//            if (entity == null) {
//                log.warn("[属性同步] 回查商品为空，productId={}", productId);
//                return;
//            }
//            productDocIndexService.rebuildByProduct(entity);
//        } catch (Exception e) {
//            log.error("[属性同步] 文档索引重建失败，productId={}", productId, e);
//        }
//    }
//
//    private boolean anyEnabled(MoveRequest.AutoUpdateConfig c) {
//        return Boolean.TRUE.equals(c.getPrice())
//                || Boolean.TRUE.equals(c.getImageList())
//                || Boolean.TRUE.equals(c.getDetailList())
//                || Boolean.TRUE.equals(c.getDescription())
//                || Boolean.TRUE.equals(c.getCategoryList())
//                || Boolean.TRUE.equals(c.getSpecList())
//                || Boolean.TRUE.equals(c.getName())
//                || Boolean.TRUE.equals(c.getInventory())
//                || Boolean.TRUE.equals(c.getWeight())
//                || Boolean.TRUE.equals(c.getBarcode())
//                || Boolean.TRUE.equals(c.getProductCode());
//    }
//
//    private boolean tryAcquire(String messageId) {
//        if (messageId == null || messageId.isEmpty()) return true;
//        try {
//            Boolean ok = stringRedisTemplate.opsForValue()
//                    .setIfAbsent(ATTR_SYNC_DONE_PREFIX + messageId, "1",
//                            Duration.ofMinutes(ATTR_SYNC_DEDUP_TTL_MINUTES));
//            return Boolean.TRUE.equals(ok);
//        } catch (Exception e) {
//            log.warn("[属性同步] 幂等键写入失败，messageId={}", messageId, e);
//            return true;
//        }
//    }
//
//    private BigDecimal parseBigDecimal(String v) {
//        if (v == null || v.trim().isEmpty()) return BigDecimal.ZERO;
//        try { return new BigDecimal(v.replaceAll("[^\\d.]", "")); }
//        catch (NumberFormatException e) { return BigDecimal.ZERO; }
//    }
//
//    private String normalizeKey(String key) {
//        if (key == null || key.trim().isEmpty()) return key;
//        String n = key.trim().replace("\\", "/");
//        while (n.startsWith("/")) n = n.substring(1);
//        return n;
//    }
//
//    private static String extractExt(String f) {
//        if (f == null || f.trim().isEmpty()) return null;
//        int d = f.lastIndexOf('.');
//        if (d < 0 || d == f.length() - 1) return null;
//        return f.substring(d + 1).toLowerCase();
//    }
//}