// ProductTransferProcessor.java
package com.example.ht.product.processor;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.customertag.mapper.CustomerTagMemberMapper;
import com.example.ht.product.context.TransferContext;
import com.example.ht.product.dto.MultiPriceRuleDTO;
import com.example.ht.product.dto.ProductRequest;
import com.example.ht.product.dto.transfer.TransferResultDTO;
import com.example.ht.product.entity.Product;
import com.example.ht.product.entity.ProductSourceUser;
import com.example.ht.product.entity.ProductSpec;
import com.example.ht.product.event.ProductCreatedEvent;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.mapper.ProductSourceUserMapper;
import com.example.ht.product.mapper.ProductSpecMapper;
import com.example.ht.product.service.ProductDocIndexService;
import com.example.ht.product.service.ProductEsService;
import com.example.ht.product.service.ProductPriceService;
import com.example.ht.shopstat.event.ShopStatProductChangedEvent;
import com.example.ht.product.strategy.TransferStrategy;
import com.example.ht.product.strategy.impl.BaseTransferStrategy;
import com.example.ht.product.util.PriceRuleUtils;
import com.example.ht.user.dto.AiSettingsDTO;
import com.example.ht.user.dto.ProductSettingsDTO;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.user.service.UserSettingsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class ProductTransferProcessor {

    private static final String USER_NICKNAME_CACHE_KEY_PREFIX = "user:nickname:";
    private static final long USER_NICKNAME_CACHE_TTL = 30;

    private final ProductMapper productMapper;
    private final com.example.ht.product.mapper.ProductScheduleMapper productScheduleMapper;
    @org.springframework.beans.factory.annotation.Autowired
    private org.springframework.transaction.PlatformTransactionManager transactionManager;
    private final com.example.ht.product.service.TransferCategoryService transferCategoryService;
    private final com.example.ht.ocr.service.TransferOcrProcessingService transferOcrProcessingService;
    private final ProductSpecMapper productSpecMapper;
    private final ProductSourceUserMapper productSourceUserMapper;
    private final TransferStrategy baseTransferStrategy;
    private final CustomerTagMemberMapper customerTagMemberMapper;
    private final UserSettingsService userSettingsService;
    @Autowired
    private com.example.ht.textregex.CodeRecognitionService codeRecognitionService;
    private final ProductPriceService productPriceService;
    /**
     * 商品文档索引服务（搜图链路的唯一入口）。
     *
     * <p>转存是「直接 productMapper.insert 建商品」、不经 ProductServiceImpl 的唯一链路，
     * 所以必须由本类在事务提交后手工补索引行；否则商品在 {@code sys_product_doc_index}
     * 里一行都没有，搜图侧（索引行 → image_search_sync_task → image_search_image_fact
     * → ES search_stat → Qdrant）整条链路都看不到它。</p>
     */
    private final ProductDocIndexService productDocIndexService;
    private final ApplicationEventPublisher eventPublisher;
    private final UserMapper userMapper;
    private final StringRedisTemplate redisTemplate;
    private final com.example.ht.storage.service.UserStorageService userStorageService;
    /**
     * 处理单个商品转存
     */
    @Transactional(rollbackFor = Exception.class)
    public TransferResultDTO.TransferDetailDTO processSingleTransfer(
            Long userId, Long sourceProductId, TransferContext context) {

        TransferResultDTO.TransferDetailDTO detail = new TransferResultDTO.TransferDetailDTO();
        detail.setSourceProductId(sourceProductId);

        try {
            // 1. 查询源商品
            Product sourceProduct = productMapper.selectById(sourceProductId);
            if (sourceProduct == null) {
                throw new RuntimeException("商品不存在");
            }

            // 2. 权限验证
            if (!new com.example.ht.product.service.ProductVisibilityAccess(productMapper).canRead(sourceProduct, userId)) {
                throw new RuntimeException("无权查看该商品");
            }
            if (sourceProduct.getCreateUserId().equals(userId)) {
                throw new RuntimeException("不能转存自己的商品");
            }
            if (!userStorageService.checkStorageQuota(userId, 1)) {
                throw new RuntimeException("云空间余量不足，请清理空间或升级套餐");
            }

            // 3. 创建新商品
            Product newProduct = createNewProduct(sourceProduct, userId, context);
            detail.setSourceName(sourceProduct.getName());

            // 重置各价格权限 price_type = 1 price_users = []
            {
                newProduct.setPrice2Type(1);
                newProduct.setPrice2Users("[]");
                newProduct.setPrice3Type(1);
                newProduct.setPrice3Users("[]");
                newProduct.setPrice4Type(1);
                newProduct.setPrice4Users("[]");
            }

            boolean scopedTransfer = "batch".equals(context.getStrategyType()) || "auto".equals(context.getStrategyType());
            if (!scopedTransfer) applyUserProductSettings(userId, context);
            newProduct = baseTransferStrategy.applyTransferStrategy(sourceProduct, newProduct, context);
            if (!scopedTransfer) {
                if (isAutoFillPriceEnabled(userId)) autoFillPriceFromDescription(newProduct);
                autoFillBarcodeAndProductCode(userId, newProduct);
            }

            if (context.getCategoryRules() != null) {
                Map<String,Object> categories = context.getCategoryRules();
                Object custom = categories.get("customCategories");
                String categoryStrategy = String.valueOf(categories.get("strategy"));
                // 本次只调整自动/批量转存；普通单件转存仍保留原来的完整分类复制。
                if (!scopedTransfer && "copy".equals(com.example.ht.product.service.TransferCategoryService.normalizeCategoryStrategy(categoryStrategy))) {
                    categoryStrategy = "copyFriendLevel";
                }
                newProduct.setCategoryList(transferCategoryService.copy(sourceProduct.getCategoryList(),
                        sourceProduct.getCreateUserId(), userId, categoryStrategy,
                        custom == null ? null : (custom instanceof String ? (String) custom : JSONUtil.toJsonStr(custom))));
            }
            applyTransferSource(newProduct, sourceProduct, context);

            com.example.ht.ocr.service.TransferOcrProcessingService.PreparedOcr imagePolicy = scopedTransfer
                    ? transferOcrProcessingService.planImages(sourceProduct, newProduct, userId, true, true) : null;
            com.example.ht.product.util.TransferPostOptions.applyCode(sourceProduct, newProduct, context.getOtherConfig());
            // 5. 保存新商品
            productMapper.insert(newProduct);
            detail.setNewProductId(newProduct.getId());
            detail.setNewPrice(newProduct.getPrice());

            // 5.1 记录来源用户ID到映射表（供应商追溯新增数据源，失败不影响主流程）
            saveSourceUserMapping(newProduct, sourceProduct.getCreateUserId());
            // 6. 复制规格信息
            if (context.shouldCopySpecs()) {
                copyProductSpecsWithRules(sourceProduct, newProduct, context);
            }

            if (scopedTransfer || "single".equals(context.getStrategyType())) {
                if (imagePolicy != null) transferOcrProcessingService.applyPrepared(sourceProduct, newProduct, userId,
                        "auto".equals(context.getStrategyType()) ? "auto_transfer" : "batch_transfer", imagePolicy);
                else transferOcrProcessingService.apply(sourceProduct, newProduct, userId,
                        "auto".equals(context.getStrategyType()) ? "auto_transfer" :
                                "batch".equals(context.getStrategyType()) ? "batch_transfer" : "single_transfer");
                if (imagePolicy != null) productMapper.update(newProduct,
                        new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<Product>()
                                .eq(Product::getId,newProduct.getId())
                                .set(newProduct.getMainImage()==null,Product::getMainImage,null)
                                .set(newProduct.getMainImageDocId()==null,Product::getMainImageDocId,null));
                else productMapper.updateById(newProduct);
            }
            detail.setNewPrice(newProduct.getPrice());

            com.example.ht.product.util.TransferPostOptions.applyCode(sourceProduct, newProduct, context.getOtherConfig());
            if (com.example.ht.product.util.TransferPostOptions.codeStrategy(context.getOtherConfig()) != null) {
                productMapper.updateById(newProduct);
            }
            java.time.LocalDateTime unpublishAt = com.example.ht.product.util.TransferPostOptions.unpublishAt(
                    context.getOtherConfig(), LocalDateTime.now());
            if (unpublishAt != null) {
                com.example.ht.product.entity.ProductSchedule schedule = new com.example.ht.product.entity.ProductSchedule();
                schedule.setProductId(newProduct.getId());
                schedule.setUserId(userId);
                schedule.setAction(com.example.ht.product.entity.ProductSchedule.ACTION_UNPUBLISH);
                schedule.setStatus(com.example.ht.product.entity.ProductSchedule.STATUS_PENDING);
                schedule.setExecuteTime(unpublishAt);
                schedule.setCreateTime(LocalDateTime.now());
                schedule.setUpdateTime(LocalDateTime.now());
                productScheduleMapper.insert(schedule);
            }
            // 7. 如果需要，立即发布
            if (context.shouldPublishImmediately()) {
                newProduct.setStatus(1);
                newProduct.setUpdateTime(LocalDateTime.now());
                productMapper.updateById(newProduct);
            }

            // 8. 补写商品文档索引（搜图链路的入口），在事务提交后执行。
            //    转存是「自己 productMapper.insert 建商品」的链路，不会经过
            //    ProductServiceImpl 的建索引逻辑；2026-08-17 重构（6152cf8c）曾把这里的
            //    索引重建删掉，导致一键 / 批量 / 自动转存的商品在 sys_product_doc_index
            //    里没有任何索引行：没有索引行 → 没有同步任务 → 没有 fact 行 →
            //    ES search_stat 没有文档 → 管理端「商品图片明细」查不到、向量库里也没有。
            //    注意必须放在最后（上面 OCR 分支可能改写/清空图片与主图），按最终数据建索引。
            scheduleProductDocIndexRebuild(newProduct.getId());

            eventPublisher.publishEvent(new ProductCreatedEvent(newProduct.getId(), userId));
            eventPublisher.publishEvent(new ShopStatProductChangedEvent(
                    userId,
                    newProduct.getId(),
                    1L,
                    Integer.valueOf(1).equals(newProduct.getStatus()) ? 1L : 0L,
                    Integer.valueOf(1).equals(newProduct.getStatus())));

            detail.setStatus("success");
            log.info("商品转存成功 - 用户ID: {}, 原商品ID: {}, 新商品ID: {}",
                    userId, sourceProductId, newProduct.getId());

        } catch (Exception e) {
            detail.setStatus("failed");
            detail.setError(e.getMessage());
            log.error("商品转存失败 - 用户ID: {}, 商品ID: {}", userId, sourceProductId, e);
            throw new RuntimeException("转存失败: " + e.getMessage(), e);
        }

        return detail;
    }

    /**
     * 批量处理转存
     */
    @Transactional(rollbackFor = Exception.class)
    public List<TransferResultDTO.TransferDetailDTO> processBatchTransfer(
            Long userId, List<Long> sourceProductIds, TransferContext context) {

        List<TransferResultDTO.TransferDetailDTO> details = new ArrayList<>();

        for (Long productId : sourceProductIds) {
            try {
                org.springframework.transaction.support.TransactionTemplate itemTransaction =
                        new org.springframework.transaction.support.TransactionTemplate(transactionManager);
                itemTransaction.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
                TransferResultDTO.TransferDetailDTO detail = itemTransaction.execute(status ->
                        processSingleTransfer(userId, productId, context));
                details.add(detail);
            } catch (Exception e) {
                // 单个失败不影响其他商品
                TransferResultDTO.TransferDetailDTO failedDetail =
                        new TransferResultDTO.TransferDetailDTO();
                failedDetail.setSourceProductId(productId);
                failedDetail.setStatus("failed");
                failedDetail.setError(e.getMessage());
                details.add(failedDetail);
            }
        }

        return details;
    }

    /**
     * 创建新商品对象
     */
    private Product createNewProduct(Product sourceProduct, Long userId, TransferContext context) {
        Product newProduct = new Product();
        ProductPriceService.PriceDisplayInfo priceInfo = productPriceService.calculateDisplayPriceForList(sourceProduct, userId);
        // 复制基本属性（排除需要重置的字段）
        BeanUtils.copyProperties(sourceProduct, newProduct,
                "id", "createUserId", "createTime", "updateTime",
                "status", "isPinned", "deleted", "pushStatus",
                "pushTime", "pushExpireTime", "pushView", "pushCustomers",
                "price1", "price1Num", "price2", "price2Num", "price3", "price3Num", "price4", "price4Num");

        // 设置新属性
        newProduct.setId(null);
        newProduct.setPrice(priceInfo.getDisplayPrice());
        newProduct.setCreateUserId(userId);
        newProduct.setCreateTime(LocalDateTime.now());
        newProduct.setUpdateTime(LocalDateTime.now());
        newProduct.setStatus(0); // 默认草稿状态
        newProduct.setIsPinned(0);
        newProduct.setDeleted(0);
        newProduct.setProductOldId(String.valueOf(sourceProduct.getId()));
        newProduct.setSourceType(resolveSourceType(context));
        newProduct.setSourceProductId(String.valueOf(sourceProduct.getId()));

        // 设置原商品拥有者信息到 sourceList
        String sourceListJson = buildSourceListJson(sourceProduct);
        if (sourceListJson != null) {
            newProduct.setSourceList(sourceListJson);
        }

        // 2026-10 修复（视频类商品转存后图片识别不到）：
        // BeanUtils 会把源商品的 mainImageDocId 一起复制过来，而视频类商品的图库首项往往是 mp4，
        // 源商品的 mainImageDocId 常为 null（历史采集数据），新商品因此没有主图；
        // 搜图侧又无法对视频 doc 做向量化，最终表现就是「转存后图片识别不到」。
        // 这里统一补一次：主图取第一张「非视频」图片的 docId。
        normalizeTransferredMedia(newProduct);
        // 【2026-10-29 新增】同一口径再兜一层（纯内存，无 IO）：只要图库里存在图片，主图就必须是它。
        // normalizeTransferredMedia 只在"全是视频"时把主图置空；这里补的是更常见的情形 ——
        // 视频排在第一位、图片排在后面，转存件的列表缩略图/分享封面就会取到 mp4。
        com.example.ht.util.ProductMediaSupport.preferImageMain(newProduct);

        return newProduct;
    }

    /**
     * 规整转存商品的媒体字段（2026-10 视频类商品转存修复）。
     *
     * <p>规则：</p>
     * <ol>
     *   <li>主图 {@code mainImageDocId} 必须指向第一张「图片」，不能是视频（mp4/mov 等）；</li>
     *   <li>下标能一一对齐时，按 URL 后缀跳过视频项再取主图；</li>
     *   <li>下标对不齐时（源商品视频项没有 docId），不重排 docIds（避免破坏既有搜图索引顺序），
     *       仅在主图为空时按同样口径兜底；</li>
     *   <li>没有可用图片时保持 null，交由展示层兜底，不强行指向视频。</li>
     * </ol>
     *
     * <p>只处理转存创建的新商品，不影响采集/搬家/手动发布。</p>
     */
    private void normalizeTransferredMedia(Product product) {
        if (product == null) {
            return;
        }
        List<String> imageUrls = parseJsonStringList(product.getImageList());
        List<Long> docIds = parseJsonLongList(product.getImageDocIds());

        // 1) 下标对齐：源商品 imageList 与 imageDocIds 一一对应，长度不一致说明中间有视频项没 docId，
        //    此时无法可靠配对，保留原有 docIds（后端按 docIds 建索引，顺序仍是上传顺序）。
        if (imageUrls.size() == docIds.size() && !imageUrls.isEmpty()) {
            Long firstImageDocId = null;
            for (int i = 0; i < imageUrls.size(); i++) {
                if (!isVideoUrl(imageUrls.get(i)) && docIds.get(i) != null) {
                    firstImageDocId = docIds.get(i);
                    break;
                }
            }
            if (firstImageDocId != null) {
                product.setMainImageDocId(firstImageDocId);
            } else if (product.getMainImageDocId() == null && !docIds.isEmpty()) {
                // 全是视频：仍不把视频设为主图，保持 null，避免搜图/封面拿到 mp4
                product.setMainImageDocId(null);
            }
            return;
        }

        // 2) 长度不一致：只在主图为空时，按「第一个非视频 URL 对应的 docId」兜底。
        //    这里不重排 docIds，避免破坏既有索引顺序。
        if (product.getMainImageDocId() == null && !docIds.isEmpty()) {
            for (int i = 0; i < imageUrls.size() && i < docIds.size(); i++) {
                if (!isVideoUrl(imageUrls.get(i)) && docIds.get(i) != null) {
                    product.setMainImageDocId(docIds.get(i));
                    break;
                }
            }
        }
    }

    /** 判断 URL 是否为视频（按后缀，忽略查询串）。 */
    private boolean isVideoUrl(String url) {
        if (url == null) {
            return false;
        }
        String path = url.split("\\?")[0].toLowerCase(Locale.ROOT);
        return path.endsWith(".mp4") || path.endsWith(".mov") || path.endsWith(".m4v")
                || path.endsWith(".avi") || path.endsWith(".mkv") || path.endsWith(".webm")
                || path.endsWith(".wmv") || path.endsWith(".3gp") || path.endsWith(".m3u8");
    }

    /** 解析 JSON 字符串数组，失败返回空列表。 */
    private List<String> parseJsonStringList(String json) {
        if (!StringUtils.hasText(json)) {
            return new ArrayList<>();
        }
        try {
            return JSONUtil.toList(JSONUtil.parseArray(json), String.class);
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    /** 解析 JSON 数字数组，失败返回空列表。 */
    private List<Long> parseJsonLongList(String json) {
        if (!StringUtils.hasText(json)) {
            return new ArrayList<>();
        }
        try {
            return JSONUtil.toList(JSONUtil.parseArray(json), Long.class);
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    /**
     * 构建原商品拥有者信息的 JSON 字符串
     */
    private String buildSourceListJson(Product sourceProduct) {
        if (sourceProduct == null || sourceProduct.getCreateUserId() == null) {
            return null;
        }

        try {
            // 查询原商品拥有者信息
            User sourceUser = userMapper.selectById(sourceProduct.getCreateUserId());
            if (sourceUser == null) {
                return null;
            }

            // 构建来源信息对象
            Map<String, Object> sourceInfo = new HashMap<>();
            sourceInfo.put("id", sourceUser.getId());
            sourceInfo.put("nickname", sourceUser.getNickname());
            sourceInfo.put("avatarUrl", sourceUser.getAvatarUrl());
            sourceInfo.put("avatarDocId", sourceUser.getAvatarDocId());
            sourceInfo.put("phone", sourceUser.getPhone());

            // 转换为 JSON 数组格式（保持与现有格式一致）
            List<Map<String, Object>> sourceList = new ArrayList<>();
            sourceList.add(sourceInfo);

            return JSONUtil.toJsonStr(sourceList);
        } catch (Exception e) {
            log.warn("构建原商品拥有者信息失败: sourceProductId={}", sourceProduct.getId(), e);
            return null;
        }
    }

    private void applyTransferSource(Product newProduct, Product sourceProduct, TransferContext context) {
        if (newProduct == null || sourceProduct == null || sourceProduct.getId() == null) {
            return;
        }
        String sourceProductId = String.valueOf(sourceProduct.getId());
        newProduct.setProductOldId(sourceProductId);
        newProduct.setSourceType(resolveSourceType(context));
        newProduct.setSourceProductId(sourceProductId);
    }

    /**
     * 保存商品来源用户映射到 sys_product_source_user（幂等：已存在则更新）
     * 用于供应商追溯查询；写入失败不影响转存/转发主流程
     * 同时供一键转发（ShopSyncServiceImpl）复用
     *
     * @param newProduct   新商品（须有 id 与 createUserId）
     * @param sourceUserId 来源用户ID（原商品创建用户ID），为 null 时不写入
     */
    public void saveSourceUserMapping(Product newProduct, Long sourceUserId) {
        if (newProduct == null || newProduct.getId() == null || sourceUserId == null) {
            return;
        }
        try {
            ProductSourceUser mapping = new ProductSourceUser();
            mapping.setProductId(newProduct.getId());
            mapping.setUserId(newProduct.getCreateUserId());
            mapping.setSourceUserId(buildSourceUserJson(sourceUserId));
            productSourceUserMapper.batchUpsert(Collections.singletonList(mapping));
            log.debug("保存商品来源用户映射成功: productId={}, userId={}, sourceUserId={}",
                    newProduct.getId(), mapping.getUserId(), mapping.getSourceUserId());
        } catch (Exception e) {
            log.warn("保存商品来源用户映射失败: productId={}, sourceUserId={}",
                    newProduct.getId(), sourceUserId, e);
        }
    }

    /**
     * 批量保存商品来源用户映射（批量 Upsert，无单条 selectOne）。
     * 适用于批量转存/转发场景，替代循环中的单条 saveSourceUserMapping。
     *
     * @param contexts 映射上下文列表
     */
    public void saveSourceUserMappings(List<SourceUserMappingContext> contexts) {
        if (contexts == null || contexts.isEmpty()) {
            return;
        }
        try {
            // 批量预热用户昵称缓存，减少高频查 sys_user
            Set<Long> sourceUserIds = contexts.stream()
                    .map(SourceUserMappingContext::getSourceUserId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            if (!sourceUserIds.isEmpty()) {
                try {
                    List<User> users = userMapper.selectBatchIds(new ArrayList<>(sourceUserIds));
                    for (User user : users) {
                        if (user != null && user.getId() != null) {
                            cacheNickname(user.getId(), user.getNickname());
                        }
                    }
                } catch (Exception e) {
                    log.debug("[SourceUser] 批量预热用户昵称缓存失败", e);
                }
            }

            List<ProductSourceUser> mappings = new ArrayList<>(contexts.size());
            for (SourceUserMappingContext ctx : contexts) {
                ProductSourceUser mapping = new ProductSourceUser();
                mapping.setProductId(ctx.getProductId());
                mapping.setUserId(ctx.getUserId());
                mapping.setSourceUserId(buildSourceUserJson(ctx.getSourceUserId()));
                mappings.add(mapping);
            }
            productSourceUserMapper.batchUpsert(mappings);
            log.debug("批量保存商品来源用户映射成功: size={}", mappings.size());
        } catch (Exception e) {
            log.warn("批量保存商品来源用户映射失败: size={}", contexts.size(), e);
        }
    }

    /**
     * 商品来源用户映射上下文
     */
    public static class SourceUserMappingContext {
        private Long productId;
        private Long userId;
        private Long sourceUserId;

        public SourceUserMappingContext() {}

        public SourceUserMappingContext(Long productId, Long userId, Long sourceUserId) {
            this.productId = productId;
            this.userId = userId;
            this.sourceUserId = sourceUserId;
        }

        public Long getProductId() {
            return productId;
        }

        public void setProductId(Long productId) {
            this.productId = productId;
        }

        public Long getUserId() {
            return userId;
        }

        public void setUserId(Long userId) {
            this.userId = userId;
        }

        public Long getSourceUserId() {
            return sourceUserId;
        }

        public void setSourceUserId(Long sourceUserId) {
            this.sourceUserId = sourceUserId;
        }
    }

    /**
     * 构造来源用户信息 JSON 数组字符串，示例：[{"id":"1171","nickname":"小然123"}]
     *
     * @param sourceUserId 来源用户ID（原商品创建用户ID）
     * @return JSON 数组字符串；查询用户失败时 nickname 为空串
     */
    private String buildSourceUserJson(Long sourceUserId) {
        if (sourceUserId == null) {
            return null;
        }
        Map<String, String> item = new LinkedHashMap<>(2);
        item.put("id", String.valueOf(sourceUserId));
        item.put("nickname", selectNicknameByUserId(sourceUserId));
        return JSONUtil.toJsonStr(Collections.singletonList(item));
    }

    /**
     * 查询用户昵称，优先读 Redis 缓存，未命中则查 sys_user 并回写缓存
     *
     * @param userId 用户ID
     * @return 用户昵称（不会返回 null，空昵称返回空串）
     */
    private String selectNicknameByUserId(Long userId) {
        if (userId == null) {
            return "";
        }
        String cacheKey = USER_NICKNAME_CACHE_KEY_PREFIX + userId;
        try {
            String cached = redisTemplate.opsForValue().get(cacheKey);
            if (cached != null) {
                return cached;
            }
        } catch (Exception e) {
            log.debug("[SourceUser] 读取用户昵称缓存失败: userId={}", userId, e);
        }
        String nickname = "";
        try {
            User user = userMapper.selectById(userId);
            if (user != null && user.getNickname() != null) {
                nickname = user.getNickname();
            }
        } catch (Exception e) {
            log.debug("[SourceUser] 查询用户昵称失败: userId={}", userId, e);
        }
        cacheNickname(userId, nickname);
        return nickname;
    }

    private void cacheNickname(Long userId, String nickname) {
        if (userId == null) {
            return;
        }
        String cacheKey = USER_NICKNAME_CACHE_KEY_PREFIX + userId;
        try {
            redisTemplate.opsForValue().set(cacheKey, nickname == null ? "" : nickname,
                    USER_NICKNAME_CACHE_TTL, TimeUnit.MINUTES);
        } catch (Exception e) {
            log.debug("[SourceUser] 写入用户昵称缓存失败: userId={}", userId, e);
        }
    }

    /**
     * 依据商品记录补齐 sys_product_source_user 来源用户映射（canal 兜底）
     *
     * <p>转存/一键转发流程在写入映射后，若存在未走该流程的新增商品（如直连 SQL、
     * 其他服务写入、历史补数），由 canal 监听到新增事件后按 source_product_id 回查
     * 源商品创建人补齐。幂等：已存在则更新；任何异常不影响主流程。</p>
     *
     * @param product 商品记录（须有 id、createUserId、sourceProductId）
     */
    public void syncSourceUserMappingIfTransferred(Product product) {
        if (product == null || product.getId() == null) {
            return;
        }
        String sourceProductIdStr = product.getSourceProductId();
        if (!StringUtils.hasText(sourceProductIdStr)) {
            // 非转存/转发商品，无来源映射
            return;
        }
        Long sourceProductId;
        try {
            sourceProductId = Long.valueOf(sourceProductIdStr.trim());
        } catch (NumberFormatException e) {
            log.debug("[SourceUser] source_product_id 非数字，跳过来源映射: productId={}, sourceProductId={}",
                    product.getId(), sourceProductIdStr);
            return;
        }
        try {
            Product sourceProduct = productMapper.selectById(sourceProductId);
            if (sourceProduct == null || sourceProduct.getCreateUserId() == null) {
                log.debug("[SourceUser] 源商品不存在或缺少创建人，跳过来源映射: productId={}, sourceProductId={}",
                        product.getId(), sourceProductId);
                return;
            }
            saveSourceUserMapping(product, sourceProduct.getCreateUserId());
        } catch (Exception e) {
            log.warn("[SourceUser] 补齐商品来源用户映射失败: productId={}, sourceProductId={}",
                    product.getId(), sourceProductId, e);
        }
    }

    private Integer resolveSourceType(TransferContext context) {
        String strategyType = context == null ? null : context.getStrategyType();
        if ("auto".equalsIgnoreCase(strategyType)) {
            return 4;
        }
        if ("batch".equalsIgnoreCase(strategyType)) {
            return 3;
        }
        return 2;
    }

    /**
     * 复制商品规格
     */
    public void copyProductSpecs(Long sourceProductId, Long newProductId) {
        try {
            List<ProductSpec> sourceSpecs =
                    productSpecMapper.selectByProductId(sourceProductId);

            if (sourceSpecs != null && !sourceSpecs.isEmpty()) {
                for (ProductSpec sourceSpec : sourceSpecs) {
                    ProductSpec newSpec = new ProductSpec();
                    BeanUtils.copyProperties(sourceSpec, newSpec);

                    // 重置ID和商品ID
                    newSpec.setId(null);
                    newSpec.setProductId(newProductId);

                    productSpecMapper.insert(newSpec);
                }
                log.info("规格复制成功 - 原商品ID: {}, 新商品ID: {}, 规格数量: {}",
                        sourceProductId, newProductId, sourceSpecs.size());
            }
        } catch (Exception e) {
            log.error("复制规格失败 - 原商品ID: {}, 新商品ID: {}", sourceProductId, newProductId, e);
            // 规格复制失败不影响主流程
        }
    }

    public void copyProductSpecsWithRules(Long sourceProductId, Long newProductId, TransferContext context) {
        if (sourceProductId == null || newProductId == null) {
            return;
        }
        try {
            Product sourceProduct = productMapper.selectById(sourceProductId);
            Product newProduct = productMapper.selectById(newProductId);
            if (sourceProduct == null || newProduct == null) {
                return;
            }
            copyProductSpecsWithRules(sourceProduct, newProduct, context);
        } catch (Exception e) {
            throw new IllegalStateException("复制转存规格失败", e);
        }
    }

    private void copyProductSpecsWithRules(Product sourceProduct, Product newProduct, TransferContext context) {
        if (sourceProduct == null || newProduct == null || newProduct.getId() == null) {
            return;
        }
        try {
            List<ProductSpec> sourceSpecs = productSpecMapper.selectByProductId(sourceProduct.getId());
            if (sourceSpecs == null || sourceSpecs.isEmpty()) {
                return;
            }

            List<ProductSpec> inserted = new ArrayList<>();
            for (ProductSpec sourceSpec : sourceSpecs) {
                ProductSpec newSpec = new ProductSpec();
                BeanUtils.copyProperties(sourceSpec, newSpec,
                        "id", "productId", "createTime", "updateTime",
                        "price1", "price2", "price3", "price4");
                newSpec.setId(null);
                newSpec.setProductId(newProduct.getId());

                applySpecPriceRules(sourceProduct, sourceSpec, newSpec, context);

                productSpecMapper.insert(newSpec);
                inserted.add(newSpec);
            }

            if (StringUtils.hasText(newProduct.getSpecDetailList()) && !inserted.isEmpty()) {
                String updated = updateSpecDetailListPrices(newProduct.getSpecDetailList(), inserted);
                if (updated != null) {
                    newProduct.setSpecDetailList(updated);
                    newProduct.setUpdateTime(LocalDateTime.now());
                    productMapper.updateById(newProduct);
                }
            }

            log.info("规格复制成功(带规则) - 原商品ID: {}, 新商品ID: {}, 规格数量: {}",
                    sourceProduct.getId(), newProduct.getId(), sourceSpecs.size());
        } catch (Exception e) {
            throw new IllegalStateException("复制转存规格失败", e);
        }
    }

    private String updateSpecDetailListPrices(String specDetailListJson, List<ProductSpec> insertedSpecs) {
        if (!StringUtils.hasText(specDetailListJson) || insertedSpecs == null || insertedSpecs.isEmpty()) {
            return null;
        }
        try {
            Map<String, ProductSpec> specMap = new HashMap<>();
            for (ProductSpec spec : insertedSpecs) {
                String key = (spec.getSpecValue() == null ? "" : spec.getSpecValue())
                        + "||" + (spec.getSubSpecValue() == null ? "" : spec.getSubSpecValue());
                specMap.put(key, spec);
            }

            List<ProductRequest.SpecDetailInfo> list = JSONUtil.toList(specDetailListJson, ProductRequest.SpecDetailInfo.class);
            if (list == null) {
                return null;
            }
            for (ProductRequest.SpecDetailInfo info : list) {
                if (info == null) continue;
                String key = (info.getSpecValue() == null ? "" : info.getSpecValue())
                        + "||" + (info.getSubSpecValue() == null ? "" : info.getSubSpecValue());
                ProductSpec spec = specMap.get(key);
                if (spec == null) continue;
                info.setPrice(spec.getPrice());
                info.setPrice1(spec.getPrice1());
                info.setPrice2(spec.getPrice2());
                info.setPrice3(spec.getPrice3());
                info.setPrice4(spec.getPrice4());
                info.setStock(spec.getStock());
                info.setWeight(spec.getWeight());
            }
            return JSONUtil.toJsonStr(list);
        } catch (Exception e) {
            return null;
        }
    }

    private void applySpecPriceRules(Product sourceProduct, ProductSpec sourceSpec, ProductSpec targetSpec, TransferContext context) {
        if (targetSpec == null) {
            return;
        }
        MultiPriceRuleDTO multiPriceRule = parseMultiPriceRule(context == null ? null : context.getMultiPriceRules());
        boolean applied = false;
        if (multiPriceRule != null) {
            applied = applyMultiPriceRuleToSpec(sourceSpec, targetSpec, multiPriceRule);
        }
        if (!applied && context != null && context.getPriceRules() != null) {
            applyNormalPriceRuleToSpec(targetSpec, context.getPriceRules());
        }
        if (shouldSyncOtherPricesToSalePrice(context, multiPriceRule)) {
            Long currentUserId = context == null ? null : context.getUserId();
            boolean keepPrice1 = sourceProduct != null && isPartialVisibleToUser(sourceProduct.getPrice1Type(), sourceProduct.getPrice1Users(), currentUserId);
            boolean keepPrice2 = sourceProduct != null && isPartialVisibleToUser(sourceProduct.getPrice2Type(), sourceProduct.getPrice2Users(), currentUserId);
            boolean keepPrice3 = sourceProduct != null && isPartialVisibleToUser(sourceProduct.getPrice3Type(), sourceProduct.getPrice3Users(), currentUserId);
            boolean keepPrice4 = sourceProduct != null && isPartialVisibleToUser(sourceProduct.getPrice4Type(), sourceProduct.getPrice4Users(), currentUserId);

            if (keepPrice1 && targetSpec.getPrice1() == null && sourceSpec != null) targetSpec.setPrice1(sourceSpec.getPrice1());
            if (keepPrice2 && targetSpec.getPrice2() == null && sourceSpec != null) targetSpec.setPrice2(sourceSpec.getPrice2());
            if (keepPrice3 && targetSpec.getPrice3() == null && sourceSpec != null) targetSpec.setPrice3(sourceSpec.getPrice3());
            if (keepPrice4 && targetSpec.getPrice4() == null && sourceSpec != null) targetSpec.setPrice4(sourceSpec.getPrice4());

            syncOtherSpecPricesToSalePriceWithVisibility(targetSpec, keepPrice1, keepPrice2, keepPrice3, keepPrice4);
        }
    }

    private MultiPriceRuleDTO parseMultiPriceRule(Object raw) {
        return PriceRuleUtils.parseMultiPriceRule(raw);
    }

    private boolean applyMultiPriceRuleToSpec(ProductSpec sourceSpec, ProductSpec targetSpec, MultiPriceRuleDTO rule) {
        return PriceRuleUtils.applyMultiPriceRuleToSpec(sourceSpec, targetSpec, rule);
    }

    private void applyNormalPriceRuleToSpec(ProductSpec spec, Map<String, Object> priceRules) {
        if (spec == null || priceRules == null) {
            return;
        }
        BigDecimal uniform = asBigDecimal(priceRules.get("uniformPrice"));
        Boolean roundToTwo = asBoolean(priceRules.get("roundToTwoDecimal"));
        if (uniform != null && "uniform".equals(asString(priceRules.get("markupType")))) {
            spec.setPrice(applyDecimalRule(uniform, roundToTwo));
            return;
        }

        String markupType = asString(priceRules.get("markupType"));
        BigDecimal markupValue = asBigDecimal(priceRules.get("markupValue"));
        String priceMethod = asString(priceRules.get("priceMethod"));

        BigDecimal p = spec.getPrice();
        if (p == null) {
            return;
        }
        BigDecimal newPrice = applyMarkup(p, markupType, markupValue, priceMethod);
        newPrice = applyDecimalRule(newPrice, roundToTwo);
        spec.setPrice(newPrice);
    }

    private void applyDeltaToSpec(ProductSpec spec, String priceType, BigDecimal amount, String method, Boolean roundToTwo) {
        if (spec == null || amount == null) {
            return;
        }
        spec.setPrice(applyDelta(spec.getPrice(), priceType, amount, method, roundToTwo));
        spec.setPrice1(applyDelta(spec.getPrice1(), priceType, amount, method, roundToTwo));
        spec.setPrice2(applyDelta(spec.getPrice2(), priceType, amount, method, roundToTwo));
        spec.setPrice3(applyDelta(spec.getPrice3(), priceType, amount, method, roundToTwo));
        spec.setPrice4(applyDelta(spec.getPrice4(), priceType, amount, method, roundToTwo));
    }

    private BigDecimal applyDelta(BigDecimal original, String priceType, BigDecimal amount, String method, Boolean roundToTwo) {
        if (original == null) {
            return null;
        }
        BigDecimal v = applyMarkup(original, priceType, amount, method);
        return applyDecimalRule(v, roundToTwo);
    }

    private BigDecimal resolveBaseSpecPrice(ProductSpec sourceSpec, MultiPriceRuleDTO rule) {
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

    private void setSpecPriceByLabel(ProductSpec spec, String label, BigDecimal value) {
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

    private boolean shouldSyncOtherPricesToSalePrice(TransferContext context, MultiPriceRuleDTO multiPriceRule) {
        if (context == null || context.getOtherConfig() == null) {
            return false;
        }
        Object v = context.getOtherConfig().get("syncOtherPricesToSalePrice");
        if (!Boolean.TRUE.equals(asBoolean(v))) {
            return false;
        }
        if (multiPriceRule != null && "change".equals(multiPriceRule.getPriceMode()) && "multi".equals(multiPriceRule.getPriceType())) {
            return false;
        }
        return true;
    }

    private void syncOtherSpecPricesToSalePriceWithVisibility(ProductSpec spec,
                                                              boolean keepPrice1,
                                                              boolean keepPrice2,
                                                              boolean keepPrice3,
                                                              boolean keepPrice4) {
        if (spec == null) return;
        BigDecimal sale = spec.getPrice();
        if (sale == null) {
            if (!keepPrice1) spec.setPrice1(null);
            if (!keepPrice2) spec.setPrice2(null);
            if (!keepPrice3) spec.setPrice3(null);
            if (!keepPrice4) spec.setPrice4(null);
            return;
        }
        if (!keepPrice1) spec.setPrice1(sale);
        if (!keepPrice2) spec.setPrice2(sale);
        if (!keepPrice3) spec.setPrice3(sale);
        if (!keepPrice4) spec.setPrice4(sale);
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

    private BigDecimal applyMarkup(BigDecimal price, String markupType, BigDecimal markupValue, String priceMethod) {
        if (price == null || markupType == null || "none".equals(markupType)) {
            return price;
        }
        if (markupValue == null) {
            markupValue = BigDecimal.ZERO;
        }
        if ("fixed".equals(markupType)) {
            if ("subtract".equals(priceMethod)) {
                BigDecimal result = price.subtract(markupValue.abs());
                return result.compareTo(BigDecimal.ZERO) > 0 ? result : BigDecimal.ZERO;
            }
            return price.add(markupValue);
        }
        if ("ratio".equals(markupType)) {
            BigDecimal ratio = markupValue.abs().divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP);
            BigDecimal delta = price.multiply(ratio);
            if ("subtract".equals(priceMethod)) {
                BigDecimal result = price.subtract(delta);
                return result.compareTo(BigDecimal.ZERO) > 0 ? result : BigDecimal.ZERO;
            }
            return price.add(delta);
        }
        return price;
    }

    private BigDecimal applyDecimalRule(BigDecimal price, Boolean keepTwoDecimals) {
        return PriceRuleUtils.applyDecimalRule(price, keepTwoDecimals);
    }

    private BigDecimal asBigDecimal(Object v) {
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

    private Boolean asBoolean(Object v) {
        if (v == null) return null;
        if (v instanceof Boolean) return (Boolean) v;
        String s = String.valueOf(v).trim();
        if ("true".equalsIgnoreCase(s) || "1".equals(s)) return true;
        if ("false".equalsIgnoreCase(s) || "0".equals(s)) return false;
        return null;
    }

    private String asString(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    /**
     * 将用户的商品发布设置应用到转存上下文中
     */
    private void applyUserProductSettings(Long userId, TransferContext context) {
        if (userId == null || context == null) {
            return;
        }
        try {
            ProductSettingsDTO settings = userSettingsService.getProductSettings(userId);
            if (settings == null) {
                return;
            }

            // 确保textRules存在
            Map<String, Object> textRules = context.getTextRules();
            if (textRules == null) {
                textRules = new HashMap<>();
                context.setTextRules(textRules);
            }

            // 应用屏蔽联系方式设置
            if (Boolean.TRUE.equals(settings.getHideContact()) && !Boolean.TRUE.equals(textRules.get("filterContactInfo"))) {
                textRules.put("filterContactInfo", true);
            }

            // 应用屏蔽描述价格设置
            if (Boolean.TRUE.equals(settings.getHideDescPrice()) && !Boolean.TRUE.equals(textRules.get("hideDescPrice"))) {
                textRules.put("hideDescPrice", true);
            }

        } catch (Exception e) {
            log.warn("获取用户商品设置失败，userId: {}", userId, e);
        }
    }

    /**
     * 检查用户是否开启了自动提取价格
     */
    private boolean isAutoFillPriceEnabled(Long userId) {
        if (userId == null) {
            return false;
        }
        try {
            ProductSettingsDTO settings = userSettingsService.getProductSettings(userId);
            return settings != null && Boolean.TRUE.equals(settings.getAutoFillPrice());
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 自动从商品描述中提取价格并填充到售价（如果售价为空）
     */
    private void autoFillPriceFromDescription(Product product) {
        if (product == null) {
            return;
        }
        // 只在售价为空时自动填充
        boolean hasSalePrice = StringUtils.hasText(product.getPrice())
                && product.getPriceNum() != null;
        if (hasSalePrice) {
            return;
        }

        if (baseTransferStrategy instanceof BaseTransferStrategy) {
            BigDecimal extracted = ((BaseTransferStrategy) baseTransferStrategy).extractPriceFromDescription(product.getDescription());
            if (extracted != null && extracted.compareTo(BigDecimal.ZERO) > 0) {
                product.setPrice(extracted.toPlainString());
                product.setPriceNum(extracted);
                log.info("自动从描述提取价格: {}", extracted);
            }
        }
    }

    /**
     * 自动从描述中提取条形码和货号并回填
     */
    private void autoFillBarcodeAndProductCode(Long userId, Product product) {
        if (userId == null || product == null) {
            return;
        }
        try {
            AiSettingsDTO aiSettings = userSettingsService.getAiSettings(userId);
            if (aiSettings == null) {
                return;
            }
            String description = product.getDescription();
            if (!StringUtils.hasText(description)) {
                return;
            }

            // 条形码自动提取（如果开启且当前为空）
            if (Boolean.TRUE.equals(aiSettings.getBarcodeEnabled())
                    && !StringUtils.hasText(product.getBarcode())) {
                String barcode = extractBarcodeFromText(description);
                if (barcode != null) {
                    product.setBarcode(barcode);
                    log.info("自动从描述提取条形码: {}", barcode);
                }
            }

            // 货号自动提取（如果开启且当前为空）
            if (Boolean.TRUE.equals(aiSettings.getProductCodeEnabled())
                    && !StringUtils.hasText(product.getProductCode())) {
                String productCode = extractProductCodeFromText(description);
                if (productCode != null) {
                    product.setProductCode(productCode);
                    log.info("自动从描述提取货号: {}", productCode);
                }
            }
        } catch (Exception e) {
            log.warn("自动提取条形码/货号失败，userId: {}", userId, e);
        }
    }

    /**
     * 从文案中提取条形码（EAN-13/EAN-8/UPC-A等纯数字条形码）
     */
    private String extractBarcodeFromText(String text) {
        if (codeRecognitionService != null) return codeRecognitionService.extract("barcode", text);
        if (!StringUtils.hasText(text)) {
            return null;
        }
        // 匹配"条形码"、"条码"、"EAN"、"UPC"等关键词后的数字
        java.util.regex.Pattern[] patterns = {
            java.util.regex.Pattern.compile("(?:条形码|条码|barcode|EAN|UPC)[：:＝=\\s]*([0-9]{8,13})"),
            java.util.regex.Pattern.compile("(?i)(?:bar\\s*code)[：:＝=\\s]*([0-9]{8,13})")
        };
        for (java.util.regex.Pattern p : patterns) {
            java.util.regex.Matcher m = p.matcher(text);
            if (m.find()) {
                return m.group(1);
            }
        }
        return null;
    }

    /**
     * 从文案中提取货号
     */
    private String extractProductCodeFromText(String text) {
        if (codeRecognitionService != null) return codeRecognitionService.extract("productCode", text);
        if (!StringUtils.hasText(text)) {
            return null;
        }
        // 匹配"货号"、"款号"、"编号"、"型号"、"article"等关键词后的编码
        java.util.regex.Pattern[] patterns = {
            java.util.regex.Pattern.compile("(?:货号|款号|编号|型号|商品编码|article)[：:＝=\\s]*([A-Za-z0-9_\\-]{3,30})"),
            java.util.regex.Pattern.compile("(?i)(?:item\\s*(?:no|number|code)|sku|style\\s*(?:no|number))[：:＝=\\s]*([A-Za-z0-9_\\-]{3,30})")
        };
        for (java.util.regex.Pattern p : patterns) {
            java.util.regex.Matcher m = p.matcher(text);
            if (m.find()) {
                return m.group(1);
            }
        }
        return null;
    }

    /**
     * 事务提交后补写新商品的文档索引行（搜图链路入口）。
     *
     * <p><b>为什么需要这个方法</b>：转存链路是 {@code productMapper.insert} 直接建商品，
     * 不走 {@link com.example.ht.product.service.impl.ProductServiceImpl} 里的
     * {@code rebuildProductDocIndexAfterCommit}。2026-08-17 的 6152cf8c（"产品检索速度优化"）
     * 把 2026-06-06 提交 36642053 加在这里的 {@code rebuildByProduct} 调用删掉了，
     * 只留下一个未使用的 import，于是转存商品在 {@code sys_product_doc_index} 里没有索引行：
     * 索引行 → image_search_sync_task → image_search_image_fact → ES search_stat → Qdrant
     * 整条搜图链路都看不到它（管理端「商品图片明细」自然查不到）。</p>
     *
     * <p><b>为什么放到事务提交后</b>：</p>
     * <ol>
     *   <li>转存过程中 {@code imagePolicy} 分支会改写图片 / 主图字段（命中联系方式时甚至会删图），
     *       必须按最终落库的数据建索引，否则会把已删除的图建进索引；</li>
     *   <li>建索引会删/插索引行并投递向量任务，放在主事务里会与商品写入交叉锁，
     *       与 ProductServiceImpl 里"提交后重建"的既有约定保持一致。</li>
     * </ol>
     *
     * <p><b>为什么用 fillMissingByProduct 而不是 rebuildByProduct</b>：前者只补不删，
     * 规避 {@code sys_product} 两代商品共用 id 空间时误删同号旧代索引行的风险；
     * 新转存商品本来没有索引行，语义完全够用。该方法内部会顺带投递向量同步任务，
     * 提交后重新 selectById 也能拿到最终 status（草稿 0 / 已发布 1）。</p>
     *
     * <p><b>失败策略</b>：只记日志、不抛异常。商品已经转存成功，索引补写失败最多是
     * 这批图片暂时不进搜图，可后续由 ProductDocIndexGapSweeper（开启时）或人工补数兜底；
     * 绝不能因为索引问题回滚用户的转存结果。</p>
     *
     * @param productId 转存后新商品 id；为空直接跳过
     */
    private void scheduleProductDocIndexRebuild(Long productId) {
        if (productId == null) {
            return;
        }
        Runnable task = () -> {
            try {
                // 读库里最终状态：转存中途会多次 updateById（OCR 改写图片、发布置 status=1），
                // 内存里的 newProduct 不一定是最终值，索引行的 product_status 必须以库为准。
                Product latest = productMapper.selectById(productId);
                if (latest == null) {
                    return;
                }
                int rows = productDocIndexService.fillMissingByProduct(latest);
                if (rows > 0) {
                    log.info("转存商品补齐文档索引: productId={}, 新增索引行={}, status={}",
                            productId, rows, latest.getStatus());
                }
            } catch (Exception e) {
                log.error("转存商品补写文档索引失败: productId={}", productId, e);
            }
        };
        // 有事务时挂到 afterCommit：批量转存的每条商品跑在 REQUIRES_NEW 事务里，同样适用。
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
            return;
        }
        // 没有事务（例如单测里直接调用）时立即执行，保证行为一致。
        task.run();
    }
}
