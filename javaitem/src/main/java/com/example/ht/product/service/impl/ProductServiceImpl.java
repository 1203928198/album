package com.example.ht.product.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.common.ErrorCode;
import com.example.ht.common.JsonUtils;
import com.example.ht.common.PageResult;
import com.example.ht.config.ElasticsearchConfig;
import com.example.ht.config.ImageSearchClientConfig;
import com.example.ht.doc.entity.SysDoc;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.util.VideoCoverUtils;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import com.example.ht.dto.*;
import com.example.ht.entity.ProductCollection;
import com.example.ht.product.dto.*;
import com.example.ht.product.entity.ProductCategory;
import com.example.ht.product.entity.ProductSpec;
import com.example.ht.product.entity.ProductShareRecord;
import com.example.ht.product.entity.ProductSourceUser;
import com.example.ht.product.event.ProductCreatedEvent;
import com.example.ht.product.event.ProductUpdatedEvent;
import com.example.ht.shopstat.event.ShopStatProductChangedEvent;
import com.example.ht.shopstat.event.ShopStatProductBatchChangedEvent;
import com.example.ht.product.mapper.ProductCategoryMapper;
import com.example.ht.product.mapper.ProductSourceUserMapper;
import com.example.ht.product.mapper.ProductSpecMapper;
import com.example.ht.product.cache.CartCacheService;
import com.example.ht.product.service.ProductDocIndexService;
import com.example.ht.product.service.ProductPriceService;
import com.example.ht.product.service.ProductSpecService;
import com.example.ht.user.cache.UserInfoCacheService;
import com.example.ht.user.dto.SimpleFollowerDTO;
import com.example.ht.user.entity.User;
import com.example.ht.user.entity.DeliveryTemplate;
import com.example.ht.user.entity.ShippingArea;
import com.example.ht.user.service.DeliveryTemplateService;
import com.example.ht.user.util.UserAvatarResolver;
import com.example.ht.exception.BusinessException;
import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.user.entity.UserFollow;
import com.example.ht.user.mapper.UserFollowMapper;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.security.service.WxContentSecurityService;
import com.example.ht.product.entity.Product;
import com.example.ht.product.document.ProductDocument;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.repository.ProductDeliveryTemplateBindingRepository;
import com.example.ht.product.service.ProductEsService;
import com.example.ht.product.service.ProductService;
import com.example.ht.product.service.ProductShareLogService;
import com.example.ht.product.service.SingleTransferMediaPolicy;
import com.example.ht.product.search.VectorImageSearchClient;
import com.example.ht.product.search.ImageSearchEmbeddingCandidate;
import com.example.ht.product.search.ImageSearchFactCandidate;
import com.example.ht.product.search.ImageSearchAssociationResolver;
import com.example.ht.imagesearch.es.ShopProductElasticsearchClient;
import com.example.ht.product.search.ImageSearchRoundRobinSorter;
import com.example.ht.product.util.LikePatternEscaper;
import com.example.ht.service.ImageSearchService;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import com.example.ht.newdata.entity.AdminMemberAgentCard;
import com.example.ht.newdata.entity.AdminPackageCard;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 商品服务实现类
 *
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductServiceImpl extends ServiceImpl<ProductMapper, Product> implements ProductService {
    @org.springframework.beans.factory.annotation.Autowired
    private com.example.ht.feedback.FeedbackSearchData feedbackSearchData;
    @org.springframework.beans.factory.annotation.Autowired
    private com.example.ht.product.service.ProductCatalogEsSearch catalogEsSearch;
    @Override
    public void prepareFeedbackSearchResults(List<Product> rows, Long viewer) {
        enrichProductsConsolidated(rows, viewer);
        for (Product row:rows) {
            productPriceService.applyDetailVisibility(row, viewer);
        }
    }
    @Override
    public boolean canReadProduct(Product product, Long userId) {
        return new com.example.ht.product.service.ProductVisibilityAccess(productMapper).canRead(product, userId);
    }
    @org.springframework.beans.factory.annotation.Autowired
    private com.example.ht.product.service.ProductUnpublishScheduler unpublishScheduler;


    /**
     * 批量操作的默认批次大小
     */
    private static final int BATCH_SIZE_DEFAULT = 3000;

    /**
     * 商品来源类型：5 = 手动发布。
     *
     * <p>用于「用户在端上直接发布 / 新建商品」这条路径，与 URL 采集（0）区分开。
     * 历史数据里发布商品也被写成 0，需用
     * {@code doc/sql/fix_source_type_manual_publish.sql} 人工核对后一次性订正。</p>
     */
    private static final int SOURCE_TYPE_MANUAL_PUBLISH = 5;

    /**
     * 商品总数缓存：60秒 TTL，避免重复执行耗时的 COUNT LIKE 扰描全局
     * key: cacheKey， value: [count, expireTimestamp]
     */
    private final java.util.concurrent.ConcurrentHashMap<String, long[]> productCountCache = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.concurrent.ConcurrentHashMap<String, Long> emptyKeywordResultCache = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.concurrent.ConcurrentHashMap<String, long[]> exactKeywordCountCache = new java.util.concurrent.ConcurrentHashMap<>();
    private static final long COUNT_CACHE_TTL_MS = 60_000L; // 60秒
    private static final long EMPTY_KEYWORD_CACHE_TTL_MS = 60_000L;
    /** 店铺商品列表缓存 TTL（毫秒），60 秒，纯过期不主动失效。 */
    private static final long SHOP_LIST_CACHE_TTL_MS = 60_000L;
    private static final int SHOP_LIST_CACHE_MAX_SIZE = 500;
    /** 店铺商品列表缓存（完成 enrich/缩略图后的结果），按访问顺序淘汰，避免手动扫描过期项。 */
    private final Map<String, CachedProductPage> shopProductListCache =
            Collections.synchronizedMap(new LinkedHashMap<String, CachedProductPage>(512, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, CachedProductPage> eldest) {
                    return size() > SHOP_LIST_CACHE_MAX_SIZE;
                }
            });
    private static final int LIST_IMAGE_DOC_LIMIT = 4;
    private static final int SHOP_LIST_THUMBNAIL_WIDTH = 720;
    private static final String KEYWORD_SEARCH_CACHE_VERSION = "v2";


    private final ProductMapper productMapper;
    private final ProductSourceUserMapper productSourceUserMapper;
    private final UserMapper userMapper;
    private final UserInfoCacheService userInfoCacheService;
    private final UserAvatarResolver userAvatarResolver;
    private final ImageSearchService imageSearchService;
    private final VectorImageSearchClient vectorImageSearchClient;
    private final ImageSearchClientConfig imageSearchClientConfig;
    private final ImageSearchAssociationResolver imageSearchAssociationResolver;
    private final ShopProductElasticsearchClient shopProductElasticsearchClient;
    private final ProductSpecService productSpecService;
    private final ProductSpecMapper productSpecMapper;
    private final DeliveryTemplateService deliveryTemplateService;
    private final ProductDeliveryTemplateBindingRepository productDeliveryTemplateBindingRepository;
    private final com.example.ht.mapper.ProductCollectionMapper productCollectionMapper;
    private final UserFollowMapper userFollowMapper;

    private final ProductPriceService productPriceService;
    private final com.example.ht.customertag.mapper.CustomerTagMemberMapper customerTagMemberMapper;

    private final ProductCategoryMapper productCategoryMapper;

    private final SysDocService sysDocService;
    /**
     * 本地文件存储配置（2026-10-29 为「视频类商品转存后图片识别不到」修复引入）。
     *
     * <p>用途：把 {@code sys_doc.local_key} 还原成磁盘绝对路径，好让 FFmpeg 抽视频封面帧。
     * 用字段注入而不是构造器参数：本类由 {@code @RequiredArgsConstructor} 生成构造器，
     * 往构造参数里加字段会牵动所有调用点（含单测）。</p>
     */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.ht.config.LocalFileConfig localFileConfig;
    private final SystemConfigService systemConfigService;
    private final com.example.ht.util.BadgeUrlResolver badgeUrlResolver;
    @org.springframework.beans.factory.annotation.Autowired
    private com.example.ht.feature.FeatureEntryService featureEntries;
    private final ProductDocIndexService productDocIndexService;
    private final CartCacheService cartCacheService;
    private final ApplicationEventPublisher eventPublisher;
    private final WxContentSecurityService wxContentSecurityService;
    private final com.example.ht.push.service.PushNotificationService pushNotificationService;
    private final com.example.ht.push.mapper.PushLogMapper pushLogMapper;
    private final com.example.ht.newdata.service.AdminPackageService adminPackageService;
    private final com.example.ht.storage.service.UserStorageService userStorageService;
    private final com.example.ht.newdata.mapper.AdminMemberAgentCardMapper adminMemberAgentCardMapper;
    private final com.example.ht.newdata.service.AdminPackageCardService adminPackageCardService;
    private final com.example.ht.product.mapper.ProductShareRecordMapper productShareRecordMapper;

    /** 分享埋点落库（share_log）：统计分享人数/次数的真实数据源 */
    private final ProductShareLogService productShareLogService;

    /**
     * Elasticsearch 配置（含 ES 查询总开关 enabled、商品 ES 查询开关 productEnabled）
     */
    private final ElasticsearchConfig elasticsearchConfig;

    /**
     * 商品 ES 查询服务（索引 products）
     */
    private final ProductEsService productEsService;

    /**
     * 商品列表 ES 查询专用执行器（getProductslistWithEs 轮询模式的 per-user 查询并行化）
     */
    @Qualifier("productEsQueryExecutor")
    private final Executor productEsQueryExecutor;

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** baseDomain 本地缓存 TTL（60s）：图片等 URL 拼接高频使用，避免每次请求都查 sys_config */
    private static final long BASE_DOMAIN_CACHE_TTL_MS = 60_000L;

    private volatile String cachedBaseDomain;
    private volatile long baseDomainCacheExpireAt;

    /**
     * 读取 baseDomain（60s 本地缓存，双重检查锁）。baseDomain 为全局静态配置，
     * 短 TTL 缓存无一致性风险，可显著减少列表等高频路径的 sys_config 查询。
     */
    private String getCachedBaseDomain() {
        long now = System.currentTimeMillis();
        if (cachedBaseDomain != null && now < baseDomainCacheExpireAt) {
            return cachedBaseDomain;
        }
        synchronized (this) {
            now = System.currentTimeMillis();
            if (cachedBaseDomain != null && now < baseDomainCacheExpireAt) {
                return cachedBaseDomain;
            }
            cachedBaseDomain = systemConfigService.getBaseDomain();
            baseDomainCacheExpireAt = System.currentTimeMillis() + BASE_DOMAIN_CACHE_TTL_MS;
            return cachedBaseDomain;
        }
    }


    /**
     * 批量填充商品的卖家用户信息（昵称、电话、头像、VIP/代理商标识）
     * <p>
     * ES 文档（ProductDocument）不包含用户字段，转换后的 Product 缺失 userNickname/phone/avatarName/isVip/isAgent，
     * 需要回表 sys_user 补齐，否则 VIP/代理商图标增强（enrichVipIconUrls/enrichAgentIconUrls）无法生效。
     */
    private void enrichUserInfoForProducts(List<Product> products) {
        if (products == null || products.isEmpty()) return;

        // 收集卖家用户ID
        Set<Long> userIds = new HashSet<>();
        for (Product p : products) {
            if (p.getCreateUserId() != null) {
                userIds.add(p.getCreateUserId());
            }
        }
        if (userIds.isEmpty()) return;

        try {
            // 批量查询用户信息（优先走 Redis 缓存，未命中再回表 sys_user）
            Map<Long, User> userMap = userInfoCacheService.batchGetUsers(userIds);
            if (userMap == null || userMap.isEmpty()) return;

            Map<Long, String> avatarDocUrlMap = userAvatarResolver.resolveDocUrls(userMap.values());
            // 回填到每条商品
            for (Product p : products) {
                User u = userMap.get(p.getCreateUserId());
                if (u == null) continue;
                p.setUserNickname(u.getNickname());
                p.setPhone(u.getPhone());
                p.setAvatarName(userAvatarResolver.resolve(u, avatarDocUrlMap));
                p.setIsVip(u.getIsVip());
                p.setIsAgent(u.getIsAgent());
            }
        } catch (Exception e) {
            log.warn("批量填充商品卖家用户信息失败", e);
        }
    }

    /**
     * 批量填充商品列表中VIP用户的套餐图标URL
     */
    private void enrichVipIconUrls(List<Product> products, String baseDomain) {
        if (products == null || products.isEmpty()) return;

        // 收集VIP用户的createUserId
        Set<Long> vipUserIds = new HashSet<>();
        for (Product p : products) {
            if (p.getIsVip() != null && p.getIsVip() == 1 && p.getCreateUserId() != null) {
                vipUserIds.add(p.getCreateUserId());
            }
        }
        if (vipUserIds.isEmpty()) return;

        try {
            // 批量查询用户 packageId（优先走 Redis 缓存，未命中再回表 sys_user）
            Map<Long, Long> userPackageMap = new HashMap<>();
            Set<Long> packageIds = new HashSet<>();
            for (User u : userInfoCacheService.batchGetUsers(vipUserIds).values()) {
                if (u.getPackageId() != null) {
                    userPackageMap.put(u.getId(), u.getPackageId());
                    packageIds.add(u.getPackageId());
                }
            }
            if (packageIds.isEmpty()) return;

            // 批量查询套餐 iconDocId
            List<com.example.ht.newdata.entity.AdminPackage> packages = adminPackageService.listByIds(packageIds);
            Map<Long, Long> packageDocMap = new HashMap<>();
            Set<Long> docIds = new HashSet<>();
            for (com.example.ht.newdata.entity.AdminPackage ap : packages) {
                if (ap.getIconDocId() != null) {
                    packageDocMap.put(ap.getId().longValue(), ap.getIconDocId());
                    docIds.add(ap.getIconDocId());
                }
            }
            if (docIds.isEmpty()) return;

            // 批量解析文档URL
            Map<Long, String> docUrlMap = sysDocService.resolveAccessUrlByIds(docIds, baseDomain);

            // 设置到每条记录
            for (Product p : products) {
                if (p.getIsVip() == null || p.getIsVip() != 1 || p.getCreateUserId() == null) continue;
                Long pkgId = userPackageMap.get(p.getCreateUserId());
                if (pkgId == null) continue;
                Long docId = packageDocMap.get(pkgId);
                if (docId == null) continue;
                p.setVipIconUrl(docUrlMap.get(docId));
            }
        } catch (Exception e) {
            log.warn("批量解析VIP套餐图标失败", e);
        }
    }

    /**
     * 批量填充商品列表中代理商用户的套餐图标URL
     */
    private void enrichAgentIconUrls(List<Product> products) {
        if (products == null || products.isEmpty()) return;

        // 收集代理商用户的createUserId
        Set<Long> agentUserIds = new HashSet<>();
        for (Product p : products) {
            if (p.getIsAgent() != null && p.getIsAgent() == 1 && p.getCreateUserId() != null) {
                agentUserIds.add(p.getCreateUserId());
            }
        }
        if (agentUserIds.isEmpty()) return;

        try {
            // 批量查询代理商卡密关联
            List<AdminMemberAgentCard> allAgentCards = adminMemberAgentCardMapper.selectList(
                    new LambdaQueryWrapper<AdminMemberAgentCard>()
                            .in(AdminMemberAgentCard::getMemberId, agentUserIds)
            );

            if (allAgentCards == null || allAgentCards.isEmpty()) return;

            Map<Long, Long> userAgentIdMap = new HashMap<>();
            Set<Long> agentIds = new HashSet<>();
            for (AdminMemberAgentCard card : allAgentCards) {
                if (card.getMemberId() != null && card.getAgentId() != null) {
                    userAgentIdMap.put(card.getMemberId(), card.getAgentId());
                    agentIds.add(card.getAgentId());
                }
            }

            if (agentIds.isEmpty()) return;

            // 批量查询套餐图标
            List<AdminPackageCard> packageCards = adminPackageCardService.listByIds(agentIds);
            Map<Long, String> agentIconMap = new HashMap<>();
            for (AdminPackageCard card : packageCards) {
                if (card.getPackageImage() != null) {
                    agentIconMap.put(card.getId(), badgeUrlResolver.resolve(card.getPackageImage()));
                }
            }

            // 设置到每条记录
            for (Product p : products) {
                if (p.getIsAgent() == null || p.getIsAgent() != 1 || p.getCreateUserId() == null) continue;
                Long agentId = userAgentIdMap.get(p.getCreateUserId());
                if (agentId != null) {
                    String iconUrl = agentIconMap.get(agentId);
                    if (iconUrl != null) {
                        p.setAgentIconUrl(iconUrl);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("批量解析代理商套餐图标失败", e);
        }
    }

    private void enrichCategoriesForProducts(List<Product> products, Long userId) {
        if (products == null || products.isEmpty()) {
            return;
        }

        try {
            // 收集所有分类ID
            Set<Long> categoryIds = new HashSet<>();
            for (Product product : products) {
                if (StringUtils.hasText(product.getCategoryList())) {
                    try {
                        // 解析JSON格式的分类列表 [{"id": 69}, {"id": 70}]
                        String categoryListStr = product.getCategoryList();
                        JSONArray jsonArray = JSONUtil.parseArray(categoryListStr);
                        if (jsonArray != null) {
                            for (int i = 0; i < jsonArray.size(); i++) {
                                JSONObject obj = jsonArray.getJSONObject(i);
                                Long id = obj.getLong("id");
                                if (id != null) {
                                    categoryIds.add(id);
                                }
                            }
                        }
                    } catch (Exception e) {
                        log.error("解析分类列表失败: {}", product.getCategoryList(), e);
                    }
                }
            }

            // 批量查询分类信息
            Map<Long, String> categoryMap = new HashMap<>();
            if (!categoryIds.isEmpty()) {
                List<Map<String, Object>> categories = productCategoryMapper.selectByIds(new ArrayList<>(categoryIds));
                for (Map<String, Object> category : categories) {
                    Object idObj = category.get("id");
                    Object nameObj = category.get("category_name");
                    if (idObj != null && nameObj != null) {
                        try {
                            categoryMap.put(Long.valueOf(idObj.toString()), nameObj.toString());
                        } catch (Exception e) {
                            log.warn("分类信息处理失败: {}", idObj);
                        }
                    }
                }
            }

            // 设置到商品中
            for (Product product : products) {
                if (StringUtils.hasText(product.getCategoryList())) {
                    try {
                        String categoryListStr = product.getCategoryList();
                        JSONArray jsonArray = JSONUtil.parseArray(categoryListStr);
                        if (jsonArray != null) {
                            List<Map<String, Object>> categories = new ArrayList<>();
                            List<String> categoryNames = new ArrayList<>();

                            for (int i = 0; i < jsonArray.size(); i++) {
                                JSONObject obj = jsonArray.getJSONObject(i);
                                Long id = obj.getLong("id");
                                if (id != null && categoryMap.containsKey(id)) {
                                    Map<String, Object> category = new HashMap<>();
                                    category.put("id", id);
                                    category.put("name", categoryMap.get(id));
                                    categories.add(category);
                                    categoryNames.add(categoryMap.get(id));
                                }
                            }

                            // 添加到商品对象
                            product.setCategories(categories);
                            if (!categoryNames.isEmpty()) {
                                product.setCategoryNames(String.join(", ", categoryNames));
                            }
                        }
                    } catch (Exception e) {
                        log.error("设置分类信息失败", e);
                    }
                }
            }

        } catch (Exception e) {
            log.error("处理分类信息失败", e);
        }
    }
    @Override
    @Transactional
    @Caching(
            evict = {
                    @CacheEvict(value = "userStatistics", key = "#userId"),
                    @CacheEvict(value = "userDynamicStats", key = "#userId")
            }
    )
    public Long addProduct(ProductRequest request, Long userId) {
        if (request != null && Integer.valueOf(2).equals(request.getSourceType())) featureEntries.requireEnabled("oneClickTransfer");
        try {
            SingleTransferMediaPolicy.ValidatedMedia referenceMedia = prepareSingleTransferMedia(request, userId, null);
            // 参数校验
            validateProductRequest(request, userId, referenceMedia != null);

            // 云空间余量校验：仅当本次发布会引入素材时才校验。
            // 纯文案商品不写素材、不新增云空间占用（素材在上传时已由
            // SysDocServiceImpl#createLocalImageDoc 记账并校验），
            // 不能因云空间超额就发不出文字商品。
            if (willOccupyStorage(request, referenceMedia) && !userStorageService.checkStorageQuota(userId, 1)) {
                throw new BusinessException(ErrorCode.STORAGE_QUOTA_EXCEEDED);
            }

            // 内容安全检测（微信小程序审核要求）
            String openid = getUserOpenid(userId);
            wxContentSecurityService.checkProductContent(request.getName(), request.getDescription(), openid);

            // 构建商品实体
            Product product = buildProductFromRequest(request, userId);
            // 【2026-10-30 合并冲突解决｜兼容双方】转存引用（9.10websock）与视频/主图修复（genter）都要保留：
            // - referenceMedia != null：本次是「引用/转存其它商品的媒体」，媒体整体取自被引用商品；
            // - 否则：按请求里的 docId 反解 URL 补齐 image_list / detail_list / main_image（2026-10-29 一键转存修复），
            //   不补则这三列落库为 NULL，列表/详情/ES 文档全都没图。
            if (referenceMedia != null) {
                referenceMedia.applyTo(product);
            } else {
                syncCreatedMedia(product, request);
            }
            // 【2026-10-29】主图优先指向图片：图库「视频 + 图片」混排时避免主图落到视频（纯内存，无 IO）
            com.example.ht.util.ProductMediaSupport.preferImageMain(product);
            if (product.getSourceType() == null) {
                // 修正：原先兜底写 0，而 0 在统计口径里是「URL 采集」，导致手动发布的商品
                // 在「ES同步统计」页被标成「采集」（客户反馈第 9 条）。
                // 现改为 5 =「手动发布」，与采集（0）彻底区分。
                product.setSourceType(SOURCE_TYPE_MANUAL_PUBLISH);
            }
            product.setStatus(1); // 设置为草稿状态   直接发布
            product.setCreateTime(LocalDateTime.now());
            product.setUpdateTime(LocalDateTime.now());

            // 处理规格信息
            processSpecifications(product, request);

            // 保存商品
            productMapper.insert(product);
            if (request.getSearchCode() != null) feedbackSearchData.bindCode(product.getId(), userId, request.getSearchCode());
            new com.example.ht.product.service.ProductVisibilityAccess(productMapper).saveViewers(product, request.getViewerUserIds());
            unpublishScheduler.savePublic(product.getId(), userId, request.getUpdatePublicSchedule(), request.getPublicAt(), product.getViewer());
            if (Boolean.TRUE.equals(request.getUpdateUnpublishSchedule())) unpublishScheduler.save(product.getId(), userId, request.getUpdateUnpublishSchedule(), request.getUnpublishAt());
            // 同步商品来源用户映射（供应商追溯数据源，来源用户ID存于映射表）
            syncSourceUserMapping(product, request.getSourceUserId() == null
                    ? null : request.getSourceUserId());
            productDeliveryTemplateBindingRepository.save(product.getId(), request.getDeliveryTemplateId());
            // 使用公共方法构建规格请求
            ProductSpecRequest specRequest = buildProductSpecRequest(product.getId(), request.getSpecDetailList());
            productSpecService.saveProductSpecs(specRequest);
            rebuildProductDocIndexAfterCommit(product);
            // 新商品列表可见性：店铺列表缓存（60s TTL，纯过期不主动失效）必须主动失效，
            // 同时立即写 ES 文档，否则重新进店首屏会命中旧缓存/等待 Canal 异步同步，
            // 表现为"刚发布的商品重新登录后不见了，刷新一下才出来"。
            evictShopProductListCache(userId);
            syncProductToEsAfterCommit(product.getId());
            // 【2026-10-29 新增】视频封面在事务提交后异步补（详见方法注释）
            scheduleVideoCoverAfterCommit(product.getId(), userId);
            eventPublisher.publishEvent(new ProductCreatedEvent(product.getId(), userId));
            publishShopStatChange(userId, product.getId(), 1L, 1L, true);
            log.info("商品添加成功，ID: {}, 用户ID: {}", product.getId(), userId);
            return product.getId();

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("商品添加失败", e);
            throw new BusinessException(ErrorCode.ERROR.code(), "商品添加失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional
    @Caching(
            evict = {
                    @CacheEvict(value = "userStatistics", key = "#userId"),
                    @CacheEvict(value = "userDynamicStats", key = "#userId")
            }
    )
    public boolean updateProduct(Long id, ProductRequest request, Long userId) {
        try {
            // 检查商品是否存在且属于当前用户
            Product existingProduct = productMapper.selectById(id);
            if (existingProduct == null) {
                throw new BusinessException(ErrorCode.PRODUCT_NOT_FOUND);
            }
            if (!existingProduct.getCreateUserId().equals(userId)) {
                throw new BusinessException(ErrorCode.PRODUCT_NOT_BELONG_TO_USER);
            }

            // 参数校验
            SingleTransferMediaPolicy.ValidatedMedia referenceMedia = prepareSingleTransferMedia(request, userId, existingProduct);
            validateProductRequest(request, userId, referenceMedia != null);

            // 内容安全检测（微信小程序审核要求）
            String openid = getUserOpenid(userId);
            wxContentSecurityService.checkProductContent(request.getName(), request.getDescription(), openid);

            // 更新商品信息
            Product product = buildProductFromRequest(request, userId);
            // 【2026-10-30 合并冲突解决｜兼容双方】同上：转存引用优先，否则按请求 docId 同步媒体；
            // 之后仍执行 2026-10-29 的主图纠正与视频封面兜底（抽帧放事务提交后，见 scheduleVideoCoverAfterCommit）。
            if (referenceMedia != null) {
                referenceMedia.applyTo(product);
            } else {
                syncEditedMedia(product, request);
            }
            // 【2026-10-29】主图优先指向图片（纯内存，无 IO）
            com.example.ht.util.ProductMediaSupport.preferImageMain(product);
            // 【2026-10-29】编辑同样要兜底「主图不得指向视频 / 纯视频商品补封面」，
            // 但抽帧是进程 + 文件 IO，必须在事务提交后做（否则事务被拉长 → 回滚报 Connection is closed），
            // 见下方 scheduleVideoCoverAfterCommit。例外：本次请求显式清空了图库（imageDocIds 传空数组）时跳过。
            boolean mediaCleared = request.getImageDocIds() != null && request.getImageDocIds().isEmpty();
            product.setId(id);
            product.setUpdateTime(LocalDateTime.now());
            // 若发布时间(createTime)不在今天，编辑时同步刷新为当前时间（等同重新发布：列表按updateTime排序顶到前面，"几天前"也显示今天）
            LocalDateTime existingCreateTime = existingProduct.getCreateTime();
            if (existingCreateTime == null || !existingCreateTime.toLocalDate().equals(LocalDate.now())) {
                product.setCreateTime(LocalDateTime.now());
            }
            if (request.getViewer() == null) product.setViewer(com.example.ht.product.util.ProductVisibility.normalize(existingProduct.getViewer()));
            product.setStatus(existingProduct.getStatus()); // 保持原有状态

            // 处理规格信息
            processSpecifications(product, request);

            // 比对 auto_update_config 相关字段，如有变化则重置所有自动更新配置为 false
            checkAndResetAutoUpdateConfig(existingProduct, product);

            // 更新商品
            // NOT_NULL 策略会跳过 null，清空图片时需显式清除封面文档 ID。
            boolean clearMainDoc = referenceMedia != null ? referenceMedia.getMainImageDocId() == null
                    : request.getImageDocIds() != null && request.getImageDocIds().isEmpty();
            int result = clearMainDoc
                    ? productMapper.update(product, new LambdaUpdateWrapper<Product>()
                            .eq(Product::getId, id).set(Product::getMainImageDocId, null))
                    : productMapper.updateById(product);

            if (result <= 0) {
                throw new BusinessException(ErrorCode.PRODUCT_UPDATE_FAILED);
            }
            if (request.getSearchCode() != null) feedbackSearchData.bindCode(product.getId(), userId, request.getSearchCode());
            new com.example.ht.product.service.ProductVisibilityAccess(productMapper).saveViewers(product, request.getViewerUserIds());
            unpublishScheduler.savePublic(id, userId, request.getUpdatePublicSchedule(), request.getPublicAt(), product.getViewer());
            productDeliveryTemplateBindingRepository.save(id, request.getDeliveryTemplateId());
            if (Boolean.TRUE.equals(request.getUpdateUnpublishSchedule())) unpublishScheduler.save(id, userId, request.getUpdateUnpublishSchedule(), request.getUnpublishAt());

            // 使用公共方法构建规格请求
            ProductSpecRequest specRequest = buildProductSpecRequest(id, request.getSpecDetailList());
            productSpecService.saveProductSpecs(specRequest);

            Product saved = productMapper.selectById(id);
            // 同步商品来源用户映射（供应商追溯数据源，来源用户ID存于映射表）
            if (saved != null) {
                syncSourceUserMapping(saved, request.getSourceUserId() == null
                        ? null : request.getSourceUserId());
            }
            rebuildProductDocIndexAfterCommit(saved);
            // 编辑会改 update_time（列表排序依据）与展示内容，列表缓存与 ES 文档都要同步刷新
            evictShopProductListCache(userId);
            syncProductToEsAfterCommit(id);
            // 【2026-10-29 新增】视频封面在事务提交后异步补（详见 scheduleVideoCoverAfterCommit）；
            // 本次显式清空图库（mediaCleared）时不补，避免把旧主图写回来。
            if (!mediaCleared) {
                scheduleVideoCoverAfterCommit(id, userId);
            }
            eventPublisher.publishEvent(new ProductUpdatedEvent(id, userId));
            publishShopStatChange(userId, id, 0L, 0L,
                    saved != null && Integer.valueOf(1).equals(saved.getStatus()));
            cartCacheService.evictCartsByProductId(id);

            log.info("商品更新成功，ID: {}, 用户ID: {}", id, userId);
            return true;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("商品更新失败", e);
            throw new BusinessException(ErrorCode.PRODUCT_UPDATE_FAILED.code(), "商品更新失败: " + e.getMessage());
        }
    }
    private SingleTransferMediaPolicy.ValidatedMedia prepareSingleTransferMedia(ProductRequest request, Long userId, Product existing) {
        // 请求级策略复用已有协作者，不改变服务构造器与普通发布契约。
        return new SingleTransferMediaPolicy(productMapper, productSpecMapper, userMapper, sysDocService, systemConfigService)
                .prepare(request, userId, existing);
    }

    /**
     * 本次发布是否会新增云空间占用：任一素材字段非空即视为占用。
     * 纯文案商品（无主图、无图片、无详情图、无转存媒体）不写素材、不占云空间，无需配额校验；
     * 带素材时沿用原有的「余量必须为正」校验，行为不变。
     */
    private boolean willOccupyStorage(ProductRequest request, SingleTransferMediaPolicy.ValidatedMedia referenceMedia) {
        if (referenceMedia != null) {
            return true;
        }
        if (request.getMainImageDocId() != null) {
            return true;
        }
        if (request.getImageDocIds() != null && !request.getImageDocIds().isEmpty()) {
            return true;
        }
        return request.getDetailDocIds() != null && !request.getDetailDocIds().isEmpty();
    }
    /** 编辑时将完整文档 ID 与图片地址一起保存，避免搬家/转存旧地址残留。 */
    private void syncEditedMedia(Product product, ProductRequest request) {
        List<Long> imageIds = request.getImageDocIds();
        List<Long> detailIds = request.getDetailDocIds();
        List<String> imageUrls = imageIds == null ? null : resolveEditedMediaUrls(imageIds);
        List<String> detailUrls = detailIds == null ? null : resolveEditedMediaUrls(detailIds);
        if (imageIds != null) {
            product.setImageDocIds(JSONUtil.toJsonStr(imageIds));
            product.setImageList(JSONUtil.toJsonStr(imageUrls));
            if (imageIds.isEmpty()) {
                product.setMainImageDocId(null);
                product.setMainImage("");
            } else {
                Long coverId = request.getMainImageDocId() == null
                        ? imageIds.get(0) : request.getMainImageDocId();
                int coverIndex = imageIds.indexOf(coverId);
                if (coverIndex < 0) {
                    throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "主图必须属于商品图片列表");
                }
                product.setMainImageDocId(coverId);
                product.setMainImage(imageUrls.get(coverIndex));
            }
        }
        if (detailIds != null) {
            product.setDetailDocIds(JSONUtil.toJsonStr(detailIds));
            product.setDetailList(JSONUtil.toJsonStr(detailUrls));
        }
    }

    private List<String> resolveEditedMediaUrls(List<Long> ids) {
        List<String> urls = new ArrayList<>(ids.size());
        if (ids.isEmpty()) return urls;
        Map<Long, String> urlMap = sysDocService.resolveAccessUrlByIds(ids);
        for (Long docId : ids) {
            String url = docId == null || docId <= 0 || urlMap == null ? null : urlMap.get(docId);
            if (!StringUtils.hasText(url)) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "商品图片不存在或无法访问，请重新上传");
            }
            urls.add(url);
        }
        return urls;
    }

    // 提取的公共方法
    private ProductSpecRequest buildProductSpecRequest(Long productId, List<ProductRequest.SpecDetailInfo> specDetailList) {
        ProductSpecRequest specRequest = new ProductSpecRequest();
        specRequest.setProductId(productId);

        if (specDetailList == null || specDetailList.isEmpty()) {
            specRequest.setSpecs(new ArrayList<>());
            return specRequest;
        }

        List<ProductSpecRequest.ProductSpecItem> specItems = new ArrayList<>();
        for (ProductRequest.SpecDetailInfo specDetail : specDetailList) {
            ProductSpecRequest.ProductSpecItem item = new ProductSpecRequest.ProductSpecItem();
            item.setSpecName(specDetail.getSpecName());
            item.setSpecValue(specDetail.getSpecValue());
            item.setSubSpecName(specDetail.getSubSpecName());
            item.setSubSpecValue(specDetail.getSubSpecValue());

            // 规格价格也支持范围
            item.setPrice(specDetail.getPrice() != null ? specDetail.getPrice() : null);
            item.setPrice1(specDetail.getPrice1() != null ? specDetail.getPrice1() : null);
            item.setPrice2(specDetail.getPrice2() != null ? specDetail.getPrice2() : null);
            item.setPrice3(specDetail.getPrice3() != null ? specDetail.getPrice3() : null);
            item.setPrice4(specDetail.getPrice4() != null ? specDetail.getPrice4() : null);

            item.setStock(specDetail.getStock());
            item.setWeight(specDetail.getWeight());

            // 处理图片列表
            if (specDetail.getImage() != null) {
                item.setImage(JSONUtil.toJsonStr(specDetail.getImage()));
            } else {
                item.setImage("[]");
            }

            specItems.add(item);
        }
        specRequest.setSpecs(specItems);

        return specRequest;
    }

    /**
     * 处理商品规格信息
     */
    private void processSpecifications(Product product, ProductRequest request) {
        // 处理规格列表
        if (request.getSpecList() != null) {
            product.setSpecList(JSONUtil.toJsonStr(request.getSpecList()));
        }

        // 处理规格详情列表
        if (request.getSpecDetailList() != null && !request.getSpecDetailList().isEmpty()) {
            product.setSpecDetailList(JSONUtil.toJsonStr(request.getSpecDetailList()));

            // 自动计算总库存和重量（取第一个规格的值或加权平均）
            calculateProductInventoryAndWeight(product, request.getSpecDetailList());
        }
    }

    /**
     * 根据规格详情计算商品的总库存和重量。
     * 规格库存均为 null 时视为未维护库存，写入 null（勿写成 0，否则前端会显示无货并禁用购买）。
     */
    private void calculateProductInventoryAndWeight(Product product, List<ProductRequest.SpecDetailInfo> specDetails) {
        if (specDetails == null || specDetails.isEmpty()) {
            return;
        }

        boolean anyStockDefined = false;
        int totalStock = 0;
        for (ProductRequest.SpecDetailInfo detail : specDetails) {
            if (detail == null || detail.getStock() == null) {
                continue;
            }
            anyStockDefined = true;
            totalStock += Math.max(0, detail.getStock());
        }
        product.setInventory(anyStockDefined ? totalStock : null);

        // 计算平均重量（取第一个规格的重量或加权平均）
        if (specDetails.get(0).getWeight() != null) {
            product.setWeight(specDetails.get(0).getWeight());
        }

        // 如果商品没有设置价格，取第一个规格的价格
        if (product.getPrice() == null && !specDetails.isEmpty()) {
            ProductRequest.SpecDetailInfo firstSpec = specDetails.get(0);
            if (firstSpec.getPrice() != null) {
                product.setPrice(firstSpec.getPrice().toString());
            }
            if (firstSpec.getPrice1() != null) {
                product.setPrice1(firstSpec.getPrice1().toString());
            }
            if (firstSpec.getPrice2() != null) {
                product.setPrice2(firstSpec.getPrice2().toString());
            }
            if (firstSpec.getPrice3() != null) {
                product.setPrice3(firstSpec.getPrice3().toString());
            }
            if (firstSpec.getPrice4() != null) {
                product.setPrice4(firstSpec.getPrice4().toString());
            }

            // 同时计算数值价格用于排序
            product.setPriceNum(calculateNumericPrice(firstSpec.getPrice().toString()));
            product.setPrice1Num(calculateNumericPrice(firstSpec.getPrice1().toString()));
            product.setPrice2Num(calculateNumericPrice(firstSpec.getPrice2().toString()));
            product.setPrice3Num(calculateNumericPrice(firstSpec.getPrice3().toString()));
            product.setPrice4Num(calculateNumericPrice(firstSpec.getPrice4().toString()));
        }
    }

    @Override
    @Transactional
    @Caching(
            evict = {
                    @CacheEvict(value = "userStatistics", key = "#userId"),
                    @CacheEvict(value = "userDynamicStats", key = "#userId")
            }
    )
    public boolean deleteProduct(Long id, Long userId) {
        try {
            // 检查商品是否存在且属于当前用户
            Product product = productMapper.selectById(id);
            if (product == null) {
                throw new BusinessException(ErrorCode.PRODUCT_NOT_FOUND);
            }
            if (!product.getCreateUserId().equals(userId)) {
                throw new BusinessException(ErrorCode.PRODUCT_NOT_BELONG_TO_USER);
            }

            // 逻辑删除商品
            int result = productMapper.deleteById(id);

            if (result <= 0) {
                throw new BusinessException(ErrorCode.PRODUCT_DELETE_FAILED);
            }
            productDeliveryTemplateBindingRepository.deleteByProductId(id);
            // 删除商品来源用户映射（供应商追溯数据源）
            deleteSourceUserMapping(id);
            productDocIndexService.updateStatusByProductId(id, 2);
            publishShopStatChange(userId, id, -1L,
                    Integer.valueOf(1).equals(product.getStatus()) ? -1L : 0L, false);

            evictShopProductListCache(userId);
            cartCacheService.evictCartsByProductId(id);

            // MySQL 逻辑删除提交成功后立即物理删除 ES 文档；Canal 继续作为异步兜底。
            deleteProductFromEsAfterCommit(id);

            log.info("商品删除成功，ID: {}, 用户ID: {}", id, userId);
            return true;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("商品删除失败", e);
            throw new BusinessException(ErrorCode.PRODUCT_DELETE_FAILED.code(), "商品删除失败: " + e.getMessage());
        }
    }

    private void deleteProductFromEsAfterCommit(Long productId) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    productEsService.deleteProduct(productId);
                }
            });
            return;
        }

        // 非事务调用时直接执行，避免遗漏 ES 清理。
        productEsService.deleteProduct(productId);
    }

    private void deleteProductsFromEsAfterCommit(List<Long> productIds) {
        if (CollUtil.isEmpty(productIds)) {
            return;
        }
        List<Long> ids = productIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        if (ids.isEmpty()) {
            return;
        }

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    productEsService.deleteProducts(ids);
                }
            });
            return;
        }

        // 当前批量入口按批次执行，非事务调用时在 MySQL 更新成功后立即清理 ES。
        productEsService.deleteProducts(ids);
    }

    @Override
    public Product getProductById(Long id) {
        Product product = productMapper.selectById(id);

        if (product != null) {
            // ✅ 生产级修复: 从product_spec表加载真实规格数据
            try {
                List<ProductSpec> productSpecs = productSpecMapper.selectByProductId(id);

                if (productSpecs != null && !productSpecs.isEmpty()) {
                    // 转换为前端期望的JSON格式
                    List<SpecDetailInfo> specDetailList = productSpecs.stream()
                            .map(spec -> {
                                SpecDetailInfo info = new SpecDetailInfo();
                                info.setSpecValue(spec.getSpecValue());
                                info.setSubSpecValue(spec.getSubSpecValue());
                                info.setPrice(spec.getPrice());
                                info.setStock(spec.getStock());
                                info.setWeight(spec.getWeight());
                                info.setPrice1(spec.getPrice1());
                                info.setPrice2(spec.getPrice2());
                                info.setPrice3(spec.getPrice3());
                                info.setPrice4(spec.getPrice4());

                                // 处理图片字段 (JSON字符串转数组)
                                if (spec.getImage() != null && !spec.getImage().isEmpty()) {
                                    try {
                                        List<String> images = JSONUtil.toList(spec.getImage(), String.class);
                                        info.setImage(images);
                                    } catch (Exception e) {
                                        log.warn("[商品查询] 规格图片JSON解析失败: {}", spec.getImage());
                                        info.setImage(new ArrayList<>());
                                    }
                                } else {
                                    info.setImage(new ArrayList<>());
                                }

                                return info;
                            })
                            .collect(Collectors.toList());

                    // 设置为JSON字符串
                    product.setSpecDetailList(JSONUtil.toJsonStr(specDetailList));
                    log.info("[商品查询] 从product_spec表加载了{}条规格数据", productSpecs.size());

                }
                // else if (product.getSpecDetailList() == null || product.getSpecDetailList().isEmpty()) {
                //     // 降级策略: 如果product_spec表无数据且主表也无数据，生成默认规格
                //     log.warn("[商品查询] 商品ID: {} 在product_spec表和主表都无规格数据，生成默认规格", id);

                //     String defaultSpecDetailList = String.format(
                //         "[{\"specValue\":\"默认\",\"subSpecValue\":\"默认\",\"price\":%s,\"stock\":%d,\"image\":[]}]",
                //         product.getPrice() != null ? product.getPrice() : 0,
                //         product.getInventory() != null ? product.getInventory() : 999
                //     );

                //     product.setSpecDetailList(defaultSpecDetailList);
                //     log.info("[商品查询] 已为商品ID: {} 生成默认 specDetailList", id);
                // }
                // 如果主表已有specDetailList数据，直接使用，不覆盖

            } catch (Exception e) {
                log.error("[商品查询] 加载商品规格失败，商品ID: {}", id, e);
                // 降级: 保持原有specDetailList或生成默认
                // if (product.getSpecDetailList() == null || product.getSpecDetailList().isEmpty()) {
                //     String defaultSpecDetailList = String.format(
                //         "[{\"specValue\":\"默认\",\"subSpecValue\":\"默认\",\"price\":%s,\"stock\":%d,\"image\":[]}]",
                //         product.getPrice() != null ? product.getPrice() : 0,
                //         product.getInventory() != null ? product.getInventory() : 999
                //     );
                //     product.setSpecDetailList(defaultSpecDetailList);
                // }
            }
        }

        applyDocImagesToProduct(product);
        product.setDeliveryTemplateId(productDeliveryTemplateBindingRepository.findTemplateId(product.getId()));
        product.setSearchCode(feedbackSearchData.codeFor(id));
        return product;
    }

    @Override
    public ProductDetailDTO getProductDetailById(Long id) {
        Product product = getProductById(id);
        if (product == null) {
            return null;
        }

        // 异步更新最后浏览时间（不影响主流程）
        try {
            baseMapper.update(null, new LambdaUpdateWrapper<Product>()
                    .eq(Product::getId, id)
                    .set(Product::getLastViewTime, java.time.LocalDateTime.now()));
        } catch (Exception e) {
            log.warn("更新商品浏览时间失败: productId={}", id, e);
        }

        ProductDetailDTO dto = new ProductDetailDTO();
        dto.setId(product.getId());
        dto.setName(product.getName());
        dto.setDescription(product.getDescription());
        dto.setViewer(product.getViewer());
        dto.setBarcode(product.getBarcode());
        dto.setProductCode(product.getProductCode());
        dto.setSearchCode(product.getSearchCode());
        dto.setDeliveryMethod(product.getDeliveryMethod());
        dto.setFixedPrice(product.getFixedPrice());
        dto.setDeliveryTemplateId(product.getDeliveryTemplateId());
        dto.setMainImageDocId(product.getMainImageDocId());
        dto.setImageDocIds(parseNullableDocIds(product.getImageDocIds()));
        dto.setDetailDocIds(parseNullableDocIds(product.getDetailDocIds()));
        List<String> imageList = parseJsonList(product.getImageList(), String.class);
        if (imageList.isEmpty()) {
            imageList = resolveDocIdListToUrls(parseLongList(product.getImageDocIds()));
        }
        dto.setImageList(imageList);

        List<String> detailList = parseJsonList(product.getDetailList(), String.class);
        if (detailList.isEmpty()) {
            detailList = resolveDocIdListToUrls(parseLongList(product.getDetailDocIds()));
        }
        dto.setDetailList(detailList);
        dto.setCategoryList(JsonUtils.safeParseToListMap(product.getCategoryList()));
        dto.setSourceList(JsonUtils.safeParseToListMap(product.getSourceList()));

        dto.setPrice(buildPriceInfo(product.getPrice(), product.getPriceType(), product.getPriceUsers()));
        dto.setPrice1(buildPriceInfo(product.getPrice1(), product.getPrice1Type(), product.getPrice1Users()));
        dto.setPrice2(buildPriceInfo(product.getPrice2(), product.getPrice2Type(), product.getPrice2Users()));
        dto.setPrice3(buildPriceInfo(product.getPrice3(), product.getPrice3Type(), product.getPrice3Users()));
        dto.setPrice4(buildPriceInfo(product.getPrice4(), product.getPrice4Type(), product.getPrice4Users()));

        dto.setPriceRangeType(product.getPriceRangeType());
        dto.setPriceRule(product.getPriceRule());
        dto.setPriceMarkupType(product.getPriceMarkupType());
        dto.setPriceMarkupFixed(product.getPriceMarkupFixed());
        dto.setPriceMarkupRatio(product.getPriceMarkupRatio());

        dto.setHideDescPrice(product.getHideDescPrice());
        dto.setAutoFillPrice(product.getAutoFillPrice());
        dto.setHideContact(product.getHideContact());
        dto.setInventory(product.getInventory());
        dto.setWeight(product.getWeight());
        dto.setRemark(buildRemarkInfo(product));

        dto.setSpecList(parseJsonList(product.getSpecList(), ProductRequest.SpecInfo.class));
        dto.setSpecDetailList(parseJsonList(product.getSpecDetailList(), ProductRequest.SpecDetailInfo.class));

        dto.setStatus(product.getStatus());
        dto.setCreateUserId(product.getCreateUserId());
        // 来源用户ID已迁移至 sys_product_source_user 映射表，从映射表查询填充
        ProductSourceUser sourceUserMapping = productSourceUserMapper.selectOne(
                new LambdaQueryWrapper<ProductSourceUser>()
                        .eq(ProductSourceUser::getProductId, product.getId())
                        .last("LIMIT 1"));
        dto.setSourceUserId(sourceUserMapping != null && sourceUserMapping.getSourceUserId() != null
                ? String.valueOf(sourceUserMapping.getSourceUserId()) : null);
        dto.setCreateTime(product.getCreateTime());
        dto.setUpdateTime(product.getUpdateTime());
        fillShippingSummary(dto, product);
        return dto;
    }

    /**
     * 填充商品详情页运费文案与不配送地区提示（关联运费模板）
     */
    private void fillShippingSummary(ProductDetailDTO dto, Product product) {
        ShippingSummary summary = resolveShippingSummary(product);
        dto.setDeliveryTemplateId(summary.deliveryTemplateId);
        dto.setNotDeliveryAreas(summary.notDeliveryAreas);
        dto.setNotDeliveryTip(summary.notDeliveryTip);
        dto.setShippingFeeText(summary.shippingFeeText);
    }

    /** 给 /product/{id} 实体补运费摘要，供详情页提前展示 */
    public void fillShippingSummaryOnProduct(Product product) {
        if (product == null) {
            return;
        }
        ShippingSummary summary = resolveShippingSummary(product);
        product.setShippingFeeText(summary.shippingFeeText);
        product.setNotDeliveryTip(summary.notDeliveryTip);
    }

    private ShippingSummary resolveShippingSummary(Product product) {
        ShippingSummary summary = new ShippingSummary();
        try {
            Long sellerId = product.getCreateUserId();
            if (sellerId == null) {
                summary.shippingFeeText = "运费以结算页为准";
                return summary;
            }
            DeliveryTemplate template = null;
            Long bindTemplateId = product.getDeliveryTemplateId();
            if (bindTemplateId != null) {
                template = deliveryTemplateService.getTemplateWithAreas(sellerId, bindTemplateId);
            }
            if (template == null) {
                DeliveryTemplate def = deliveryTemplateService.getSellerDefaultTemplate(sellerId);
                if (def != null) {
                    template = deliveryTemplateService.getTemplateWithAreas(sellerId, def.getId());
                }
            }
            if (template == null) {
                summary.shippingFeeText = "包邮";
                return summary;
            }
            summary.deliveryTemplateId = template.getId();
            summary.notDeliveryAreas = template.getNotDeliveryAreas();
            summary.notDeliveryTip = formatNotDeliveryTip(template.getNotDeliveryAreas());

            List<ShippingArea> areas = template.getShippingAreas();
            ShippingArea nationwide = null;
            if (areas != null && !areas.isEmpty()) {
                for (ShippingArea a : areas) {
                    if (a == null) continue;
                    if (a.getProvinces() == null || a.getProvinces().trim().isEmpty()
                            || "[]".equals(a.getProvinces().trim())
                            || (a.getName() == null || a.getName().trim().isEmpty())) {
                        nationwide = a;
                        break;
                    }
                }
                if (nationwide == null) {
                    nationwide = areas.get(0);
                }
            }
            summary.shippingFeeText = buildShippingFeeText(nationwide, template);
        } catch (Exception e) {
            log.warn("填充商品运费摘要失败 productId={}", product.getId(), e);
            summary.shippingFeeText = "运费以结算页为准";
        }
        return summary;
    }

    private static class ShippingSummary {
        Long deliveryTemplateId;
        String notDeliveryAreas;
        String notDeliveryTip;
        String shippingFeeText;
    }

    private String buildShippingFeeText(ShippingArea area, DeliveryTemplate template) {
        String type = area != null && area.getType() != null ? area.getType() : template.getType();
        if (type == null) type = "fixed";
        switch (type) {
            case "free":
                return "包邮";
            case "fixed": {
                BigDecimal price = area != null && area.getFixedPrice() != null
                        ? area.getFixedPrice()
                        : template.getFixedPrice();
                if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) {
                    return "包邮";
                }
                return "运费¥" + price.stripTrailingZeros().toPlainString();
            }
            case "byQuantity":
            case "piece":
                return "运费按件数计算";
            case "byWeight":
                return "运费按重量计算";
            default:
                return "运费以结算页为准";
        }
    }

    private String formatNotDeliveryTip(String notDeliveryAreasJson) {
        if (notDeliveryAreasJson == null || notDeliveryAreasJson.trim().isEmpty()) {
            return "";
        }
        try {
            JSONArray arr = JSONUtil.parseArray(notDeliveryAreasJson);
            if (arr == null || arr.isEmpty()) {
                return "";
            }
            List<String> areas = arr.toList(String.class);
            if (areas == null || areas.isEmpty()) {
                return "";
            }
            if (areas.size() > 4) {
                return "不配送：" + String.join("、", areas.subList(0, 4)) + "等";
            }
            return "不配送：" + String.join("、", areas);
        } catch (Exception e) {
            return "";
        }
    }

    private ProductRequest.PriceInfo buildPriceInfo(String price, Integer type, String usersJson) {
        ProductRequest.PriceInfo info = new ProductRequest.PriceInfo();
        info.setPrice(price);
        info.setType(type);
        info.setUsers(parseLongList(usersJson));
        return info;
    }

    private ProductRequest.RemarkInfo buildRemarkInfo(Product product) {
        ProductRequest.RemarkInfo info = new ProductRequest.RemarkInfo();
        info.setRemark(product.getRemark());
        info.setInventory(product.getInventory());
        info.setWeight(product.getWeight());
        info.setType(product.getRemarkType());
        info.setUsers(parseLongList(product.getRemarkUsers()));
        return info;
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

    /** 媒体ID按位置返回，null代表原URL引用，不能像普通ID集合一样过滤。 */
    private List<Long> parseNullableDocIds(String json) {
        List<Long> ids = new ArrayList<>();
        if (!StringUtils.hasText(json)) return ids;
        try {
            JSONArray values = JSONUtil.parseArray(json);
            for (int index = 0; index < values.size(); index++) ids.add(values.getLong(index));
        } catch (RuntimeException ignored) { ids.clear(); }
        return ids;
    }

    private <T> List<T> parseJsonList(String json, Class<T> clazz) {
        if (!StringUtils.hasText(json) || "[]".equals(json.trim())) {
            return new ArrayList<>();
        }
        try {
            return JSONUtil.toList(JSONUtil.parseArray(json), clazz);
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private List<String> resolveDocIdListToUrls(List<Long> docIds) {
        if (docIds == null || docIds.isEmpty()) {
            return new ArrayList<>();
        }
        Map<Long, String> urlMap = sysDocService.resolveAccessUrlByIds(docIds);
        List<String> urls = new ArrayList<>(docIds.size());
        for (Long id : docIds) {
            String url = urlMap.get(id);
            if (StringUtils.hasText(url)) {
                urls.add(url);
            }
        }
        return urls;
    }

    /**
     * 规格详情信息 (内部类，用于JSON序列化)
     */
    @Data
    private static class SpecDetailInfo {
        private String specName;
        private String specValue;
        private String subSpecName;
        private String subSpecValue;
        private BigDecimal price;
        private BigDecimal price1;
        private BigDecimal price2;
        private BigDecimal price3;
        private BigDecimal price4;
        private Integer stock;
        private BigDecimal weight;
        private List<String> image;
    }

    private void attachSpecStocksFromProductSpecOrInventory(List<Product> products) {
        if (products == null || products.isEmpty()) {
            return;
        }

        List<Long> productIds = products.stream()
                .map(Product::getId)
                .filter(id -> id != null)
                .distinct()
                .collect(Collectors.toList());

        if (productIds.isEmpty()) {
            return;
        }

        List<ProductSpec> allSpecs = productSpecMapper.selectByProductIds(productIds);
        if (allSpecs == null) {
            allSpecs = new ArrayList<>();
        }

        final List<ProductSpec> finalAllSpecs = allSpecs;
        final java.util.Map<Long, List<ProductSpec>> specsByProductId = finalAllSpecs.stream()
                .filter(s -> s != null && s.getProductId() != null)
                .collect(Collectors.groupingBy(ProductSpec::getProductId));

        for (Product product : products) {
            if (product == null || product.getId() == null) {
                continue;
            }

            List<ProductSpec> specs = specsByProductId.get(product.getId());
            if (specs == null || specs.isEmpty()) {
                product.setSpecDetailList(null);
                continue;
            }

            boolean anyStockDefined = false;
            int totalStock = 0;
            List<SpecDetailInfo> specDetailList = new ArrayList<>();
            for (ProductSpec spec : specs) {
                if (spec == null) continue;

                SpecDetailInfo info = new SpecDetailInfo();
                info.setSpecName(spec.getSpecName());
                info.setSpecValue(spec.getSpecValue());
                info.setSubSpecName(spec.getSubSpecName());
                info.setSubSpecValue(spec.getSubSpecValue());
                info.setPrice(spec.getPrice());
                info.setPrice1(spec.getPrice1());
                info.setPrice2(spec.getPrice2());
                info.setPrice3(spec.getPrice3());
                info.setPrice4(spec.getPrice4());
                info.setStock(spec.getStock());
                info.setWeight(spec.getWeight());

                if (spec.getImage() != null && !spec.getImage().isEmpty()) {
                    try {
                        info.setImage(JSONUtil.toList(spec.getImage(), String.class));
                    } catch (Exception e) {
                        info.setImage(new ArrayList<>());
                    }
                } else {
                    info.setImage(new ArrayList<>());
                }

                specDetailList.add(info);

                if (spec.getStock() != null) {
                    anyStockDefined = true;
                    totalStock += Math.max(0, spec.getStock());
                }
            }

            product.setSpecDetailList(JSONUtil.toJsonStr(specDetailList));
            // 规格库存均未设置时保持/置为 null，避免汇总成 0 导致「无货」
            product.setInventory(anyStockDefined ? totalStock : null);
        }
    }
    @Override
    public ProductPageResult getNewProducts(Long shopUserId, Long currentUserId, String keyword, Integer page, Integer size) {
        return getNewProducts(shopUserId, currentUserId, keyword, null, null, null, null, page, size);
    }
    @Override
    public ProductPageResult getNewProducts(Long shopUserId, Long currentUserId, String keyword,
                                            String startTime, String endTime,
                                            String sourceList, String categoryList,
                                            Integer page, Integer size) {
        // 需求11.1-28：不带品牌筛选的调用一律转发到带品牌的 10 参实现，
        // 由它把 brand 归一为 null，SQL 与老版本逐字一致（Mapper 里整个 <if> 跳过）。
        return getNewProducts(shopUserId, currentUserId, keyword, startTime, endTime,
                sourceList, categoryList, null, page, size);
    }

    @Override
    public ProductPageResult getNewProducts(Long shopUserId, Long currentUserId, String keyword,
                                            String startTime, String endTime,
                                            String sourceList, String categoryList,
                                            String brand,
                                            Integer page, Integer size) {
        log.info("[商品查询] 查询上新商品，userId={}, keyword={}, page={}, size={}",
                shopUserId, keyword, page, size);
        LocalDateTime start = null;
        LocalDateTime end = null;
        if (StringUtils.hasText(startTime) && StringUtils.hasText(endTime)) {
            try {
                start = LocalDate.parse(startTime).atStartOfDay();
                end = LocalDate.parse(endTime).atTime(23, 59, 59);
            } catch (Exception e) {
                log.warn("[商品查询] 日期参数解析失败，startTime={}, endTime={}", startTime, endTime, e);
            }
        }
        String finalSourceList = strConcatBrackets(sourceList);
        // 【2026-10 变更】分类筛选改为"展开父分类 + 全部子分类"后再下发：
        // 商品只挂二级分类 id，原样传一级分类 id 会让 JSON 交集恒为空（详见 expandCategoryWithDescendants 说明）。
        // 只传二级分类时展开结果就是它自己，输出格式与 strConcatBrackets 一致，SQL 侧无需改动。
        String finalCategoryList = expandCategoryWithDescendants(categoryList, shopUserId);
        int offset = (page - 1) * size;
        List<String> keywordTokens = splitSearchWords(keyword);
        // 需求11.1-28：品牌名转义后交给 Mapper 的 #{brand}；无品牌时为 null → Mapper 整体跳过该条件
        String brandPattern = LikePatternEscaper.escapeOrNull(brand);
        final LocalDateTime startFinal = start;
        final LocalDateTime endFinal = end;
        List<Long> productIds;
        if (StringUtils.hasText(keyword)) {
            String cacheKey = buildKeywordSearchCacheKey("new", shopUserId, keyword, startTime, endTime, finalSourceList, finalCategoryList, null, brandPattern);
            productIds = searchKeywordIdsWithFallback(
                    cacheKey,
                    offset,
                    size + 1,
                    (queryOffset, querySize) -> productMapper.selectNewProductIdsWithPageFastKeyword(
                            shopUserId, keyword, keywordTokens, startFinal, endFinal, finalSourceList, finalCategoryList, brandPattern, queryOffset, querySize),
                    (queryOffset, querySize) -> productMapper.selectNewProductIdsWithPage(
                            shopUserId, keyword, keywordTokens, startFinal, endFinal, finalSourceList, finalCategoryList, brandPattern, queryOffset, querySize),
                    (queryOffset, querySize) -> productMapper.selectNewProductIdsWithPageDescriptionFallback(
                            shopUserId, keyword, keywordTokens, startFinal, endFinal, finalSourceList, finalCategoryList, brandPattern, queryOffset, querySize)
            );
        } else {
            productIds = productMapper.selectNewProductIdsWithPage(
                    shopUserId, null, keywordTokens, startFinal, endFinal, finalSourceList, finalCategoryList, brandPattern, offset, size + 1);
        }
        if (productIds == null || productIds.isEmpty()) {
            return new ProductPageResult(page, size, 0L, new ArrayList<>());
        }
        boolean hasMore = productIds.size() > size;
        if (hasMore) {
            productIds = new ArrayList<>(productIds.subList(0, size));
        }
        List<Product> products = fetchOrderedProductListByIds(productIds);
        Long total = hasMore ? (long) page * size + 1 : (long) offset + products.size();
        enrichProductsConsolidated(products, currentUserId);
        applyListThumbnailUrls(products, SHOP_LIST_THUMBNAIL_WIDTH);
        return new ProductPageResult(page, size, total, products);
    }

    @Override
    public ProductPageResult getProductsByPrice(Long shopUserId, Long currentUserId, String keyword, Boolean ascending,
                                                Integer page, Integer size) {
        return getProductsByPrice(shopUserId, currentUserId, keyword, ascending, null, null, null, null, page, size);
    }

    @Override
    public ProductPageResult getProductsByPrice(Long shopUserId, Long currentUserId, String keyword, Boolean ascending,
                                                String startTime, String endTime,
                                                String sourceList, String categoryList,
                                                Integer page, Integer size) {
        // 需求11.1-28：不带品牌筛选的调用一律转发到带品牌的 10 参实现，SQL 与老版本逐字一致。
        return getProductsByPrice(shopUserId, currentUserId, keyword, ascending, startTime, endTime,
                sourceList, categoryList, null, page, size);
    }

    @Override
    public ProductPageResult getProductsByPrice(Long shopUserId, Long currentUserId, String keyword, Boolean ascending,
                                                String startTime, String endTime,
                                                String sourceList, String categoryList,
                                                String brand,
                                                Integer page, Integer size) {
        log.info("[商品查询] 按价格查询商品，userId={}, keyword={}, ascending={}, page={}, size={}",
                shopUserId, keyword, ascending, page, size);
        LocalDateTime start = null;
        LocalDateTime end = null;
        if (StringUtils.hasText(startTime) && StringUtils.hasText(endTime)) {
            try {
                start = LocalDate.parse(startTime).atStartOfDay();
                end = LocalDate.parse(endTime).atTime(23, 59, 59);
            } catch (Exception e) {
                log.warn("[商品查询] 日期参数解析失败，startTime={}, endTime={}", startTime, endTime, e);
            }
        }
        String finalSourceList = strConcatBrackets(sourceList);
        // 【2026-10 变更】分类筛选改为"展开父分类 + 全部子分类"后再下发：
        // 商品只挂二级分类 id，原样传一级分类 id 会让 JSON 交集恒为空（详见 expandCategoryWithDescendants 说明）。
        // 只传二级分类时展开结果就是它自己，输出格式与 strConcatBrackets 一致，SQL 侧无需改动。
        String finalCategoryList = expandCategoryWithDescendants(categoryList, shopUserId);
        int offset = (page - 1) * size;
        List<String> keywordTokens = splitSearchWords(keyword);
        // 需求11.1-28：品牌名转义后交给 Mapper 的 #{brand}；无品牌时为 null → Mapper 整体跳过该条件
        String brandPattern = LikePatternEscaper.escapeOrNull(brand);
        final LocalDateTime startFinal = start;
        final LocalDateTime endFinal = end;
        List<Long> productIds;
        if (StringUtils.hasText(keyword)) {
            String cacheKey = buildKeywordSearchCacheKey("price", shopUserId, keyword, startTime, endTime, finalSourceList, finalCategoryList, ascending, brandPattern);
            productIds = searchKeywordIdsWithFallback(
                    cacheKey,
                    offset,
                    size + 1,
                    (queryOffset, querySize) -> productMapper.selectPriceSortedProductIdsWithPageFastKeyword(
                            shopUserId, keyword, keywordTokens, ascending, startFinal, endFinal, finalSourceList, finalCategoryList, brandPattern, queryOffset, querySize),
                    (queryOffset, querySize) -> productMapper.selectPriceSortedProductIdsWithPage(
                            shopUserId, keyword, keywordTokens, ascending, startFinal, endFinal, finalSourceList, finalCategoryList, brandPattern, queryOffset, querySize),
                    (queryOffset, querySize) -> productMapper.selectPriceSortedProductIdsWithPageDescriptionFallback(
                            shopUserId, keyword, keywordTokens, ascending, startFinal, endFinal, finalSourceList, finalCategoryList, brandPattern, queryOffset, querySize)
            );
        } else {
            productIds = productMapper.selectPriceSortedProductIdsWithPage(
                    shopUserId, null, keywordTokens, ascending, startFinal, endFinal, finalSourceList, finalCategoryList, brandPattern, offset, size + 1);
        }
        if (productIds == null || productIds.isEmpty()) {
            return new ProductPageResult(page, size, 0L, new ArrayList<>());
        }
        boolean hasMore = productIds.size() > size;
        if (hasMore) {
            productIds = new ArrayList<>(productIds.subList(0, size));
        }
        List<Product> products = fetchOrderedProductListByIds(productIds);
        Long total = hasMore ? (long) page * size + 1 : (long) offset + products.size();
        enrichProductsConsolidated(products, currentUserId);
        applyListThumbnailUrls(products, SHOP_LIST_THUMBNAIL_WIDTH);
        return new ProductPageResult(page, size, total, products);
    }

    private List<Product> fetchOrderedProductListByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return new ArrayList<>();
        }
        List<Product> products = productMapper.selectProductListByIds(ids);
        Map<Long, Product> productMap = new HashMap<>();
        for (Product product : products) {
            if (product != null && product.getId() != null) {
                productMap.put(product.getId(), product);
            }
        }
        List<Product> orderedProducts = new ArrayList<>(ids.size());
        for (Long id : ids) {
            Product product = productMap.get(id);
            if (product != null) {
                orderedProducts.add(product);
            }
        }
        return orderedProducts;
    }

    private List<Product> fetchOrderedProductLiteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return new ArrayList<>();
        }
        List<Product> products = productMapper.selectProductLiteByIds(ids);
        Map<Long, Product> productMap = new HashMap<>();
        for (Product product : products) {
            if (product != null && product.getId() != null) {
                productMap.put(product.getId(), product);
            }
        }
        List<Product> orderedProducts = new ArrayList<>(ids.size());
        for (Long id : ids) {
            Product product = productMap.get(id);
            if (product != null) {
                orderedProducts.add(product);
            }
        }
        return orderedProducts;
    }

    private void filterHttpReadableProducts(List<Product> products) {
        if (org.springframework.web.context.request.RequestContextHolder.getRequestAttributes() == null) return;
        new com.example.ht.product.service.ProductVisibilityAccess(productMapper).retainReadable(
                products, com.example.ht.security.SecurityUserUtil.currentUserIdOrNull());
    }

    private void applyDocImagesToProducts(List<Product> products, String baseDomain) {
        filterHttpReadableProducts(products);
        if (products == null || products.isEmpty()) {
            return;
        }

        Set<Long> allImageDocIds = products.parallelStream().collect(
                HashSet::new,
                (resultSet, product) -> {
                    Long mainImageDocId = product.getMainImageDocId();
                    if (mainImageDocId != null) {
                        resultSet.add(mainImageDocId);
                    }
                    List<Long> imageDocIds = parseLongList(product.getImageDocIds());
                    if (imageDocIds != null && !imageDocIds.isEmpty()) {
                        resultSet.addAll(imageDocIds);
                    }

                    List<Long> detailDocIds = parseLongList(product.getDetailDocIds());
                    if (detailDocIds != null && !detailDocIds.isEmpty()) {
                        resultSet.addAll(detailDocIds);
                    }
                },
                Set::addAll
        );

        Map<Long, String> urlMap = sysDocService.resolveAccessUrlByIds(allImageDocIds, baseDomain);

        for (Product product : products) {
            Long mainImageDocId = product.getMainImageDocId();
            if (mainImageDocId != null && !hasStoredTransferMain(product)) {
                String url = urlMap.get(mainImageDocId);
                if (StringUtils.hasText(url)) {
                    product.setMainImage(url);
                }
            }

            List<Long> imageDocIds = parseLongList(product.getImageDocIds());
            if (!StringUtils.hasText(product.getImageList())) {
                if (imageDocIds != null && !imageDocIds.isEmpty()) {
                    List<String> urls = new ArrayList<>(imageDocIds.size());
                    for (Long docId : imageDocIds) {
                        String url = urlMap.get(docId);
                        if (StringUtils.hasText(url)) {
                            urls.add(url);
                        }
                    }
                    product.setImageList(JSONUtil.toJsonStr(urls));
                    if (!StringUtils.hasText(product.getMainImage()) && !urls.isEmpty()) {
                        product.setMainImage(urls.get(0));
                    }
                }
            }

            List<Long> detailDocIds = parseLongList(product.getDetailDocIds());
            if (!StringUtils.hasText(product.getDetailList())) {
                if (detailDocIds != null && !detailDocIds.isEmpty()) {
                    List<String> urls = new ArrayList<>(detailDocIds.size());
                    for (Long docId : detailDocIds) {
                        String url = urlMap.get(docId);
                        if (StringUtils.hasText(url)) {
                            urls.add(url);
                        }
                    }
                    product.setDetailList(JSONUtil.toJsonStr(urls));
                }
            }
        }
    }

    /**
     * 为店铺商品列表补充缩略图字段，原图字段保持不变。
     *
     * <p>【2026-10-29 修复｜店铺列表图片全部空白】原来这里会把本地图片改写成
     * {@code /api/files/thumb/{width}/images/...}，页面再去请求缩略图接口。但本地/线上图片
     * 由**图片服务**提供（本地是 isc-imgserver 假 CDN:19999，线上是宝塔静态站点），
     * 只映射了 {@code /api/files/images/}，没有 {@code /thumb/} 路由，于是每个列表项拿到的
     * 都是 404 地址，列表图片整体空白（微信端表现为一片灰格）。</p>
     *
     * <p>现改为：本地存储的图片**直接使用原图地址**（与 {@code imageList} 完全一致，前端
     * 的 {@code buildProductMediaCards} 会因"缩略图源与原图源相同"而回退到原图）；
     * 仅腾讯云 COS 等外部图床继续追加 {@code imageMogr2} 处理参数。</p>
     */
    private void applyListThumbnailUrls(List<Product> products, int width) {
        if (products == null || products.isEmpty()) {
            return;
        }
        for (Product product : products) {
            if (product == null) {
                continue;
            }
            product.setMainImageThumbnail(toListThumbnailUrl(product.getMainImage(), width));

            if (!StringUtils.hasText(product.getImageList())) {
                continue;
            }
            try {
                JSONArray imageArray = JSONUtil.parseArray(product.getImageList());
                List<String> thumbnailUrls = new ArrayList<>(imageArray.size());
                for (int i = 0; i < imageArray.size(); i++) {
                    String imageUrl = imageArray.getStr(i);
                    if (StringUtils.hasText(imageUrl)) {
                        thumbnailUrls.add(toListThumbnailUrl(imageUrl, width));
                    }
                }
                product.setImageListThumbnail(JSONUtil.toJsonStr(thumbnailUrls));
                if (!StringUtils.hasText(product.getMainImageThumbnail()) && !thumbnailUrls.isEmpty()) {
                    product.setMainImageThumbnail(thumbnailUrls.get(0));
                }
            } catch (Exception e) {
                log.debug("生成商品列表缩略图地址失败，productId={}", product.getId(), e);
            }
        }
    }

    /**
     * 生成列表用缩略图地址。
     *
     * @param sourceUrl 原图地址
     * @param width     目标宽度（仅外部图床使用）
     * @return 缩略图地址；本地存储的图片/视频返回原地址
     */
    private String toListThumbnailUrl(String sourceUrl, int width) {
        if (!StringUtils.hasText(sourceUrl)) {
            return sourceUrl;
        }
        String url = sourceUrl.trim();
        String lowerUrl = url.toLowerCase(Locale.ROOT);
        if (isVideoMediaUrl(lowerUrl) || lowerUrl.contains("/files/thumb/")) {
            return url;
        }

        // 【2026-10-29】本地存储的图片（/api/files/images/、/files/images/）不再改写为缩略图接口地址：
        // 图片服务只映射了 /api/files/images/，/thumb/ 路由不存在 → 改写必然 404 → 列表图片空白。
        // 直接返回原图地址，让前端按原图渲染（前端已有"失败回退原图→占位图"的兜底）。
        if (lowerUrl.contains("/api/files/images/") || lowerUrl.contains("/files/images/")) {
            return url;
        }

        if (lowerUrl.contains(".myqcloud.com/") || lowerUrl.contains(".cos.")) {
            String cleanUrl = url.split("\\?", 2)[0];
            return cleanUrl + "?imageMogr2/thumbnail/" + width + "x/format/webp/quality/80";
        }
        return url;
    }

    private boolean isVideoMediaUrl(String url) {
        String cleanUrl = url == null ? "" : url.split("[?#]", 2)[0];
        return cleanUrl.endsWith(".mp4")
                || cleanUrl.endsWith(".mov")
                || cleanUrl.endsWith(".m4v")
                || cleanUrl.endsWith(".avi")
                || cleanUrl.endsWith(".mkv")
                || cleanUrl.endsWith(".webm");
    }

    private void applyDocImagesToProduct(Product product) {
        if (product == null) {
            return;
        }

        Long mainImageDocId = product.getMainImageDocId();
        if (mainImageDocId != null && !hasStoredTransferMain(product)) {
            String url = sysDocService.resolveAccessUrl(sysDocService.getById(mainImageDocId));
            if (StringUtils.hasText(url)) {
                product.setMainImage(url);
            }
        }

        List<Long> imageDocIds = parseLongList(product.getImageDocIds());
        if (!StringUtils.hasText(product.getImageList())) {
            if (imageDocIds != null && !imageDocIds.isEmpty()) {
                Map<Long, String> urlMap = sysDocService.resolveAccessUrlByIds(imageDocIds);
                List<String> urls = new ArrayList<>(imageDocIds.size());
                for (Long docId : imageDocIds) {
                    String url = urlMap.get(docId);
                    if (StringUtils.hasText(url)) {
                        urls.add(url);
                    }
                }
                product.setImageList(JSONUtil.toJsonStr(urls));
                if (!StringUtils.hasText(product.getMainImage()) && !urls.isEmpty()) {
                    product.setMainImage(urls.get(0));
                }
            }
        }

        List<Long> detailDocIds = parseLongList(product.getDetailDocIds());
        if (!StringUtils.hasText(product.getDetailList())) {
            if (detailDocIds != null && !detailDocIds.isEmpty()) {
                Map<Long, String> urlMap = sysDocService.resolveAccessUrlByIds(detailDocIds);
                List<String> urls = new ArrayList<>(detailDocIds.size());
                for (Long docId : detailDocIds) {
                    String url = urlMap.get(docId);
                    if (StringUtils.hasText(url)) {
                        urls.add(url);
                    }
                }
                product.setDetailList(JSONUtil.toJsonStr(urls));
            }
        }
    }

    private void applyDocImagesToProduct(Product product, String baseDomain) {
        if (product == null) {
            return;
        }

        Long mainImageDocId = product.getMainImageDocId();
        if (mainImageDocId != null && !hasStoredTransferMain(product)) {
            String url = sysDocService.resolveAccessUrl(sysDocService.getById(mainImageDocId), baseDomain);
            if (StringUtils.hasText(url)) {
                product.setMainImage(url);
            }
        }

        List<Long> imageDocIds = parseLongList(product.getImageDocIds());
        if (imageDocIds != null && !imageDocIds.isEmpty() && !hasStoredTransferImages(product, false)) {
            Map<Long, String> urlMap = sysDocService.resolveAccessUrlByIds(imageDocIds, baseDomain);
            List<String> urls = new ArrayList<>(imageDocIds.size());
            for (Long docId : imageDocIds) {
                String url = urlMap.get(docId);
                if (StringUtils.hasText(url)) {
                    urls.add(url);
                }
            }
            product.setImageList(JSONUtil.toJsonStr(urls));
            if (!StringUtils.hasText(product.getMainImage()) && !urls.isEmpty()) {
                product.setMainImage(urls.get(0));
            }
        }

        List<Long> detailDocIds = parseLongList(product.getDetailDocIds());
        if (detailDocIds != null && !detailDocIds.isEmpty() && !hasStoredTransferImages(product, true)) {
            Map<Long, String> urlMap = sysDocService.resolveAccessUrlByIds(detailDocIds, baseDomain);
            List<String> urls = new ArrayList<>(detailDocIds.size());
            for (Long docId : detailDocIds) {
                String url = urlMap.get(docId);
                if (StringUtils.hasText(url)) {
                    urls.add(url);
                }
            }
            product.setDetailList(JSONUtil.toJsonStr(urls));
        }
    }

    @Override
    public ProductPageResult getMyShopProductsByUserId(Long shopUserId, Long currentUserId, String keyword,
                                                       String startTime, String endTime,
                                                       String sourceList, String categoryList,
                                                       Integer page, Integer size) {
        long t0 = System.currentTimeMillis();
        LocalDateTime start = null;
        LocalDateTime end = null;
        if (StringUtils.hasText(startTime) && StringUtils.hasText(endTime)) {
            try {
                start = LocalDate.parse(startTime).atStartOfDay();
                end = LocalDate.parse(endTime).atTime(23, 59, 59);
            } catch (Exception e) {
                log.warn("[商品查询] 日期参数解析失败，startTime={}, endTime={}", startTime, endTime, e);
            }
        }
        log.info("[商品查询] 查询用户{}的商品列表，页码:{}，大小:{}", shopUserId, page, size);

        String finalSourceList = strConcatBrackets(sourceList);
        // 【2026-10 变更】分类筛选改为"展开父分类 + 全部子分类"后再下发：
        // 商品只挂二级分类 id，原样传一级分类 id 会让 JSON 交集恒为空（详见 expandCategoryWithDescendants 说明）。
        // 只传二级分类时展开结果就是它自己，输出格式与 strConcatBrackets 一致，SQL 侧无需改动。
        String finalCategoryList = expandCategoryWithDescendants(categoryList, shopUserId);
        List<String> keywordTokens = splitSearchWords(keyword);
        final LocalDateTime startFinal = start;
        final LocalDateTime endFinal = end;

        // 店铺商品列表缓存（非 keyword 路径）：60s TTL 纯过期，避免快速往返重复全量查库
        if (!StringUtils.hasText(keyword)) {
            String listCacheKey = buildShopListCacheKey(shopUserId, "comprehensive-time",
                    finalSourceList, finalCategoryList, startTime, endTime, page, size, currentUserId);
            ProductPageResult cachedList = getShopListCached(listCacheKey);
            if (cachedList != null) {
                log.debug("[商品列表缓存] 命中，userId={}, page={}, size={}", shopUserId, page, size);
                return cachedList;
            }
        }

        int offset = (page - 1) * size;
        List<Long> productIds;
        String cacheKey = null;
        if (StringUtils.hasText(keyword)) {
            cacheKey = buildKeywordSearchCacheKey("my-shop-full", shopUserId, keyword, startTime, endTime, finalSourceList, finalCategoryList, null);
            productIds = searchKeywordIdsWithFallback(
                    cacheKey,
                    offset,
                    size + 1,
                    (queryOffset, querySize) -> productMapper.selectMyShopProductIdsByUserIdWithPage2FastKeyword(
                            shopUserId, keyword, keywordTokens, startFinal, endFinal, finalSourceList, finalCategoryList, queryOffset, querySize),
                    (queryOffset, querySize) -> productMapper.selectMyShopProductIdsByUserIdWithPage2(
                            shopUserId, keyword, keywordTokens, startFinal, endFinal, finalSourceList, finalCategoryList, queryOffset, querySize),
                    (queryOffset, querySize) -> productMapper.selectMyShopProductIdsByUserIdWithPage2DescriptionFallback(
                            shopUserId, keyword, keywordTokens, startFinal, endFinal, finalSourceList, finalCategoryList, queryOffset, querySize)
            );
        } else {
            productIds = productMapper.selectMyShopProductIdsByUserIdWithPage2(
                    shopUserId, null, keywordTokens, startFinal, endFinal, finalSourceList, finalCategoryList, offset, size + 1);
        }
        log.info("[性能] selectMyShopProduct 耗时={}ms, 返回{}条", System.currentTimeMillis() - t0, productIds == null ? 0 : productIds.size());

        if (productIds == null || productIds.isEmpty()) {
            return new ProductPageResult(page, size, 0L, new ArrayList<>());
        }

        boolean hasMore = productIds.size() > size;
        if (hasMore) {
            productIds = new ArrayList<>(productIds.subList(0, size));
        }

        List<Product> products = fetchOrderedProductListByIds(productIds);
        Long total = hasMore ? (long) page * size + 1 : (long) offset + products.size();
        if (!hasMore && cacheKey != null) {
            cacheExactKeywordCount(cacheKey, total);
        }
        enrichProductsConsolidated(products, currentUserId);
        enrichShareTime(products, currentUserId);
        applyListThumbnailUrls(products, SHOP_LIST_THUMBNAIL_WIDTH);
        ProductPageResult result = new ProductPageResult(page, size, total, products);

        // 写店铺商品列表缓存（仅非 keyword 路径，与读取一致）
        if (!StringUtils.hasText(keyword)) {
            String listCacheKey = buildShopListCacheKey(shopUserId, "comprehensive-time",
                    finalSourceList, finalCategoryList, startTime, endTime, page, size, currentUserId);
            putShopListCached(listCacheKey, result);
        }

        log.info("[性能] 全流程总耗时={}ms", System.currentTimeMillis() - t0);
        return result;
    }

    /**
     * 批量补充商品的“分享时间”（当前用户分享该商品到动态的时间）
     */
    private void enrichShareTime(List<Product> products, Long userId) {
        if (products == null || products.isEmpty() || userId == null) return;
        List<Long> productIds = products.stream()
                .map(Product::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
        if (productIds.isEmpty()) return;
        List<ProductShareRecord> records =
                productShareRecordMapper.selectShareTimeByProductIds(productIds, userId);
        log.info("[分享时间] userId={}, productIds.size={}, records.size={}",
                userId, productIds.size(), records == null ? 0 : records.size());
        if (records == null || records.isEmpty()) return;
        Map<Long, LocalDateTime> shareTimeMap = records.stream()
                .filter(r -> r.getProductId() != null && r.getCreateTime() != null)
                .collect(Collectors.toMap(
                        ProductShareRecord::getProductId,
                        ProductShareRecord::getCreateTime,
                        (a, b) -> a));
        int count = 0;
        for (Product product : products) {
            LocalDateTime st = shareTimeMap.get(product.getId());
            if (st != null) count++;
            product.setShareTime(st);
        }
        log.info("[分享时间] 已设置 shareTime，共 {} 个商品有分享记录", count);
    }

    private String strConcatBrackets(String str) {
        if (!StringUtils.isEmpty(str) && !str.contains("[")) {
            str = "[" + str + "]";
        }
        return str;
    }

    // ==================== 【2026-10 新增】分类筛选：父分类包含子分类 ====================
    //
    // 背景（本次修复的实际问题）：
    //   店铺分类是两级结构（product_category.level=1/2，二级用 parent_id 指向一级），
    //   但 sys_product.category_list 只记录商品实际挂的【二级】分类 id，例如
    //   [{"id": 18568, "categoryName": "全部鞋子👟（中高端）"}]；
    //   商品从来不挂一级分类 id（实测：dev 库某店铺 8.2 万条商品中 category_list 含
    //   一级分类 18567 的为 0 条，含其子分类 18568 的为 175 条）。
    //
    // 原行为与症状：
    //   列表接口把前端传来的 categoryList（逗号串）原样套进
    //   JSON_OVERLAPS(category_list -> '$[*].id', '[18567]') 做"数组交集"，
    //   交集要求双方都是数组、且元素相等 —— 于是按一级分类筛选恒为 0 条，
    //   表现为"从大分类点进来列表是空的，点小分类才有数据"。
    //
    // 本次口径：
    //   把传入的每个分类 id 展开成"自身 + 其全部下级分类 id"，再交给 SQL 判定
    //   「商品所属分类是否落在该集合内」。即使一级分类本身没有被任何商品直接使用，
    //   也能通过子分类命中商品；只传二级分类时集合就是它自己，结果与修复前完全一致
    //   （不会多也不会少）。
    //
    // 为什么会话内缓存 tmp：
    //   同一次请求里，列表查询、计数、批量管理等会多次调用本方法，展开结果只与分类树有关，
    //   60 秒 TTL 足够覆盖一次操作的多次查询，避免每个请求都回表 product_category；
    //   分类增删改后最迟 60 秒自动纠正，且不影响商品数据本身。
    //
    // 为什么解析失败时"保持原样"而不是清空：
    //   展开只是增强语义，绝不能因为它出错让用户看到空列表；解析异常时退化为原参数，
    //   行为与修复前一致，只是失去父分类包含子分类的能力。

    /** 分类展开结果缓存：key = 店铺 userId，value = {expireAtMillis, Map<分类id, 该分类+全部子孙 id>}。 */
    private static final java.util.concurrent.ConcurrentHashMap<Long, Object[]> CATEGORY_SCOPE_CACHE =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** 分类展开结果缓存有效期（毫秒）。 */
    private static final long CATEGORY_SCOPE_CACHE_TTL_MS = 60_000L;

    /** 设置里"未分类"筛选的哨兵值：具体 SQL 对 "0"/"[0]" 有各自分支（见 ProductMapper.xml），不参与展开。 */
    private static final String UNCLASSIFIED_CATEGORY_SENTINEL = "0";

    /**
     * 把前端传来的分类筛选（逗号串，如 "18567"）展开为「自身 + 全部下级分类 id 集合」的 JSON 数组串。
     *
     * <p><b>输入格式</b>：与各接口的 {@code categoryList} 参数一致，逗号分隔的分类 id，
     * 允许首尾空格、允许已带方括号。"0"（未分类哨兵）、"{...}"（JSON 对象形态）不参与展开，原样返回。</p>
     *
     * <p><b>输出格式</b>：按 id 升序去重的 JSON 数组串，如 {@code "[18567,18568,18574]"}；
     * 与 {@link #strConcatBrackets(String)} 的输出格式完全一致，因此可以直接替换原有调用，
     * 下游 mapper（productMapper 的 category 参数）无需任何改动。</p>
     *
     * <p><b>边界</b>：</p>
     * <ul>
     *   <li>不查店铺归属：同一店铺内分类 id 全局唯一，不传 userId 时按"全部店铺"建索引，
     *       避免多店铺引用同一分类 id 时漏展开；</li>
     *   <li>查询异常 / 分类树里查不到该 id：原样返回原始参数，绝不让用户因展开失败而看到空列表；</li>
     *   <li>展开结果只增不减，因此"只传二级分类"的旧入口语义不变。</li>
     * </ul>
     *
     * @param categoryList 原始分类参数（逗号串）
     * @param userId       店铺 userId，用于缓存分桶；可为 null
     * @return 展开后的 JSON 数组串；无分类参数时返回空串或原值
     */
    private String expandCategoryWithDescendants(String categoryList, Long userId) {
        // 空参数 / 未分类哨兵 / 非法 JSON 形态：完全不展开，保持原有语义
        if (!StringUtils.hasText(categoryList)
                || categoryList.contains("[")
                || categoryList.contains("{")
                || UNCLASSIFIED_CATEGORY_SENTINEL.equals(categoryList.trim())) {
            return categoryList;
        }
        try {
            Set<Long> requested = new LinkedHashSet<>();
            for (String part : categoryList.split(",")) {
                String text = part == null ? "" : part.trim();
                if (text.isEmpty()) {
                    continue;
                }
                // 单个 id 非法时只跳过它，不放弃整次筛选（与原 strConcatBrackets 宽松口径一致）
                requested.add(Long.valueOf(text));
            }
            if (requested.isEmpty()) {
                return categoryList;
            }
            Map<Long, Set<Long>> scopes = loadCategoryScopes(userId);
            // 合并所有选中分类的展开结果；任一分类查不到时只保留它自己（交由 SQL 正常判定）
            Set<Long> expanded = new TreeSet<>();
            for (Long id : requested) {
                Set<Long> scope = scopes.get(id);
                if (scope != null && !scope.isEmpty()) {
                    expanded.addAll(scope);
                } else {
                    expanded.add(id);
                }
            }
            if (expanded.isEmpty()) {
                return categoryList;
            }
            String result = expanded.stream().map(String::valueOf).collect(Collectors.joining(",", "[", "]"));
            log.debug("[商品查询] 分类筛选展开：{} → {}", categoryList, result);
            return result;
        } catch (Exception e) {
            // 展开失败必须静默降级：否则一次分类表抖动就会让所有列表接口报错或返回空
            log.warn("[商品查询] 分类筛选展开失败，按原参数查询：categoryList={}, err={}",
                    categoryList, e.getMessage());
            return categoryList;
        }
    }

    /**
     * 读取（并缓存）分类 id → {自身 + 全部下级 id} 的映射。
     *
     * <p>为什么一次查全表：`product_category` 每店铺通常只有几十条，单次
     * {@code SELECT id, parent_id FROM product_category} 走主键/全表扫描代价极低，
     * 比"按需逐层递归查询"更简单、也不会有 N+1。</p>
     *
     * @param userId 店铺 userId（缓存 key）；为 null 时用 -1 作为全局桶
     * @return 不可变的使用视图：Map&lt;Long, Set&lt;Long&gt;&gt;
     */
    @SuppressWarnings("unchecked")
    private Map<Long, Set<Long>> loadCategoryScopes(Long userId) {
        Long cacheKey = userId == null ? -1L : userId;
        long now = System.currentTimeMillis();
        Object[] cached = CATEGORY_SCOPE_CACHE.get(cacheKey);
        if (cached != null && (Long) cached[0] > now) {
            return (Map<Long, Set<Long>>) cached[1];
        }
        // 只取构建关系所需的两列；分类表没有逻辑删除列，全量参与即可
        List<ProductCategory> all = productCategoryMapper.selectList(
                new LambdaQueryWrapper<ProductCategory>()
                        .select(ProductCategory::getId, ProductCategory::getParentId));
        Map<Long, List<Long>> childrenByParent = new HashMap<>();
        for (ProductCategory category : all) {
            if (category == null || category.getId() == null) {
                continue;
            }
            Long parentId = category.getParentId();
            childrenByParent.computeIfAbsent(parentId == null ? 0L : parentId, k -> new ArrayList<>())
                    .add(category.getId());
        }
        Map<Long, Set<Long>> scopes = new HashMap<>();
        for (ProductCategory category : all) {
            if (category == null || category.getId() == null) {
                continue;
            }
            // 广度优先收集子孙：visited 同时兼作环保护，防止脏数据形成的循环父子关系导致死循环
            Set<Long> scope = new LinkedHashSet<>();
            Deque<Long> queue = new ArrayDeque<>();
            queue.add(category.getId());
            while (!queue.isEmpty()) {
                Long current = queue.poll();
                if (!scope.add(current)) {
                    continue;
                }
                List<Long> children = childrenByParent.get(current);
                if (children != null) {
                    queue.addAll(children);
                }
            }
            scopes.put(category.getId(), scope);
        }
        Map<Long, Set<Long>> immutable = Collections.unmodifiableMap(scopes);
        CATEGORY_SCOPE_CACHE.put(cacheKey, new Object[]{now + CATEGORY_SCOPE_CACHE_TTL_MS, immutable});
        return immutable;
    }

    private void enrichProductsConsolidated(List<Product> products, Long currentUserId) {
        enrichProductsConsolidated(products, currentUserId, false);
    }

    /**
     * 列表通用增强：卖家用户信息(Redis缓存优先)、显示价、分类名、列表图片、VIP/代理商图标。
     * <p>skipSpecs=true 供 ES 路径使用：商品已带 ES 冗余的 specDetailList/inventory，跳过回表 product_spec，
     * 避免多余的规格查询且防止覆盖文档已带出的规格数据；MySQL 路径（DB 商品无冗余规格字段）必须回表。</p>
     */
    private void enrichProductsConsolidated(List<Product> products, Long currentUserId, boolean skipSpecs) {
        filterHttpReadableProducts(products);
        if (products == null || products.isEmpty()) {
            return;
        }
        Map<Long,String> searchCodes = feedbackSearchData.codesFor(products.stream().map(Product::getId).collect(Collectors.toList()));
        products.forEach(row -> row.setSearchCode(searchCodes.get(row.getId())));
        long tTotal = System.currentTimeMillis();
        long t;

        List<Long> productIds = new ArrayList<>();
        Set<Long> createUserIds = new HashSet<>();
        Set<Long> categoryIds = new HashSet<>();
        Set<Long> docIds = new HashSet<>();

        for (Product p : products) {
            productIds.add(p.getId());
            if (p.getCreateUserId() != null) {
                createUserIds.add(p.getCreateUserId());
            }
            if (p.getMainImageDocId() != null) {
                docIds.add(p.getMainImageDocId());
            }
            collectDocIdsFromJson(p.getImageDocIds(), docIds, LIST_IMAGE_DOC_LIMIT);
            collectCategoryIdsFromJson(p.getCategoryList(), categoryIds);
        }
        log.info("[性能] A.ID收集 耗时={}ms, 商品={}, docIds={}, userIds={}",
                System.currentTimeMillis() - tTotal, products.size(), docIds.size(), createUserIds.size());

        t = System.currentTimeMillis();
        Map<Long, List<ProductSpec>> specsByProductId = new HashMap<>();
        if (!skipSpecs) {
            List<ProductSpec> allSpecs = productSpecMapper.selectByProductIds(productIds);
            specsByProductId = allSpecs.stream()
                    .filter(s -> s.getProductId() != null)
                    .collect(Collectors.groupingBy(ProductSpec::getProductId));
        }
        log.info("[性能] B1.规格查询(跳过={}) 耗时={}ms", skipSpecs, System.currentTimeMillis() - t);

        t = System.currentTimeMillis();
        Map<Long, User> userMap = userInfoCacheService.batchGetUsers(createUserIds);
        List<User> users = new ArrayList<>(userMap.values());
        log.info("[性能] B2.用户查询(Redis缓存优先) 耗时={}ms", System.currentTimeMillis() - t);

        t = System.currentTimeMillis();
        LambdaQueryWrapper<AdminMemberAgentCard> agentWrapper = new LambdaQueryWrapper<>();
        agentWrapper.in(AdminMemberAgentCard::getMemberId, createUserIds);
        List<AdminMemberAgentCard> agentCards = adminMemberAgentCardMapper.selectList(agentWrapper);
        Map<Long, AdminMemberAgentCard> userAgentCardMap = agentCards.stream()
                .collect(Collectors.toMap(AdminMemberAgentCard::getMemberId, Function.identity(), (v1, v2) -> v1));
        log.info("[性能] B3.代理商查询 耗时={}ms", System.currentTimeMillis() - t);

        t = System.currentTimeMillis();
        Map<Long, String> categoryNameMap = new HashMap<>();
        if (!categoryIds.isEmpty()) {
            List<Map<String, Object>> cats = productCategoryMapper.selectByIds(new ArrayList<>(categoryIds));
            for (Map<String, Object> cat : cats) {
                categoryNameMap.put((Long) cat.get("id"), (String) cat.get("category_name"));
            }
        }
        log.info("[性能] B4.分类查询 耗时={}ms", System.currentTimeMillis() - t);

        Map<Integer, Long> packageToIconDocId = new HashMap<>();
        Map<Long, String> agentToIconUrl = new HashMap<>();

        Set<Integer> packageIds = new HashSet<>();
        Set<Long> packageCardIds = new HashSet<>();
        for (User u : users) {
            if (u.getPackageId() != null) {
                packageIds.add(u.getPackageId().intValue());
            }
        }
        for (AdminMemberAgentCard c : agentCards) {
            if (c.getAgentId() != null) {
                packageCardIds.add(c.getAgentId());
            }
        }

        t = System.currentTimeMillis();
        if (!packageIds.isEmpty()) {
            List<com.example.ht.newdata.entity.AdminPackage> packages = adminPackageService.listByIds(packageIds);
            for (com.example.ht.newdata.entity.AdminPackage pkg : packages) {
                if (pkg.getIconDocId() != null) {
                    docIds.add(pkg.getIconDocId());
                    packageToIconDocId.put(pkg.getId(), pkg.getIconDocId());
                }
            }
        }
        if (!packageCardIds.isEmpty()) {
            List<AdminPackageCard> packageCards = adminPackageCardService.listByIds(packageCardIds);
            for (AdminPackageCard packageCard : packageCards) {
                if (packageCard.getPackageImage() != null) {
                    agentToIconUrl.put(packageCard.getId(), badgeUrlResolver.resolve(packageCard.getPackageImage()));
                }
            }
        }
        log.info("[性能] B5.图标查询 耗时={}ms", System.currentTimeMillis() - t);

        t = System.currentTimeMillis();
        String baseDomain = getCachedBaseDomain();
        Map<Long, String> docUrlMap = sysDocService.resolveAccessUrlByIds(docIds, baseDomain);
        log.info("[性能] B6.DocURL解析 耗时={}ms, docIds数量={}", System.currentTimeMillis() - t, docIds.size());

        t = System.currentTimeMillis();
        for (Product p : products) {
            if (!skipSpecs) {
                populateSpecs(p, specsByProductId.get(p.getId()));
            }
            populateCategories(p, categoryNameMap);
            populateListImages(p, docUrlMap, LIST_IMAGE_DOC_LIMIT);

            User user = userMap.get(p.getCreateUserId());
            if (user != null) {
                // 补齐卖家用户信息（ES文档不含用户字段，DB JOIN同样来自sys_user，此处统一兜底）
                p.setUserNickname(user.getNickname());
                p.setPhone(user.getPhone());
                p.setAvatarName(user.getAvatarName());
            }
            if (user != null && user.getPackageId() != null) {
                Long iconDocId = packageToIconDocId.get(user.getPackageId().intValue());
                if (iconDocId != null) {
                    p.setVipIconUrl(docUrlMap.get(iconDocId));
                }
                p.setIsVip(1);
            } else {
                p.setIsVip(0);
            }

            AdminMemberAgentCard agentCard = userAgentCardMap.get(p.getCreateUserId());
            if (agentCard != null) {
                p.setIsAgent(1);
                String iconUrl = agentToIconUrl.get(agentCard.getAgentId());
                if (iconUrl != null) {
                    p.setAgentIconUrl(iconUrl);
                }
            } else {
                p.setIsAgent(0);
            }
        }
        productPriceService.calculateDisplayPrices(products, currentUserId);
        // ES 文档只冗余了 price/priceNum，price1~price4 及其可见性类型在列表响应里恒为 null，
        // 导致店铺页「商品属性」价格组展开为空白。这里按本页 id 批量回表补齐，且只对当前用户自己的商品生效：
        // 访客既不多查库，也不会因此拿到私密价格；不依赖 ES mapping，也就无需重建索引/全量重刷。
        if (skipSpecs) {
            enrichOwnerPriceGroups(products, currentUserId);
        }
        log.info("[性能] C.回填循环 耗时={}ms", System.currentTimeMillis() - t);
        log.info("[性能] enrichProductsConsolidated 合计耗时={}ms", System.currentTimeMillis() - tTotal);
    }

    /**
     * 店主视角补齐价格档（售价/拿货价/批发价/打包价/代发价及其可见性类型）。
     *
     * <p>列表走 ES 时文档不含这些列，只有 price/priceNum，店主在店铺页展开「商品属性」看到的价格组会是空的。
     * 这里对 currentUserId 等于商品 createUserId 的条目做一次主键 IN 查询回填，成本与列表条数同级。
     * 访客视角直接跳过，保持原有行为，不额外查库、不下发私密价格。</p>
     */
    private void enrichOwnerPriceGroups(List<Product> products, Long currentUserId) {
        if (currentUserId == null || products == null || products.isEmpty()) {
            return;
        }
        List<Long> ownerProductIds = new ArrayList<>();
        for (Product p : products) {
            if (p.getId() != null && currentUserId.equals(p.getCreateUserId())) {
                ownerProductIds.add(p.getId());
            }
        }
        if (ownerProductIds.isEmpty()) {
            return;
        }
        long t = System.currentTimeMillis();
        try {
            LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<>();
            wrapper.select(Product::getId,
                            Product::getPrice, Product::getPriceNum, Product::getPriceType,
                            Product::getPrice1, Product::getPrice1Num, Product::getPrice1Type,
                            Product::getPrice2, Product::getPrice2Num, Product::getPrice2Type,
                            Product::getPrice3, Product::getPrice3Num, Product::getPrice3Type,
                            Product::getPrice4, Product::getPrice4Num, Product::getPrice4Type)
                    .in(Product::getId, ownerProductIds);
            List<Product> rows = productMapper.selectList(wrapper);
            if (rows == null || rows.isEmpty()) {
                return;
            }
            Map<Long, Product> priceMap = new HashMap<>();
            for (Product row : rows) {
                if (row.getId() != null) {
                    priceMap.put(row.getId(), row);
                }
            }
            for (Product p : products) {
                Product src = priceMap.get(p.getId());
                if (src == null) {
                    continue;
                }
                p.setPrice(src.getPrice());
                p.setPriceNum(src.getPriceNum());
                p.setPriceType(src.getPriceType());
                p.setPrice1(src.getPrice1());
                p.setPrice1Num(src.getPrice1Num());
                p.setPrice1Type(src.getPrice1Type());
                p.setPrice2(src.getPrice2());
                p.setPrice2Num(src.getPrice2Num());
                p.setPrice2Type(src.getPrice2Type());
                p.setPrice3(src.getPrice3());
                p.setPrice3Num(src.getPrice3Num());
                p.setPrice3Type(src.getPrice3Type());
                p.setPrice4(src.getPrice4());
                p.setPrice4Num(src.getPrice4Num());
                p.setPrice4Type(src.getPrice4Type());
            }
            log.info("[价格档] 店主视角回表补齐，商品数={}，命中={}，耗时={}ms",
                    products.size(), priceMap.size(), System.currentTimeMillis() - t);
        } catch (Exception e) {
            // 价格档仅用于属性面板展示，补齐失败不应影响列表主流程
            log.warn("[价格档] 回表补齐失败，已忽略: {}", e.getMessage());
        }
    }

    private void collectDocIdsFromJson(String json, Set<Long> docIds) {
        collectDocIdsFromJson(json, docIds, Integer.MAX_VALUE);
    }

    private void collectDocIdsFromJson(String json, Set<Long> docIds, int limit) {
        if (!StringUtils.hasText(json)) {
            return;
        }
        try {
            JSONArray arr = JSONUtil.parseArray(json);
            int max = Math.min(arr.size(), Math.max(0, limit));
            for (int i = 0; i < max; i++) {
                docIds.add(arr.getLong(i));
            }
        } catch (Exception ignored) {
        }
    }

    private void collectCategoryIdsFromJson(String json, Set<Long> categoryIds) {
        if (!StringUtils.hasText(json)) {
            return;
        }
        try {
            JSONArray arr = JSONUtil.parseArray(json);
            for (int i = 0; i < arr.size(); i++) {
                Long id = arr.getJSONObject(i).getLong("id");
                if (id != null) {
                    categoryIds.add(id);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void populateSpecs(Product p, List<ProductSpec> specs) {
        if (specs == null || specs.isEmpty()) {
            p.setSpecDetailList(null);
            return;
        }
        boolean anyStockDefined = false;
        int totalStock = 0;
        List<SpecDetailInfo> details = new ArrayList<>();
        for (ProductSpec s : specs) {
            SpecDetailInfo info = new SpecDetailInfo();
            BeanUtils.copyProperties(s, info);
            if (StringUtils.hasText(s.getImage())) {
                try {
                    info.setImage(JSONUtil.toList(s.getImage(), String.class));
                } catch (Exception ignored) {
                }
            }
            details.add(info);
            if (s.getStock() != null) {
                anyStockDefined = true;
                totalStock += Math.max(0, s.getStock());
            }
        }
        p.setSpecDetailList(JSONUtil.toJsonStr(details));
        p.setInventory(anyStockDefined ? totalStock : null);
    }

    private void populateCategories(Product p, Map<Long, String> categoryNameMap) {
        if (!StringUtils.hasText(p.getCategoryList())) {
            return;
        }
        try {
            JSONArray arr = JSONUtil.parseArray(p.getCategoryList());
            StringJoiner joiner = new StringJoiner(",");
            for (int i = 0; i < arr.size(); i++) {
                Long id = arr.getJSONObject(i).getLong("id");
                String name = categoryNameMap.get(id);
                if (name != null) {
                    joiner.add(name);
                }
            }
            p.setCategoryNames(joiner.toString());
        } catch (Exception ignored) {
        }
    }

    private void populateImages(Product p, Map<Long, String> docUrlMap) {
        if (p.getMainImageDocId() != null && !hasStoredTransferMain(p)) {
            p.setMainImage(docUrlMap.get(p.getMainImageDocId()));
        }

        List<String> imageUrls = mapDocIdsToUrls(p.getImageDocIds(), docUrlMap);
        if (!imageUrls.isEmpty() && !hasStoredTransferImages(p, false)) {
            p.setImageList(JSONUtil.toJsonStr(imageUrls));
            if (!StringUtils.hasText(p.getMainImage())) {
                p.setMainImage(imageUrls.get(0));
            }
        }

        List<String> detailUrls = mapDocIdsToUrls(p.getDetailDocIds(), docUrlMap);
        if (!detailUrls.isEmpty() && !hasStoredTransferImages(p, true)) {
            p.setDetailList(JSONUtil.toJsonStr(detailUrls));
        }
    }

    private void populateListImages(Product p, Map<Long, String> docUrlMap, int limit) {
        if (hasStoredTransferImages(p, false)) {
            // 原URL与可空ID一同裁剪，避免docId解析把外链、视频或独立封面挤掉。
            List<String> urls = parseJsonList(p.getImageList(), String.class);
            List<Long> ids = parseNullableDocIds(p.getImageDocIds());
            int count = Math.min(urls.size(), Math.max(0, limit));
            p.setImageList(JSONUtil.toJsonStr(urls.subList(0, count)));
            if (ids.size() == urls.size()) {
                StringJoiner values = new StringJoiner(",", "[", "]");
                for (Long id : ids.subList(0, count)) values.add(id == null ? "null" : id.toString());
                p.setImageDocIds(values.toString());
            }
            p.setDetailList(null);
            p.setDetailDocIds(null);
            return;
        }
        if (p.getMainImageDocId() != null) {
            p.setMainImage(docUrlMap.get(p.getMainImageDocId()));
        }

        List<String> imageUrls = mapDocIdsToUrls(p.getImageDocIds(), docUrlMap, limit);
        if (!imageUrls.isEmpty()) {
            p.setImageList(JSONUtil.toJsonStr(imageUrls));
            if (!StringUtils.hasText(p.getMainImage())) {
                p.setMainImage(imageUrls.get(0));
            }
        }

        p.setDetailList(null);
        p.setDetailDocIds(null);
    }

    private boolean hasStoredTransferImages(Product product, boolean detail) {
        return SingleTransferMediaPolicy.isReferenceTransfer(product)
                && StringUtils.hasText(detail ? product.getDetailList() : product.getImageList());
    }

    private boolean hasStoredTransferMain(Product product) {
        return SingleTransferMediaPolicy.isReferenceTransfer(product) && StringUtils.hasText(product.getMainImage());
    }

    private List<String> mapDocIdsToUrls(String json, Map<Long, String> docUrlMap) {
        return mapDocIdsToUrls(json, docUrlMap, Integer.MAX_VALUE);
    }

    private List<String> mapDocIdsToUrls(String json, Map<Long, String> docUrlMap, int limit) {
        if (!StringUtils.hasText(json)) {
            return Collections.emptyList();
        }
        List<String> urls = new ArrayList<>();
        try {
            JSONArray arr = JSONUtil.parseArray(json);
            int max = Math.min(arr.size(), Math.max(0, limit));
            for (int i = 0; i < max; i++) {
                String url = docUrlMap.get(arr.getLong(i));
                if (url != null) {
                    urls.add(url);
                }
            }
        } catch (Exception ignored) {
        }
        return urls;
    }

    @Override
    public ProductPageResult getMyShopProductsByUserIdLite(Long shopUserId, Long currentUserId, String keyword,
                                                           String startTime, String endTime,
                                                           String sourceList, String categoryList,
                                                           Integer page, Integer size) {
        // 需求11.1-28：不带品牌筛选的调用一律转发到带品牌的 10 参实现，SQL 与老版本逐字一致。
        return getMyShopProductsByUserIdLite(shopUserId, currentUserId, keyword, startTime, endTime,
                sourceList, categoryList, null, page, size);
    }

    @Override
    public ProductPageResult getMyShopProductsByUserIdLite(Long shopUserId, Long currentUserId, String keyword,
                                                           String startTime, String endTime,
                                                           String sourceList, String categoryList,
                                                           String brand,
                                                           Integer page, Integer size) {
        long t0 = System.currentTimeMillis();
        LocalDateTime start = null;
        LocalDateTime end = null;
        if (StringUtils.hasText(startTime) && StringUtils.hasText(endTime)) {
            try {
                start = LocalDate.parse(startTime).atStartOfDay();
                end = LocalDate.parse(endTime).atTime(23, 59, 59);
            } catch (Exception e) {
                log.warn("[商品查询] 日期参数解析失败，startTime={}, endTime={}", startTime, endTime, e);
            }
        }
        String finalSourceList = strConcatBrackets(sourceList);
        // 【2026-10 变更】分类筛选改为"展开父分类 + 全部子分类"后再下发：
        // 商品只挂二级分类 id，原样传一级分类 id 会让 JSON 交集恒为空（详见 expandCategoryWithDescendants 说明）。
        // 只传二级分类时展开结果就是它自己，输出格式与 strConcatBrackets 一致，SQL 侧无需改动。
        String finalCategoryList = expandCategoryWithDescendants(categoryList, shopUserId);
        List<String> keywordTokens = splitSearchWords(keyword);
        // 需求11.1-28：品牌名转义后交给 Mapper 的 #{brand}；无品牌时为 null → Mapper 整体跳过该条件
        String brandPattern = LikePatternEscaper.escapeOrNull(brand);
        log.info("[商品查询] 查询商品列表，userId={}, keyword={}, page={}, size={}",
                shopUserId, keyword, page, size);
        log.info("[商品查询] 查询条件，categoryList={}, sourceList={}, startTime={}, endTime={}",
                categoryList, sourceList, startTime, endTime);
        // 店铺商品列表缓存（非 keyword 路径）：60s TTL 纯过期，避免快速往返重复全量查库
        if (!StringUtils.hasText(keyword)) {
            String listCacheKey = buildShopListCacheKey(shopUserId, "comprehensive-time",
                    finalSourceList, finalCategoryList, startTime, endTime, page, size, currentUserId, brandPattern);
            ProductPageResult cachedList = getShopListCached(listCacheKey);
            if (cachedList != null) {
                log.debug("[商品列表缓存] 命中(lite)，userId={}, page={}, size={}", shopUserId, page, size);
                return cachedList;
            }
        }
        int offset = (page - 1) * size;
        List<Long> productIds;
        final LocalDateTime startFinal = start;
        final LocalDateTime endFinal = end;
        if (StringUtils.hasText(keyword)) {
            String cacheKey = buildKeywordSearchCacheKey("my-shop-lite", shopUserId, keyword, startTime, endTime, finalSourceList, finalCategoryList, null, brandPattern);
            productIds = searchKeywordIdsWithFallback(
                    cacheKey,
                    offset,
                    size + 1,
                    (queryOffset, querySize) -> productMapper.selectMyShopProductIdsByUserIdWithPageLiteFastKeyword(
                            shopUserId, keyword, keywordTokens, startFinal, endFinal, finalSourceList, finalCategoryList, brandPattern, queryOffset, querySize),
                    (queryOffset, querySize) -> productMapper.selectMyShopProductIdsByUserIdWithPageLite(
                            shopUserId, keyword, keywordTokens, startFinal, endFinal, finalSourceList, finalCategoryList, brandPattern, queryOffset, querySize),
                    (queryOffset, querySize) -> productMapper.selectMyShopProductIdsByUserIdWithPageLiteDescriptionFallback(
                            shopUserId, keyword, keywordTokens, startFinal, endFinal, finalSourceList, finalCategoryList, brandPattern, queryOffset, querySize)
            );
        } else {
            productIds = productMapper.selectMyShopProductIdsByUserIdWithPageLite(
                    shopUserId, null, keywordTokens, startFinal, endFinal, finalSourceList, finalCategoryList, brandPattern, offset, size + 1);
        }
        log.info("[性能] selectMyShopProduct 耗时={}ms, 返回{}条", System.currentTimeMillis() - t0, productIds == null ? 0 : productIds.size());
        if (productIds == null || productIds.isEmpty()) {
            return new ProductPageResult(page, size, 0L, new ArrayList<>());
        }
        boolean hasMore = productIds.size() > size;
        if (hasMore) {
            productIds = new ArrayList<>(productIds.subList(0, size));
        }
        List<Product> products = fetchOrderedProductLiteByIds(productIds);
        String baseDomain = getCachedBaseDomain();
        applyDocImagesToProducts(products, baseDomain);
        enrichShareTime(products, currentUserId);

        applyListThumbnailUrls(products, SHOP_LIST_THUMBNAIL_WIDTH);
        Long total = hasMore ? (long) page * size + 1 : (long) offset + products.size();
        ProductPageResult liteResult = new ProductPageResult(page, size, total, products);
        // 写店铺商品列表缓存（仅非 keyword 路径，与读取一致）
        if (!StringUtils.hasText(keyword)) {
            String listCacheKey = buildShopListCacheKey(shopUserId, "comprehensive-time",
                    finalSourceList, finalCategoryList, startTime, endTime, page, size, currentUserId, brandPattern);
            putShopListCached(listCacheKey, liteResult);
        }
        return liteResult;
    }

    @Override
    public ProductPageResult getMyShopProductsExcludePinned(Long shopUserId, Long currentUserId, String keyword,
                                                            String startTime, String endTime,
                                                            String sourceList, String categoryList,
                                                            String brand,
                                                            Integer page, Integer size) {
        // 需求变更：数据库只写不读——普通区（排除置顶）查询只走 ES，不再降级 MySQL。
        // ES 查询成功即返回（空结果返回空）；ES 查询异常直接抛错，不回退数据库。
        try {
            ProductPageResult esResult = getMyShopProductsExcludePinnedFromEs(shopUserId, currentUserId, keyword,
                    startTime, endTime, sourceList, categoryList, page, size, false);
            return esResult != null ? esResult : new ProductPageResult(page, size, 0L, new ArrayList<>());
        } catch (Exception e) {
            log.error("[商品查询] ES 排除置顶查询失败，不再降级MySQL: shopUserId={}", shopUserId, e);
            throw new RuntimeException("ES查询店铺商品（排除置顶）失败", e);
        }
        // ↓↓↓ 原 MySQL 降级兜底逻辑，按需求注释停用，保留供回滚 ↓↓↓
        // try {
        //     ProductPageResult esResult = getMyShopProductsExcludePinnedFromEs(shopUserId, currentUserId, keyword,
        //             startTime, endTime, sourceList, categoryList, page, size);
        //     if (esResult != null && esResult.getProducts() != null && !esResult.getProducts().isEmpty()) {
        //         return esResult;
        //     }
        //     log.warn("[商品查询] ES 排除置顶查询为空，尝试降级MySQL: shopUserId={}, keyword={}", shopUserId, keyword);
        // } catch (Exception e) {
        //     log.warn("[商品查询] ES 排除置顶查询失败，降级MySQL: shopUserId={}, err={}", shopUserId, e.getMessage());
        // }
        // if (mysqlQueryFallbackEnabled()) {
        //     return getMyShopProductsExcludePinnedByUserId(shopUserId, currentUserId, keyword, startTime, endTime,
        //             sourceList, categoryList, page, size);
        // }
        // return new ProductPageResult(page, size, 0L, new ArrayList<>());
    }

    @Override
    public ProductPageResult getMyShopProductsExcludePinnedByCreated(Long shopUserId, Long currentUserId, String keyword,
                                                                    String startTime, String endTime,
                                                                    String sourceList, String categoryList,
                                                                    String brand,
                                                                    Integer page, Integer size) {
        // 左侧日期列、日期分组落地页、时间轴弹窗与时间范围过滤都以 createTime 为基准，
        // 排序若用 updateTime，被编辑/刷新过的商品会插到别的日期组中间，日期列出现回跳。
        try {
            ProductPageResult esResult = getMyShopProductsExcludePinnedFromEs(shopUserId, currentUserId, keyword,
                    startTime, endTime, sourceList, categoryList, page, size, true);
            return esResult != null ? esResult : new ProductPageResult(page, size, 0L, new ArrayList<>());
        } catch (Exception e) {
            log.error("[商品查询] ES 排除置顶(按创建时间)查询失败: shopUserId={}", shopUserId, e);
            throw new RuntimeException("ES查询店铺商品（排除置顶/按创建时间）失败", e);
        }
    }

    @Override
    public ProductPageResult getMyShopProductsExcludePinnedByUpdateTime(Long shopUserId, Long currentUserId, String keyword,
                                                                       String startTime, String endTime,
                                                                       String sourceList, String categoryList,
                                                                       String brand,
                                                                       Integer page, Integer size) {
        // "按更新时间排序"：全局按 updateTime 倒序完整重排；前端列表式日期列同步改按"更新日期"分天，
        // 分组键与排序主键同源，日期组顺序不会错乱；时间范围过滤也按 updateTime。
        try {
            ProductPageResult esResult = getMyShopProductsExcludePinnedFromEsByUpdateTime(shopUserId, currentUserId, keyword,
                    startTime, endTime, sourceList, categoryList, page, size);
            return esResult != null ? esResult : new ProductPageResult(page, size, 0L, new ArrayList<>());
        } catch (Exception e) {
            log.error("[商品查询] ES 排除置顶(更新时间)查询失败: shopUserId={}", shopUserId, e);
            throw new RuntimeException("ES查询店铺商品（排除置顶/更新时间）失败", e);
        }
    }

    /** 与 {@link #getMyShopProductsExcludePinnedFromEs} 同流程，只把排序/过滤口径换成"全局更新时间"。 */
    private ProductPageResult getMyShopProductsExcludePinnedFromEsByUpdateTime(Long shopUserId, Long currentUserId, String keyword,
                                                                              String startTime, String endTime,
                                                                              String sourceList, String categoryList,
                                                                              Integer page, Integer size) {
        long t0 = System.currentTimeMillis();
        org.springframework.data.domain.Page<ProductDocument> esPage =
                // 【合并 9.10websock → genter/1.0.0 冲突解决（2026-10-26）】
                // 两侧在同一行各改了一个维度，本次合并取「方法用 theirs + 分类参数用 ours」：
                //   · 方法名：ours 调 searchMyShopProductsExcludePinnedByDayUpdate（按"发布日"分天排序，
                //     createTime 缺失回落 relaCreateTime）；theirs 调 ...ByUpdateTime（全局 updateTime 倒序）。
                //     合并后 ProductEsService / ProductEsServiceImpl 只有 ...ByUpdateTime 这一族方法
                //     （9.10websock 把日期列口径整体改成"按更新日期分天"，前端同步改），
                //     ...ByDayUpdate 已随 theirs 的方法重命名消失，调它必然编译失败，故采用 theirs 的方法名。
                //   · 分类参数：ours 用 splitCategoryFilter(categoryList)（先做"父分类 + 全部子分类"展开再拆 id，
                //     解决"点一级分类看不到挂在子分类下的商品"）；theirs 仍是 splitCommaList(categoryList)。
                //     保留 ours 的展开逻辑：它对 ES 侧 categoryList 的 wildcard 匹配同样适用，
                //     且 splitCategoryFilter 内部在"无需展开"时等价于直接拆逗号，不会破坏 theirs 的行为。
                productEsService.searchMyShopProductsExcludePinnedByUpdateTime(
                        shopUserId, keyword, startTime, endTime, splitCommaList(sourceList), splitCategoryFilter(categoryList),
                        page, size);
        long tEs = System.currentTimeMillis();
        if (esPage == null || esPage.getContent() == null || esPage.getContent().isEmpty()) {
            log.info("[性能] 店铺商品列表(排除置顶/更新时间) ES查询={}ms, 结果为空, page={}, size={}",
                    tEs - t0, page, size);
            return new ProductPageResult(page, size, 0L, new ArrayList<>());
        }
        List<Product> products = esPage.getContent().stream()
                .map(doc -> productEsService.convertToProduct(doc))
                .collect(Collectors.toList());
        // 与数据库查询一致的增强逻辑（ES 文档已冗余规格，跳过规格回表）
        enrichProductsConsolidated(products, currentUserId, true);
        enrichShareTime(products, currentUserId);
        applyListThumbnailUrls(products, SHOP_LIST_THUMBNAIL_WIDTH);
        log.info("[性能] 店铺商品列表(排除置顶/更新时间) ES查询={}ms, 组装增强={}ms, 总耗时={}ms, page={}, size={}, 条数={}",
                tEs - t0, System.currentTimeMillis() - tEs, System.currentTimeMillis() - t0,
                page, size, products.size());
        return new ProductPageResult(page, size, esPage.getTotalElements(), products);
    }

    private ProductPageResult getMyShopProductsExcludePinnedFromEs(Long shopUserId, Long currentUserId, String keyword,
                                                                  String startTime, String endTime,
                                                                  String sourceList, String categoryList,
                                                                  Integer page, Integer size,
                                                                  boolean orderByCreated) {
        long t0 = System.currentTimeMillis();
        org.springframework.data.domain.Page<ProductDocument> esPage = productEsService.searchMyShopProductsExcludePinned(
                shopUserId, keyword, startTime, endTime, splitCommaList(sourceList), splitCategoryFilter(categoryList), page, size,
                orderByCreated);
        long tEs = System.currentTimeMillis();
        if (esPage == null || esPage.getContent() == null || esPage.getContent().isEmpty()) {
            log.info("[性能] 店铺商品列表(排除置顶/ES) ES查询={}ms, 结果为空, page={}, size={}",
                    tEs - t0, page, size);
            return new ProductPageResult(page, size, 0L, new ArrayList<>());
        }
        List<Product> products = esPage.getContent().stream()
                .map(doc -> productEsService.convertToProduct(doc))
                .collect(Collectors.toList());
        // 与数据库查询一致的增强逻辑（ES 文档已冗余规格，跳过规格回表）
        enrichProductsConsolidated(products, currentUserId, true);
        enrichShareTime(products, currentUserId);
        applyListThumbnailUrls(products, SHOP_LIST_THUMBNAIL_WIDTH);
        log.info("[性能] 店铺商品列表(排除置顶/ES) ES查询={}ms, 组装增强={}ms, 总耗时={}ms, page={}, size={}, 条数={}",
                tEs - t0, System.currentTimeMillis() - tEs, System.currentTimeMillis() - t0,
                page, size, products.size());
        return new ProductPageResult(page, size, esPage.getTotalElements(), products);
    }

    /**
     * 排除置顶商品的 MySQL 降级实现。
     * （已停用：数据库只写不读，普通区查询只走 ES；此方法保留供回滚，当前无调用方。）
     * 注：降级路径不带品牌条件（品牌筛选主要用于商城档口，普通区极少走到），
     * ES 正常时品牌条件由 ES 路径生效。
     */
    private ProductPageResult getMyShopProductsExcludePinnedByUserId(Long shopUserId, Long currentUserId, String keyword,
                                                                     String startTime, String endTime,
                                                                     String sourceList, String categoryList,
                                                                     Integer page, Integer size) {
        LocalDateTime start = null;
        LocalDateTime end = null;
        if (StringUtils.hasText(startTime) && StringUtils.hasText(endTime)) {
            try {
                start = LocalDate.parse(startTime).atStartOfDay();
                end = LocalDate.parse(endTime).atTime(23, 59, 59);
            } catch (Exception e) {
                log.warn("[商品查询] 日期参数解析失败，startTime={}, endTime={}", startTime, endTime, e);
            }
        }
        List<String> keywordTokens = splitSearchWords(keyword);
        int offset = (page - 1) * size;
        List<Long> productIds = productMapper.selectMyShopProductIdsExcludePinned(
                shopUserId,
                StringUtils.hasText(keyword) ? keyword : null,
                keywordTokens,
                start, end,
                strConcatBrackets(sourceList), expandCategoryWithDescendants(categoryList, shopUserId),
                offset, size + 1);
        if (productIds == null || productIds.isEmpty()) {
            return new ProductPageResult(page, size, 0L, new ArrayList<>());
        }
        boolean hasMore = productIds.size() > size;
        if (hasMore) {
            productIds = new ArrayList<>(productIds.subList(0, size));
        }
        List<Product> products = fetchOrderedProductListByIds(productIds);
        enrichProductsConsolidated(products, currentUserId);
        enrichShareTime(products, currentUserId);
        applyListThumbnailUrls(products, SHOP_LIST_THUMBNAIL_WIDTH);
        Long total = hasMore ? (long) page * size + 1 : (long) offset + products.size();
        return new ProductPageResult(page, size, total, products);
    }

    @Override
    public long countMyShopProductsByUserId(Long shopUserId, Long currentUserId, String keyword,
                                            String startTime, String endTime,
                                            String sourceList, String categoryList) {
        LocalDateTime start = null;
        LocalDateTime end = null;

        if (StringUtils.hasText(startTime) && StringUtils.hasText(endTime)) {
            try {
                start = LocalDate.parse(startTime).atStartOfDay();
                end = LocalDate.parse(endTime).atTime(23, 59, 59);
            } catch (Exception e) {
                log.warn("[商品总数] 日期参数解析失败，startTime={}, endTime={}", startTime, endTime, e);
            }
        }

        log.info("[商品总数] 查询用户{}的商品列表总数（综合排序），关键词：{}",
                shopUserId, keyword);
        log.info("[商品总数] categoryList={}, sourceList={}, startTime={}, endTime={}",
                categoryList, sourceList, startTime, endTime);

        String finalSourceList = strConcatBrackets(sourceList);
        // 【2026-10 变更】分类筛选改为"展开父分类 + 全部子分类"后再下发：
        // 商品只挂二级分类 id，原样传一级分类 id 会让 JSON 交集恒为空（详见 expandCategoryWithDescendants 说明）。
        // 只传二级分类时展开结果就是它自己，输出格式与 strConcatBrackets 一致，SQL 侧无需改动。
        String finalCategoryList = expandCategoryWithDescendants(categoryList, shopUserId);

        // 获取总数
        List<String> keywordTokens = splitSearchWords(keyword);
        String cacheKey = null;
        if (StringUtils.hasText(keyword)) {
            cacheKey = buildKeywordSearchCacheKey("my-shop-full", shopUserId, keyword, startTime, endTime, finalSourceList, finalCategoryList, null);
            Long cachedTotal = getExactKeywordCountCache(cacheKey);
            if (cachedTotal != null) {
                return cachedTotal;
            }
            if (isEmptyKeywordCacheHit(cacheKey)) {
                return 0L;
            }
        }
        Long total = productMapper.countMyShopProductByUserId(
                shopUserId, keyword, keywordTokens, start, end, finalSourceList, finalCategoryList);
        if ((total == null || total == 0L) && StringUtils.hasText(keyword)) {
            total = productMapper.countMyShopProductByUserIdDescriptionFallback(
                    shopUserId, keyword, keywordTokens, start, end, finalSourceList, finalCategoryList);
        }
        if (cacheKey != null && total != null) {
            if (total == 0L) {
                rememberEmptyKeywordCache(cacheKey);
            }
            cacheExactKeywordCount(cacheKey, total);
        }
        return total;
    }

    // 检查今天是否还能推送
    private boolean canPushToday(Long userId) {
        // 查询用户今天是否已推送过
        LocalDateTime todayStart = LocalDateTime.now().withHour(0).withMinute(0).withSecond(0);
        LocalDateTime todayEnd = LocalDateTime.now().withHour(23).withMinute(59).withSecond(59);

        LambdaQueryWrapper<Product> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Product::getCreateUserId, userId)
                .eq(Product::getStatus, 1)
                .eq(Product::getDeleted, 0)
                .eq(Product::getPushStatus, 1)
                .ge(Product::getPushTime, todayStart)
                .le(Product::getPushTime, todayEnd);

        Long count = productMapper.selectCount(queryWrapper);
        return count == 0;
    }

    /** 保存推送日志，失败不影响主流程 */
    private void savePushLog(Long userId, List<Long> productIds, LocalDateTime pushTime, LocalDateTime expireTime) {
        try {
            com.example.ht.push.entity.PushLog pushLog = new com.example.ht.push.entity.PushLog();
            pushLog.setUserId(userId);
            pushLog.setProductIds(JSONUtil.toJsonStr(productIds));
            pushLog.setProductCount(productIds.size());
            pushLog.setVisibility(2);
            pushLog.setPushTime(pushTime);
            pushLog.setExpireTime(expireTime);
            pushLog.setNotifyCount(0);
            pushLog.setNotifySuccessCount(0);
            pushLog.setCreateTime(LocalDateTime.now());
            pushLogMapper.insert(pushLog);
            log.info("[推送日志] 已持久化，用户ID：{}，商品数量：{}", userId, productIds.size());
        } catch (Exception e) {
            log.warn("[推送日志] 持久化失败，不影响推送主流程", e);
        }
    }


    @Override
    @Transactional
    @Caching(
            evict = {
                    @CacheEvict(value = "userStatistics", key = "#userId"),
                    @CacheEvict(value = "userDynamicStats", key = "#userId")
            }
    )
    public boolean pushProductsForNew(Long userId, List<Long> productIds, Integer visibility, List<Long> customerIds) {
        try {
            log.info("[推送上新] 用户{}开始推送商品，商品数量：{}", userId, productIds.size());

            boolean canPushToday = canPushToday(userId);
            if (!canPushToday) {
                throw new BusinessException(ErrorCode.OPERATION_FAILED, "今日已推送过商品，请明天再试");
            }

            if (productIds.size() > 10) {
                throw new BusinessException(ErrorCode.OPERATION_FAILED, "最多只能推送10个商品");
            }

            LocalDateTime now = LocalDateTime.now();
            LocalDateTime expireTime = now.plusHours(24);

            for (Long productId : productIds) {
                Product product = productMapper.selectById(productId);
                if (product == null) {
                    log.warn("[推送上新] 商品不存在，商品ID：{}", productId);
                    continue;
                }

                if (!product.getCreateUserId().equals(userId)) {
                    log.warn("[推送上新] 用户{}无权限推送商品{}", userId, productId);
                    continue;
                }

                product.setPushStatus(1);
                product.setPushTime(now);
                product.setPushExpireTime(expireTime);
                product.setPushVisibility(visibility);

                if (visibility == 3 && customerIds != null && !customerIds.isEmpty()) {
                    product.setPushCustomers(JSONUtil.toJsonStr(customerIds));
                }

                productMapper.updateById(product);
                // 推送上新只改 push_* 字段，updateById 不刷新 update_time；
                // 按商品自身 create_time/update_time 判定是否今日动态，与 rebuild 口径一致，
                // 避免把非今日创建/更新的上架商品算进 shop_stat.dynamic_num 造成虚增
                publishShopStatChange(userId, productId, 0L, 0L,
                        Integer.valueOf(1).equals(product.getStatus()) && isTodayDynamic(product));
                log.info("[推送上新] 商品{}推送成功", productId);
            }

            savePushLog(userId, productIds, now, expireTime);

            try {
                Product firstProduct = productMapper.selectById(productIds.get(0));
                String productName = firstProduct != null ? firstProduct.getName() : "新品上架";
                User shopUser = userMapper.selectById(userId);
                String shopName = shopUser != null && shopUser.getNickname() != null ? shopUser.getNickname() : "店铺";
                pushNotificationService.sendNewProductNotification(userId, productName, productIds.size(), shopName);
            } catch (Exception e) {
                log.warn("[推送上新] 发送订阅通知异常，不影响推送结果", e);
            }

            log.info("[推送上新] 推送完成，用户ID：{}，商品数量：{}", userId, productIds.size());
            return true;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("[推送上新] 推送失败", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "推送失败");
        }
    }

    @Override
    public List<ProductPushDTO> getMyPushList(Long userId, Integer page, Integer size) {
        try {
            log.info("[我的推送列表] 查询用户{}的推送动态", userId);

            LambdaQueryWrapper<Product> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(Product::getCreateUserId, userId)
                    .eq(Product::getDeleted, 0)
                    .eq(Product::getPushStatus, 1)
                    .gt(Product::getPushExpireTime, LocalDateTime.now())
                    .orderByDesc(Product::getIsPinned)
                    .orderByDesc(Product::getPushTime);

            Page<Product> productPage = new Page<>(page, size);
            IPage<Product> result = productMapper.selectPage(productPage, queryWrapper);
            return convertToPushDTO(result.getRecords(), userId);

        } catch (Exception e) {
            log.error("[我的推送列表] 查询失败", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "查询失败");
        }
    }

    @Override
    public List<ProductPushDTO> getFollowingPushList(Long userId, Integer page, Integer size) {
        try {
            log.info("[关注好友推送列表] 查询用户{}的关注好友推送动态", userId);

            List<Long> followingIds = getFollowingUserIds(userId);
            if (followingIds.isEmpty()) {
                return new ArrayList<>();
            }

            LambdaQueryWrapper<Product> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.in(Product::getCreateUserId, followingIds)
                    .eq(Product::getDeleted, 0)
                    .eq(Product::getPushStatus, 1)
                    .gt(Product::getPushExpireTime, LocalDateTime.now())
                    .and(wrapper -> wrapper
                            .eq(Product::getPushView, 2)
                            .or()
                            .and(subWrapper -> subWrapper
                                    .eq(Product::getPushView, 3)
                                    .apply("JSON_CONTAINS(push_customers, CAST({0} AS JSON))", userId)
                            )
                    )
                    .orderByDesc(Product::getPushTime);

            Page<Product> productPage = new Page<>(page, size);
            IPage<Product> result = productMapper.selectPage(productPage, queryWrapper);
            return convertToPushDTO(result.getRecords(), userId);

        } catch (Exception e) {
            log.error("[关注好友推送列表] 查询失败", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "查询失败");
        }
    }

    @Override
    public PushStatusDTO getTodayPushStatus(Long userId) {
        try {
            LocalDateTime todayStart = LocalDateTime.now().withHour(0).withMinute(0).withSecond(0);
            LocalDateTime todayEnd = LocalDateTime.now().withHour(23).withMinute(59).withSecond(59);

            LambdaQueryWrapper<Product> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(Product::getCreateUserId, userId)
                    .eq(Product::getPushStatus, 1)
                    .ge(Product::getPushTime, todayStart)
                    .le(Product::getPushTime, todayEnd);

            Long todayPushCount = productMapper.selectCount(queryWrapper);

            PushStatusDTO statusDTO = new PushStatusDTO();
            statusDTO.setHasPushedToday(todayPushCount > 0);
            statusDTO.setPushCount(todayPushCount.intValue());
            statusDTO.setRemainingCount(Math.max(0, 10 - todayPushCount.intValue()));
            statusDTO.setCanPushToday(todayPushCount == 0);

            return statusDTO;
        } catch (Exception e) {
            log.error("获取今日推送状态失败", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "获取状态失败");
        }
    }

    private List<Long> getFollowingUserIds(Long userId) {
        try {
            LambdaQueryWrapper<UserFollow> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(UserFollow::getFollowerId, userId)
                    .eq(UserFollow::getStatus, 1)
                    .select(UserFollow::getFollowingId);

            List<UserFollow> followList = userFollowMapper.selectList(queryWrapper);
            return followList.stream()
                    .map(UserFollow::getFollowingId)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("获取关注用户列表失败", e);
            return new ArrayList<>();
        }
    }

    private List<ProductPushDTO> convertToPushDTO(List<Product> products, Long currentUserId) {
        if (products == null || products.isEmpty()) {
            return new ArrayList<>();
        }

        Set<Long> userIds = products.stream()
                .map(Product::getCreateUserId)
                .collect(Collectors.toSet());

        final Map<Long, User> userMap;
        if (!userIds.isEmpty()) {
            userMap = userInfoCacheService.batchGetUsers(userIds);
        } else {
            userMap = new HashMap<>();
        }

        final Set<Long> collectedProductIds;
        if (currentUserId != null) {
            List<Long> productIds = products.stream()
                    .map(Product::getId)
                    .collect(Collectors.toList());

            LambdaQueryWrapper<ProductCollection> collectionWrapper = new LambdaQueryWrapper<>();
            collectionWrapper.eq(ProductCollection::getUserId, currentUserId)
                    .in(ProductCollection::getProductId, productIds);
            List<ProductCollection> collections = productCollectionMapper.selectList(collectionWrapper);

            collectedProductIds = collections.stream()
                    .map(ProductCollection::getProductId)
                    .collect(Collectors.toSet());
        } else {
            collectedProductIds = new HashSet<>();
        }

        return products.stream().map(product -> {
            ProductPushDTO dto = new ProductPushDTO();
            BeanUtils.copyProperties(product, dto);

            dto.setPushTime(product.getPushTime());
            dto.setPushExpireTime(product.getPushExpireTime());
            dto.setPushView(product.getPushView());

            if (StringUtils.hasText(product.getImageList())) {
                try {
                    List<String> imageList = JSONUtil.toList(product.getImageList(), String.class);
                    dto.setImageList(imageList);
                    if (!imageList.isEmpty() && !SingleTransferMediaPolicy.isReferenceTransfer(product)) {
                        dto.setMainImage(imageList.get(0));
                    }
                } catch (Exception e) {
                    log.warn("解析商品图片列表失败", e);
                }
            }
            if (dto.getImageList() == null || dto.getImageList().isEmpty()) {
                List<String> imageList = resolveDocIdListToUrls(parseLongList(product.getImageDocIds()));
                dto.setImageList(imageList);
                if (!imageList.isEmpty() && !SingleTransferMediaPolicy.isReferenceTransfer(product)) {
                    dto.setMainImage(imageList.get(0));
                }
            }

            User user = userMap.get(product.getCreateUserId());
            if (user != null) {
                dto.setUserNickname(user.getNickname());
                dto.setAvatarName(user.getAvatarName());
                dto.setIsVip(user.getIsVip() != null && user.getIsVip() == 1);
            }

            dto.setIsCollected(collectedProductIds.contains(product.getId()));
            return dto;
        }).collect(Collectors.toList());
    }

    @Override
    public ProductPageResult getNewProductsPaged(Integer page, Integer size, Long userId) {
        log.info("[商品查询] 分页查询新上架商品列表，页码：{}，每页大小：{}", page, size);

        try {
            // 构建分页对象
            Page<Product> pageParam = new Page<>(page, size);

            // 构建查询条件
            LambdaQueryWrapper<Product> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(Product::getStatus, 1);
            queryWrapper.eq(Product::getDeleted, 0);
            queryWrapper.orderByDesc(Product::getCreateTime);

            // 执行分页查询
            Page<Product> productPage = productMapper.selectPage(pageParam, queryWrapper);

            String baseDomain = getCachedBaseDomain();

            applyDocImagesToProducts(productPage.getRecords(), baseDomain);
            enrichVipIconUrls(productPage.getRecords(), baseDomain);
            enrichAgentIconUrls(productPage.getRecords());

            // 返回结果
            return new ProductPageResult(
                    (int) productPage.getCurrent(),
                    (int) productPage.getSize(),
                    productPage.getTotal(),
                    productPage.getRecords()
            );

        } catch (Exception e) {
            log.error("[商品查询] 分页查询新上架商品失败", e);
            throw new BusinessException(ErrorCode.BAD_REQUEST, "查询新商品失败: " + e.getMessage());
        }
    }


    @Override
    public List<Product> getUnpublishedProducts(Long userId, String searchWords, Integer page, Integer size) {
        log.info("[商品查询] 查询用户{}的已下架商品列表（回收站），关键词：{}", userId, searchWords);
        Integer offset = null;
        Integer limit = null;
        if (page != null && size != null && page > 0 && size > 0) {
            offset = (page - 1) * size;
            limit = size;
        }
        List<Product> products = productMapper.selectUnpublishedByUserId(userId, searchWords, offset, limit);

        attachSpecStocksFromProductSpecOrInventory(products);

        // 计算显示价格
        productPriceService.calculateDisplayPrices(products, userId);

        enrichCategoriesForProducts(products, userId);

        String baseDomain = getCachedBaseDomain();

        applyDocImagesToProducts(products, baseDomain);
        enrichVipIconUrls(products, baseDomain);
        enrichAgentIconUrls(products);

        return products;
    }

    @Override
    @Transactional
    public boolean refreshProduct(Long id, Long userId) {
        return refreshProduct(id, userId, null, null, null);
    }

    @Override
    @Transactional
    public boolean refreshProduct(Long id, Long userId, Long targetProductId, String position) {
        return refreshProduct(id, userId, targetProductId, position, null);
    }

    @Override
    @Transactional
    public boolean refreshProduct(Long id, Long userId, Long targetProductId, String position, String sortType) {
        try {
            // sortType=created（按发布时间排序）时位置由 create_time 决定，其余口径维持只动 update_time
            boolean byCreated = "created".equalsIgnoreCase(sortType);
            log.info("[商品刷新] 用户{}刷新商品{}，目标位置：{} {}，排序口径：{}", userId, id, targetProductId, position,
                    byCreated ? "created(发布时间)" : "updated(更新时间)");

            // 检查商品是否存在且属于当前用户
            Product product = productMapper.selectById(id);
            if (product == null) {
                throw new BusinessException(ErrorCode.PRODUCT_NOT_FOUND);
            }
            if (!product.getCreateUserId().equals(userId)) {
                throw new BusinessException(ErrorCode.PRODUCT_NOT_BELONG_TO_USER);
            }

            // 检查商品状态，只有已发布的商品才能刷新
            if (product.getStatus() != 1) {
                throw new BusinessException(ErrorCode.OPERATION_FAILED, "只有已发布的商品才能刷新");
            }

            LocalDateTime now = LocalDateTime.now();
            if (byCreated) {
                refreshProductByCreated(product, targetProductId, position, now);
            } else {
                refreshProductByUpdated(product, targetProductId, position, now);
            }

            int result = productMapper.updateById(product);

            if (result <= 0) {
                throw new BusinessException(ErrorCode.OPERATION_FAILED, "刷新失败");
            }
            publishShopStatChange(userId, id, 0L, 0L, true);
            // 刷新改的是 MySQL 的 update_time（created 口径还改 create_time），不刷 ES 会出现
            // "点了刷新、排序却不动"：列表排序读的是 ES 文档里的时间字段，必须同步一次（与置顶 pinProduct 同一写法）。
            syncProductToEsAfterCommit(id);

            log.info("[商品刷新] 商品刷新成功，ID: {}, 用户ID: {}", id, userId);
            return true;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("[商品刷新] 商品刷新异常", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "系统繁忙，请稍后再试");
        }
    }

    /**
     * "按更新时间排序"口径的刷新：只动 update_time。
     * 常规刷新 update_time=now（排到最前）；指定位置 = 目标 update_time 前/后 1 秒
     * （MySQL DATETIME 为秒级精度，±1ms 会被截断，必须 ±1s）。
     */
    private void refreshProductByUpdated(Product product, Long targetProductId, String position, LocalDateTime now) {
        LocalDateTime newUpdateTime = now;
        if (targetProductId != null) {
            Product target = requireRefreshTarget(product, targetProductId);
            boolean isBefore = "before".equalsIgnoreCase(position);
            if (!isBefore && !"after".equalsIgnoreCase(position)) {
                throw new BusinessException(ErrorCode.OPERATION_FAILED, "位置参数无效");
            }
            LocalDateTime baseTime = target.getUpdateTime() != null
                    ? target.getUpdateTime()
                    : (target.getCreateTime() != null ? target.getCreateTime() : now);
            // before = 目标之上 → 目标时间 +1s；after = 目标之下 → 目标时间 -1s
            newUpdateTime = isBefore ? baseTime.plusSeconds(1) : baseTime.minusSeconds(1);
            // 参照商品本身刚刷新过时 +1s 可能落在未来，钳到当前时间
            if (newUpdateTime.isAfter(now)) {
                newUpdateTime = now;
            }
        }
        product.setUpdateTime(newUpdateTime);
    }

    /**
     * "按发布时间排序"口径的刷新：位置由 create_time 决定，且<b>不允许跨时间组移动</b>——
     * 只有"今天"时间组（发布时间倒序下即列表最前的组）内的商品支持刷新移动。
     *
     * <p>① 常规刷新：create_time=now（组内置顶，语义与"编辑=重新发布"一致）；
     * ② 指定位置：create_time=目标 create_time 前/后 1 秒，钳制不跨出今天。</p>
     */
    private void refreshProductByCreated(Product product, Long targetProductId, String position, LocalDateTime now) {
        LocalDate today = now.toLocalDate();
        if (product.getCreateTime() == null || !today.equals(product.getCreateTime().toLocalDate())) {
            // 非今天组的商品刷到顶部/指定位置 = 跨时间组移动，明确拒绝
            throw new BusinessException(ErrorCode.OPERATION_FAILED, "仅今天发布的商品支持刷新排序");
        }
        LocalDateTime newCreateTime = now;
        if (targetProductId != null) {
            Product target = requireRefreshTarget(product, targetProductId);
            boolean isBefore = "before".equalsIgnoreCase(position);
            if (!isBefore && !"after".equalsIgnoreCase(position)) {
                throw new BusinessException(ErrorCode.OPERATION_FAILED, "位置参数无效");
            }
            if (target.getCreateTime() == null || !today.equals(target.getCreateTime().toLocalDate())) {
                throw new BusinessException(ErrorCode.OPERATION_FAILED, "仅同一时间组内的商品可相互调整位置");
            }
            // before = 目标之上 → 目标发布时间 +1s；after = 目标之下 → -1s（秒级精度必须 ±1s）
            newCreateTime = isBefore ? target.getCreateTime().plusSeconds(1) : target.getCreateTime().minusSeconds(1);
            // after 最早商品时 -1s 会跨到昨天 → 钳回今天 00:00:00（仍在今天组内、组内最后）
            if (newCreateTime.toLocalDate().isBefore(today)) {
                newCreateTime = today.atStartOfDay();
            }
            // before 刚发布的商品时 +1s 可能落在未来，钳到当前时间
            if (newCreateTime.isAfter(now)) {
                newCreateTime = now;
            }
        }
        product.setCreateTime(newCreateTime);
        product.setUpdateTime(now);
    }

    /** 刷新指定位置时的目标商品公共校验：存在 / 同属主 / 已发布 / 不能是自己。 */
    private Product requireRefreshTarget(Product product, Long targetProductId) {
        Product target = productMapper.selectById(targetProductId);
        if (target == null) {
            throw new BusinessException(ErrorCode.PRODUCT_NOT_FOUND);
        }
        if (!target.getCreateUserId().equals(product.getCreateUserId())) {
            throw new BusinessException(ErrorCode.PRODUCT_NOT_BELONG_TO_USER);
        }
        if (target.getStatus() != 1) {
            throw new BusinessException(ErrorCode.OPERATION_FAILED, "目标商品未发布，无法作为位置参照");
        }
        if (target.getId().equals(product.getId())) {
            throw new BusinessException(ErrorCode.OPERATION_FAILED, "不能以当前商品自身作为位置参照");
        }
        return target;
    }

    @Override
    public ProductPageResult getProductslist(Integer page, Integer size, Long userId, String searchWords,
                                             String sortType, Boolean priceAscending,
                                             String startTime, String endTime,
                                             String sourceList, String categoryList,Boolean includeSelf) {
        // 构建分页对象
        String startStr = null;
        String endStr = null;

        if (StringUtils.hasText(startTime) && StringUtils.hasText(endTime)) {
            try {
                LocalDateTime start = LocalDate.parse(startTime).atStartOfDay();
                LocalDateTime end = LocalDate.parse(endTime).atTime(23, 59, 59);
                startStr = start.format(FORMATTER);
                endStr = end.format(FORMATTER);
            } catch (Exception e) {
                log.warn("[商品列表] 日期参数解析失败，startTime={}, endTime={}", startTime, endTime, e);
            }
        }

        Page<Product> pageParam = new Page<>(page, size);
        String finalSourceList = strConcatBrackets(sourceList);
        // 【2026-10 变更】分类筛选改为"展开父分类 + 全部子分类"后再下发：
        // 商品只挂二级分类 id，原样传一级分类 id 会让 JSON 交集恒为空（详见 expandCategoryWithDescendants 说明）。
        // 只传二级分类时展开结果就是它自己，输出格式与 strConcatBrackets 一致，SQL 侧无需改动。
        String finalCategoryList = expandCategoryWithDescendants(categoryList, userId);
        List<String> keywordTokens = splitSearchWords(searchWords);
        boolean keywordSearch = StringUtils.hasText(searchWords);

        // 优化：直接查ID列表，避免查询整个UserFollow实体再stream转换
        List<Long> followingUserIds = userFollowMapper.selectFollowingIdsByFollowerId(userId);
        boolean includeSelfInQuery = (includeSelf != null && includeSelf) || keywordSearch;
        List<Long> participantIds;
        if (includeSelfInQuery) {
            // <--- 修复点：将自己加入轮询列表，实现关注人+自己各展示一条的循环排序
            participantIds = new ArrayList<>(followingUserIds);
            if (!participantIds.contains(userId)) {
                participantIds.add(0, userId); // 自己排在最前面
            }
        } else {
            participantIds = followingUserIds;
        }

        if (participantIds == null || participantIds.isEmpty()) {
            return new ProductPageResult(page, size, 0L, new ArrayList<>());
        }

        List<Long> roundRobinParticipantIds = participantIds.size() > ROUND_ROBIN_MAX_USERS
                ? new ArrayList<>(participantIds.subList(0, ROUND_ROBIN_MAX_USERS))
                : participantIds;

        List<String> productIds;
        long total;

        // 综合排序：轮询模式，关注人（含自己）各展示一条，循环展示
        if ("comprehensive".equalsIgnoreCase(sortType) && !keywordSearch) {
            pageParam.setSearchCount(false);
            productIds = productMapper.selectFollowingProductIdsRoundRobin(
                    pageParam, searchWords, keywordTokens, startStr, endStr,
                    finalSourceList, finalCategoryList, roundRobinParticipantIds
            );
            // 延迟获取total，使用缓存
            total = getCachedProductCount(
                    userId, searchWords, keywordTokens, sortType, priceAscending,
                    startStr, endStr, finalSourceList, finalCategoryList, participantIds
            );
        } else {
            // 价格/时间排序：先按排序规则查ID，再回表
            pageParam.setSearchCount(false);
            if (keywordSearch) {
                pageParam.setSize(size + 1L);
            }
            productIds = productMapper.selectFollowingProductIdsOptimized(
                    pageParam, userId, searchWords, keywordTokens, sortType, priceAscending,
                    startStr, endStr, finalSourceList, finalCategoryList, participantIds
            );
            if (keywordSearch) {
                boolean hasMore = productIds != null && productIds.size() > size;
                if (hasMore) {
                    productIds = new ArrayList<>(productIds.subList(0, size));
                    total = (long) page * size + 1;
                } else {
                    total = (long) ((page - 1) * size + (productIds == null ? 0 : productIds.size()));
                }
            } else {
                total = getCachedProductCount(
                        userId, searchWords, keywordTokens, sortType, priceAscending,
                        startStr, endStr, finalSourceList, finalCategoryList, participantIds
                );
            }
        }

        if (productIds == null || productIds.isEmpty()) {
            return new ProductPageResult(page, size, 0L, new ArrayList<>());
        }

        List<Product> productList = productMapper.selectFollowingProductsByIds(productIds, sortType, priceAscending, userId);
        Page<Product> productPage = new Page<>(pageParam.getCurrent(), size, total);
        productPage.setRecords(productList);

        // 2. 获取当前页的数据
        List<Product> products = productPage.getRecords();

        attachSpecStocksFromProductSpecOrInventory(products);

        // 3. 为每个商品计算显示价
        productPriceService.calculateDisplayPrices(products, userId);

        // 4. 如果有其他业务逻辑
        enrichCategoriesForProducts(products, userId);

        String baseDomain = getCachedBaseDomain();

        applyDocImagesToProducts(products, baseDomain);
        enrichVipIconUrls(products, baseDomain);
        enrichAgentIconUrls(products);

        // 5. 将处理后的数据设置回 Page 对象
        productPage.setRecords(products);

        return new ProductPageResult(
                (int) productPage.getCurrent(),
                (int) productPage.getSize(),
                productPage.getTotal(),
                productPage.getRecords()
        );
    }

    /**
     * 查询商品列表（ES 优先版）
     * <p>
     * 优先通过 Elasticsearch（索引 products）查询关注用户（含自己）的商品列表；
     * 仅当 ES 查询异常时，按"降级 MySQL 查询"开关决定是否回落到数据库查询
     * （原 getProductslist 逻辑，不做任何改动）。
     */
    @Override
    public ProductPageResult getProductslistWithEs(Integer page, Integer size, Long userId, String searchWords,
                                                   String sortType, Boolean priceAscending,
                                                   String startTime, String endTime,
                                                   String sourceList, String categoryList, Boolean includeSelf) {
        Exception esFailure = null;
        ProductPageResult esResult = null;
        try {
            esResult = getProductslistFromEs(
                    page, size, userId, searchWords, sortType, priceAscending,
                    startTime, endTime, sourceList, categoryList, includeSelf);
            if (esResult != null && esResult.getProducts() != null && !esResult.getProducts().isEmpty()) {
                return esResult;
            }
            if (esResult == null) {
                // ES 返回 null 视为查询失败，统一走降级判断
                throw new IllegalStateException("ES查询商品列表返回null");
            }
            // ES 查询成功但结果为空（如 ES 索引滞后于数据库），开启降级开关时回落到数据库查询
            log.warn("[商品列表] ES查询商品列表结果为空，尝试降级MySQL查询: userId={}, searchWords={}, sortType={}",
                    userId, searchWords, sortType);
        } catch (Exception e) {
            esFailure = e;
            log.warn("[商品列表] ES查询失败: userId={}, searchWords={}, sortType={}",
                    userId, searchWords, sortType, e);
        }
        if (mysqlQueryFallbackEnabled()) {
            // 降级到数据库查询
            return getProductslist(page, size, userId, searchWords, sortType, priceAscending,
                    startTime, endTime, sourceList, categoryList, includeSelf);
        }
        if (esFailure != null) {
            // 降级开关关闭：不理会降级查询，向上抛出异常
            throw new RuntimeException("ES查询商品列表失败，且降级MySQL查询开关未开启", esFailure);
        }
        return esResult != null ? esResult : new ProductPageResult(page, size, 0L, new ArrayList<>());
    }

    /**
     * 通过 Elasticsearch（索引 products）查询关注用户（含自己）的商品列表，并复用原有增强逻辑。
     * 与数据库一致，采用「每个用户轮询展示」模式：无论综合/价格/时间排序、有无关键词，
     * 均按关注人（含自己）各展示一条、循环往复，见 getProductslistFromEsRoundRobin。
     */
    private ProductPageResult getProductslistFromEs(Integer page, Integer size, Long userId, String searchWords,
                                                    String sortType, Boolean priceAscending,
                                                    String startTime, String endTime,
                                                    String sourceList, String categoryList, Boolean includeSelf) {
        // 1. 构建参与用户列表（关注人 + 自己），与数据库查询逻辑保持一致
        List<Long> followingUserIds = userFollowMapper.selectFollowingIdsByFollowerId(userId);
        boolean keywordSearch = StringUtils.hasText(searchWords);
        boolean includeSelfInQuery = (includeSelf != null && includeSelf) || keywordSearch;
        List<Long> participantIds;
        if (includeSelfInQuery) {
            participantIds = new ArrayList<>(followingUserIds);
            if (!participantIds.contains(userId)) {
                participantIds.add(0, userId); // 自己排在最前面
            }
        } else {
            participantIds = followingUserIds;
        }
        if (participantIds == null || participantIds.isEmpty()) {
            return new ProductPageResult(page, size, 0L, new ArrayList<>());
        }

        // 2. 将逗号分隔的来源/分类参数转为 List
        //    分类同样先展开"父分类 + 全部子分类"，与店铺列表/图搜口径一致（见 splitCategoryFilter 说明）
        List<String> sourceTokens = splitCommaList(sourceList);
        List<String> categoryTokens = splitCategoryFilter(categoryList);

        // 3. 与数据库一致，按「关注人（含自己）各展示一条、循环展示」轮询；
        //    无论综合/价格/时间排序、有无关键词，均采用轮询模式（getProductslistFromEsRoundRobin）
        return getProductslistFromEsRoundRobin(page, size, userId,
                searchWords, sortType, priceAscending,
                startTime, endTime, sourceTokens, categoryTokens, participantIds);
    }

    /**
     * ES「每个用户轮询展示」：关注人（含自己）各展示一条，循环往复；
     * 支持任意排序条件（综合/价格/时间）与关键词搜索，每用户内部按对应排序取前 N 条，
     * 与数据库 selectRoundRobinFollowingProductIds 逻辑保持一致（ROUND_ROBIN_MAX_USERS=50）。
     */
    private ProductPageResult getProductslistFromEsRoundRobin(Integer page, Integer size, Long userId,
                                                              String searchWords, String sortType, Boolean priceAscending,
                                                              String startTime, String endTime,
                                                              List<String> sourceTokens, List<String> categoryTokens,
                                                              List<Long> participantIds) {
        int safePage = page == null || page <= 0 ? 1 : page;
        int safeSize = size == null || size <= 0 ? 20 : size;
        int globalOffset = (safePage - 1) * safeSize;

        // 限制参与轮询的用户数，超出部分截断（与数据库 selectRoundRobinFollowingProductIds 一致）
        List<Long> limitedIds = participantIds.size() > ROUND_ROBIN_MAX_USERS
                ? participantIds.subList(0, ROUND_ROBIN_MAX_USERS)
                : participantIds;
        if (limitedIds.isEmpty()) {
            return new ProductPageResult(page, size, 0L, new ArrayList<>());
        }

        // 每个用户需查询的条数（与数据库 perUserLimit 算法一致，上限200），单次赋值保证 lambda 可捕获
        int perUserLimit = Math.min(
                Math.max(1, (int) Math.ceil((double) (globalOffset + safeSize) / limitedIds.size()) + 1),
                200);

        // 优化点：per-user 查询相互独立，并行提交到专用线程池，避免串行 50 次 ES 查询拖慢接口。
        // 每个用户内部按传入排序条件 + 置顶优先，每用户取前 perUserLimit 条。
        Map<Long, CompletableFuture<org.springframework.data.domain.Page<ProductDocument>>> userQueryFutures =
                new HashMap<>();
        for (Long uid : limitedIds) {
            if (uid == null) {
                continue;
            }
            userQueryFutures.put(uid, CompletableFuture.supplyAsync(() -> {
                try {
                    return productEsService.searchProductsList(
                            Collections.singletonList(uid), searchWords, sortType, priceAscending,
                            startTime, endTime, sourceTokens, categoryTokens, 1, perUserLimit);
                } catch (Exception e) {
                    log.warn("[商品列表-轮询] 用户{}的ES查询失败，跳过该用户", uid, e);
                    return null;
                }
            }, productEsQueryExecutor));
        }

        // 全局总数：与数据库 getCachedProductCount(participantIds) 语义一致（统计全部参与用户）。
        // ES 的 totalElements 是不受 size 截断的匹配总数，因此当参与用户未超 50（未截断）时，
        // 各用户 total 之和 userSumTotal 与全量 count 完全一致，可省略一次单独的 count 查询。
        boolean needSeparateCount = participantIds.size() > limitedIds.size();
        CompletableFuture<Long> countFuture = null;
        if (needSeparateCount) {
            countFuture = CompletableFuture.supplyAsync(() -> {
                try {
                    org.springframework.data.domain.Page<ProductDocument> countPage = productEsService.searchProductsList(
                            participantIds, searchWords, sortType, priceAscending,
                            startTime, endTime, sourceTokens, categoryTokens, 1, 1);
                    return countPage != null ? countPage.getTotalElements() : 0L;
                } catch (Exception e) {
                    log.warn("[商品列表-轮询] ES总数统计失败，后续按用户合计兜底", e);
                    return 0L;
                }
            }, productEsQueryExecutor);
        }

        // 等待并行查询结果并汇总（future 内部已捕获异常返回 null，join 不会抛出）
        Map<Long, Queue<ProductDocument>> docsByUser = new LinkedHashMap<>();
        long userSumTotal = 0L;
        for (Map.Entry<Long, CompletableFuture<org.springframework.data.domain.Page<ProductDocument>>> entry
                : userQueryFutures.entrySet()) {
            org.springframework.data.domain.Page<ProductDocument> userPage = entry.getValue().join();
            if (userPage != null) {
                userSumTotal += userPage.getTotalElements();
                if (userPage.getContent() != null && !userPage.getContent().isEmpty()) {
                    docsByUser.put(entry.getKey(), new LinkedList<>(userPage.getContent()));
                }
            }
        }
        if (docsByUser.isEmpty()) {
            return new ProductPageResult(page, size, 0L, new ArrayList<>());
        }
        long total = countFuture != null ? countFuture.join() : 0L;
        if (total == 0L) {
            total = userSumTotal; // 截断发生时 count 查询失败，用按用户合计兜底
        }

        // 轮询：每个用户各取一条，循环往复
        List<ProductDocument> orderedDocs = new ArrayList<>(globalOffset + safeSize);
        boolean appended;
        do {
            appended = false;
            for (Long uid : limitedIds) {
                Queue<ProductDocument> queue = docsByUser.get(uid);
                if (queue != null && !queue.isEmpty()) {
                    orderedDocs.add(queue.poll());
                    appended = true;
                    if (orderedDocs.size() >= globalOffset + safeSize) {
                        break;
                    }
                }
            }
        } while (appended && orderedDocs.size() < globalOffset + safeSize);

        // 截取当前页
        List<ProductDocument> pageDocs;
        if (orderedDocs.size() <= globalOffset) {
            pageDocs = new ArrayList<>();
        } else {
            pageDocs = new ArrayList<>(orderedDocs.subList(globalOffset, Math.min(orderedDocs.size(), globalOffset + safeSize)));
        }

        // 文档转商品实体
        List<Product> products = pageDocs.stream()
                .map(doc -> productEsService.convertToProduct(doc))
                .collect(Collectors.toList());

        // 复用与数据库查询一致的增强逻辑（卖家用户信息、显示价、分类、图片、VIP/代理商图标）。
        // 规格库存（specDetailList/inventory）由同步时冗余进 ES 文档，convertToProduct 已直接带出，不再回表
        enrichUserInfoForProducts(products);
        productPriceService.calculateDisplayPrices(products, userId);
        enrichCategoriesForProducts(products, userId);
        String baseDomain = getCachedBaseDomain();
        applyDocImagesToProducts(products, baseDomain);
        enrichVipIconUrls(products, baseDomain);
        enrichAgentIconUrls(products);

        return new ProductPageResult(safePage, safeSize, total, products);
    }

    /**
     * 将逗号分隔的字符串转为去重后的 List
     */
    private List<String> splitCommaList(String str) {
        if (!StringUtils.hasText(str)) {
            return Collections.emptyList();
        }
        return Arrays.stream(str.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * ES 侧的「分类筛选 token 列表」：先做"父分类 + 全部子分类"展开，再拆成 id 列表。
     *
     * <p><b>为什么要单独一个方法</b>：{@link #expandCategoryWithDescendants} 返回的是
     * JSON 数组串（{@code "[18567,18568]"}，供 SQL 的 JSON_CONTAINS 直接使用），
     * 而 ES 查询需要的是纯 id 字符串列表；直接在 {@code splitCommaList} 上拼会把方括号
     * 当成 id 的一部分（得到 {@code "[18567"}），导致 ES 侧一条都匹配不上。</p>
     *
     * <p><b>与 MySQL 分支的一致性</b>：两边都先展开再筛选，因此"点一级分类也能看到挂在
     * 子分类下的商品"在 DB 路径与 ES 路径同时成立，不会出现口径分裂。</p>
     *
     * @param categoryList 前端传入的分类筛选（逗号串，可能是一级分类 id）
     * @return 展开后的 id 列表（含自身与全部下级）；无参数时为空列表
     */
    private List<String> splitCategoryFilter(String categoryList) {
        String expanded = expandCategoryWithDescendants(categoryList, null);
        if (!StringUtils.hasText(expanded)) {
            return Collections.emptyList();
        }
        // 展开成功时是 JSON 数组串，去掉方括号后再按逗号拆；未展开时原样拆，两者都能正确处理
        String normalized = expanded.replace("[", "").replace("]", "");
        return splitCommaList(normalized);
    }

    /**
     * 是否允许 ES 查询失败时降级到 MySQL 查询（由"降级 MySQL 查询"开关控制）。
     * ES 查询本身无条件执行，仅当 ES 查询异常时按此开关决定是否走 MySQL 兜底。
     */
    private boolean mysqlQueryFallbackEnabled() {
        return elasticsearchConfig != null
                && elasticsearchConfig.isMysqlFallbackEnabled();
    }

    @Override
    public ProductPageResult getNewProductsWithEs(Long shopUserId, Long currentUserId, String keyword, Integer page, Integer size) {
        return getNewProductsWithEs(shopUserId, currentUserId, keyword, null, null, null, null, page, size);
    }

    @Override
    public ProductPageResult getNewProductsWithEs(Long shopUserId, Long currentUserId, String keyword,
                                                  String startTime, String endTime,
                                                  String sourceList, String categoryList,
                                                  Integer page, Integer size) {
        Exception esFailure = null;
        ProductPageResult esResult = null;
        try {
            esResult = getNewProductsFromEs(shopUserId, currentUserId, keyword,
                    startTime, endTime, sourceList, categoryList, page, size);
        } catch (Exception e) {
            esFailure = e;
            log.warn("[商品查询] ES查询上新商品失败: shopUserId={}, keyword={}", shopUserId, keyword, e);
        }
        // TODO 统一走 ES：降级 MySQL 逻辑按需求停用
        // if (mysqlQueryFallbackEnabled()) {
        //     return getNewProducts(shopUserId, currentUserId, keyword, startTime, endTime, sourceList, categoryList, page, size);
        // }
        if (esFailure != null) {
            throw new RuntimeException("ES查询上新商品失败", esFailure);
        }
        return esResult != null ? esResult : new ProductPageResult(page, size, 0L, new ArrayList<>());
    }

    @Override
    public ProductPageResult getNewProductsWithEs(Long shopUserId, Long currentUserId, String keyword,
                                                  String startTime, String endTime,
                                                  String sourceList, String categoryList,
                                                  String brand,
                                                  Integer page, Integer size) {
        String brandPattern = LikePatternEscaper.escapeOrNull(brand);
        if (brandPattern == null) {
            // 没有品牌筛选：原样走 ES 路径，行为与上面 9 参重载完全一致
            return getNewProductsWithEs(shopUserId, currentUserId, keyword,
                    startTime, endTime, sourceList, categoryList, page, size);
        }
        // 需求11.1-28：品牌筛选按「商品名 LIKE 包含」过滤，ES 文档侧不做该字段筛选，
        // 走带品牌条件的数据库查询（内存过滤会把 total 与分页都算错）。
        return getNewProducts(shopUserId, currentUserId, keyword,
                startTime, endTime, sourceList, categoryList, brandPattern, page, size);
    }

    private ProductPageResult getNewProductsFromEs(Long shopUserId, Long currentUserId, String keyword,
                                                   String startTime, String endTime,
                                                   String sourceList, String categoryList,
                                                   Integer page, Integer size) {
        // ES 上新：按创建时间倒序（sortType=time）
        org.springframework.data.domain.Page<ProductDocument> esPage = productEsService.searchProductsList(
                Collections.singletonList(shopUserId), keyword, "time", false,
                startTime, endTime, splitCommaList(sourceList), splitCategoryFilter(categoryList), page, size);
        if (esPage == null || esPage.getContent() == null || esPage.getContent().isEmpty()) {
            return new ProductPageResult(page, size, 0L, new ArrayList<>());
        }
        List<Product> products = esPage.getContent().stream()
                .map(doc -> productEsService.convertToProduct(doc))
                .collect(Collectors.toList());
        // 与数据库查询一致的增强逻辑（ES 文档已冗余规格，跳过规格回表）
        enrichProductsConsolidated(products, currentUserId, true);
        applyListThumbnailUrls(products, SHOP_LIST_THUMBNAIL_WIDTH);
        return new ProductPageResult(page, size, esPage.getTotalElements(), products);
    }

    @Override
    public ProductPageResult getProductsByPriceWithEs(Long shopUserId, Long currentUserId, String keyword, Boolean ascending,
                                                      Integer page, Integer size) {
        return getProductsByPriceWithEs(shopUserId, currentUserId, keyword, ascending, null, null, null, null, page, size);
    }

    @Override
    public ProductPageResult getProductsByPriceWithEs(Long shopUserId, Long currentUserId, String keyword, Boolean ascending,
                                                      String startTime, String endTime,
                                                      String sourceList, String categoryList,
                                                      Integer page, Integer size) {
        Exception esFailure = null;
        ProductPageResult esResult = null;
        try {
            esResult = getProductsByPriceFromEs(shopUserId, currentUserId, keyword, ascending,
                    startTime, endTime, sourceList, categoryList, page, size);
        } catch (Exception e) {
            esFailure = e;
            log.warn("[商品查询] ES查询价格排序商品失败: shopUserId={}, keyword={}", shopUserId, keyword, e);
        }
        // 统一走 ES：降级 MySQL 逻辑按需求停用（保留备查）
        // if (mysqlQueryFallbackEnabled()) {
        //     return getProductsByPrice(shopUserId, currentUserId, keyword, ascending, startTime, endTime, sourceList, categoryList, page, size);
        // }
        if (esFailure != null) {
            throw new RuntimeException("ES查询价格排序商品失败", esFailure);
        }
        return esResult != null ? esResult : new ProductPageResult(page, size, 0L, new ArrayList<>());
    }

    @Override
    public ProductPageResult getProductsByPriceWithEs(Long shopUserId, Long currentUserId, String keyword, Boolean ascending,
                                                      String startTime, String endTime,
                                                      String sourceList, String categoryList,
                                                      String brand,
                                                      Integer page, Integer size) {
        String brandPattern = LikePatternEscaper.escapeOrNull(brand);
        if (brandPattern == null) {
            // 没有品牌筛选：原样走 ES 路径，行为与上面 9 参重载完全一致
            return getProductsByPriceWithEs(shopUserId, currentUserId, keyword, ascending,
                    startTime, endTime, sourceList, categoryList, page, size);
        }
        // 需求11.1-28：品牌筛选走带品牌条件的数据库查询，原因同 getNewProductsWithEs
        return getProductsByPrice(shopUserId, currentUserId, keyword, ascending,
                startTime, endTime, sourceList, categoryList, brandPattern, page, size);
    }

    private ProductPageResult getProductsByPriceFromEs(Long shopUserId, Long currentUserId, String keyword, Boolean ascending,
                                                       String startTime, String endTime,
                                                       String sourceList, String categoryList,
                                                       Integer page, Integer size) {
        // ES 价格排序（sortType=price）
        org.springframework.data.domain.Page<ProductDocument> esPage = productEsService.searchProductsList(
                Collections.singletonList(shopUserId), keyword, "price", ascending,
                startTime, endTime, splitCommaList(sourceList), splitCategoryFilter(categoryList), page, size);
        if (esPage == null || esPage.getContent() == null || esPage.getContent().isEmpty()) {
            return new ProductPageResult(page, size, 0L, new ArrayList<>());
        }
        List<Product> products = esPage.getContent().stream()
                .map(doc -> productEsService.convertToProduct(doc))
                .collect(Collectors.toList());
        // ES 文档已冗余规格，跳过规格回表
        enrichProductsConsolidated(products, currentUserId, true);
        applyListThumbnailUrls(products, SHOP_LIST_THUMBNAIL_WIDTH);
        return new ProductPageResult(page, size, esPage.getTotalElements(), products);
    }

    @Override
    public ProductPageResult getMyShopProductsByUserIdWithEs(Long shopUserId, Long currentUserId, String keyword,
                                                             String startTime, String endTime,
                                                             String sourceList, String categoryList,
                                                             Integer page, Integer size) {
        Exception esFailure = null;
        ProductPageResult esResult = null;
        try {
            esResult = getMyShopProductsByUserIdFromEs(shopUserId, currentUserId, keyword,
                    startTime, endTime, sourceList, categoryList, page, size);
        } catch (Exception e) {
            esFailure = e;
            log.warn("[商品查询] ES查询店铺商品列表失败: shopUserId={}, keyword={}", shopUserId, keyword, e);
        }
        // 统一走 ES：降级 MySQL 逻辑停用（保留备查）
        // if (mysqlQueryFallbackEnabled()) {
        //     long tFallback = System.currentTimeMillis();
        //     ProductPageResult fallbackResult = getMyShopProductsByUserId(
        //             shopUserId, currentUserId, keyword, startTime, endTime, sourceList, categoryList, page, size);
        //     log.info("[性能] 店铺商品列表 MySQL降级 耗时={}ms, page={}, size={}",
        //             System.currentTimeMillis() - tFallback, page, size);
        //     return fallbackResult;
        // }
        if (esFailure != null) {
            throw new RuntimeException("ES查询店铺商品列表失败", esFailure);
        }
        return esResult != null ? esResult : new ProductPageResult(page, size, 0L, new ArrayList<>());
    }

    @Override
    public ProductPageResult getMyShopProductsByUserIdWithEs(Long shopUserId, Long currentUserId, String keyword,
                                                             String startTime, String endTime,
                                                             String sourceList, String categoryList,
                                                             String brand,
                                                             Integer page, Integer size) {
        String brandPattern = LikePatternEscaper.escapeOrNull(brand);
        if (brandPattern == null) {
            // 没有品牌筛选：原样走 ES 路径，行为与上面 9 参重载完全一致
            return getMyShopProductsByUserIdWithEs(shopUserId, currentUserId, keyword,
                    startTime, endTime, sourceList, categoryList, page, size);
        }
        // 需求11.1-28：品牌筛选走带品牌条件的数据库查询（Lite 版，与访客侧同一个 SQL 家族），
        // 保证"共N条"与本页商品来自同一套过滤条件
        return getMyShopProductsByUserIdLite(shopUserId, currentUserId, keyword,
                startTime, endTime, sourceList, categoryList, brandPattern, page, size);
    }

    @Override
    public ProductPageResult getMyShopProductsByUserIdWithEsByUpdateTime(Long shopUserId, Long currentUserId, String keyword,
                                                                        String startTime, String endTime,
                                                                        String sourceList, String categoryList,
                                                                        String brand,
                                                                        Integer page, Integer size) {
        // 区别只是访客侧不排除置顶商品。
        String brandPattern = LikePatternEscaper.escapeOrNull(brand);
        if (brandPattern != null) {
            // 品牌筛选走 DB（与品牌重载同源）：DB 侧没有"全局更新时间"口径，退化为原有查询。
            return getMyShopProductsByUserIdLite(shopUserId, currentUserId, keyword,
                    startTime, endTime, sourceList, categoryList, brandPattern, page, size);
        }
        Exception esFailure = null;
        ProductPageResult esResult = null;
        try {
            esResult = getMyShopProductsByUserIdFromEsByUpdateTime(shopUserId, currentUserId, keyword,
                    startTime, endTime, sourceList, categoryList, page, size);
        } catch (Exception e) {
            esFailure = e;
            log.warn("[商品查询] ES查询店铺商品列表(更新时间)失败: shopUserId={}, keyword={}", shopUserId, keyword, e);
        }
        if (esFailure != null) {
            throw new RuntimeException("ES查询店铺商品列表（更新时间）失败", esFailure);
        }
        return esResult != null ? esResult : new ProductPageResult(page, size, 0L, new ArrayList<>());
    }

    /** 与 {@link #getMyShopProductsByUserIdFromEs} 同流程，只把排序/过滤口径换成"全局更新时间"。 */
    private ProductPageResult getMyShopProductsByUserIdFromEsByUpdateTime(Long shopUserId, Long currentUserId, String keyword,
                                                                         String startTime, String endTime,
                                                                         String sourceList, String categoryList,
                                                                         Integer page, Integer size) {
        long t0 = System.currentTimeMillis();
        // 【合并 9.10websock → genter/1.0.0 冲突解决（2026-10-26）】与上面
        // getMyShopProductsExcludePinnedFromEsByUpdateTime 同一口径：
        //   方法名取 theirs（...ByUpdateTime，合并后的接口里只保留这一族），
        //   分类参数保留 ours 的 splitCategoryFilter（父分类 + 全部子分类展开后再拆 id）。
        org.springframework.data.domain.Page<ProductDocument> esPage = productEsService.searchMyShopProductsByUpdateTime(
                shopUserId, keyword, startTime, endTime, splitCommaList(sourceList), splitCategoryFilter(categoryList), page, size);
        long tEs = System.currentTimeMillis();
        if (esPage == null || esPage.getContent() == null || esPage.getContent().isEmpty()) {
            log.info("[性能] 店铺商品列表(ES/更新时间) ES查询={}ms, 结果为空, page={}, size={}",
                    tEs - t0, page, size);
            return new ProductPageResult(page, size, 0L, new ArrayList<>());
        }
        List<Product> products = esPage.getContent().stream()
                .map(doc -> productEsService.convertToProduct(doc))
                .collect(Collectors.toList());
        // 与数据库查询一致的增强逻辑（ES 文档已冗余规格，跳过规格回表）
        enrichProductsConsolidated(products, currentUserId, true);
        enrichShareTime(products, currentUserId);
        applyListThumbnailUrls(products, SHOP_LIST_THUMBNAIL_WIDTH);
        log.info("[性能] 店铺商品列表(ES/更新时间) ES查询={}ms, 组装增强={}ms, 总耗时={}ms, page={}, size={}, 条数={}",
                tEs - t0, System.currentTimeMillis() - tEs, System.currentTimeMillis() - t0,
                page, size, products.size());
        return new ProductPageResult(page, size, esPage.getTotalElements(), products);
    }

    private ProductPageResult getMyShopProductsByUserIdFromEs(Long shopUserId, Long currentUserId, String keyword,
                                                              String startTime, String endTime,
                                                              String sourceList, String categoryList,
                                                              Integer page, Integer size) {
        long t0 = System.currentTimeMillis();
        // ES 综合排序：置顶优先 + 更新时间倒序
        org.springframework.data.domain.Page<ProductDocument> esPage = productEsService.searchMyShopProducts(
                shopUserId, keyword, startTime, endTime, splitCommaList(sourceList), splitCategoryFilter(categoryList), page, size);
        long tEs = System.currentTimeMillis();
        if (esPage == null || esPage.getContent() == null || esPage.getContent().isEmpty()) {
            log.info("[性能] 店铺商品列表(ES) ES查询={}ms, 结果为空(可能触发MySQL降级), page={}, size={}",
                    tEs - t0, page, size);
            return new ProductPageResult(page, size, 0L, new ArrayList<>());
        }
        List<Product> products = esPage.getContent().stream()
                .map(doc -> productEsService.convertToProduct(doc))
                .collect(Collectors.toList());
        // 与数据库查询一致的增强逻辑（ES 文档已冗余规格，跳过规格回表）
        enrichProductsConsolidated(products, currentUserId, true);
        enrichShareTime(products, currentUserId);
        applyListThumbnailUrls(products, SHOP_LIST_THUMBNAIL_WIDTH);
        log.info("[性能] 店铺商品列表(ES) ES查询={}ms, 组装增强={}ms, 总耗时={}ms, page={}, size={}, 条数={}",
                tEs - t0, System.currentTimeMillis() - tEs, System.currentTimeMillis() - t0,
                page, size, products.size());
        return new ProductPageResult(page, size, esPage.getTotalElements(), products);
    }

    @Override
    public ProductPageResult getMyShopProductsByUserIdLiteWithEs(Long shopUserId, Long currentUserId, String keyword,
                                                                 String startTime, String endTime,
                                                                 String sourceList, String categoryList,
                                                                 Integer page, Integer size) {
        Exception esFailure = null;
        ProductPageResult esResult = null;
        try {
            esResult = getMyShopProductsByUserIdLiteFromEs(shopUserId, currentUserId, keyword,
                    startTime, endTime, sourceList, categoryList, page, size);
        } catch (Exception e) {
            esFailure = e;
            log.warn("[商品查询] ES查询店铺商品列表(Lite)失败: shopUserId={}, keyword={}", shopUserId, keyword, e);
        }
        // 统一走 ES：降级 MySQL 逻辑按需求停用（保留备查）
        // if (mysqlQueryFallbackEnabled()) {
        //     return getMyShopProductsByUserIdLite(shopUserId, currentUserId, keyword, startTime, endTime, sourceList, categoryList, page, size);
        // }
        if (esFailure != null) {
            throw new RuntimeException("ES查询店铺商品列表(Lite)失败", esFailure);
        }
        return esResult != null ? esResult : new ProductPageResult(page, size, 0L, new ArrayList<>());
    }

    private ProductPageResult getMyShopProductsByUserIdLiteFromEs(Long shopUserId, Long currentUserId, String keyword,
                                                                  String startTime, String endTime,
                                                                  String sourceList, String categoryList,
                                                                  Integer page, Integer size) {
        org.springframework.data.domain.Page<ProductDocument> esPage = productEsService.searchMyShopProducts(
                shopUserId, keyword, startTime, endTime, splitCommaList(sourceList), splitCategoryFilter(categoryList), page, size);
        if (esPage == null || esPage.getContent() == null || esPage.getContent().isEmpty()) {
            return new ProductPageResult(page, size, 0L, new ArrayList<>());
        }
        List<Product> products = esPage.getContent().stream()
                .map(doc -> productEsService.convertToProduct(doc))
                .collect(Collectors.toList());
        // 与 Lite 数据库查询一致的增强逻辑
        String baseDomain = getCachedBaseDomain();
        applyDocImagesToProducts(products, baseDomain);
        enrichShareTime(products, currentUserId);
        applyListThumbnailUrls(products, SHOP_LIST_THUMBNAIL_WIDTH);
        return new ProductPageResult(page, size, esPage.getTotalElements(), products);
    }

    @Override
    public long countMyShopProductsByUserIdWithEs(Long shopUserId, Long currentUserId, String keyword,
                                                  String startTime, String endTime,
                                                  String sourceList, String categoryList) {
        try {
            long count = productEsService.countMyShopProducts(shopUserId, keyword, startTime, endTime,
                    splitCommaList(sourceList), splitCategoryFilter(categoryList));
            log.info("[商品查询] ES统计店铺商品总数: shopUserId={}, count={}", shopUserId, count);
            return count;
        } catch (Exception e) {
            log.warn("[商品查询] ES统计店铺商品总数失败: shopUserId={}", shopUserId, e);
            if (mysqlQueryFallbackEnabled()) {
                return countMyShopProductsByUserId(shopUserId, currentUserId, keyword, startTime, endTime, sourceList, categoryList);
            }
            throw new RuntimeException("ES统计店铺商品总数失败，且降级MySQL查询开关未开启", e);
        }
    }

    @Override
    public ProductPageResult getPinnedProductsByUserIdWithEs(Long shopUserId, Long currentUserId, Integer page, Integer size) {
        // 需求变更：数据库只写不读——置顶商品查询只走 ES，不再降级 MySQL。
        // ES 查询成功即返回（无置顶数据返回空）；ES 查询异常直接抛错，不回退数据库。
        try {
            ProductPageResult esResult = getPinnedProductsByUserIdFromEs(shopUserId, currentUserId, page, size);
            return esResult != null ? esResult : new ProductPageResult(page, size, 0L, new ArrayList<>());
        } catch (Exception e) {
            log.error("[商品查询] ES查询置顶商品失败，不再降级MySQL: shopUserId={}", shopUserId, e);
            throw new RuntimeException("ES查询置顶商品失败", e);
        }
        // ↓↓↓ 原 MySQL 降级兜底逻辑，按需求注释停用，保留供回滚 ↓↓↓
        // Exception esFailure = null;
        // ProductPageResult esResult = null;
        // try {
        //     esResult = getPinnedProductsByUserIdFromEs(shopUserId, currentUserId, page, size);
        //     if (esResult != null && esResult.getProducts() != null && !esResult.getProducts().isEmpty()) {
        //         return esResult;
        //     }
        //     log.warn("[商品查询] ES查询置顶商品结果为空，尝试降级MySQL查询: shopUserId={}", shopUserId);
        // } catch (Exception e) {
        //     esFailure = e;
        //     log.warn("[商品查询] ES查询置顶商品失败: shopUserId={}", shopUserId, e);
        // }
        // if (mysqlQueryFallbackEnabled()) {
        //     return getPinnedProductsByUserId(shopUserId, currentUserId, page, size);
        // }
        // if (esFailure != null) {
        //     throw new RuntimeException("ES查询置顶商品失败，且降级MySQL查询开关未开启", esFailure);
        // }
        // return esResult != null ? esResult : new ProductPageResult(page, size, 0L, new ArrayList<>());
    }

    /**
     * 置顶商品的数据库查询（ES 兜底路径）：已上架 + 未删除 + is_pinned=1，按更新时间倒序。
     * 与 ES 查询保持同一套过滤条件，避免置顶集合页在 ES 不可用时空白。
     * （已停用：数据库只写不读，置顶区查询只走 ES；此方法保留供回滚，当前无调用方。）
     */
    private ProductPageResult getPinnedProductsByUserId(Long shopUserId, Long currentUserId, Integer page, Integer size) {
        int safePage = (page == null || page <= 0) ? 1 : page;
        int safeSize = (size == null || size <= 0) ? 20 : size;
        LambdaQueryWrapper<Product> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Product::getCreateUserId, shopUserId)
                .eq(Product::getDeleted, 0)
                .eq(Product::getStatus, 1)
                .eq(Product::getIsPinned, 1)
                .orderByDesc(Product::getUpdateTime);
        Page<Product> productPage = new Page<>(safePage, safeSize);
        IPage<Product> pageResult = productMapper.selectPage(productPage, queryWrapper);
        List<Product> products = pageResult.getRecords();
        if (products == null || products.isEmpty()) {
            return new ProductPageResult(safePage, safeSize, 0L, new ArrayList<>());
        }
        enrichProductsConsolidated(products, currentUserId);
        enrichShareTime(products, currentUserId);
        applyListThumbnailUrls(products, SHOP_LIST_THUMBNAIL_WIDTH);
        return new ProductPageResult(safePage, safeSize, pageResult.getTotal(), products);
    }

    private ProductPageResult getPinnedProductsByUserIdFromEs(Long shopUserId, Long currentUserId, Integer page, Integer size) {
        org.springframework.data.domain.Page<ProductDocument> esPage = productEsService.searchPinnedProducts(shopUserId, page, size);
        if (esPage == null || esPage.getContent() == null || esPage.getContent().isEmpty()) {
            return new ProductPageResult(page, size, 0L, new ArrayList<>());
        }
        List<Product> products = esPage.getContent().stream()
                .map(doc -> productEsService.convertToProduct(doc))
                .collect(Collectors.toList());
        // 与数据库查询一致的增强逻辑（ES 文档已冗余规格，跳过规格回表）
        enrichProductsConsolidated(products, currentUserId, true);
        enrichShareTime(products, currentUserId);
        applyListThumbnailUrls(products, SHOP_LIST_THUMBNAIL_WIDTH);
        return new ProductPageResult(page, size, esPage.getTotalElements(), products);
    }

    @Override
    public ProductPageResult getNewProductsPagedWithEs(Integer page, Integer size, Long userId) {
        Exception esFailure = null;
        ProductPageResult esResult = null;
        try {
            esResult = getNewProductsPagedFromEs(page, size, userId);
            if (esResult != null && esResult.getProducts() != null && !esResult.getProducts().isEmpty()) {
                return esResult;
            }
            // ES 查询成功但结果为空（如 ES 索引滞后于数据库），开启降级开关时回落到数据库查询
            log.warn("[商品查询] ES查询全平台新上架商品结果为空，尝试降级MySQL查询: userId={}", userId);
        } catch (Exception e) {
            esFailure = e;
            log.warn("[商品查询] ES查询全平台新上架商品失败: userId={}", userId, e);
        }
        if (mysqlQueryFallbackEnabled()) {
            return getNewProductsPaged(page, size, userId);
        }
        if (esFailure != null) {
            throw new RuntimeException("ES查询全平台新上架商品失败，且降级MySQL查询开关未开启", esFailure);
        }
        return esResult != null ? esResult : new ProductPageResult(page, size, 0L, new ArrayList<>());
    }

    private ProductPageResult getNewProductsPagedFromEs(Integer page, Integer size, Long userId) {
        org.springframework.data.domain.Page<ProductDocument> esPage = productEsService.searchNewProducts(page, size);
        if (esPage == null || esPage.getContent() == null || esPage.getContent().isEmpty()) {
            return new ProductPageResult(page, size, 0L, new ArrayList<>());
        }
        List<Product> products = esPage.getContent().stream()
                .map(doc -> productEsService.convertToProduct(doc))
                .collect(Collectors.toList());
        // 与数据库查询一致的增强逻辑
        String baseDomain = getCachedBaseDomain();
        applyDocImagesToProducts(products, baseDomain);
        enrichVipIconUrls(products, baseDomain);
        enrichAgentIconUrls(products);
        return new ProductPageResult(page, size, esPage.getTotalElements(), products);
    }

    @Override
    public ProductPageResult productListIndexAllWithEs(Integer page, Integer size, Long userId, Boolean lite) {
        Exception esFailure = null;
        ProductPageResult esResult = null;
        try {
            esResult = productListIndexAllFromEs(page, size, userId, lite);
            if (esResult != null && esResult.getProducts() != null && !esResult.getProducts().isEmpty()) {
                return esResult;
            }
            // ES 查询成功但结果为空（如 ES 索引滞后于数据库），开启降级开关时回落到数据库查询
            log.warn("[商品查询] ES查询关注用户商品列表结果为空，尝试降级MySQL查询: userId={}", userId);
        } catch (Exception e) {
            esFailure = e;
            log.warn("[商品查询] ES查询关注用户商品列表失败: userId={}", userId, e);
        }
        if (mysqlQueryFallbackEnabled()) {
            return productListIndexAll(page, size, userId, lite);
        }
        if (esFailure != null) {
            throw new RuntimeException("ES查询关注用户商品列表失败，且降级MySQL查询开关未开启", esFailure);
        }
        return esResult != null ? esResult : new ProductPageResult(page, size, 0L, new ArrayList<>());
    }

    private ProductPageResult productListIndexAllFromEs(Integer page, Integer size, Long userId, Boolean lite) {
        // 查询关注id列表（与数据库查询一致）
        LambdaQueryWrapper<UserFollow> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.select(UserFollow::getFollowingId)
                .eq(UserFollow::getFollowerId, userId)
                .eq(UserFollow::getStatus, 1);
        List<UserFollow> followingUsers = userFollowMapper.selectList(queryWrapper);
        if (followingUsers.isEmpty()) {
            return new ProductPageResult(page, size, 0L, new ArrayList<>());
        }
        List<Long> followingUserIds = followingUsers.stream()
                .map(UserFollow::getFollowingId)
                .collect(Collectors.toList());
        // ES 查询关注用户的所有在售商品（comprehensive：置顶 + 更新时间updateTime倒序，编辑过的排前面）
        org.springframework.data.domain.Page<ProductDocument> esPage = productEsService.searchProductsList(
                followingUserIds, null, "comprehensive", false, null, null, null, null, page, size);
        if (esPage == null || esPage.getContent() == null || esPage.getContent().isEmpty()) {
            return new ProductPageResult(page, size, 0L, new ArrayList<>());
        }
        List<Product> products = esPage.getContent().stream()
                .map(doc -> productEsService.convertToProduct(doc))
                .collect(Collectors.toList());
        // 补齐卖家用户信息（ES文档不含用户字段，回表sys_user填充userNickname/phone/avatarName/isVip/isAgent）。
        // 规格库存已冗余进 ES 文档（specDetailList/inventory），无需回表 sys_product_spec
        enrichUserInfoForProducts(products);
        boolean liteMode = Boolean.TRUE.equals(lite);
        if (!liteMode) {
            productPriceService.calculateDisplayPrices(products, userId);
            enrichCategoriesForProducts(products, userId);
        }
        String baseDomain = getCachedBaseDomain();
        applyDocImagesToProducts(products, baseDomain);
        if (!liteMode) {
            enrichVipIconUrls(products, baseDomain);
            enrichAgentIconUrls(products);
        }
        return new ProductPageResult(page, size, esPage.getTotalElements(), products);
    }

    private List<String> splitSearchWords(String searchWords) {
        if (!StringUtils.hasText(searchWords)) {
            return Collections.emptyList();
        }
        String normalized = searchWords.trim();
        // <--- 修复点：降低分词阈值到4，文案太长时整串LIKE无法匹配，分词后提高命中率
        if (normalized.length() < 4) {
            return Collections.emptyList();
        }
        return Arrays.stream(normalized.split("[\\s,，。；;、/|]+"))
                .map(String::trim)
                .filter(token -> token.length() >= 2)
                .distinct()
                .limit(8)
                .collect(Collectors.toList());
    }

    // <--- 修复点：带缓存的count查询，60秒TTL，避免每次翻页都全表扫描count
    @FunctionalInterface
    private interface KeywordIdQuery {
        List<Long> execute(int offset, int size);
    }

    private List<Long> searchKeywordIdsWithFallback(String cacheKey,
                                                    int offset,
                                                    int fetchSize,
                                                    KeywordIdQuery fastQuery,
                                                    KeywordIdQuery primaryQuery,
                                                    KeywordIdQuery descriptionQuery) {
        if (isEmptyKeywordCacheHit(cacheKey)) {
            return new ArrayList<>();
        }

        int candidateSize = offset + fetchSize;
        LinkedHashSet<Long> mergedIds = new LinkedHashSet<>(candidateSize);

        addIdsUntilLimit(mergedIds, safeIdList(fastQuery.execute(0, candidateSize)), candidateSize);
        if (mergedIds.size() < candidateSize) {
            int primaryLimit = candidateSize + Math.max(fetchSize, mergedIds.size());
            addIdsUntilLimit(mergedIds, safeIdList(primaryQuery.execute(0, primaryLimit)), candidateSize);
        }
        if (mergedIds.size() < candidateSize && descriptionQuery != null) {
            int descriptionLimit = candidateSize + Math.max(fetchSize, mergedIds.size());
            addIdsUntilLimit(mergedIds, safeIdList(descriptionQuery.execute(0, descriptionLimit)), candidateSize);
        }
        List<Long> mergedList = new ArrayList<>(mergedIds);
        if (mergedList.isEmpty()) {
            rememberEmptyKeywordCache(cacheKey);
            return mergedList;
        }
        if (mergedList.size() <= offset) {
            return new ArrayList<>();
        }

        int end = Math.min(mergedList.size(), offset + fetchSize);
        return new ArrayList<>(mergedList.subList(offset, end));
    }

    private List<Long> safeIdList(List<Long> ids) {
        return ids == null ? Collections.emptyList() : ids;
    }

    private void addIdsUntilLimit(LinkedHashSet<Long> target, List<Long> source, int limit) {
        if (source == null || source.isEmpty()) {
            return;
        }
        for (Long id : source) {
            if (id == null) {
                continue;
            }
            target.add(id);
            if (target.size() >= limit) {
                return;
            }
        }
    }

    private String buildKeywordSearchCacheKey(String scene,
                                              Long userId,
                                              String keyword,
                                              String startTime,
                                              String endTime,
                                              String sourceList,
                                              String categoryList,
                                              Boolean ascending) {
        return buildKeywordSearchCacheKey(scene, userId, keyword, startTime, endTime,
                sourceList, categoryList, ascending, null);
    }

    /**
     * 带品牌筛选的关键词搜索缓存键（需求11.1-28）。
     *
     * <p>brand 为空时返回的键与老版本<b>逐字一致</b>（老缓存继续命中）；
     * 非空时在末尾追加 {@code :brand=} 段，避免"带品牌"与"不带品牌"共用同一份缓存导致串数据。</p>
     */
    private String buildKeywordSearchCacheKey(String scene,
                                              Long userId,
                                              String keyword,
                                              String startTime,
                                              String endTime,
                                              String sourceList,
                                              String categoryList,
                                              Boolean ascending,
                                              String brand) {
        String key = String.join(":",
                KEYWORD_SEARCH_CACHE_VERSION,
                scene,
                String.valueOf(userId),
                String.valueOf(keyword == null ? "" : keyword.trim()),
                String.valueOf(startTime == null ? "" : startTime),
                String.valueOf(endTime == null ? "" : endTime),
                String.valueOf(sourceList == null ? "" : sourceList),
                String.valueOf(categoryList == null ? "" : categoryList),
                String.valueOf(ascending == null ? "" : ascending));
        return StringUtils.hasText(brand) ? key + ":brand=" + brand.trim() : key;
    }

    private boolean isEmptyKeywordCacheHit(String cacheKey) {
        if (!StringUtils.hasText(cacheKey)) {
            return false;
        }
        Long expireAt = emptyKeywordResultCache.get(cacheKey);
        if (expireAt == null) {
            return false;
        }
        long now = System.currentTimeMillis();
        if (now < expireAt) {
            return true;
        }
        emptyKeywordResultCache.remove(cacheKey, expireAt);
        return false;
    }

    private void rememberEmptyKeywordCache(String cacheKey) {
        if (!StringUtils.hasText(cacheKey)) {
            return;
        }
        long expireAt = System.currentTimeMillis() + EMPTY_KEYWORD_CACHE_TTL_MS;
        emptyKeywordResultCache.put(cacheKey, expireAt);
        if (emptyKeywordResultCache.size() > 1000) {
            long now = System.currentTimeMillis();
            emptyKeywordResultCache.entrySet().removeIf(entry -> entry.getValue() <= now);
        }
    }

    private Long getExactKeywordCountCache(String cacheKey) {
        if (!StringUtils.hasText(cacheKey)) {
            return null;
        }
        long[] cached = exactKeywordCountCache.get(cacheKey);
        if (cached == null) {
            return null;
        }
        long now = System.currentTimeMillis();
        if (now < cached[1]) {
            return cached[0];
        }
        exactKeywordCountCache.remove(cacheKey, cached);
        return null;
    }

    private void cacheExactKeywordCount(String cacheKey, long count) {
        if (!StringUtils.hasText(cacheKey)) {
            return;
        }
        exactKeywordCountCache.put(cacheKey, new long[]{count, System.currentTimeMillis() + EMPTY_KEYWORD_CACHE_TTL_MS});
        if (exactKeywordCountCache.size() > 1000) {
            long now = System.currentTimeMillis();
            exactKeywordCountCache.entrySet().removeIf(entry -> entry.getValue()[1] <= now);
        }
    }

    private long getCachedProductCount(Long userId, String searchWords, List<String> keywordTokens,
                                       String sortType, Boolean priceAscending,
                                       String startStr, String endStr,
                                       String sourceList, String categoryList,
                                       List<Long> participantIds) {
        String cacheKey = "fl:" + userId + ":" + (searchWords == null ? "" : searchWords)
                + ":" + (startStr == null ? "" : startStr) + ":" + (endStr == null ? "" : endStr)
                + ":" + (sourceList == null ? "" : sourceList) + ":" + (categoryList == null ? "" : categoryList)
                + ":" + participantIds.hashCode();

        long[] cached = productCountCache.get(cacheKey);
        if (cached != null && System.currentTimeMillis() < cached[1]) {
            return cached[0];
        }

        long count = productMapper.countFollowingProductsOptimized(
                userId, searchWords, keywordTokens, sortType, priceAscending,
                startStr, endStr, sourceList, categoryList, participantIds
        );

        productCountCache.put(cacheKey, new long[]{count, System.currentTimeMillis() + COUNT_CACHE_TTL_MS});
        // 清理过期缓存
        if (productCountCache.size() > 500) {
            long now = System.currentTimeMillis();
            productCountCache.entrySet().removeIf(e -> now > e.getValue()[1]);
        }
        return count;
    }

    /** 店铺商品列表缓存条目：保存完整 ProductPageResult + 过期时间戳。 */
    private static final class CachedProductPage {
        final ProductPageResult result;
        final long expireAt;
        CachedProductPage(ProductPageResult result, long expireAt) {
            this.result = result;
            this.expireAt = expireAt;
        }
    }

    /**
     * 店铺商品列表缓存键（覆盖排序/筛选/分页，不含 keyword——keyword 走现有 searchKeyword 缓存路径）。
     */
    private static String buildShopListCacheKey(Long shopUserId, String sortType, String sourceList,
                                                String categoryList, String startTime, String endTime,
                                                Integer page, Integer size, Long viewerUserId) {
        return buildShopListCacheKey(shopUserId, sortType, sourceList, categoryList, startTime, endTime,
                page, size, viewerUserId, null);
    }

    /**
     * 带品牌筛选的店铺商品列表缓存键（需求11.1-28）。
     *
     * <p>brand 为空时返回的键与老版本<b>逐字一致</b>（老缓存继续命中）；
     * 非空时在末尾追加 {@code :brand=} 段，避免"带品牌"与"不带品牌"共用同一份缓存导致串数据。</p>
     */
    private static String buildShopListCacheKey(Long shopUserId, String sortType, String sourceList,
                                                String categoryList, String startTime, String endTime,
                                                Integer page, Integer size, Long viewerUserId,
                                                String brand) {
        String key = "shopList:" + shopUserId + ":" + (sortType == null ? "" : sortType)
                + ":" + (sourceList == null ? "" : sourceList)
                + ":" + (categoryList == null ? "" : categoryList)
                + ":" + (startTime == null ? "" : startTime)
                + ":" + (endTime == null ? "" : endTime)
                + ":" + page + ":" + size + ":" + (viewerUserId == null ? "anon" : viewerUserId);
        return StringUtils.hasText(brand) ? key + ":brand=" + brand.trim() : key;
    }

    /**
     * 读店铺商品列表缓存：命中且未过期返回浅拷贝结果，否则返回 null。
     */
    private ProductPageResult getShopListCached(String cacheKey) {
        CachedProductPage entry = shopProductListCache.get(cacheKey);
        if (entry == null) {
            return null;
        }
        if (System.currentTimeMillis() >= entry.expireAt) {
            shopProductListCache.remove(cacheKey);
            return null;
        }
        // 浅拷贝 products 列表，避免调用方 modify 污染缓存对象
        ProductPageResult src = entry.result;
        List<Product> products = src.getProducts() == null ? new ArrayList<>() : new ArrayList<>(src.getProducts());
        filterHttpReadableProducts(products);
        return new ProductPageResult(src.getPage(), src.getSize(), src.getTotal(), products);
    }

    /**
     * 写店铺商品列表缓存（TTL 后惰性过期；容量超限时按 LRU 淘汰）。
     */
    private void putShopListCached(String cacheKey, ProductPageResult result) {
        if (result == null) {
            return;
        }
        shopProductListCache.put(cacheKey,
                new CachedProductPage(result, System.currentTimeMillis() + SHOP_LIST_CACHE_TTL_MS));
    }

    /** 删除商品后清理该店铺所有分页缓存，避免 ES 降级到 MySQL 时命中旧列表。 */
    private void evictShopProductListCache(Long shopUserId) {
        if (shopUserId == null) {
            return;
        }
        String cacheKeyPrefix = "shopList:" + shopUserId + ":";
        synchronized (shopProductListCache) {
            shopProductListCache.keySet().removeIf(key -> key.startsWith(cacheKeyPrefix));
        }
    }

    // <--- 修复点：综合排序最大查询用户数限制，避免关注大量用户时发起N次DB查询导致超时
    private static final int ROUND_ROBIN_MAX_USERS = 50;

    private List<String> selectRoundRobinFollowingProductIds(Integer page,
                                                             Integer size,
                                                             String searchWords,
                                                             List<String> keywordTokens,
                                                             String startStr,
                                                             String endStr,
                                                             String sourceList,
                                                             String categoryList,
                                                             List<Long> participantIds) {
        if (participantIds == null || participantIds.isEmpty()) {
            return Collections.emptyList();
        }

        int safePage = page == null || page <= 0 ? 1 : page;
        int safeSize = size == null || size <= 0 ? 20 : size;
        int globalOffset = (safePage - 1) * safeSize;

        // 优化：限制参与轮询的用户数，超出部分截断，避免N次查询
        List<Long> limitedIds = participantIds.size() > ROUND_ROBIN_MAX_USERS
                ? participantIds.subList(0, ROUND_ROBIN_MAX_USERS)
                : participantIds;

        int perUserLimit = Math.max(1, (int) Math.ceil((double) (globalOffset + safeSize) / limitedIds.size()) + 1);
        // 优化：perUserLimit上限，避免单个用户查过多数据
        perUserLimit = Math.min(perUserLimit, 200);

        Map<Long, java.util.Queue<String>> idsByUser = new LinkedHashMap<>();
        for (Long uid : limitedIds) {
            if (uid == null) continue;
            List<String> ids = productMapper.selectFollowingProductIdsBySingleUser(
                    uid, searchWords, keywordTokens, startStr, endStr,
                    sourceList, categoryList, perUserLimit
            );
            if (ids != null && !ids.isEmpty()) {
                idsByUser.put(uid, new java.util.LinkedList<>(ids));
            }
        }

        if (idsByUser.isEmpty()) {
            return Collections.emptyList();
        }

        // 轮询：每个用户各取一条，循环往复
        List<String> orderedIds = new ArrayList<>(globalOffset + safeSize);
        boolean appended;
        do {
            appended = false;
            for (Long uid : limitedIds) {
                java.util.Queue<String> queue = idsByUser.get(uid);
                if (queue != null && !queue.isEmpty()) {
                    orderedIds.add(queue.poll());
                    appended = true;
                    if (orderedIds.size() >= globalOffset + safeSize) {
                        return new ArrayList<>(orderedIds.subList(globalOffset, orderedIds.size()));
                    }
                }
            }
        } while (appended);

        if (orderedIds.size() <= globalOffset) {
            return Collections.emptyList();
        }
        return new ArrayList<>(orderedIds.subList(globalOffset, Math.min(orderedIds.size(), globalOffset + safeSize)));
    }


    @Override
    public List<Product> getProductsByCategory(Long categoryId) {
        return productMapper.selectByCategory(categoryId);
    }

    @Override
    @Transactional
    public boolean publishProduct(Long id, Long userId) {
        try {
            // 检查商品是否存在且属于当前用户
            Product product = productMapper.selectById(id);
            if (product == null) {
                throw new BusinessException(ErrorCode.PRODUCT_NOT_FOUND);
            }
            if (!product.getCreateUserId().equals(userId)) {
                throw new BusinessException(ErrorCode.PRODUCT_NOT_BELONG_TO_USER);
            }

            // 检查商品状态
            if (product.getStatus() == 1) {
                throw new BusinessException(ErrorCode.PRODUCT_ALREADY_PUBLISHED);
            }

            // 检查商品信息是否完整
            if (StrUtil.isBlank(product.getDescription())) {
                throw new BusinessException(ErrorCode.PRODUCT_DESCRIPTION_REQUIRED);
            }

            // 价格检查 - 修改为检查 price_num
            if (product.getPriceNum() == null || product.getPriceNum().compareTo(BigDecimal.ZERO) < 0) {
                throw new BusinessException(ErrorCode.PRODUCT_PRICE_INVALID);
            }

            // 更新商品状态为已发布
            product.setStatus(1);
            product.setUpdateTime(LocalDateTime.now());

            int result = productMapper.updateById(product);

            if (result <= 0) {
                throw new BusinessException(ErrorCode.PRODUCT_UPDATE_FAILED);
            }
            productDocIndexService.updateStatusByProductId(id, 1);
            // 上架改变列表可见性：清掉店铺列表缓存并立即刷新 ES 文档，避免 60s 内查不到
            evictShopProductListCache(userId);
            syncProductToEsAfterCommit(id);
            publishShopStatChange(userId, id, 0L, 1L, true);

            log.info("商品发布成功，ID: {}, 用户ID: {}", id, userId);
            return true;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("商品发布失败", e);
            throw new BusinessException(ErrorCode.PRODUCT_UPDATE_FAILED.code(), "商品发布失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional
    public boolean unpublishProduct(Long id, Long userId) {
        try {
            // 检查商品是否存在且属于当前用户
            Product product = productMapper.selectById(id);
            if (product == null) {
                throw new BusinessException(ErrorCode.PRODUCT_NOT_FOUND);
            }
            if (!product.getCreateUserId().equals(userId)) {
                throw new BusinessException(ErrorCode.PRODUCT_NOT_BELONG_TO_USER);
            }

            // 检查商品状态
            if (product.getStatus() == 2) {
                throw new BusinessException(ErrorCode.PRODUCT_ALREADY_UNPUBLISHED);
            }

            // 更新商品状态为已下架
            product.setStatus(2);
            product.setUpdateTime(LocalDateTime.now());

            int result = productMapper.updateById(product);

            if (result <= 0) {
                throw new BusinessException(ErrorCode.PRODUCT_UPDATE_FAILED);
            }
            productDocIndexService.updateStatusByProductId(id, 2);
            // 下架同样改变列表可见性：清掉店铺列表缓存并立即刷新 ES 文档
            evictShopProductListCache(userId);
            syncProductToEsAfterCommit(id);
            publishShopStatChange(userId, id, 0L, -1L, false);
            cartCacheService.evictCartsByProductId(id);

            log.info("商品下架成功，ID: {}, 用户ID: {}", id, userId);
            return true;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("商品下架失败", e);
            throw new BusinessException(ErrorCode.PRODUCT_UPDATE_FAILED.code(), "商品下架失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional
    public boolean pinProduct(Long id, Long userId) {
        try {
            // 获取商品详情并校验权限
            Product product = productMapper.selectById(id);
            if (product == null) {
                throw new BusinessException(ErrorCode.PRODUCT_NOT_FOUND);
            }
            if (!product.getCreateUserId().equals(userId)) {
                throw new BusinessException(ErrorCode.PRODUCT_NOT_BELONG_TO_USER);
            }

            boolean currentPinned = product.getIsPinned() == 1;
            boolean newPinned = !currentPinned;

            // 切换置顶状态，支持多商品同时置顶
            product.setIsPinned(newPinned ? 1 : 0);
            product.setUpdateTime(LocalDateTime.now());
            int result = productMapper.updateById(product);

            if (result <= 0) {
                throw new BusinessException(ErrorCode.OPERATION_FAILED, "操作失败");
            }
            // 店铺列表缓存（60s）与 ES 文档都冗余了 isPinned，置顶后必须同步失效，
            // 否则 /product/user/{userId} 仍返回旧的 isPinned=0，刷新后商品还在原列表位置。
            evictShopProductListCache(userId);
            syncProductToEsAfterCommit(id);
            publishShopStatChange(userId, id, 0L, 0L,
                    Integer.valueOf(1).equals(product.getStatus()));

            String action = newPinned ? "置顶" : "取消置顶";
            log.info("商品{}成功，ID: {}, 用户ID: {}", action, id, userId);
            return true;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("切换商品置顶状态异常", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "系统繁忙，请稍后再试");
        }
    }

    /**
     * 文档索引重建放到提交后执行，避免与商品主事务交叉锁导致死锁，也避免保存接口被索引重建拖慢。
     */
    private void rebuildProductDocIndexAfterCommit(Product product) {
        if (product == null || product.getId() == null) {
            return;
        }
        Long productId = product.getId();
        Runnable task = () -> {
            try {
                Product latest = productMapper.selectById(productId);
                productDocIndexService.rebuildByProduct(latest != null ? latest : product);
            } catch (Exception e) {
                log.error("提交后重建商品文档索引失败: productId={}", productId, e);
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
            return;
        }
        task.run();
    }

    /**
     * 置顶状态变更后同步 ES 文档（ES 查询链路直接读文档的 isPinned）。
     * MySQL 提交成功后再写 ES，Canal 继续作为异步兜底。
     */
    private void syncProductToEsAfterCommit(Long productId) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    syncProductToEs(productId);
                }
            });
            return;
        }
        syncProductToEs(productId);
    }

    private void syncProductToEs(Long productId) {
        try {
            Product latest = productMapper.selectById(productId);
            if (latest == null) {
                return;
            }
            productEsService.syncProduct(latest);
        } catch (Exception e) {
            log.error("同步商品到ES失败: productId={}", productId, e);
        }
    }

    /**
     * 从请求构建商品实体
     */
    private Product buildProductFromRequest(ProductRequest request, Long userId) {
        Product product = new Product();

        // 基本信息
        product.setName(request.getName());
        product.setDescription(request.getDescription());
        product.setViewer(com.example.ht.product.util.ProductVisibility.normalize(request.getViewer()));
        product.setBarcode(request.getBarcode());
        product.setProductCode(request.getProductCode());
        product.setDeliveryMethod(request.getDeliveryMethod());
        product.setFixedPrice(request.getFixedPrice());
        product.setDeliveryTemplateId(request.getDeliveryTemplateId());

        // 图片信息
        if (request.getImageList() != null) {
            product.setImageList(JSONUtil.toJsonStr(request.getImageList()));
        }
        if (request.getDetailList() != null) {
            product.setDetailList(JSONUtil.toJsonStr(request.getDetailList()));
        }
        if (request.getImageDocIds() != null) {
            product.setImageDocIds(JSONUtil.toJsonStr(request.getImageDocIds()));
        }
        if (request.getDetailDocIds() != null) {
            product.setDetailDocIds(JSONUtil.toJsonStr(request.getDetailDocIds()));
        }
        if (request.getMainImageDocId() != null) {
            product.setMainImageDocId(request.getMainImageDocId());
        }

        // 分类和来源
        if (request.getCategoryList() != null) {
            product.setCategoryList(JSONUtil.toJsonStr(request.getCategoryList()));
            // 同时回填主分类 category_id：搬家（取第一个分类）、采集、转存都会写这一列，
            // 而手动发布原先只写 category_list，导致「ES同步统计」的分类维度把这类商品
            // 全部算成「未归类」（客户反馈第 8 条分类统计列表要能统计到）。
            // 与搬家保持一致：取分类列表的第一个作为主分类。
            if (product.getCategoryId() == null) {
                for (ProductRequest.CategoryInfo category : request.getCategoryList()) {
                    if (category != null && category.getId() != null && category.getId() > 0) {
                        product.setCategoryId(category.getId());
                        break;
                    }
                }
            }
        }
        if (request.getSourceList() != null) {
            product.setSourceList(JSONUtil.toJsonStr(request.getSourceList()));
        }

        // 处理价格信息（支持范围）
        processPriceInfo(product, request.getPrice(), "price");
        processPriceInfo(product, request.getPrice1(), "price1");
        processPriceInfo(product, request.getPrice2(), "price2");
        processPriceInfo(product, request.getPrice3(), "price3");
        processPriceInfo(product, request.getPrice4(), "price4");

        // 加价设置
        product.setPriceMarkupType(request.getPriceMarkupType());
        product.setPriceMarkupFixed(request.getPriceMarkupFixed());
        product.setPriceMarkupRatio(request.getPriceMarkupRatio());

        // 开关设置
        product.setHideDescPrice(request.getHideDescPrice());
        product.setAutoFillPrice(request.getAutoFillPrice());
        product.setHideContact(request.getHideContact());

        // 库存和重量
        product.setInventory(request.getInventory());
        product.setWeight(request.getWeight());

        // 备注信息
        if (request.getRemark() != null) {
            product.setRemark(request.getRemark().getRemark());
            product.setRemarkType(request.getRemark().getType());
            List<Long> remarkUsers = request.getRemark().getUsers() == null ? new ArrayList<>() : request.getRemark().getUsers();
            product.setRemarkUsers(JSONUtil.toJsonStr(remarkUsers));
        }

        // 价格相关设置
        product.setPriceRule(request.getPriceRule());
        product.setPriceRangeType(request.getPriceRangeType());

        // 设置创建者
        product.setCreateUserId(userId);
        Integer sourceType = request.getSourceType();
        String sourceProductId = request.getSourceProductId();
        if (sourceType != null) {
            product.setSourceType(sourceType);
        }
        if (sourceProductId != null) {
            product.setSourceProductId(sourceProductId);
            product.setProductOldId(sourceProductId);
        }

        // 来源用户ID已迁移至 sys_product_source_user 映射表，由 syncSourceUserMapping 统一维护

        return product;
    }

    private void publishShopStatChange(Long userId, Long productId, long productDelta,
                                       long onSaleDelta, boolean dynamicActive) {
        eventPublisher.publishEvent(new ShopStatProductChangedEvent(
                userId, productId, productDelta, onSaleDelta, dynamicActive));
    }

    /**
     * 今日动态判定：商品今日创建或今日更新。
     *
     * <p>只用于「操作不改 update_time 却需要决定是否计今日动态」的场景
     * （如推送上新），与 rebuild 的 update_time>=today 口径保持一致。</p>
     */
    private static boolean isTodayDynamic(Product product) {
        if (product == null) {
            return false;
        }
        LocalDate today = LocalDate.now();
        return isSameDay(product.getCreateTime(), today) || isSameDay(product.getUpdateTime(), today);
    }

    private static boolean isSameDay(LocalDateTime time, LocalDate day) {
        return time != null && time.toLocalDate().isEqual(day);
    }

    private void publishShopStatBatchChange(Long userId, List<Long> productIds, long productDelta,
                                            long onSaleDelta, boolean dynamicActive) {
        if (productIds == null || productIds.isEmpty()) {
            return;
        }
        eventPublisher.publishEvent(new ShopStatProductBatchChangedEvent(
                userId, new ArrayList<>(productIds), productDelta, onSaleDelta, dynamicActive));
    }

    // ==================== 视频类商品媒体兜底（2026-10-29 新增） ====================
    // 背景（甲方需求）：修复视频类商品「一键转存 / 批量转存 / 自动转存」场景图片识别不到的问题。
    //
    // 现象：转存出来的视频商品在列表/详情里没有图片，以图搜图也永远搜不到它。
    // 根因（实测数据 id=6429054 对照源商品 id=3663575）：
    //   1) 小程序「一键转存」是前端拼参数 + POST /product/add，只传 imageDocIds/detailDocIds/
    //      mainImageDocId，不传 imageList/detailList；而 buildProductFromRequest 只在请求带
    //      imageList 时才写库，main_image 更是从不写 → 落库后 image_list/detail_list/main_image 全为空。
    //   2) 视频商品的 doc 全是 video/mp4，main_image_doc_id 也指向视频；而图搜的候选图来自
    //      sys_product_doc_index 的 doc 行、由 Python worker 逐张出向量 —— 视频无法向量化，
    //      于是这个商品「一张可识别的图片都没有」→ 图片识别不到。
    //   3) 后端上传视频时其实用 FFmpeg 抽了封面 jpg，但既没落库也没返回，转存时拿不到。
    //
    // 修复：create 时用 doc 反解出 URL 补齐 image_list/detail_list，并为"纯视频"商品用
    // FFmpeg 抽帧生成封面图 doc，作为主图写回（main_image_doc_id / main_image），
    // 使列表有封面、图搜有可向量化的候选图。视频本身仍按 image_list 正常播放。

    /** 图片类扩展名（用于判断某个 doc 是不是"真图片"） */
    private static final List<String> COVER_IMAGE_EXTS =
            Arrays.asList("jpg", "jpeg", "png", "gif", "webp", "bmp");

    /** 视频类扩展名 */
    private static final List<String> COVER_VIDEO_EXTS =
            Arrays.asList("mp4", "mov", "m4v", "avi", "mkv", "webm", "wmv", "3gp", "m3u8");

    /**
     * 视频抽帧能力是否已确认为"当前平台不可用"（2026-10-29 新增，防止把商品保存搞挂）。
     *
     * <p><b>为什么需要这个开关</b>：javacv 的原生库按平台打 classifier（pom 里 ffmpeg 只声明了
     * {@code linux-x86_64}），在 Windows 开发机上调用 {@code FFmpegFrameGrabber} 会抛
     * {@code java.lang.UnsatisfiedLinkError: no jniavutil in java.library.path}。
     * 它是 {@link Error} 而不是 {@link Exception}，不会被 {@code catch (Exception)} 拦住，
     * 会一路冒到 Controller 变成 500「Handler dispatch failed」，导致整笔转存失败。</p>
     *
     * <p>因此：首次遇到 {@code Error} 就置为 true，后续直接跳过抽帧（只记一条 info 日志），
     * 保证「缺少原生库」最多只影响封面生成，绝不影响商品保存。
     * volatile：多线程并发发布商品时共享同一结论。</p>
     */
    private static volatile boolean videoCoverNativeUnavailable = false;

    /** 已提示过"原生库不可用"的日志标记，避免每次转存都刷 warn */
    private static volatile boolean videoCoverNativeWarned = false;

    /**
     * 新建商品时用 docId 反解 URL 补齐媒体字段（2026-10-29 新增）。
     *
     * <p>为什么要有它：{@code /product/add} 的请求里可能只有 docIds（一键转存就是这样），
     * 而 {@code buildProductFromRequest} 只在请求带 imageList/detailList 时才写这两列，
     * {@code main_image} 则完全不写 —— 结果商品的媒体列全为 NULL，
     * 列表接口、ES 文档、分享封面都拿不到图。</p>
     *
     * <p>与编辑链路 {@code syncEditedMedia} 的区别：那边是"以请求为准 + 缺失即报错"，
     * 这边以 docId 为准、解析失败就跳过（新建商品不能让一次 doc 解析失败把整单发布打断）。</p>
     *
     * @param product 已由请求构建好的商品实体（原地修改）
     * @param request 原始请求（读取 docIds 与 mainImageDocId）
     */
    private void syncCreatedMedia(Product product, ProductRequest request) {
        if (product == null || request == null) {
            return;
        }
        List<Long> imageIds = request.getImageDocIds();
        if (imageIds != null && !imageIds.isEmpty()) {
            List<String> urls = resolveDocIdListToUrls(imageIds);
            product.setImageDocIds(JSONUtil.toJsonStr(imageIds));
            if (!urls.isEmpty()) {
                product.setImageList(JSONUtil.toJsonStr(urls));
            }
            // 主图：优先用请求指定的 doc（必须属于图库），否则退回图库第一项。
            Long coverId = request.getMainImageDocId() != null && imageIds.contains(request.getMainImageDocId())
                    ? request.getMainImageDocId() : imageIds.get(0);
            product.setMainImageDocId(coverId);
            int coverIndex = imageIds.indexOf(coverId);
            if (coverIndex >= 0 && coverIndex < urls.size()) {
                product.setMainImage(urls.get(coverIndex));
            }
        }
        List<Long> detailIds = request.getDetailDocIds();
        if (detailIds != null && !detailIds.isEmpty()) {
            List<String> urls = resolveDocIdListToUrls(detailIds);
            product.setDetailDocIds(JSONUtil.toJsonStr(detailIds));
            if (!urls.isEmpty()) {
                product.setDetailList(JSONUtil.toJsonStr(urls));
            }
        }
    }

    /**
     * 在事务提交之后，异步补视频商品封面（2026-10-29 新增）。
     *
     * <p><b>为什么要放到事务外</b>：抽帧是"启动 FFmpeg 进程 + 读写文件"，慢的时候几秒到几十秒。
     * 之前把它放在 {@code addProduct} 的 {@code @Transactional} 里，事务被拉长到连接被 MySQL
     * 服务端或连接池回收，提交/回滚时直接报
     * {@code JDBC rollback failed; nested exception is java.sql.SQLException: Connection is closed}，
     * 用户看到的就是"商品添加失败"（实际商品逻辑本身没写错）。</p>
     *
     * <p><b>做法</b>：事务同步回调里起一个异步任务 → 重新读一次商品 → 走
     * {@link #ensureVideoProductCoverImage} 同一套口径（主图不得是视频；纯视频则抽帧生成封面 doc）
     * → 只有真的算出新的主图 doc 才更新商品行 → 重建 doc 索引（图搜候选图）→ 同步 ES。</p>
     *
     * <p>任何异常都只记日志：这是"锦上添花"的补图流程，不允许影响已成功的商品保存；
     * 失败时商品保持原样（没有封面），下次编辑/转存会再尝试一次。</p>
     *
     * @param productId 商品 id
     * @param userId    商品归属用户
     */
    private void scheduleVideoCoverAfterCommit(Long productId, Long userId) {
        if (productId == null) {
            return;
        }
        Runnable task = () -> {
            try {
                Product latest = productMapper.selectById(productId);
                if (latest == null) {
                    return;
                }
                // patch 只承接"需要写回"的字段（主图 doc / 主图 url），不整体覆盖商品
                Product patch = new Product();
                patch.setId(productId);
                ensureVideoProductCoverImage(patch, latest, userId);
                if (patch.getMainImageDocId() == null) {
                    // 已经是图片主图、或抽帧不可用 → 无需写库（幂等，避免每次保存都触发 canal 更新）
                    return;
                }
                // 只更新"算出来的主图"；mainImage 解析失败时不要用 null 覆盖掉原值
                LambdaUpdateWrapper<Product> wrapper = new LambdaUpdateWrapper<Product>()
                        .eq(Product::getId, productId)
                        .set(Product::getMainImageDocId, patch.getMainImageDocId());
                if (StringUtils.hasText(patch.getMainImage())) {
                    wrapper.set(Product::getMainImage, patch.getMainImage());
                }
                productMapper.update(null, wrapper);
                // 主图变了 → doc 索引（图搜候选图）与 ES 文档都要跟着刷新
                Product refreshed = productMapper.selectById(productId);
                productDocIndexService.rebuildByProduct(refreshed);
                syncProductToEs(productId);
                log.info("[视频封面] 已在事务提交后补齐主图: productId={}, mainImageDocId={}",
                        productId, patch.getMainImageDocId());
            } catch (Throwable t) {
                log.warn("[视频封面] 事务提交后补封面失败（不影响商品本身）: productId={}", productId, t);
            }
        };
        Runnable async = () -> CompletableFuture.runAsync(task);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    async.run();
                }
            });
            return;
        }
        async.run();
    }

    /**
     * {@link #doEnsureVideoProductCoverImage} 的安全包装。
     *
     * <p>媒体规整 + 视频封面生成属于"锦上添花"：无论是 doc 解析异常，还是抽帧时的
     * {@link UnsatisfiedLinkError}（缺原生库）之类的 {@link Error}，都<b>不允许</b>影响商品保存。
     * 这里统一接住 {@link Throwable} 并降级为日志 —— 之前就是因为没有这层包装，
     * 一次缺 native 库直接把「一键转存」变成了 500。</p>
     */
    private void ensureVideoProductCoverImage(Product product, Product fallbackSource, Long userId) {
        try {
            doEnsureVideoProductCoverImage(product, fallbackSource, userId);
        } catch (Throwable t) {
            log.warn("视频商品媒体兜底处理失败（不影响商品保存）: productId={}",
                    product == null ? null : product.getId(), t);
        }
    }

    /**
     * 保证视频类商品有一张「可识别的图片」作为主图（2026-10-29 新增）。
     *
     * <p>处理规则：</p>
     * <ol>
     *   <li>商品媒体里若已存在图片 doc，但主图 doc 指向视频 → 主图改指向第一张图片 doc；</li>
     *   <li>若媒体里<b>全是视频</b>（典型：一键转存的视频商品），且存在<b>本地存储</b>的视频 doc，
     *       用 {@link VideoCoverUtils} 抽第 3 秒后的帧生成 jpg，落库为新的 {@code sys_doc}，
     *       再作为主图写回（{@code main_image_doc_id} + {@code main_image}）；</li>
     *   <li>外链视频（COS/OSS）拿不到文件，无法抽帧 → 保持原样（不报错）。</li>
     * </ol>
     *
     * <p>为什么封面必须落库成 doc 而不只是写 URL：图搜的候选图来自
     * {@code sys_product_doc_index}，只有 doc 才会被 worker 向量化；
     * 只写 main_image URL 仍会「图片识别不到」。</p>
     *
     * @param product        待保存的商品（原地修改；可能被写入 imageDocIds/mainImageDocId/mainImage）
     * @param fallbackSource 编辑场景下的库中原商品（请求没带媒体时用它兜底；新建传 null）
     * @param userId         商品归属用户（新建封面 doc 的 owner）
     */
    private void doEnsureVideoProductCoverImage(Product product, Product fallbackSource, Long userId) {
        if (product == null) {
            return;
        }
        List<Long> imageDocIds = parseLongList(product.getImageDocIds());
        List<Long> detailDocIds = parseLongList(product.getDetailDocIds());
        Long mainDocId = product.getMainImageDocId();
        // 编辑时请求可能没带媒体（例如只改价格）：用库中原值兜底，避免误判"没有媒体"
        if (imageDocIds.isEmpty() && detailDocIds.isEmpty() && mainDocId == null && fallbackSource != null) {
            imageDocIds = parseLongList(fallbackSource.getImageDocIds());
            detailDocIds = parseLongList(fallbackSource.getDetailDocIds());
            mainDocId = fallbackSource.getMainImageDocId();
        }
        Set<Long> orderedIds = new LinkedHashSet<>();
        if (mainDocId != null) {
            orderedIds.add(mainDocId);
        }
        orderedIds.addAll(imageDocIds);
        orderedIds.addAll(detailDocIds);
        if (orderedIds.isEmpty()) {
            return;
        }

        List<SysDoc> docs = sysDocService.listByIds(orderedIds);
        Map<Long, SysDoc> docById = new HashMap<>();
        for (SysDoc doc : docs) {
            if (doc != null && doc.getId() != null) {
                docById.put(doc.getId(), doc);
            }
        }

        Long firstImageDocId = null;
        Long firstLocalVideoDocId = null;
        for (Long docId : orderedIds) {
            SysDoc doc = docById.get(docId);
            if (doc == null) {
                continue;
            }
            if (isImageDoc(doc)) {
                if (firstImageDocId == null) {
                    firstImageDocId = docId;
                }
            } else if (firstLocalVideoDocId == null && isVideoDoc(doc) && isLocalStoredDoc(doc)) {
                firstLocalVideoDocId = docId;
            }
        }

        // 1) 已有图片：只纠正"主图指向视频"的脏数据
        if (firstImageDocId != null) {
            SysDoc mainDoc = mainDocId == null ? null : docById.get(mainDocId);
            if (mainDoc == null || !isImageDoc(mainDoc)) {
                product.setMainImageDocId(firstImageDocId);
                String url = resolveSingleDocUrl(firstImageDocId);
                if (StringUtils.hasText(url)) {
                    product.setMainImage(url);
                } else {
                    // 解析不到 URL 时至少要保证"主图指向图片 doc"，否则图搜依旧无可识别图片
                    log.warn("视频商品主图纠正后仍无法解析访问地址: productId={}, coverDocId={}",
                            product.getId(), firstImageDocId);
                }
            }
            return;
        }

        // 2) 纯视频商品：抽帧生成封面 doc
        if (firstLocalVideoDocId == null) {
            log.info("视频商品缺少可识别图片且无可抽帧的本地视频，跳过封面生成: productId={}, mainDocId={}",
                    product.getId(), mainDocId);
            return;
        }
        Long coverDocId = createCoverDocFromLocalVideo(docById.get(firstLocalVideoDocId), userId);
        if (coverDocId == null) {
            return;
        }
        product.setMainImageDocId(coverDocId);
        String coverUrl = resolveSingleDocUrl(coverDocId);
        if (StringUtils.hasText(coverUrl)) {
            product.setMainImage(coverUrl);
        }
        log.info("视频商品已生成封面图并设为主图: productId={}, videoDocId={}, coverDocId={}",
                product.getId(), firstLocalVideoDocId, coverDocId);
    }

    /**
     * 用本地存储的视频文件抽帧生成封面 jpg，并落库为 image/jpeg 的 sys_doc。
     *
     * @param videoDoc 本地视频 doc（storageType=1，localKey 指向 {file.upload.path} 下的相对路径）
     * @param userId   封面 doc 的归属用户（= 新商品发布者）
     * @return 新建的封面 docId；任何环节失败都返回 null（不影响主流程）
     */
    private Long createCoverDocFromLocalVideo(SysDoc videoDoc, Long userId) {
        if (videoDoc == null || userId == null || localFileConfig == null) {
            return null;
        }
        String localKey = videoDoc.getLocalKey();
        if (!StringUtils.hasText(localKey)) {
            return null;
        }
        try {
            Path uploadRoot = Paths.get(localFileConfig.getUploadPath()).toAbsolutePath().normalize();
            Path videoPath = uploadRoot.resolve(localKey).normalize();
            if (!Files.exists(videoPath)) {
                log.warn("视频文件不存在，无法生成封面: localKey={}, path={}", localKey, videoPath);
                return null;
            }
            Path videoDir = videoPath.getParent();
            String videoName = videoPath.getFileName().toString();
            // 封面输出路径：与 VideoCoverUtils 的约定一致（同目录、同名 .jpeg），
            // 提前算出来，两条抽帧实现（JNI / 外部 ffmpeg 命令）共用同一个输出文件。
            String baseName = videoName.contains(".")
                    ? videoName.substring(0, videoName.lastIndexOf('.')) : videoName;
            Path coverPath = videoDir.resolve(baseName + ".jpeg").toAbsolutePath().normalize();

            // 路线①：javacv（JNI + 打包进 jar 的 FFmpeg 原生库）
            if (!videoCoverNativeUnavailable) {
                // 原生库解压目录兜底：javacv 默认解压到 ~/.javacpp/cache，
                // 服务器上若运行账号 home 不可写（我们这边没有登录权限、无法排查）会直接失败，
                // 这里在未显式配置时指到临时目录；运维也可用 -Dorg.bytedeco.javacpp.cachedir=... 覆盖。
                if (System.getProperty("org.bytedeco.javacpp.cachedir") == null) {
                    System.setProperty("org.bytedeco.javacpp.cachedir",
                            Paths.get(System.getProperty("java.io.tmpdir", "."), "javacpp-cache").toString());
                }
                try {
                    // 跳过前 3 帧再截取，避免黑帧（与视频上传时的封面生成口径一致）
                    Map<String, Object> coverResult =
                            VideoCoverUtils.getVedioImg(videoDir.toString(), videoName, 3);
                    Object imgPath = coverResult == null ? null : coverResult.get("imgPath");
                    if (imgPath != null) {
                        coverPath = Paths.get(String.valueOf(imgPath)).toAbsolutePath().normalize();
                    }
                } catch (Throwable t) {
                    // Error（典型：UnsatisfiedLinkError 缺原生库）不能漏接，否则会冒成 500。
                    // 标记本环境不可用 → 后续商品不再走 JNI；本次继续尝试路线②。
                    if (t instanceof Error) {
                        videoCoverNativeUnavailable = true;
                        if (!videoCoverNativeWarned) {
                            videoCoverNativeWarned = true;
                            log.warn("[视频封面] javacv 原生库不可用，改用 ffmpeg 命令抽帧: localKey={}, error={}",
                                    localKey, t.toString());
                        }
                    } else {
                        log.warn("[视频封面] javacv 抽帧失败，改用 ffmpeg 命令: localKey={}", localKey, t);
                    }
                }
            }

            // 路线②：服务器上装了 ffmpeg 命令时兜底（不依赖 JNI/原生库打包，最稳的一条路）
            if (!Files.exists(coverPath)) {
                if (generateCoverByFfmpegCommand(videoPath, coverPath)) {
                    log.info("[视频封面] 已通过 ffmpeg 命令生成封面: video={}, cover={}", videoPath, coverPath);
                }
            }
            if (!Files.exists(coverPath)) {
                log.warn("[视频封面] 两条抽帧路线都未生成封面，跳过（不影响商品保存）: localKey={}", localKey);
                return null;
            }

            // 封面与视频同目录，localKey 直接由封面绝对路径反推，保证 /files/** 能访问
            String coverLocalKey = uploadRoot.relativize(coverPath).toString().replace('\\', '/');
            long size = Files.size(coverPath);
            String coverFileName = coverPath.getFileName().toString();
            Long coverDocId = sysDocService.createLocalImageDoc(
                    userId, 3, coverLocalKey, coverFileName, "image/jpeg", size, null);
            if (coverDocId == null) {
                return null;
            }
            log.info("视频封面已落库: videoLocalKey={}, coverLocalKey={}, coverDocId={}, size={}",
                    localKey, coverLocalKey, coverDocId, size);
            return coverDocId;
        } catch (Throwable t) {
            // 任何异常（含 Error）都不允许影响商品保存：这是线上事故点（UnsatisfiedLinkError 直接 500）
            if (t instanceof Error) {
                videoCoverNativeUnavailable = true;
                if (!videoCoverNativeWarned) {
                    videoCoverNativeWarned = true;
                    log.warn("[视频封面] 当前运行环境缺少 javacv/FFmpeg 原生库，已跳过封面生成"
                                    + "（不影响商品保存；如需封面请补齐对应平台的 javacpp/ffmpeg classifier）: "
                                    + "localKey={}, error={}", localKey, t.toString());
                }
            } else {
                log.warn("生成视频封面图失败（不影响商品保存）: localKey={}", localKey, t);
            }
            return null;
        }
    }

    /**
     * 用外部 {@code ffmpeg} 命令抽帧生成封面（不依赖 javacv/原生库）。
     *
     * <p>存在的意义：部署环境可能缺少 javacv 原生库、或原生库无法在 fat jar 里加载，
     * 而 Linux 服务器上一般都能装 ffmpeg（宝塔/系统包）。这条路线纯靠进程调用，
     * 成功率高且不挑 JVM。</p>
     *
     * <p>失败（命令不存在/超时/非 0 退出）一律返回 false，由调用方降级为"跳过封面"。</p>
     *
     * @param videoPath 视频绝对路径
     * @param coverPath 期望输出的 jpg 绝对路径
     * @return 是否成功写出封面文件
     */
    private boolean generateCoverByFfmpegCommand(Path videoPath, Path coverPath) {
        try {
            Files.createDirectories(coverPath.getParent());
            // -ss 3：跳到第 3 秒（避开黑帧）；-frames:v 1：只取一帧；-q:v 3：质量与体积平衡
            ProcessBuilder builder = new ProcessBuilder(
                    "ffmpeg", "-y", "-ss", "3", "-i", videoPath.toString(),
                    "-frames:v", "1", "-q:v", "3", coverPath.toString());
            builder.redirectErrorStream(true);
            Process process = builder.start();
            // 必须消费输出流，否则 ffmpeg 写满管道缓冲区会卡住
            try (java.io.InputStream input = process.getInputStream()) {
                byte[] buf = new byte[4096];
                while (input.read(buf) != -1) {
                    // 丢弃输出，仅用于排空管道
                }
            }
            if (!process.waitFor(15, java.util.concurrent.TimeUnit.SECONDS)) {
                process.destroyForcibly();
                log.warn("[视频封面] ffmpeg 命令超时，已终止: {}", videoPath);
                return false;
            }
            return process.exitValue() == 0 && Files.exists(coverPath);
        } catch (Exception e) {
            // 命令不存在（IOException: Cannot run program "ffmpeg"）也会走这里，属预期降级
            log.info("[视频封面] ffmpeg 命令不可用或执行失败，跳过: {}", e.getMessage());
            return false;
        }
    }

    /** 该 doc 是否图片（mime 或扩展名判定） */
    private boolean isImageDoc(SysDoc doc) {
        String ext = resolveDocExt(doc);
        String mime = doc.getMimeType() == null ? "" : doc.getMimeType().toLowerCase(Locale.ROOT);
        if (mime.startsWith("image/")) {
            return true;
        }
        return ext != null && COVER_IMAGE_EXTS.contains(ext);
    }

    /** 该 doc 是否视频（mime 或扩展名判定） */
    private boolean isVideoDoc(SysDoc doc) {
        String ext = resolveDocExt(doc);
        String mime = doc.getMimeType() == null ? "" : doc.getMimeType().toLowerCase(Locale.ROOT);
        if (mime.contains("video")) {
            return true;
        }
        return ext != null && COVER_VIDEO_EXTS.contains(ext);
    }

    /** 该 doc 是否本地存储（只有本地文件才能被 FFmpeg 抽帧） */
    private boolean isLocalStoredDoc(SysDoc doc) {
        return doc != null && doc.getStorageType() != null && doc.getStorageType() == 1;
    }

    /** 取 doc 的扩展名（优先 ext 字段，其次原文件名/本地键的后缀），统一小写 */
    private String resolveDocExt(SysDoc doc) {
        if (doc == null) {
            return null;
        }
        String candidates = doc.getExt();
        if (!StringUtils.hasText(candidates)) {
            candidates = doc.getOriginalName();
        }
        if (!StringUtils.hasText(candidates)) {
            candidates = doc.getLocalKey();
        }
        if (!StringUtils.hasText(candidates)) {
            return null;
        }
        String value = candidates.trim();
        int dot = value.lastIndexOf('.');
        if (dot < 0 || dot == value.length() - 1) {
            // ext 字段本身就是不带点的扩展名
            return value.toLowerCase(Locale.ROOT);
        }
        return value.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    /** 解析单个 doc 的访问地址（失败返回 null） */
    private String resolveSingleDocUrl(Long docId) {
        if (docId == null) {
            return null;
        }
        Map<Long, String> urlMap = sysDocService.resolveAccessUrlByIds(Collections.singletonList(docId));
        return urlMap == null ? null : urlMap.get(docId);
    }

    /**
     * 处理价格信息（支持范围）
     */
    private void processPriceInfo(Product product, ProductRequest.PriceInfo priceInfo, String priceField) {
        if (priceInfo == null) return;

        String priceStr = priceInfo.getPrice();

        // 存储原始价格字符串
        switch (priceField) {
            case "price":
                product.setPrice(priceStr);
                product.setPriceType(priceInfo.getType());
                break;
            case "price1":
                product.setPrice1(priceStr);
                product.setPrice1Type(priceInfo.getType());
                break;
            case "price2":
                product.setPrice2(priceStr);
                product.setPrice2Type(priceInfo.getType());
                break;
            case "price3":
                product.setPrice3(priceStr);
                product.setPrice3Type(priceInfo.getType());
                break;
            case "price4":
                product.setPrice4(priceStr);
                product.setPrice4Type(priceInfo.getType());
                break;
        }

        List<Long> users = priceInfo.getUsers() == null ? new ArrayList<>() : priceInfo.getUsers();
        String usersJson = JSONUtil.toJsonStr(users);
        switch (priceField) {
            case "price": product.setPriceUsers(usersJson); break;
            case "price1": product.setPrice1Users(usersJson); break;
            case "price2": product.setPrice2Users(usersJson); break;
            case "price3": product.setPrice3Users(usersJson); break;
            case "price4": product.setPrice4Users(usersJson); break;
        }

        // 计算并存储数值价格（用于排序）
        BigDecimal priceNum = calculateNumericPrice(priceStr);
        switch (priceField) {
            case "price": product.setPriceNum(priceNum); break;
            case "price1": product.setPrice1Num(priceNum); break;
            case "price2": product.setPrice2Num(priceNum); break;
            case "price3": product.setPrice3Num(priceNum); break;
            case "price4": product.setPrice4Num(priceNum); break;
        }
    }

    /**
     * 计算数值价格（用于排序）
     */
    private BigDecimal calculateNumericPrice(String priceStr) {
        if (priceStr == null || priceStr.trim().isEmpty()) {
            return BigDecimal.ZERO;
        }

        try {
            // 如果是范围价格，取最低值
            if (priceStr.contains("~")) {
                String[] parts = priceStr.split("~");
                if (parts.length > 0) {
                    return new BigDecimal(parts[0].trim());
                }
            }
            // 如果是范围价格的另一种写法
            else if (priceStr.contains("-")) {
                String[] parts = priceStr.split("-");
                if (parts.length > 0) {
                    return new BigDecimal(parts[0].trim());
                }
            }
            // 单值价格
            return new BigDecimal(priceStr.trim());
        } catch (Exception e) {
            log.warn("计算数值价格失败: {}", priceStr, e);
            return BigDecimal.ZERO;
        }
    }

    /**
     * 校验商品请求参数
     */
    private void validateProductRequest(ProductRequest request, Long userId, boolean referenceTransfer) {
        if (request == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "请求参数不能为空");
        }

        // 商品名称校验
//        if (StrUtil.isBlank(request.getName())) {
//            throw new BusinessException(ErrorCode.PRODUCT_NAME_REQUIRED);
//        }
//        if (request.getName().length() > 200) {
//            throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "商品名称不能超过200字符");
//        }

        // 商品描述校验
        if (StrUtil.isBlank(request.getDescription())) {
            throw new BusinessException(ErrorCode.PRODUCT_DESCRIPTION_REQUIRED);
        }

        if (!referenceTransfer && request.getImageList() != null && !request.getImageList().isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "商品图片请改用imageDocIds提交");
        }
        if (!referenceTransfer && request.getDetailList() != null && !request.getDetailList().isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "详情图请改用detailDocIds提交");
        }

//        validateDocOwnership(userId, request.getMainImageDocId());
//        validateDocOwnership(userId, request.getImageDocIds());
//        validateDocOwnership(userId, request.getDetailDocIds());

        if (!referenceTransfer && request.getSpecDetailList() != null && !request.getSpecDetailList().isEmpty()) {
            for (ProductRequest.SpecDetailInfo spec : request.getSpecDetailList()) {
                if (spec == null || spec.getImage() == null) {
                    continue;
                }
                for (String img : spec.getImage()) {
                    if (!isSafeImageUrl(img)) {
                        throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "规格图片不允许提交外部URL，请使用系统上传后的资源");
                    }
                }
            }
        }

        // 价格校验（支持范围）
        if (request.getPrice() != null && request.getPrice().getPrice() != null) {
            String priceStr = request.getPrice().getPrice();

            try {
                // 如果是范围价格
                if (isValidPriceRange(priceStr)) {
                    PriceRange range = parsePriceRange(priceStr);
                    if (range.getMinPrice().compareTo(BigDecimal.ZERO) < 0) {
                        throw new BusinessException(ErrorCode.PRODUCT_PRICE_INVALID);
                    }
                    if (range.getMaxPrice().compareTo(new BigDecimal("999999.99")) > 0) {
                        throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "商品价格不能超过999999.99");
                    }
                } else {
                    // 单值价格
                    BigDecimal price = new BigDecimal(priceStr);
                    if (price.compareTo(BigDecimal.ZERO) < 0) {
                        throw new BusinessException(ErrorCode.PRODUCT_PRICE_INVALID);
                    }
                    if (price.compareTo(new BigDecimal("999999.99")) > 0) {
                        throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "商品价格不能超过999999.99");
                    }
                }
            } catch (NumberFormatException e) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "价格格式错误: " + priceStr);
            }
        }

        // 库存校验
        if (request.getInventory() != null && request.getInventory() < 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "库存不能为负数");
        }

        // 重量校验
        if (request.getWeight() != null && request.getWeight().compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "重量不能为负数");
        }

        // 商品只能关联当前用户自己创建的运费模板，后端校验不能依赖前端下拉列表。
        if (request.getDeliveryTemplateId() != null
                && deliveryTemplateService.getTemplateById(userId, request.getDeliveryTemplateId()) == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "运费模板不存在或不属于当前用户");
        }

        // 条形码校验
        if (StrUtil.isNotBlank(request.getBarcode()) && request.getBarcode().length() > 100) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "条形码不能超过100字符");
        }

        // 货号校验
        if (StrUtil.isNotBlank(request.getProductCode()) && request.getProductCode().length() > 100) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "货号不能超过100字符");
        }
    }

    private void validateDocOwnership(Long userId, Long docId) {
        if (docId == null) {
            return;
        }
        com.example.ht.doc.entity.SysDoc doc = sysDocService.getById(docId);
        if (doc == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "图片资源不存在: " + docId);
        }
        if (userId != null && doc.getOwnerUserId() != null && !userId.equals(doc.getOwnerUserId())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "无权使用该图片资源: " + docId);
        }
    }

    private void validateDocOwnership(Long userId, List<Long> docIds) {
        if (docIds == null || docIds.isEmpty()) {
            return;
        }
        List<com.example.ht.doc.entity.SysDoc> docs = sysDocService.listByIds(docIds);
        if (docs == null || docs.size() != docIds.size()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "图片资源不存在或已失效");
        }
        for (com.example.ht.doc.entity.SysDoc doc : docs) {
            if (doc == null) {
                continue;
            }
            if (userId != null && doc.getOwnerUserId() != null && !userId.equals(doc.getOwnerUserId())) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "无权使用该图片资源: " + doc.getId());
            }
        }
    }

    private boolean isSafeImageUrl(String url) {
        if (!StringUtils.hasText(url)) {
            return true;
        }
        String u = url.trim().toLowerCase();
        if (!(u.startsWith("http://") || u.startsWith("https://"))) {
            return true;
        }
        if (u.contains(".cos.") && u.contains(".myqcloud.com/")) {
            return true;
        }
        if (u.contains("/files/")) {
            return true;
        }
        return false;
    }

    /**
     * 验证是否为有效的价格范围
     */
    private boolean isValidPriceRange(String priceStr) {
        if (priceStr == null) return false;
        return priceStr.contains("~") || priceStr.contains("-");
    }

    /**
     * 解析价格范围
     */
    private PriceRange parsePriceRange(String priceStr) {
        if (priceStr == null) {
            return new PriceRange(BigDecimal.ZERO, BigDecimal.ZERO);
        }

        try {
            String[] parts = priceStr.split("[~\\-]");
            if (parts.length >= 2) {
                BigDecimal min = new BigDecimal(parts[0].trim());
                BigDecimal max = new BigDecimal(parts[1].trim());
                return new PriceRange(min, max);
            } else {
                BigDecimal single = new BigDecimal(priceStr.trim());
                return new PriceRange(single, single);
            }
        } catch (Exception e) {
            log.warn("解析价格范围失败: {}", priceStr, e);
            return new PriceRange(BigDecimal.ZERO, BigDecimal.ZERO);
        }
    }

    @Data
    @AllArgsConstructor
    private static class PriceRange {
        private BigDecimal minPrice;
        private BigDecimal maxPrice;
    }

    @Override
    public PageResult<ProductSearchResultDTO> searchProducts(ProductSearchQueryDTO queryDTO, Long currentUserId) {
        Map<String,String> params = new HashMap<>();
        params.put("page", String.valueOf(queryDTO.getPage()));
        params.put("size", String.valueOf(queryDTO.getSize()));
        params.put("keyword", queryDTO.getKeyword() == null ? "" : queryDTO.getKeyword());
        params.put("searchMode", "advanced");
        params.put("sortField", queryDTO.getSortField());
        params.put("sortDirection", queryDTO.getSortDirection());
        if (queryDTO.getHasVideo()!=null) params.put("hasVideo",queryDTO.getHasVideo().toString());
        if (queryDTO.getMinImages()!=null) params.put("minImages",queryDTO.getMinImages().toString());
        if (queryDTO.getMaxImages()!=null) params.put("maxImages",queryDTO.getMaxImages().toString());
        if (queryDTO.getHasPriceText()!=null) params.put("hasPriceText",queryDTO.getHasPriceText().toString());
        if (queryDTO.getTextOnly()!=null) params.put("textOnly",queryDTO.getTextOnly().toString());
        if (queryDTO.getCategory()!=null) params.put("categoryName",queryDTO.getCategory());
        if (queryDTO.getMinPrice()!=null) params.put("minPrice",queryDTO.getMinPrice());
        if (queryDTO.getMaxPrice()!=null) params.put("maxPrice",queryDTO.getMaxPrice());
        if (queryDTO.getStartTime()!=null) params.put("startTime",queryDTO.getStartTime());
        if (queryDTO.getEndTime()!=null) params.put("endTime",queryDTO.getEndTime());
        if (Boolean.TRUE.equals(queryDTO.getOnlyInStock())) params.put("onlyInStock","true");
        if ("price".equals(queryDTO.getSortField())) {
            params.put("sortType","price");params.put("priceAscending",String.valueOf("asc".equals(queryDTO.getSortDirection())));
        }
        ProductPageResult result=catalogEsSearch.search(params,null,currentUserId,false);
        productPriceService.calculateDisplayPrices(result.getProducts(),currentUserId);
        List<ProductSearchResultDTO> rows=result.getProducts().stream().map(this::convertToSearchResultDTO).collect(Collectors.toList());
        return new PageResult<>(rows,result.getTotal(),queryDTO.getPage(),queryDTO.getSize());
    }

    private boolean isPublicShopImageRequest(ProductImageSearchDTO dto) {
        if (!"shop".equals(dto.getSearchScope()) || dto.getTargetUserId() == null) return false;
        org.springframework.web.context.request.RequestAttributes attributes = org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
        if (!(attributes instanceof org.springframework.web.context.request.ServletRequestAttributes)) return false;
        String path = ((org.springframework.web.context.request.ServletRequestAttributes) attributes).getRequest().getRequestURI();
        return (path.startsWith("/public/shop/") || path.startsWith("/api/public/shop/")) && path.endsWith("/search-by-image");
    }

    @Override
    public ProductImageSearchResultDTO searchProductsByImage(ProductImageSearchDTO imageSearchDTO) {
        final long searchStartedAt = System.nanoTime();
        try {
            log.info("以图搜图: {}", imageSearchDTO.getCategory());

            // 验证图片文件
            long stageStartedAt = System.nanoTime();
            if (!imageSearchService.isValidImageFormat(imageSearchDTO.getImage())) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "不支持的图片格式或文件过大");
            }
            long validationElapsedMs = elapsedMillis(stageStartedAt);

            int pageNo = imageSearchDTO.getPage() == null ? 1 : Math.max(1, imageSearchDTO.getPage());
            int pageSize = imageSearchDTO.getSize() == null ? 20 : Math.max(1, imageSearchDTO.getSize());
            int want = Math.min(200, Math.max(50, pageNo * pageSize * 5));
            double similarityThreshold = imageSearchDTO.getSimilarityThreshold() == null
                    ? 0.7D
                    : Math.max(0D, Math.min(1D, imageSearchDTO.getSimilarityThreshold()));

            stageStartedAt = System.nanoTime();
            // LinkedHashSet keeps the business order: current user first, followed users next.
            Set<Long> targetUserIds = new LinkedHashSet<>();
            if (imageSearchDTO.getCurrentUserId() == null && !isPublicShopImageRequest(imageSearchDTO)) {
                throw new BusinessException(ErrorCode.UNAUTHORIZED.code(), "以图搜图需要先登录");
            }

            String searchScope = imageSearchDTO.getSearchScope();
            if (!StringUtils.hasText(searchScope)) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "searchScope不能为空");
            }
            switch (searchScope.trim().toLowerCase(Locale.ROOT)) {
                case "dynamic":
                    targetUserIds.add(imageSearchDTO.getCurrentUserId());
                    List<SimpleFollowerDTO> followedUsers =
                            userFollowMapper.selectAllSimpleFollowers(imageSearchDTO.getCurrentUserId());
                    if (CollUtil.isNotEmpty(followedUsers)) {
                        targetUserIds.addAll(followedUsers.stream()
                                .map(SimpleFollowerDTO::getId)
                                .filter(Objects::nonNull)
                                .collect(Collectors.toList()));
                    }
                    break;
                case "self":
                    targetUserIds.add(imageSearchDTO.getCurrentUserId());
                    break;
                case "shop":
                    if (imageSearchDTO.getTargetUserId() == null) {
                        throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "店铺搜图缺少targetUserId");
                    }
                    targetUserIds.add(imageSearchDTO.getTargetUserId());
                    break;
                default:
                    throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "不支持的searchScope");
            }
            if (!"self".equalsIgnoreCase(searchScope)) {
                List<User> visibleUsers = userMapper.selectBatchIds(targetUserIds);
                Set<Long> publicUserIds = visibleUsers.stream()
                        .filter(Objects::nonNull)
                        .filter(user -> user.getDeleted() == null || user.getDeleted() == 0)
                        .filter(user -> user.getStatus() != null && user.getStatus() == 1)
                        .filter(user -> user.getAlbumVisibility() == null || user.getAlbumVisibility() == 0)
                        .map(User::getId)
                        .collect(Collectors.toSet());
                publicUserIds.add(imageSearchDTO.getCurrentUserId());
                targetUserIds.retainAll(publicUserIds);
                if (targetUserIds.isEmpty()) {
                    return emptyImageSearchResult(pageNo, pageSize);
                }
            }
            log.info("以图搜图范围: scope={}, currentUserId={}, targetUserIds={}",
                    searchScope, imageSearchDTO.getCurrentUserId(), targetUserIds);
            long scopeElapsedMs = elapsedMillis(stageStartedAt);

            if (Boolean.TRUE.equals(imageSearchClientConfig.getCanonicalEnabled())) {
                ProductImageSearchResultDTO canonicalResult = searchProductsByCanonicalEmbeddings(
                        imageSearchDTO,
                        targetUserIds,
                        pageNo,
                        pageSize,
                        similarityThreshold
                );
                log.info("image_search_service_timing mode=canonical validationMs={} scopeMs={} totalMs={} imageBytes={}",
                        validationElapsedMs,
                        scopeElapsedMs,
                        elapsedMillis(searchStartedAt),
                        imageSearchDTO.getImage() == null ? 0L : imageSearchDTO.getImage().getSize());
                return canonicalResult;
            }

            stageStartedAt = System.nanoTime();
            VectorImageSearchClient.VectorSearchResult searchResult = vectorImageSearchClient.searchProducts(
                    imageSearchDTO.getImage(),
                    new ArrayList<>(targetUserIds),
                    want,
                    resolveImageSearchQueryVariant(imageSearchDTO)
            );
            long vectorElapsedMs = elapsedMillis(stageStartedAt);
            Map<Long, Double> scoreByProductId = searchResult.getScoreByProductId() == null
                    ? Collections.emptyMap()
                    : searchResult.getScoreByProductId();
            Map<Long, String> matchedImageUrlByProductId = searchResult.getMatchedImageUrlByProductId() == null
                    ? Collections.emptyMap()
                    : searchResult.getMatchedImageUrlByProductId();
            Map<Long, Long> matchedDocIdByProductId = searchResult.getMatchedDocIdByProductId() == null
                    ? Collections.emptyMap()
                    : searchResult.getMatchedDocIdByProductId();
            List<Long> similarProductIds = searchResult.getProductIds().stream()
                    .filter(Objects::nonNull)
                    .filter(productId -> {
                        Double score = scoreByProductId.get(productId);
                        return score != null && score >= similarityThreshold;
                    })
                    .collect(Collectors.toList());

            if (similarProductIds.isEmpty()) {
                // 如果没有找到相似商品，返回空结果
                return toImageSearchResult(
                        new PageResult<>(new ArrayList<>(), 0L, pageNo, pageSize),
                        imageSearchDTO.getImage(),
                        searchResult.getQueryVariants()
                );
            }

            stageStartedAt = System.nanoTime();
            // 2026-10 新增：带关键词软过滤兜底加载。
            // 先记录"本次是否带了关键词"，加载后若 keyword 已被兜底逻辑清空，
            // 说明关键词把结果全滤掉了、本次已降级为纯图搜，需要在返回结果里标记 keywordIgnored，
            // 让前端提示"关键词未匹配到，已展示全部相似商品"。
            boolean hadKeyword = StringUtils.hasText(imageSearchDTO.getKeyword());
            List<Product> products = loadImageSearchProductsWithKeywordFallback(
                    similarProductIds,
                    targetUserIds,
                    imageSearchDTO
            );
            boolean keywordIgnored = hadKeyword && !StringUtils.hasText(imageSearchDTO.getKeyword());
            long productQueryElapsedMs = elapsedMillis(stageStartedAt);

            // 获取所有卖家ID
            Set<Long> sellerIds = products.stream()
                    .map(Product::getCreateUserId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());

            // 批量查询卖家信息（包括头像）
            Map<Long, User> userMap = new HashMap<>();
            stageStartedAt = System.nanoTime();
            if (!sellerIds.isEmpty()) {
                List<User> users = userMapper.selectBatchIds(sellerIds);
                userMap = users.stream()
                        .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a));
            }
            long sellerQueryElapsedMs = elapsedMillis(stageStartedAt);

            stageStartedAt = System.nanoTime();
            Map<Long, Product> byId = products.stream().collect(Collectors.toMap(Product::getId, Function.identity(), (a, b) -> a));
            List<Product> ordered = new ArrayList<>();
            for (Long id : similarProductIds) {
                Product p = byId.get(id);
                if (p != null) {
                    ordered.add(p);
                }
            }
            if ("dynamic".equalsIgnoreCase(searchScope.trim())) {
                ordered = ImageSearchRoundRobinSorter.order(
                        ordered,
                        targetUserIds,
                        Product::getCreateUserId
                );
            }
            // 图六：按请求的排序方式重排（综合=保持上面的相似度顺序；上新=创建时间倒序；价格=升/降序）。
            // 必须在分页之前，否则翻页结果会自相矛盾。
            new com.example.ht.product.service.ProductVisibilityAccess(productMapper).retainReadable(ordered, imageSearchDTO.getCurrentUserId());
            ordered = applyImageSearchSort(ordered, imageSearchDTO);

            long total = ordered.size();
            int fromIndex = Math.max(0, (pageNo - 1) * pageSize);
            int toIndex = Math.min(ordered.size(), fromIndex + pageSize);
            List<Product> pageRecords = fromIndex >= ordered.size() ? Collections.emptyList() : ordered.subList(fromIndex, toIndex);
            pageRecords = hydrateImageSearchPageProducts(pageRecords, targetUserIds, imageSearchDTO);

            productPriceService.calculateDisplayPrices(pageRecords, imageSearchDTO.getCurrentUserId());

            // 本页结果装配需要的 doc 在循环外一次性收集并批量查询，循环内只做 Map 查表，
            // 消除原先逐条 sysDocService.getById 的 N+1。收集范围与原逐条查询逐一对应：
            // 1) 上游未返回图片 URL 时的命中图 doc（原 4475 行 getById）；
            // 2) 商品主图 doc（原 convertToSearchResultDTO 内 getById(product.getMainImageDocId())）；
            // 3) imageList 为空、需要按 imageDocIds 兜底的商品图片 doc（原逐商品 resolveDocIdListToUrls）。
            Set<Long> pageDocIds = new LinkedHashSet<>();
            for (Product product : pageRecords) {
                if (!StringUtils.hasText(matchedImageUrlByProductId.get(product.getId()))) {
                    Long matchedDocId = matchedDocIdByProductId.get(product.getId());
                    if (matchedDocId != null) {
                        pageDocIds.add(matchedDocId);
                    }
                }
                if (product.getMainImageDocId() != null) {
                    pageDocIds.add(product.getMainImageDocId());
                }
                if (needsImageDocUrlFallback(product.getImageList())) {
                    pageDocIds.addAll(parseLongList(product.getImageDocIds()));
                }
            }
            Map<Long, String> matchedUrlByDocId = pageDocIds.isEmpty()
                    ? Collections.emptyMap()
                    // 需求8：传本类已缓存的 baseDomain（60s TTL，见 getCachedBaseDomain），
                    // 否则本地存储(storageType=1)下每个 doc 都会各查一次无缓存的 sys_config。
                    : sysDocService.resolveAccessUrlByIds(pageDocIds, getCachedBaseDomain());

            // 转换为DTO
            List<ProductSearchResultDTO> dtoList = new ArrayList<>();
            for (Product product : pageRecords) {
                ProductSearchResultDTO dto = convertToSearchResultDTO(product, false, matchedUrlByDocId);

                // 设置卖家头像
                if (product.getCreateUserId() != null && userMap.containsKey(product.getCreateUserId())) {
                    User seller = userMap.get(product.getCreateUserId());
                    dto.setAvatarName(seller.getAvatarName()); // 假设User实体中有getAvatarName()方法
                    dto.setSellerNickname(seller.getNickname());
                }

                Double score = scoreByProductId.get(product.getId());
                dto.setRelevanceScore(score != null ? score : similarityThreshold);
                String matchedImageUrl = matchedImageUrlByProductId.get(product.getId());
                if (!StringUtils.hasText(matchedImageUrl)) {
                    Long matchedDocId = matchedDocIdByProductId.get(product.getId());
                    if (matchedDocId != null) {
                        matchedImageUrl = matchedUrlByDocId.get(matchedDocId);
                    }
                }
                moveMatchedImageToFront(dto, matchedImageUrl);
                dtoList.add(dto);
            }
            long resultBuildElapsedMs = elapsedMillis(stageStartedAt);

            log.info("以图搜图完成，共找到{}个商品", total);
            stageStartedAt = System.nanoTime();
            ProductImageSearchResultDTO result = toImageSearchResult(
                    new PageResult<>(dtoList, total, pageNo, pageSize),
                    imageSearchDTO.getImage(),
                    searchResult.getQueryVariants()
            );
            // 2026-10 新增：关键词被兜底忽略时如实告知前端（详见 loadImageSearchProductsWithKeywordFallback）。
            result.setKeywordIgnored(keywordIgnored);
            long candidateBuildElapsedMs = elapsedMillis(stageStartedAt);
            log.info("image_search_service_timing mode=legacy validationMs={} scopeMs={} vectorMs={} " +
                            "productQueryMs={} sellerQueryMs={} resultBuildMs={} candidateBuildMs={} totalMs={} " +
                            "imageBytes={} vectorProducts={} matchedProducts={} pageItems={}",
                    validationElapsedMs,
                    scopeElapsedMs,
                    vectorElapsedMs,
                    productQueryElapsedMs,
                    sellerQueryElapsedMs,
                    resultBuildElapsedMs,
                    candidateBuildElapsedMs,
                    elapsedMillis(searchStartedAt),
                    imageSearchDTO.getImage() == null ? 0L : imageSearchDTO.getImage().getSize(),
                    similarProductIds.size(),
                    total,
                    dtoList.size());
            return result;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("以图搜图失败", e);
            throw new BusinessException(ErrorCode.ERROR.code(), "以图搜图失败: " + e.getMessage());
        }
    }

    private long elapsedMillis(long startedAt) {
        return Math.max(0L, (System.nanoTime() - startedAt) / 1_000_000L);
    }

    /**
     * 搜图列表只读取展示、价格权限和图片解析需要的字段，避免把商品详情图、
     * 来源关系、推送配置等大字段带入在线搜索查询。
     */
    private void selectImageSearchProductFields(LambdaQueryWrapper<Product> wrapper) {
        wrapper.select(
                Product::getId,
                Product::getName,
                Product::getDescription,
                Product::getImageList,
                Product::getImageDocIds,
                Product::getViewer,
                Product::getCategoryList,
                // 2026-10 新增：来源筛选依赖这个字段。
                // 原白名单没有 source_list，虽然 loadImageSearchProductsFromMysql 把
                // "id OR shopId" 条件拼进了 SQL，但查询回来的 Product 对象 sourceList 恒为 null，
                // 导致"图搜 + 来源筛选"组合在 MySQL 分支上永远匹配不到商品。
                Product::getSourceList,
                Product::getBarcode,
                Product::getProductCode,
                Product::getFixedPrice,
                Product::getPrice,
                Product::getPriceNum,
                Product::getPriceType,
                Product::getPriceUsers,
                Product::getPrice1,
                Product::getPrice1Num,
                Product::getPrice1Type,
                Product::getPrice1Users,
                Product::getPrice2,
                Product::getPrice2Num,
                Product::getPrice2Type,
                Product::getPrice2Users,
                Product::getPrice3,
                Product::getPrice3Num,
                Product::getPrice3Type,
                Product::getPrice3Users,
                Product::getPrice4,
                Product::getPrice4Num,
                Product::getPrice4Type,
                Product::getPrice4Users,
                Product::getPriceRangeType,
                Product::getPriceRule,
                Product::getInventory,
                Product::getMainImage,
                Product::getMainImageDocId,
                Product::getSpecDetailList,
                Product::getStatus,
                Product::getCreateUserId,
                Product::getCreateTime,
                Product::getUpdateTime,
                Product::getDeleted
        );
    }

    private List<Product> loadImageSearchProducts(
            List<Long> productIds,
            Set<Long> targetUserIds,
            ProductImageSearchDTO imageSearchDTO
    ) {
        String store = imageSearchClientConfig.getProductStore() == null
                ? "mysql"
                : imageSearchClientConfig.getProductStore().trim().toLowerCase(Locale.ROOT);
        if ("es".equals(store)) {
            // Hard cutover rule: once shop_product is selected, ES is the only
            // product source. Hiding an ES failure behind a MySQL query creates
            // inconsistent results and reintroduces the slow-query path.
            return filterImageSearchProducts(
                    shopProductElasticsearchClient.findFilterProjectionByIds(productIds),
                    targetUserIds,
                    imageSearchDTO
            );
        }

        List<Product> mysqlProducts = loadImageSearchProductsFromMysql(productIds, targetUserIds, imageSearchDTO);
        if ("shadow".equals(store)) {
            compareShopProductShadow(mysqlProducts, productIds, targetUserIds, imageSearchDTO);
        }
        return mysqlProducts;
    }

    /**
     * 带"关键词软过滤兜底"的商品加载（2026-10 新增）。
     *
     * <p><b>为什么需要兜底</b>：甲方要求图搜带搜索框关键词、且与图片结果是"且"的关系。
     * 但真实数据里用户输入的关键词经常与库中文案对不上（实测：用户输入「全套飞机盒装」，
     * 而库里文案是「全套飞机盒包装」，整串匹配命中 0）。严格 AND 会把本来能靠图片召回的同款商品
     * 全部滤掉，用户看到的就是"搜不到任何结果"，且完全不知道是关键词导致的。</p>
     *
     * <p><b>兜底口径</b>：先按关键词过滤；如果过滤后一条都不剩，就自动退回"纯图搜"结果
     * （即本次请求不再用关键词收窄），并把 DTO 的 keyword 清空。</p>
     *
     * <p><b>为什么要把 keyword 真的清空、而不是只标记一下</b>：清空后，后续
     * {@link #hydrateImageSearchPageProducts} 等步骤也走无关键词口径，保证"整轮请求降级"这件事
     * 前后一致；否则会出现"过滤阶段已放行、水合阶段又被滤掉"的自相矛盾结果。</p>
     *
     * <p><b>调用方如何知道发生了兜底</b>：调用前记录 {@code StringUtils.hasText(dto.getKeyword())}，
     * 调用后若变为 false，即表示本次已降级为纯图搜，据此把返回 DTO 的 keywordIgnored 置为 true。</p>
     *
     * @param productIds     向量召回得到的商品 id 列表（数量有限，最多约 200 条）
     * @param targetUserIds  可见店铺范围
     * @param imageSearchDTO 请求条件；发生兜底时其 keyword 会被置为 null（出参语义）
     * @return 过滤后的商品列表；若发生兜底，返回的是不带关键词过滤的结果
     */
    private List<Product> loadImageSearchProductsWithKeywordFallback(
            List<Long> productIds,
            Set<Long> targetUserIds,
            ProductImageSearchDTO imageSearchDTO
    ) {
        List<Product> products = loadImageSearchProducts(productIds, targetUserIds, imageSearchDTO);
        if (!products.isEmpty() || !StringUtils.hasText(imageSearchDTO.getKeyword())) {
            return products;
        }
        // 【2026-10-29 新增｜严格关键词模式：关键词没命中就空着，不回退纯图搜】
        // 调用方（搜索页）传 keywordFallback=false 时走这里：
        //   · 不清空 keyword → 上层 hadKeyword && !hasText(keyword) 判定为 false，
        //     所以 keywordIgnored 不会被置 true，前端不会弹"已展示全部相似商品"；
        //   · 直接返回这份空结果（products 为空）→ 前端渲染"未找到相似商品"空态。
        // 放在这里而不是两个分支各自处理：降级只发生在本方法内，legacy/canonical 都复用它。
        if (Boolean.FALSE.equals(imageSearchDTO.getKeywordFallback())) {
            log.info("图搜关键词未命中，按调用方要求保持空结果（不回退纯图搜）: keyword={}, candidates={}",
                    imageSearchDTO.getKeyword(), productIds == null ? 0 : productIds.size());
            return products;
        }
        // 到这里：带关键词过滤后一条不剩。先判断到底是不是关键词造成的 ——
        // 也可能是来源/时间/分类等其它条件把结果滤空了（此时即使去掉关键词也依然是空）。
        String savedKeyword = imageSearchDTO.getKeyword();
        imageSearchDTO.setKeyword(null);
        List<Product> withoutKeyword = loadImageSearchProducts(productIds, targetUserIds, imageSearchDTO);
        if (withoutKeyword.isEmpty()) {
            // 去掉关键词仍然为空 → 空结果与关键词无关，恢复关键词：
            // ① 保持请求条件语义不变（日志/后续步骤看到的是用户真实的筛选条件）；
            // ② 调用方据此判定"未发生兜底"，不会误报"关键词未匹配到商品"。
            imageSearchDTO.setKeyword(savedKeyword);
            return products;
        }
        log.info("图搜关键词未命中任何商品，本次回退为纯图搜: keyword={}, candidates={}",
                savedKeyword, productIds == null ? 0 : productIds.size());
        // 确认是关键词导致的空 → 保持 keyword 为空完成本轮降级，
        // 调用方通过"有关键词却已被清空"识别出兜底并回传 keywordIgnored=true。
        return withoutKeyword;
    }

    private List<Product> hydrateImageSearchPageProducts(
            List<Product> pageProducts,
            Set<Long> targetUserIds,
            ProductImageSearchDTO imageSearchDTO
    ) {
        String store = imageSearchClientConfig.getProductStore() == null
                ? "mysql"
                : imageSearchClientConfig.getProductStore().trim().toLowerCase(Locale.ROOT);
        if (!"es".equals(store) || pageProducts == null || pageProducts.isEmpty()) {
            return pageProducts;
        }
        List<Long> pageIds = pageProducts.stream()
                .map(Product::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
        List<Product> fullProducts = filterImageSearchProducts(
                shopProductElasticsearchClient.findByIds(pageIds),
                targetUserIds,
                imageSearchDTO
        );
        Map<Long, Product> byId = fullProducts.stream()
                .collect(Collectors.toMap(Product::getId, Function.identity(), (a, b) -> a));
        return pageIds.stream()
                .map(byId::get)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    private List<Product> loadImageSearchProductsFromMysql(
            List<Long> productIds,
            Set<Long> targetUserIds,
            ProductImageSearchDTO imageSearchDTO
    ) {
        if (productIds == null || productIds.isEmpty() || targetUserIds == null || targetUserIds.isEmpty()) {
            return new ArrayList<>();
        }
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<>();
        selectImageSearchProductFields(wrapper);
        wrapper.eq(Product::getDeleted, 0);
        wrapper.eq(Product::getStatus, 1);
        wrapper.in(Product::getCreateUserId, targetUserIds);
        wrapper.in(Product::getId, productIds);
        if (StringUtils.hasText(imageSearchDTO.getCategory())) {
            wrapper.like(Product::getCategoryList, imageSearchDTO.getCategory());
        }
        // 2026-10 新增：关键词筛选（与图片相似度是"且"的关系）。
        // 背景：甲方要求搜索框里输入内容后点相机做图搜，输入的关键词也要参与筛选。
        //
        // 【2026-10 修正：必须包含 description】初版只匹配 name / barcode / product_code
        // （依据前端搜索框 placeholder「标题/搜索码/货号」），但线上数据实测：
        //   sys_product 总 626 万行，name 非空仅 2,189 行(0.03%)、barcode 1,031 行、
        //   product_code 2,062 行，而 description 非空 531 万行(84.9%)。
        //   商品标题基本为空，商家把「香奈儿新款发财包 / 全套飞机盒包装 / size」等全部文案写在描述里。
        // 结果就是初版在任何真实数据上都命中 0 条、图搜必空。故这里与文字搜索
        // searchProducts()（见其 keyword 分支）完全同口径，四字段匹配。
        //
        // 性能说明：本方法在 wrapper.in(Product::getId, productIds) 之后追加条件，
        // 而 productIds 是向量召回结果（最多 200 条），因此 description 的 LIKE 只在这几十~两百行上生效，
        // 不会退化成对 600 万行的全表扫描。
        // 用 and(...) 包一层括号，避免 OR 条件把上面的店铺范围、分类、来源等 AND 条件"或"掉。
        if (StringUtils.hasText(imageSearchDTO.getKeyword())) {
            String keyword = imageSearchDTO.getKeyword().trim();
            wrapper.and(w -> w.like(Product::getName, keyword)
                    .or().like(Product::getDescription, keyword)
                    .or().like(Product::getBarcode, keyword)
                    .or().like(Product::getProductCode, keyword));
        }
        // 图六：多选分类/来源走 JSON 数组匹配（与列表接口同一套口径），避免 LIKE 误匹配
        // 【2026-10 变更】分类不再用 JSON_OVERLAPS + 原始 id：
        //   JSON_OVERLAPS 要求"两侧都是数组且元素相等"，只传一级分类 id 时商品上永远没有对应的
        //   数组元素（商品只挂二级分类），筛选恒为空。改为两步：
        //   ① 先把一级分类展开成"自身 + 全部子分类"的 id 集合（expandCategoryWithDescendants）；
        //   ② 再用 JSON_CONTAINS 判定"商品的 category_list.id 数组里是否包含集合中的全部 id"，
        //      即集合 ⊆ 商品分类，语义正好是"商品所属分类落在所选(含下级)分类范围内"。
        //   只传二级分类时集合只有它自己，结果与改动前完全一致。
        //   说明：参数直接拼进 SQL（沿用本方法原有写法），值来源已由 parseCsvLongs 保证为纯数字，
        //   不存在注入风险；此处从 categoryList 重新解析而不是复用 imageSearchJsonArrayParam，
        //   是为了让"展开"发生在类型转换之前。
        String categoryCsv = imageSearchDTO.getCategoryList();
        String categoryJson = expandCategoryWithDescendants(categoryCsv, null);
        if (StringUtils.hasText(categoryJson) && categoryJson.startsWith("[")) {
            wrapper.apply("JSON_CONTAINS(category_list -> '$[*].id', CAST({0} AS JSON))", categoryJson);
        } else if (StringUtils.hasText(categoryJson)) {
            // 展开被跳过（未分类哨兵/非法形态）：退回原 JSON_OVERLAPS 口径，保持与历史行为一致
            String legacyCategoryJson = imageSearchJsonArrayParam(categoryCsv);
            if (StringUtils.hasText(legacyCategoryJson)) {
                wrapper.apply("JSON_OVERLAPS(category_list -> '$[*].id', {0})", legacyCategoryJson);
            }
        }
        String sourceJson = imageSearchJsonArrayParam(imageSearchDTO.getSourceList());
        if (StringUtils.hasText(sourceJson)) {
            // 2026-10 修复：来源条件兼容 source_list 的两种结构，与原 ProductMapper.xml 同一口径
            // （那里 19 处已统一改为「id OR shopId」，见该文件顶部说明）。
            //   ① 老数据：[{"id":525,"nickname":"..."}]                  —— 含 id
            //   ② 同步数据：[{"type":"shopsync","shopId":525,...}]        —— 只含 shopId（占 99.99%）
            // 原实现只判 ①，导致同步来的商品按来源筛选恒为空。
            // 括号必须保留：否则 OR 会把它前面的店铺范围、状态、分类、时间等 AND 条件"或"掉。
            // 注意 {0}/{1} 分别绑定同一个参数值：同一个占位符在 SQL 里出现两次时，
            // MyBatis 需要两个独立的参数位，只传一个会抛参数个数不匹配。
            wrapper.apply("(JSON_OVERLAPS(source_list -> '$[*].id', {0})"
                    + " OR JSON_OVERLAPS(source_list -> '$[*].shopId', {1}))", sourceJson, sourceJson);
        }
        // 图六：时间窗（yyyy-MM-dd 按整天计，含当天）
        LocalDateTime windowStart = parseImageSearchTimeBound(imageSearchDTO.getStartTime(), false);
        if (windowStart != null) {
            wrapper.ge(Product::getCreateTime, windowStart);
        }
        LocalDateTime windowEnd = parseImageSearchTimeBound(imageSearchDTO.getEndTime(), true);
        if (windowEnd != null) {
            wrapper.le(Product::getCreateTime, windowEnd);
        }
        if (StringUtils.hasText(imageSearchDTO.getMinPrice())) {
            wrapper.ge(Product::getPrice, new BigDecimal(imageSearchDTO.getMinPrice()));
        }
        if (StringUtils.hasText(imageSearchDTO.getMaxPrice())) {
            wrapper.le(Product::getPrice, new BigDecimal(imageSearchDTO.getMaxPrice()));
        }
        if (Boolean.TRUE.equals(imageSearchDTO.getOnlyInStock())) {
            wrapper.gt(Product::getInventory, 0);
        }
        return productMapper.selectList(wrapper);
    }

    private List<Product> filterImageSearchProducts(
            List<Product> products,
            Set<Long> targetUserIds,
            ProductImageSearchDTO imageSearchDTO
    ) {
        if (products == null || products.isEmpty()) {
            return new ArrayList<>();
        }
        BigDecimal minimum = parseOptionalDecimal(imageSearchDTO.getMinPrice());
        BigDecimal maximum = parseOptionalDecimal(imageSearchDTO.getMaxPrice());
        String category = imageSearchDTO.getCategory();
        // 2026-10 新增：关键词（ES 分支的内存过滤）。
        // 与 MySQL 分支同一口径：name / description / barcode / product_code 四字段包含即命中，空值不筛选。
        // 用 trim + toLowerCase 做忽略大小写的包含判断，尽量贴近 MySQL LIKE（utf8mb4 默认 collation
        // 大小写不敏感）的行为，避免"MySQL 分支能搜到、ES 分支搜不到"的口径分裂。
        // 注意：description 参与匹配依赖 ES 侧把该字段查回来，见 ShopProductElasticsearchClient
        // 的 FILTER_SOURCE_FIELDS（2026-10 已同步补齐 name/description/barcode/product_code）。
        String keyword = imageSearchDTO.getKeyword() == null ? "" : imageSearchDTO.getKeyword().trim();
        String keywordLower = keyword.toLowerCase(Locale.ROOT);
        // 图六：多选分类/来源 + 时间窗（与列表接口同一套口径）
        // 【2026-10 变更】分类 id 先展开成"自身 + 全部子分类"再做"任一命中"判断：
        // 与列表接口（JSON_CONTAINS 版本）保持同一语义 —— 图搜分类多选里点一级分类
        // 也要能召回只挂了它子分类的商品，否则又会出现"列表有、图搜没有"的口径分裂。
        Set<Long> categoryIds = parseCsvLongs(expandCategoryWithDescendants(imageSearchDTO.getCategoryList(), null));
        Set<Long> sourceIds = parseCsvLongs(imageSearchDTO.getSourceList());
        LocalDateTime windowStart = parseImageSearchTimeBound(imageSearchDTO.getStartTime(), false);
        LocalDateTime windowEnd = parseImageSearchTimeBound(imageSearchDTO.getEndTime(), true);
        List<Product> result = new ArrayList<>();
        for (Product product : products) {
            if (product == null || product.getId() == null || product.getStatus() == null
                    || product.getStatus() != 1 || Integer.valueOf(1).equals(product.getDeleted())
                    || product.getCreateUserId() == null || !targetUserIds.contains(product.getCreateUserId())) {
                continue;
            }
            if (StringUtils.hasText(category)
                    && (product.getCategoryList() == null || !product.getCategoryList().contains(category))) {
                continue;
            }
            // 2026-10 新增：关键词收窄（与图片/分类/来源/时间/价格等条件是"且"的关系）。
            // 命中任意一个字段即通过该条件；四个字段都不包含时才剔除。
            if (!keywordLower.isEmpty()
                    && !containsKeyword(product.getName(), keywordLower)
                    && !containsKeyword(product.getDescription(), keywordLower)
                    && !containsKeyword(product.getBarcode(), keywordLower)
                    && !containsKeyword(product.getProductCode(), keywordLower)) {
                continue;
            }
            if (!categoryIds.isEmpty() && !jsonArrayHasAnyId(product.getCategoryList(), categoryIds)) {
                continue;
            }
            if (!sourceIds.isEmpty()
                    && !jsonArrayHasAnyId(product.getSourceList(), sourceIds, "id", "shopId")) {
                // 2026-10 修复：来源需兼容 source_list 两种结构（老数据 id / 同步数据 shopId），
                // 与原 ProductMapper.xml、图搜 MySQL 分支同一口径。
                // 原来只按 "id" 匹配，导致占 99.99% 的 shopsync 商品在 ES 图搜分支里也会被全部滤掉。
                continue;
            }
            if (windowStart != null
                    && (product.getCreateTime() == null || product.getCreateTime().isBefore(windowStart))) {
                continue;
            }
            if (windowEnd != null
                    && (product.getCreateTime() == null || product.getCreateTime().isAfter(windowEnd))) {
                continue;
            }
            BigDecimal price = product.getPriceNum() != null
                    ? product.getPriceNum()
                    : parseOptionalDecimal(product.getPrice());
            if (minimum != null && (price == null || price.compareTo(minimum) < 0)) {
                continue;
            }
            if (maximum != null && (price == null || price.compareTo(maximum) > 0)) {
                continue;
            }
            if (Boolean.TRUE.equals(imageSearchDTO.getOnlyInStock())
                    && (product.getInventory() == null || product.getInventory() <= 0)) {
                continue;
            }
            result.add(product);
        }
        return result;
    }

    // ==================== 图六：图搜结果的筛选与排序辅助 ====================

    /**
     * 图搜关键词的字段级包含判断（忽略大小写）。
     *
     * <p>2026-10 新增，仅供 {@link #filterImageSearchProducts} 使用：
     * ES 分支走内存过滤，没有 SQL 的 LIKE 可用，这里用 toLowerCase + contains 模拟
     * MySQL utf8mb4 默认 collation 下 `LIKE '%kw%'` 的大小写不敏感行为。</p>
     *
     * @param fieldValue   商品字段值（可能为 null）
     * @param keywordLower 已 trim 并转小写的关键词，调用方保证非空
     * @return true 表示该字段包含关键词
     */
    private boolean containsKeyword(String fieldValue, String keywordLower) {
        if (fieldValue == null || fieldValue.isEmpty()) {
            return false;
        }
        return fieldValue.toLowerCase(Locale.ROOT).contains(keywordLower);
    }

    /**
     * 逗号串 → Long 集合（"5,7" → {5,7}）；非法项忽略。
     * 用于图搜的分类/来源多选筛选，与列表接口的 sourceList/categoryList 口径一致。
     */
    private Set<Long> parseCsvLongs(String csv) {
        Set<Long> values = new LinkedHashSet<>();
        if (!StringUtils.hasText(csv)) {
            return values;
        }
        for (String part : csv.split(",")) {
            if (!StringUtils.hasText(part)) {
                continue;
            }
            try {
                values.add(Long.valueOf(part.trim()));
            } catch (NumberFormatException ignored) {
                // 非数字项忽略，不影响其余筛选值
            }
        }
        return values;
    }

    /** 逗号串 → JSON 数组串（"5,7" → "[5,7]"），供 JSON_OVERLAPS 匹配 JSON 源列。 */
    private String imageSearchJsonArrayParam(String csv) {
        Set<Long> ids = parseCsvLongs(csv);
        if (ids.isEmpty()) {
            return "";
        }
        return ids.stream().map(String::valueOf).collect(Collectors.joining(",", "[", "]"));
    }

    /**
     * 筛选时间边界。支持 yyyy-MM-dd（按日期给定时，起始补 00:00:00、结束补 23:59:59）与
     * yyyy-MM-dd HH:mm:ss；无法解析时返回 null（视为不筛选，与列表接口"传空不筛"一致）。
     */
    private LocalDateTime parseImageSearchTimeBound(String value, boolean endOfDay) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String text = value.trim();
        try {
            if (text.length() <= 10) {
                LocalDate date = LocalDate.parse(text, DateTimeFormatter.ofPattern("yyyy-MM-dd"));
                return endOfDay ? date.atTime(23, 59, 59) : date.atStartOfDay();
            }
            return LocalDateTime.parse(text.replace(' ', 'T'));
        } catch (Exception e) {
            return null;
        }
    }

    /** JSON 数组（形如 [{"id":5,...}] 或 [5,7]）里是否命中任一目标 id。 */
    private boolean jsonArrayHasAnyId(String json, Set<Long> ids) {
        return jsonArrayHasAnyId(json, ids, "id");
    }

    /**
     * JSON 数组里是否存在任意一项的指定字段命中给定 id 集合。
     *
     * <p>2026-10 新增可变字段名重载：source_list 存在两种结构，
     * 老数据用 {@code id}、同步数据（shopsync，占 99.99%）用 {@code shopId}，
     * 因此来源过滤必须两个字段都看；而 category_list 只有 {@code id}，
     * 调用方按需传入字段名，避免把不同列的判断口径混在一起。</p>
     *
     * @param json        JSON 数组字符串（如 source_list / category_list）
     * @param ids         待匹配的 id 集合；为空视为"不筛选"直接放行
     * @param fieldNames  元素上允许命中的字段名，任一字段命中即通过
     * @return true 表示有元素命中（或未指定筛选条件）
     */
    private boolean jsonArrayHasAnyId(String json, Set<Long> ids, String... fieldNames) {
        if (ids == null || ids.isEmpty()) {
            return true;
        }
        if (!StringUtils.hasText(json)) {
            return false;
        }
        String[] fields = (fieldNames == null || fieldNames.length == 0)
                ? new String[]{"id"}
                : fieldNames;
        try {
            JSONArray array = JSONUtil.parseArray(json);
            for (Object item : array) {
                if (!(item instanceof JSONObject)) {
                    // 纯数字元素的数组：按元素本身匹配（保持旧行为）
                    if (matchesAnyId(item, ids)) {
                        return true;
                    }
                    continue;
                }
                JSONObject object = (JSONObject) item;
                for (String field : fields) {
                    Object rawId = object.get(field);
                    if (rawId != null && matchesAnyId(rawId, ids)) {
                        return true;
                    }
                }
            }
        } catch (Exception e) {
            return false;
        }
        return false;
    }

    /** 把单个 JSON 值转成 Long 后判断是否落在 ids 集合里；非数字值一律忽略。 */
    private boolean matchesAnyId(Object rawId, Set<Long> ids) {
        if (rawId == null) {
            return false;
        }
        try {
            return ids.contains(Long.valueOf(String.valueOf(rawId).trim()));
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    /** 图搜排序用的价格：优先 priceNum，回退解析 price。 */
    private BigDecimal imageSearchSortPrice(Product product) {
        if (product == null) {
            return null;
        }
        return product.getPriceNum() != null ? product.getPriceNum() : parseOptionalDecimal(product.getPrice());
    }

    /**
     * 图六：图搜结果排序。
     * comprehensive（默认）保持调用方传入的相似度顺序（dynamic 范围已做轮询均衡）；
     * new = 创建时间倒序；price = 价格升/降序（priceAscending=false 为降序）。
     */
    private List<Product> applyImageSearchSort(List<Product> products, ProductImageSearchDTO imageSearchDTO) {
        if (products == null || products.size() < 2 || imageSearchDTO == null) {
            return products;
        }
        String sortType = imageSearchDTO.getSortType() == null
                ? "comprehensive"
                : imageSearchDTO.getSortType().trim().toLowerCase(Locale.ROOT);
        if ("new".equals(sortType) || "time".equals(sortType)) {
            return products.stream()
                    .sorted(Comparator.comparing(Product::getCreateTime,
                            Comparator.nullsLast(Comparator.reverseOrder())))
                    .collect(Collectors.toList());
        }
        if ("price".equals(sortType)) {
            boolean ascending = !Boolean.FALSE.equals(imageSearchDTO.getPriceAscending());
            Comparator<Product> byPrice = Comparator.comparing(
                    this::imageSearchSortPrice,
                    Comparator.nullsLast(Comparator.naturalOrder()));
            return products.stream()
                    .sorted(ascending ? byPrice : byPrice.reversed())
                    .collect(Collectors.toList());
        }
        return products;
    }

    private BigDecimal parseOptionalDecimal(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return new BigDecimal(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void compareShopProductShadow(
            List<Product> mysqlProducts,
            List<Long> productIds,
            Set<Long> targetUserIds,
            ProductImageSearchDTO imageSearchDTO
    ) {
        int percent = imageSearchClientConfig.getElasticsearchShadowSamplePercent() == null
                ? 0
                : Math.max(0, Math.min(100, imageSearchClientConfig.getElasticsearchShadowSamplePercent()));
        if (percent == 0 || java.util.concurrent.ThreadLocalRandom.current().nextInt(100) >= percent) {
            return;
        }
        try {
            List<Product> esProducts = filterImageSearchProducts(
                    shopProductElasticsearchClient.findFilterProjectionByIds(productIds),
                    targetUserIds,
                    imageSearchDTO
            );
            Set<Long> mysqlIds = mysqlProducts.stream().map(Product::getId).collect(Collectors.toSet());
            Set<Long> esIds = esProducts.stream().map(Product::getId).collect(Collectors.toSet());
            if (!mysqlIds.equals(esIds)) {
                log.warn("shop_product shadow 对比不一致: mysqlProductIds={}, esProductIds={}", mysqlIds, esIds);
            }
        } catch (RuntimeException e) {
            log.warn("shop_product shadow 查询失败，MySQL 搜图结果不受影响", e);
        }
    }

    private ProductImageSearchResultDTO searchProductsByCanonicalEmbeddings(
            ProductImageSearchDTO imageSearchDTO,
            Set<Long> targetUserIds,
            int pageNo,
            int pageSize,
            double similarityThreshold
    ) {
        long canonicalStartedAt = System.nanoTime();
        int candidateMax = imageSearchClientConfig.getSearchCandidateMax() == null
                ? 500
                : Math.max(1, imageSearchClientConfig.getSearchCandidateMax());
        boolean dynamicScope = "dynamic".equalsIgnoreCase(imageSearchDTO.getSearchScope().trim());
        // Dynamic pagination must use one stable candidate window. Otherwise page 2 can
        // introduce a new owner into round 1 and cause duplicates or omissions.
        long desiredCandidates = dynamicScope
                ? candidateMax
                : Math.max(100L, (long) pageNo * pageSize * 5L);
        int fetchK = (int) Math.min(candidateMax, desiredCandidates);
        long stageStartedAt = System.nanoTime();
        VectorImageSearchClient.EmbeddingSearchResult embeddingSearchResult = vectorImageSearchClient.searchEmbeddingsWithVariants(
                imageSearchDTO.getImage(),
                fetchK,
                resolveImageSearchQueryVariant(imageSearchDTO)
        );
        long vectorElapsedMs = elapsedMillis(stageStartedAt);
        List<ImageSearchEmbeddingCandidate> candidates = embeddingSearchResult.getCandidates();
        if (CollUtil.isEmpty(candidates)) {
            return toImageSearchResult(
                    new PageResult<>(new ArrayList<>(), 0L, pageNo, pageSize),
                    imageSearchDTO.getImage(),
                    embeddingSearchResult.getQueryVariants()
            );
        }

        Map<Long, Double> scoreByEmbeddingId = new HashMap<>();
        Map<Long, Integer> rankByEmbeddingId = new HashMap<>();
        int candidateRank = 0;
        for (ImageSearchEmbeddingCandidate candidate : candidates) {
            if (candidate == null || candidate.getEmbeddingId() == null || candidate.getScore() == null) {
                continue;
            }
            if (candidate.getScore() >= similarityThreshold) {
                scoreByEmbeddingId.merge(candidate.getEmbeddingId(), candidate.getScore(), Math::max);
                rankByEmbeddingId.putIfAbsent(candidate.getEmbeddingId(), candidateRank);
            }
            candidateRank++;
        }
        if (scoreByEmbeddingId.isEmpty()) {
            return toImageSearchResult(
                    new PageResult<>(new ArrayList<>(), 0L, pageNo, pageSize),
                    imageSearchDTO.getImage(),
                    embeddingSearchResult.getQueryVariants()
            );
        }

        List<Long> embeddingIds = candidates.stream()
                .filter(Objects::nonNull)
                .filter(candidate -> candidate.getEmbeddingId() != null && candidate.getScore() != null)
                .filter(candidate -> candidate.getScore() >= similarityThreshold)
                .map(ImageSearchEmbeddingCandidate::getEmbeddingId)
                .distinct()
                .collect(Collectors.toList());
        List<Long> ownerIds = new ArrayList<>(targetUserIds);
        stageStartedAt = System.nanoTime();
        List<ImageSearchFactCandidate> associations = imageSearchAssociationResolver.resolve(
                embeddingIds,
                ownerIds,
                (int) Math.min(candidateMax, desiredCandidates)
        );
        long associationElapsedMs = elapsedMillis(stageStartedAt);

        Map<Long, Double> scoreByProductId = new HashMap<>();
        Map<Long, Integer> rankByProductId = new HashMap<>();
        Map<Long, Long> matchedDocIdByProductId = new HashMap<>();
        for (ImageSearchFactCandidate association : associations) {
            if (association == null || association.getProductId() == null || association.getEmbeddingId() == null) {
                continue;
            }
            Double score = scoreByEmbeddingId.get(association.getEmbeddingId());
            if (score == null) {
                continue;
            }
            int rank = rankByEmbeddingId.getOrDefault(association.getEmbeddingId(), Integer.MAX_VALUE);
            Double previous = scoreByProductId.get(association.getProductId());
            int previousRank = rankByProductId.getOrDefault(association.getProductId(), Integer.MAX_VALUE);
            Long previousDocId = matchedDocIdByProductId.get(association.getProductId());
            boolean betterDocTie = previousDocId == null
                    || (association.getDocId() != null && association.getDocId() < previousDocId);
            if (previous == null || score > previous
                    || (Double.compare(score, previous) == 0 && (rank < previousRank
                    || (rank == previousRank && betterDocTie)))) {
                scoreByProductId.put(association.getProductId(), score);
                rankByProductId.put(association.getProductId(), rank);
                matchedDocIdByProductId.put(association.getProductId(), association.getDocId());
            }
        }
        if (scoreByProductId.isEmpty()) {
            return toImageSearchResult(
                    new PageResult<>(new ArrayList<>(), 0L, pageNo, pageSize),
                    imageSearchDTO.getImage(),
                    embeddingSearchResult.getQueryVariants()
            );
        }

        List<Long> similarProductIds = scoreByProductId.keySet().stream()
                .sorted(Comparator
                        .<Long, Double>comparing(scoreByProductId::get).reversed()
                        .thenComparing(rankByProductId::get)
                        .thenComparingLong(Long::longValue))
                .collect(Collectors.toList());

        stageStartedAt = System.nanoTime();
        // 2026-10 新增：canonical 分支同样走关键词软过滤兜底，口径与 legacy 分支完全一致
        // （带关键词过滤后若一条不剩，退回纯图搜并标记 keywordIgnored）。
        boolean hadKeyword = StringUtils.hasText(imageSearchDTO.getKeyword());
        List<Product> products = loadImageSearchProductsWithKeywordFallback(
                similarProductIds,
                targetUserIds,
                imageSearchDTO
        );
        boolean keywordIgnored = hadKeyword && !StringUtils.hasText(imageSearchDTO.getKeyword());
        long productQueryElapsedMs = elapsedMillis(stageStartedAt);
        stageStartedAt = System.nanoTime();
        Map<Long, Product> productById = products.stream()
                .collect(Collectors.toMap(Product::getId, Function.identity(), (a, b) -> a));
        List<Product> ordered = similarProductIds.stream()
                .map(productById::get)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
        if (dynamicScope) {
            ordered = ImageSearchRoundRobinSorter.order(
                    ordered,
                    targetUserIds,
                    Product::getCreateUserId
            );
        }
        // 图六：按请求的排序方式重排（与 legacy 路径同一实现；分页前生效）
        new com.example.ht.product.service.ProductVisibilityAccess(productMapper).retainReadable(ordered, imageSearchDTO.getCurrentUserId());
        ordered = applyImageSearchSort(ordered, imageSearchDTO);

        long total = ordered.size();
        int fromIndex = Math.max(0, (pageNo - 1) * pageSize);
        int toIndex = Math.min(ordered.size(), fromIndex + pageSize);
        List<Product> pageRecords = fromIndex >= ordered.size()
                ? Collections.emptyList()
                : ordered.subList(fromIndex, toIndex);
        pageRecords = hydrateImageSearchPageProducts(pageRecords, targetUserIds, imageSearchDTO);

        productPriceService.calculateDisplayPrices(pageRecords, imageSearchDTO.getCurrentUserId());

        Set<Long> sellerIds = pageRecords.stream()
                .map(Product::getCreateUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, User> userMap = sellerIds.isEmpty()
                ? Collections.emptyMap()
                : userMapper.selectBatchIds(sellerIds).stream()
                  .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a));
        Set<Long> pageDocIds = pageRecords.stream()
                .map(Product::getId)
                .map(matchedDocIdByProductId::get)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        for (Product product : pageRecords) {
            if (product.getMainImageDocId() != null) {
                pageDocIds.add(product.getMainImageDocId());
            }
            pageDocIds.addAll(parseLongList(product.getImageDocIds()));
        }
        Map<Long, String> matchedUrlByDocId = pageDocIds.isEmpty()
                ? Collections.emptyMap()
                : sysDocService.resolveAccessUrlByIds(pageDocIds);

        List<ProductSearchResultDTO> dtoList = new ArrayList<>();
        for (Product product : pageRecords) {
            ProductSearchResultDTO dto = convertToSearchResultDTO(product, false, matchedUrlByDocId);
            User seller = userMap.get(product.getCreateUserId());
            if (seller != null) {
                dto.setAvatarName(seller.getAvatarName());
                dto.setSellerNickname(seller.getNickname());
            }
            dto.setRelevanceScore(scoreByProductId.getOrDefault(product.getId(), similarityThreshold));
            Long matchedDocId = matchedDocIdByProductId.get(product.getId());
            moveMatchedImageToFront(dto, matchedDocId == null ? null : matchedUrlByDocId.get(matchedDocId));
            dtoList.add(dto);
        }
        log.info("image_search_canonical_timing vectorMs={} associationMs={} productQueryMs={} " +
                        "enrichmentMs={} totalMs={} embeddings={} associations={} products={} pageItems={} store={}",
                vectorElapsedMs,
                associationElapsedMs,
                productQueryElapsedMs,
                elapsedMillis(stageStartedAt),
                elapsedMillis(canonicalStartedAt),
                embeddingIds.size(),
                associations.size(),
                products.size(),
                dtoList.size(),
                imageSearchClientConfig.getAssociationStore());
        ProductImageSearchResultDTO canonicalResult = toImageSearchResult(
                new PageResult<>(dtoList, total, pageNo, pageSize),
                imageSearchDTO.getImage(),
                embeddingSearchResult.getQueryVariants()
        );
        // 2026-10 新增：canonical 分支同样如实回传"关键词被兜底忽略"，与 legacy 分支口径一致。
        canonicalResult.setKeywordIgnored(keywordIgnored);
        return canonicalResult;
    }

    private ProductImageSearchResultDTO emptyImageSearchResult(int pageNo, int pageSize) {
        return toImageSearchResult(
                new PageResult<>(new ArrayList<>(), 0L, pageNo, pageSize),
                null,
                Collections.emptyList()
        );
    }

    private ProductImageSearchResultDTO toImageSearchResult(
            PageResult<ProductSearchResultDTO> pageResult,
            MultipartFile image,
            List<VectorImageSearchClient.QueryVariant> variants
    ) {
        // 2026-10 说明：DTO 新增 keywordIgnored 字段（@AllArgsConstructor 参数随之变为 7 个）。
        // 这里默认传 false —— 绝大多数路径关键词都正常参与了过滤；
        // 只有"关键词把结果全滤空、已回退为纯图搜"的分支会在拿到结果后用
        // result.setKeywordIgnored(true) 显式改写（见 searchProductsByImage 与 canonical 分支）。
        return new ProductImageSearchResultDTO(
                pageResult.getItems(),
                pageResult.getNextCursor(),
                pageResult.getTotal(),
                pageResult.getPage(),
                pageResult.getSize(),
                buildImageSearchCandidates(image, variants),
                false
        );
    }

    /**
     * 向量服务里"整图"查询区域的固定 id（tu/vector-service/app/api.py 的 _query_image_variant_boxes）。
     * 该区域是默认检索本身使用的整张查询图，不作为可供用户点选的"内容候选"下发。
     */
    private static final String FULL_QUERY_VARIANT_ID = "full";

    /** 候选区域包含度阈值（百分比）：交集占较小框面积达到该值即视为重复候选。 */
    private static final int CANDIDATE_OVERLAP_PERCENT = 85;

    /**
     * 候选区域去重。
     *
     * <p>上游（tu/vector-service）在竖屏截图场景会同时给出 {@code screenshot_top_media} 与
     * {@code screenshot_top_square} 两个高度重叠的框，后者基本被前者包含；不去重就会向下游
     * 下发两张几乎一样的候选图，用户只能自己分辨，观感就是"识别得一塌糊涂"。</p>
     *
     * <p>这里用「交集 / 较小框面积」而不是 IoU：一大一小的框 IoU 可能不高（例如 0.7 左右），
     * 但包含度接近 1，用包含度判断更贴合"同一个内容块被重复提出"这一实际情形。</p>
     */
    private static boolean isDuplicateCandidate(List<int[]> acceptedBoxes, int left, int top, int right, int bottom) {
        long area = (long) (right - left) * (bottom - top);
        if (area <= 0) {
            return true;
        }
        for (int[] accepted : acceptedBoxes) {
            int overlapWidth = Math.min(right, accepted[2]) - Math.max(left, accepted[0]);
            int overlapHeight = Math.min(bottom, accepted[3]) - Math.max(top, accepted[1]);
            if (overlapWidth <= 0 || overlapHeight <= 0) {
                continue;
            }
            long overlap = (long) overlapWidth * overlapHeight;
            long acceptedArea = (long) (accepted[2] - accepted[0]) * (accepted[3] - accepted[1]);
            long smallerArea = Math.min(area, acceptedArea);
            if (smallerArea > 0 && overlap * 100L >= smallerArea * CANDIDATE_OVERLAP_PERCENT) {
                return true;
            }
        }
        return false;
    }

    private List<ImageSearchQueryCandidateDTO> buildImageSearchCandidates(
            MultipartFile image,
            List<VectorImageSearchClient.QueryVariant> variants
    ) {
        if (image == null || image.isEmpty() || CollUtil.isEmpty(variants)) {
            return Collections.emptyList();
        }
        long validVariantCount = variants.stream()
                .filter(Objects::nonNull)
                .filter(variant -> StringUtils.hasText(variant.getId()))
                .count();
        // 一个候选就是原图本身，不需要在 Java 再解码、裁剪和 Base64 编码。
        // 只有识别出多块内容时才生成候选缩略图供前端选择。
        if (validVariantCount <= 1L) {
            return Collections.emptyList();
        }
        try {
            BufferedImage source = javax.imageio.ImageIO.read(new ByteArrayInputStream(image.getBytes()));
            if (source == null || source.getWidth() < 1 || source.getHeight() < 1) {
                return Collections.emptyList();
            }
            List<ImageSearchQueryCandidateDTO> result = new ArrayList<>();
            // 已接受的候选框，用于去重（见 isDuplicateCandidate）
            List<int[]> acceptedCandidateBoxes = new ArrayList<>();
            for (VectorImageSearchClient.QueryVariant variant : variants) {
                if (variant == null || !StringUtils.hasText(variant.getId())) {
                    continue;
                }
                // 整图（id=full）是默认检索本身用的查询图，不属于"识别出的一块内容"。
                // 原先它也被一起下发成"候选图1"，于是候选条里混着一张整张截图，
                // 配合按序号命名的标签，观感就是甲方反馈的"截图识别一塌糊涂"。
                if (FULL_QUERY_VARIANT_ID.equalsIgnoreCase(variant.getId())) {
                    continue;
                }
                int left = Math.max(0, Math.min(source.getWidth() - 1, variant.getLeft()));
                int top = Math.max(0, Math.min(source.getHeight() - 1, variant.getTop()));
                int right = Math.max(left + 1, Math.min(source.getWidth(), variant.getRight()));
                int bottom = Math.max(top + 1, Math.min(source.getHeight(), variant.getBottom()));
                // 上游在竖屏截图场景会同时给出高度重叠的两个框（top_media 与 top_square），
                // 不去重就会下发两张几乎一样的候选图，用户只能靠自己分辨。
                if (isDuplicateCandidate(acceptedCandidateBoxes, left, top, right, bottom)) {
                    continue;
                }
                String imageUrl = toImageDataUrl(source.getSubimage(left, top, right - left, bottom - top));
                if (StringUtils.hasText(imageUrl)) {
                    acceptedCandidateBoxes.add(new int[]{left, top, right, bottom});
                    result.add(new ImageSearchQueryCandidateDTO(
                            variant.getId(),
                            "候选图" + (result.size() + 1),
                            imageUrl
                    ));
                }
            }
            return result;
        } catch (Exception e) {
            log.warn("生成搜图候选缩略图失败: {}", e.getClass().getSimpleName());
            return Collections.emptyList();
        }
    }

    private String resolveImageSearchQueryVariant(ProductImageSearchDTO imageSearchDTO) {
        if (imageSearchDTO == null) {
            return null;
        }
        if (StringUtils.hasText(imageSearchDTO.getCandidateId())) {
            return imageSearchDTO.getCandidateId();
        }
        return imageSearchDTO.getQueryVariant();
    }

    private String toImageDataUrl(BufferedImage image) {
        if (image == null || image.getWidth() < 1 || image.getHeight() < 1) {
            return "";
        }
        int maxEdge = 480;
        double scale = Math.min(1D, maxEdge / (double) Math.max(image.getWidth(), image.getHeight()));
        int width = Math.max(1, (int) Math.round(image.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(image.getHeight() * scale));
        BufferedImage output = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = output.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(image, 0, 0, width, height, null);
        } finally {
            graphics.dispose();
        }
        try (ByteArrayOutputStream stream = new ByteArrayOutputStream()) {
            if (!javax.imageio.ImageIO.write(output, "jpg", stream)) {
                return "";
            }
            return "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(stream.toByteArray());
        } catch (Exception e) {
            return "";
        }
    }

    /**
     * 转换Product为ProductSearchResultDTO
     */
    private void moveMatchedImageToFront(ProductSearchResultDTO dto, String matchedImageUrl) {
        if (dto == null || !StringUtils.hasText(matchedImageUrl)) {
            return;
        }
        List<String> images = dto.getImageList() == null ? new ArrayList<>() : new ArrayList<>(dto.getImageList());
        int matchedIndex = -1;
        for (int i = 0; i < images.size(); i++) {
            if (isSameImageUrl(images.get(i), matchedImageUrl)) {
                matchedIndex = i;
                break;
            }
        }
        String firstImage = matchedImageUrl;
        if (matchedIndex >= 0) {
            firstImage = images.remove(matchedIndex);
        }
        List<String> reordered = new ArrayList<>();
        reordered.add(firstImage);
        for (String image : images) {
            if (!isSameImageUrl(image, firstImage)) {
                reordered.add(image);
            }
        }
        dto.setImageList(reordered);
        dto.setMainImage(firstImage);
    }

    private boolean isSameImageUrl(String left, String right) {
        if (!StringUtils.hasText(left) || !StringUtils.hasText(right)) {
            return false;
        }
        String a = normalizeImageUrlForCompare(left);
        String b = normalizeImageUrlForCompare(right);
        return a.equals(b) || a.endsWith(b) || b.endsWith(a);
    }

    private String normalizeImageUrlForCompare(String value) {
        String v = value == null ? "" : value.trim();
        int queryIndex = v.indexOf('?');
        if (queryIndex >= 0) {
            v = v.substring(0, queryIndex);
        }
        int hashIndex = v.indexOf('#');
        if (hashIndex >= 0) {
            v = v.substring(0, hashIndex);
        }
        int schemeIndex = v.indexOf("://");
        if (schemeIndex >= 0) {
            int pathIndex = v.indexOf('/', schemeIndex + 3);
            if (pathIndex >= 0) {
                v = v.substring(pathIndex);
            }
        }
        return v;
    }

    /**
     * 判断 imageList(JSON) 是否会导致 convertToSearchResultDTO 走 imageDocIds 兜底解析。
     * 判定条件必须与该转换方法内 “dto.getImageList() == null || dto.getImageList().isEmpty()”
     * 完全一致：JSON 为空、解析结果为空数组、或解析抛异常（此时 DTO 的 imageList 仍为 null）都要兜底。
     * 只在确实需要时才把 imageDocIds 放进批量查询集合，避免多解析用不到的 doc。
     */
    private boolean needsImageDocUrlFallback(String imageListJson) {
        if (!StringUtils.hasText(imageListJson)) {
            return true;
        }
        try {
            List<String> imageList = JSONUtil.toList(imageListJson, String.class);
            return imageList == null || imageList.isEmpty();
        } catch (Exception e) {
            return true;
        }
    }

    private ProductSearchResultDTO convertToSearchResultDTO(Product product) {
        return convertToSearchResultDTO(product, true);
    }

    private ProductSearchResultDTO convertToSearchResultDTO(Product product, boolean querySeller) {
        return convertToSearchResultDTO(product, querySeller, null);
    }

    private ProductSearchResultDTO convertToSearchResultDTO(
            Product product,
            boolean querySeller,
            Map<Long, String> preloadedDocUrls
    ) {
        ProductSearchResultDTO dto = new ProductSearchResultDTO();

        // 复制基本属性
        BeanUtils.copyProperties(product, dto);

        // 格式化时间
        if (product.getCreateTime() != null) {
            dto.setCreateTime(product.getCreateTime().format(FORMATTER));
        }
        if (product.getUpdateTime() != null) {
            dto.setUpdateTime(product.getUpdateTime().format(FORMATTER));
        }

        // 处理图片列表
        if (StringUtils.hasText(product.getImageList())) {
            try {
                List<String> imageList = JSONUtil.toList(product.getImageList(), String.class);
                dto.setImageList(imageList);
                // 设置首图
                if (!imageList.isEmpty() && !SingleTransferMediaPolicy.isReferenceTransfer(product)) {
                    dto.setMainImage(imageList.get(0));
                }
            } catch (Exception e) {
                log.warn("解析商品图片列表失败, productId: {}", product.getId(), e);
            }
        }

        if (dto.getImageList() == null || dto.getImageList().isEmpty()) {
            List<Long> docIds = parseLongList(product.getImageDocIds());
            List<String> urls;
            if (preloadedDocUrls == null) {
                urls = resolveDocIdListToUrls(docIds);
            } else {
                urls = docIds.stream()
                        .map(preloadedDocUrls::get)
                        .filter(StringUtils::hasText)
                        .collect(Collectors.toList());
            }
            dto.setImageList(urls);
            if (!urls.isEmpty() && !SingleTransferMediaPolicy.isReferenceTransfer(product)) {
                dto.setMainImage(urls.get(0));
            }
        }

        if (product.getMainImageDocId() != null && !SingleTransferMediaPolicy.isReferenceTransfer(product)) {
            String url = preloadedDocUrls == null
                    ? sysDocService.resolveAccessUrl(sysDocService.getById(product.getMainImageDocId()))
                    : preloadedDocUrls.get(product.getMainImageDocId());
            if (StringUtils.hasText(url)) {
                dto.setMainImage(url);
            }
        }

        // 处理分类列表
        if (StringUtils.hasText(product.getCategoryList())) {
            try {
                List<String> categoryList = JSONUtil.toList(product.getCategoryList(), String.class);
                dto.setCategoryList(categoryList);
            } catch (Exception e) {
                log.warn("解析商品分类列表失败, productId: {}", product.getId(), e);
            }
        }

        // 设置卖家信息
        dto.setSellerId(product.getCreateUserId());
        if (querySeller && product.getCreateUserId() != null) {
            try {
                User user = userMapper.selectById(product.getCreateUserId());
                if (user != null) {
                    dto.setSellerNickname(user.getNickname());
                }
            } catch (Exception e) {
                log.warn("获取卖家信息失败, userId: {}", product.getCreateUserId(), e);
            }
        }

        // 设置默认相关性评分
        dto.setRelevanceScore(1.0);

        return dto;
    }

    @Override
    public boolean checkProductAvailability(Long productId, Integer quantity) {
        // 获取商品信息
        Product product = productMapper.selectById(productId);
        if (product == null || product.getStatus() != 1) {
            log.warn("商品{}不存在或已下架", productId);
            return false;
        }

        // 检查库存
        if (product.getInventory() < quantity) {
            log.warn("商品{}库存不足，需要{}，实际{}", productId, quantity, product.getInventory());
            return false;
        }

        return true;
    }

    @Override
    public ProductInfoDTO getProductInfo(Long productId) {
        Product product = productMapper.selectById(productId);
        if (product == null) {
            log.warn("商品{}不存在", productId);
            return null;
        }

        ProductInfoDTO dto = new ProductInfoDTO();
        BeanUtils.copyProperties(product, dto);
        return dto;
    }

    @Override
    public ProductSpecRequest getProductSpecInfo(Long productId, String productSpec) {
        // 查询商品规格
        ProductSpec spec = productSpecMapper.selectByProductIdAndSpec(productId, productSpec);
        if (spec == null) {
            log.warn("商品{}规格{}不存在", productId, productSpec);
            return null;
        }

        ProductSpecRequest dto = new ProductSpecRequest();
        BeanUtils.copyProperties(spec, dto);
        return dto;
    }

    @Override
    public List<ProductInfoDTO> batchGetProductInfo(List<Long> productIds) {
        List<Product> products = productMapper.selectBatchIds(productIds);

        return products.stream().map(product -> {
            ProductInfoDTO dto = new ProductInfoDTO();
            BeanUtils.copyProperties(product, dto);
            return dto;
        }).collect(Collectors.toList());
    }

    @Override
    public BigDecimal getProductRealTimePrice(Long productId, Integer quantity) {
        // 获取商品基本信息
        ProductInfoDTO productInfo = getProductInfo(productId);
        if (productInfo == null) {
            log.warn("商品{}不存在", productId);
            return BigDecimal.ZERO;
        }

        // 获取促销信息
        ProductPromotionInfoDTO promotionInfo = getProductPromotionInfo(productId);
        BigDecimal price = productInfo.getPrice();

        // 如果有有效促销，计算促销价格
        if (promotionInfo != null && promotionInfo.getValid()) {
            switch (promotionInfo.getPromotionType()) {
                case 1: // 折扣
                    price = price.multiply(promotionInfo.getDiscount());
                    break;
                case 2: // 满减
                    BigDecimal total = price.multiply(BigDecimal.valueOf(quantity));
                    if (total.compareTo(promotionInfo.getConditionAmount()) >= 0) {
                        price = price.subtract(promotionInfo.getReductionAmount()
                                .divide(BigDecimal.valueOf(quantity), 2, RoundingMode.HALF_UP)); // 使用 RoundingMode.HALF_UP
                    }
                    break;
                case 3: // 限时优惠
                    price = promotionInfo.getDiscount();
                    break;
            }
        }

        return price;
    }

    @Override
    public boolean isProductOnPromotion(Long productId) {
        ProductPromotionInfoDTO promotionInfo = getProductPromotionInfo(productId);
        return promotionInfo != null && promotionInfo.getValid();
    }

    @Override
    public ProductPromotionInfoDTO getProductPromotionInfo(Long productId) {
        // 调用促销服务获取商品促销信息
//        return promotionService.getProductPromotionInfo(productId);
        return null;
    }

    /**
     * 收藏/取消收藏商品
     * ✅ 新增实现: 使用 ProductCollectionService 切换收藏状态
     *
     * @param userId 用户ID
     * @param productId 商品ID
     * @return 是否成功
     * @author ysg
     * @since 2025-12-13
     */
    @Override
    @Transactional
    public boolean toggleCollect(Long userId, Long productId) {
        try {
            log.info("收藏操作 - 用户ID: {}, 商品ID: {}", userId, productId);

            // 检查商品是否存在
            Product product = productMapper.selectById(productId);
            if (product == null) {
                log.warn("商品不存在 - 商品ID: {}", productId);
                throw new BusinessException(ErrorCode.PRODUCT_NOT_FOUND, "商品不存在");
            }

            // 查询是否已收藏
            LambdaQueryWrapper<com.example.ht.entity.ProductCollection> queryWrapper =
                    new LambdaQueryWrapper<>();
            queryWrapper.eq(com.example.ht.entity.ProductCollection::getUserId, userId)
                    .eq(com.example.ht.entity.ProductCollection::getProductId, productId);

            com.example.ht.entity.ProductCollection existingCollection =
                    productCollectionMapper.selectOne(queryWrapper);

            if (existingCollection != null) {
                // 已收藏，执行取消收藏
                int deleted = productCollectionMapper.delete(queryWrapper);
                log.info("取消收藏成功 - 用户ID: {}, 商品ID: {}, 删除记录数: {}", userId, productId, deleted);
                return deleted > 0;
            } else {
                // 未收藏，执行添加收藏
                com.example.ht.entity.ProductCollection newCollection =
                        new com.example.ht.entity.ProductCollection();
                newCollection.setUserId(userId);
                newCollection.setProductId(productId);
                newCollection.setCreateTime(LocalDateTime.now());

                int inserted = productCollectionMapper.insert(newCollection);
                log.info("添加收藏成功 - 用户ID: {}, 商品ID: {}, 插入记录数: {}", userId, productId, inserted);
                return inserted > 0;
            }

        } catch (BusinessException e) {
            log.error("收藏操作业务异常 - 用户ID: {}, 商品ID: {}, 错误: {}", userId, productId, e.getMessage());
            throw e;
        } catch (Exception e) {
            log.error("收藏操作失败 - 用户ID: {}, 商品ID: {}", userId, productId, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "收藏操作失败: " + e.getMessage());
        }
    }

    /**
     * 批量删除商品
     */
    @Override
    @Caching(
            evict = {
                    @CacheEvict(value = "userStatistics", key = "#userId"),
                    @CacheEvict(value = "userDynamicStats", key = "#userId")
            }
    )
    public java.util.Map<String, Object> batchDeleteProducts(List<Long> productIds, Long userId) {
        log.info("[批量删除商品] 开始执行 - 用户ID: {}, 商品数量: {}", userId, productIds.size());

        Map<String, Object> result = new HashMap<>();
        int successCount = 0;
        int failedCount = 0;
        List<Long> failedIds = new ArrayList<>();

        int batchSize = BATCH_SIZE_DEFAULT;
        LocalDateTime updateTime = LocalDateTime.now();

        // 按 batchSize 批量执行一次数据库操作
        for (int i = 0; i < productIds.size(); i += batchSize) {
            List<Long> batchIds = productIds.subList(i, Math.min(i + batchSize, productIds.size()));
            try {
                this.batchDeleteProductsSingleRun(batchIds, userId, updateTime);
                successCount += batchIds.size();
            } catch (Exception e) {
                failedCount += batchIds.size();
                failedIds.addAll(batchIds);
                log.error("[批量删除商品] 批量更新失败 - 用户ID: {}, 错误: {}, ID列表: {}", userId, e.getMessage(), batchIds);
            }
        }

        result.put("successCount", successCount);
        result.put("failedCount", failedCount);
        result.put("failedIds", failedIds);

        log.info("[批量删除商品] 执行完成 - 用户ID: {}, 成功: {}, 失败: {}", userId, successCount, failedCount);
        return result;
    }

    /**
     * 批量删除商品
     * 单批次
     * 最多传入 5000条id
     */
    @Transactional(rollbackFor = Exception.class)
    @Caching(
            evict = {
                    @CacheEvict(value = "userStatistics", key = "#userId"),
                    @CacheEvict(value = "userDynamicStats", key = "#userId")
            }
    )
    public void batchDeleteProductsSingleRun (List<Long> productIds, Long userId, LocalDateTime updateTime) {
        List<Product> beforeProducts = productMapper.selectBatchIds(productIds);
        int successCount = productMapper.batchUpdateDeletedByIdsAndCreateUserId(productIds, userId, 1, updateTime);

        // 更新记录小于参数时 回滚数据
        if (successCount < productIds.size()) {
            log.error("[批量删除商品] 单批更新失败 - 用户ID: {}, 更新数量: {}, ID列表: {}", userId, successCount, productIds);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "批量删除商品失败");
        }

        // 批量更新商品资源索引 sys_product_doc_index
        productDocIndexService.batchUpdateStatusByProductIds(productIds, 2, updateTime);
        // 批量删除商品来源用户映射（供应商追溯数据源）
        batchDeleteSourceUserMapping(productIds);
        List<Long> changedIds = beforeProducts.stream()
                .filter(product -> product != null && product.getCreateUserId().equals(userId))
                .map(Product::getId)
                .collect(Collectors.toList());
        long onSaleCount = beforeProducts.stream()
                .filter(product -> product != null && product.getCreateUserId().equals(userId))
                .filter(product -> Integer.valueOf(1).equals(product.getStatus()))
                .count();
        publishShopStatBatchChange(userId, changedIds, -changedIds.size(), -onSaleCount, false);

        evictShopProductListCache(userId);
        // MySQL 逻辑删除成功后立即清理 ES；Canal 保留为异步兜底。
        deleteProductsFromEsAfterCommit(productIds);
    }

    /**
     * 同步商品来源用户映射（供应商追溯数据源 sys_product_source_user）
     * 请求显式携带来源用户ID则新增/更新映射；未携带则不动（保留既有映射，避免误清转存来源）。
     * 失败仅记录 WARN，不影响商品主流程
     */
    private void syncSourceUserMapping(Product product, String sourceUserId) {
        if (product == null || product.getId() == null || sourceUserId == null) {
            return;
        }
        try {
            ProductSourceUser existing = productSourceUserMapper.selectOne(
                    new LambdaQueryWrapper<ProductSourceUser>()
                            .eq(ProductSourceUser::getProductId, product.getId()));
            if (existing == null) {
                ProductSourceUser mapping = new ProductSourceUser();
                mapping.setProductId(product.getId());
                mapping.setUserId(product.getCreateUserId());
                mapping.setSourceUserId(sourceUserId);
                productSourceUserMapper.insert(mapping);
            } else {
                existing.setUserId(product.getCreateUserId());
                existing.setSourceUserId(sourceUserId);
                productSourceUserMapper.updateById(existing);
            }
            log.debug("同步商品来源用户映射成功: productId={}, userId={}, sourceUserId={}",
                    product.getId(), product.getCreateUserId(), sourceUserId);
        } catch (Exception e) {
            log.warn("同步商品来源用户映射失败: productId={}, sourceUserId={}",
                    product.getId(), sourceUserId, e);
        }
    }

    /**
     * 删除商品来源用户映射（供应商追溯数据源）
     * 失败仅记录 WARN，不影响商品删除主流程
     */
    private void deleteSourceUserMapping(Long productId) {
        if (productId == null) {
            return;
        }
        try {
            productSourceUserMapper.deleteByProductId(productId);
        } catch (Exception e) {
            log.warn("删除商品来源用户映射失败: productId={}", productId, e);
        }
    }

    /**
     * 批量删除商品来源用户映射（供应商追溯数据源）
     * 失败仅记录 WARN，不影响批量删除主流程
     */
    private void batchDeleteSourceUserMapping(List<Long> productIds) {
        if (CollUtil.isEmpty(productIds)) {
            return;
        }
        try {
            productSourceUserMapper.delete(
                    new LambdaQueryWrapper<ProductSourceUser>()
                            .in(ProductSourceUser::getProductId, productIds));
        } catch (Exception e) {
            log.warn("批量删除商品来源用户映射失败: productIds={}", productIds, e);
        }
    }

    /**
     * 批量发布商品
     * ✅ 新增方法: 批量发布多个商品（设置status=1）
     *
     * @param productIds 商品ID列表
     * @param userId 用户ID
     * @return 批量操作结果（成功数量、失败数量、失败的ID列表）
     * @author ysg - 资深架构师
     * @since 2025-12-15
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public java.util.Map<String, Object> batchPublishProducts(List<Long> productIds, Long userId) {
        log.info("[批量发布商品] 开始执行 - 用户ID: {}, 商品数量: {}, 商品IDs: {}",
                userId, productIds.size(), productIds);

        // 初始化结果
        java.util.Map<String, Object> result = new java.util.HashMap<>();
        int successCount = 0;
        int failedCount = 0;
        List<Long> failedIds = new ArrayList<>();
        List<Long> statsPublishedIds = new ArrayList<>();

        // 逐个发布商品
        for (Long productId : productIds) {
            try {
                // 1. 查询商品
                Product product = productMapper.selectById(productId);
                if (product == null) {
                    log.warn("[批量发布商品] 商品不存在 - 商品ID: {}", productId);
                    failedCount++;
                    failedIds.add(productId);
                    continue;
                }

                // 2. 权限验证：只能发布自己的商品
                if (!product.getCreateUserId().equals(userId)) {
                    log.warn("[批量发布商品] 无权限发布 - 用户ID: {}, 商品ID: {}, 商品所有者: {}",
                            userId, productId, product.getCreateUserId());
                    failedCount++;
                    failedIds.add(productId);
                    continue;
                }

                // 3. 检查商品是否已删除
                if (product.getDeleted() == 1) {
                    log.warn("[批量发布商品] 商品已删除 - 商品ID: {}", productId);
                    failedCount++;
                    failedIds.add(productId);
                    continue;
                }

                // 4. 执行发布（设置status=1）
                boolean wasPublished = Integer.valueOf(1).equals(product.getStatus());
                product.setStatus(1);
                product.setUpdateTime(LocalDateTime.now());
                int updateResult = productMapper.updateById(product);

                if (updateResult > 0) {
                    log.info("[批量发布商品] 发布成功 - 商品ID: {}", productId);
                    successCount++;
                    productDocIndexService.updateStatusByProductId(productId, 1);
                    if (!wasPublished) {
                        statsPublishedIds.add(productId);
                    }
                } else {
                    log.warn("[批量发布商品] 发布失败 - 商品ID: {}", productId);
                    failedCount++;
                    failedIds.add(productId);
                }

            } catch (Exception e) {
                log.error("[批量发布商品] 发布异常 - 商品ID: {}, 错误: {}", productId, e.getMessage(), e);
                failedCount++;
                failedIds.add(productId);
            }
        }

        // 构建返回结果
        result.put("successCount", successCount);
        result.put("failedCount", failedCount);
        result.put("failedIds", failedIds);
        publishShopStatBatchChange(userId, statsPublishedIds,
                0L, statsPublishedIds.size(), true);

        log.info("[批量发布商品] 执行完成 - 用户ID: {}, 成功: {}, 失败: {}, 失败IDs: {}",
                userId, successCount, failedCount, failedIds);

        return result;
    }

    @Override
    public java.util.Map<String, Object> batchUpdateCategory(List<Long> productIds, List<Map<String, Object>> categoryList, Long userId) {
        log.info("[批量更新分类] 开始 - 用户ID: {}, 商品数量: {}", userId, productIds.size());

        // 初始化结果
        java.util.Map<String, Object> result = new java.util.HashMap<>();
        int successCount = 0;
        int failedCount = 0;
        List<Long> failedIds = new ArrayList<>();

        // 准备分类JSON
        String categoryJson = "[]";
        if (categoryList != null && !categoryList.isEmpty()) {
            try {
                // 格式化分类数据
                List<Map<String, Object>> formattedCategories = new ArrayList<>();
                for (Map<String, Object> category : categoryList) {
                    Map<String, Object> formattedCategory = new HashMap<>();

                    // 处理ID
                    Object idObj = category.get("id") != null ? category.get("id") : category.get("categoryId");
                    if (idObj == null) continue;

                    try {
                        formattedCategory.put("id", Long.valueOf(idObj.toString()));
                    } catch (NumberFormatException e) {
                        continue;
                    }

                    // 处理名称
                    Object nameObj = category.get("categoryName") != null ?
                            category.get("categoryName") : category.get("name");
                    formattedCategory.put("categoryName", nameObj != null ? nameObj.toString() : "未命名");

                    formattedCategories.add(formattedCategory);
                }

                if (!formattedCategories.isEmpty()) {
                    categoryJson = JSONUtil.toJsonStr(formattedCategories);
                }
            } catch (Exception e) {
                log.error("[批量更新分类] 分类数据格式化失败", e);
                return result;
            }
        }

        int batchSize = BATCH_SIZE_DEFAULT;
        LocalDateTime updateTime = LocalDateTime.now();

        // 按 batchSize 批量执行一次数据库操作
        for (int i = 0; i < productIds.size(); i += batchSize) {
            List<Long> batchIds = productIds.subList(i, Math.min(i + batchSize, productIds.size()));
            try {
                this.batchUpdateCategorySingleRun(batchIds, categoryJson, userId, updateTime);
                successCount += batchIds.size();
            } catch (Exception e) {
                failedCount += batchIds.size();
                failedIds.addAll(batchIds);
                log.error("[批量更新分类] 批量更新失败 - 用户ID: {}, 错误: {}, ID列表: {}", userId, e.getMessage(), batchIds);
            }
        }

        // 构建结果
        result.put("successCount", successCount);
        result.put("failedCount", failedCount);
        result.put("failedIds", failedIds);

        log.info("[批量更新分类] 完成 - 成功: {}, 失败: {}", successCount, failedCount);
        return result;
    }

    /**
     * 批量更新分类
     * 单批次
     * 最多传入 5000条id
     *
     * @param productIds
     * @param categoryListJson
     * @param userId
     * @param updateTime
     */
    @Transactional(rollbackFor = Exception.class)
    public void batchUpdateCategorySingleRun(
            List<Long> productIds,
            String categoryListJson,
            Long userId,
            LocalDateTime updateTime
    ) {
        List<Product> beforeProducts = productMapper.selectBatchIds(productIds);
        int successCount = productMapper.batchUpdateCategoryListByIdsAndCreateUserId(productIds, categoryListJson, userId, updateTime);

        // 更新记录小于参数时 回滚数据
        if (successCount < productIds.size()) {
            log.error("[批量更新分类] 单批更新失败 - 用户ID: {}, 更新数量: {}, ID列表: {}", userId, successCount, productIds);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "批量更新分类失败");
        }
        List<Long> activeIds = beforeProducts.stream()
                .filter(product -> product != null && userId.equals(product.getCreateUserId()))
                .filter(product -> Integer.valueOf(1).equals(product.getStatus()))
                .map(Product::getId)
                .collect(Collectors.toList());
        publishShopStatBatchChange(userId, activeIds, 0L, 0L, true);

        // 批量改分类后显式同步 ES，避免 ES 仍按旧分类索引导致按分类筛选漏商品。
        // ES 同步失败只记 warn 日志，不回滚数据库事务。
        syncProductsToEsQuietly(activeIds);
    }

    /**
     * 将商品列表同步到 ES（如批量改分类后刷新分类索引）。
     * ES 同步失败只记 warn 日志，不影响数据库事务。
     */
    private void syncProductsToEsQuietly(List<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return;
        }
        try {
            List<Product> products = productMapper.selectBatchIds(productIds);
            if (products == null || products.isEmpty()) {
                return;
            }
            productEsService.syncProducts(products);
            log.info("[批量更新分类] ES同步完成, 数量: {}", products.size());
        } catch (Exception e) {
            log.warn("[批量更新分类] ES同步失败(不影响数据库事务): ids={}, error={}", productIds, e.getMessage(), e);
        }
    }

    /**
     * 批量下架商品
     * ✅ 新增方法: 批量下架多个商品（设置status=2）
     */
    @Override
    public java.util.Map<String, Object> batchUnpublishProducts(List<Long> productIds, Long userId) {
        log.info("[批量下架商品] 开始执行 - 用户ID: {}, 商品数量: {}, 商品IDs: {}",
                userId, productIds.size(), productIds);

        // 初始化结果
        java.util.Map<String, Object> result = new java.util.HashMap<>();
        int successCount = 0;
        int failedCount = 0;
        List<Long> failedIds = new ArrayList<>();

        int batchSize = BATCH_SIZE_DEFAULT;
        LocalDateTime updateTime = LocalDateTime.now();

        // 按 batchSize 批量执行一次数据库操作
        for (int i = 0; i < productIds.size(); i += batchSize) {
            List<Long> batchIds = productIds.subList(i, Math.min(i + batchSize, productIds.size()));
            try {
                this.batchUnpublishProductsSingleRun(batchIds, userId, updateTime);
                successCount += batchIds.size();
            } catch (Exception e) {
                failedCount += batchIds.size();
                failedIds.addAll(batchIds);
                log.error("[批量下架商品] 批量更新失败 - 用户ID: {}, 错误: {}, ID列表: {}", userId, e.getMessage(), batchIds);
            }
        }

        // 构建返回结果
        result.put("successCount", successCount);
        result.put("failedCount", failedCount);
        result.put("failedIds", failedIds);

        log.info("[批量下架商品] 执行完成 - 用户ID: {}, 成功: {}, 失败: {}, 失败IDs: {}",
                userId, successCount, failedCount, failedIds);

        return result;
    }

    /**
     * 批量下架商品
     * 单批次
     */
    @Transactional(rollbackFor = Exception.class)
    public void batchUnpublishProductsSingleRun(List<Long> productIds, Long userId, LocalDateTime updateTime) {
        List<Product> beforeProducts = productMapper.selectBatchIds(productIds);
        int successCount = productMapper.batchUnpublishByIdsAndCreateUserId(productIds, userId, 2, updateTime);

        // 更新记录小于参数时 回滚数据
        if (successCount < productIds.size()) {
            log.error("[批量下架商品] 单批更新失败 - 用户ID: {}, 更新数量: {}, ID列表: {}", userId, successCount, productIds);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "批量下架商品失败");
        }

        for (Long productId : productIds) {
            productDocIndexService.updateStatusByProductId(productId, 2);
        }
        List<Long> changedIds = beforeProducts.stream()
                .filter(product -> product != null && product.getCreateUserId().equals(userId))
                .filter(product -> Integer.valueOf(1).equals(product.getStatus()))
                .map(Product::getId)
                .collect(Collectors.toList());
        publishShopStatBatchChange(userId, changedIds, 0L, -changedIds.size(), false);
    }

    /**
     * 批量设置商品可见性
     * ✅ 新增方法: 批量设置多个商品的可见性
     */
    @Override
    public java.util.Map<String, Object> batchSetViewer(List<Long> productIds, String viewer, Long userId) {
        log.info("[批量设置可见性] 开始执行 - 用户ID: {}, 商品数量: {}, viewer: {}",
                userId, productIds.size(), viewer);

        // 初始化结果
        java.util.Map<String, Object> result = new java.util.HashMap<>();
        int successCount = 0;
        int failedCount = 0;
        List<Long> failedIds = new ArrayList<>();

        // 验证viewer值（0: 所有人可见, 1: 仅自己可见）
        String validatedViewer = com.example.ht.product.util.ProductVisibility.normalize(viewer);
        if ("2".equals(validatedViewer)) throw new BusinessException(400, "指定用户可见请在商品编辑中选择用户");
        if ("所有人可见".equals(viewer)) {
            validatedViewer = "0";
        } else if ("仅自己可见".equals(viewer)) {
            validatedViewer = "1";
        }

        int batchSize = BATCH_SIZE_DEFAULT;
        LocalDateTime updateTime = LocalDateTime.now();

        // 按 batchSize 批量执行一次数据库操作
        for (int i = 0; i < productIds.size(); i += batchSize) {
            List<Long> batchIds = productIds.subList(i, Math.min(i + batchSize, productIds.size()));
            try {
                this.batchSetViewerSingleRun(batchIds, validatedViewer, userId, updateTime);
                successCount += batchIds.size();
            } catch (Exception e) {
                failedCount += batchIds.size();
                failedIds.addAll(batchIds);
                log.error("[批量删除商品] 批量更新失败 - 用户ID: {}, 错误: {}, ID列表: {}", userId, e.getMessage(), batchIds);
            }
        }

        // 构建返回结果
        result.put("successCount", successCount);
        result.put("failedCount", failedCount);
        result.put("failedIds", failedIds);

        log.info("[批量设置可见性] 执行完成 - 用户ID: {}, 成功: {}, 失败: {}, 失败IDs: {}",
                userId, successCount, failedCount, failedIds);

        return result;
    }

    /**
     * 批量设置商品可见性
     * ✅ 新增方法: 批量设置多个商品的可见性
     */
    @Transactional(rollbackFor = Exception.class)
    public void batchSetViewerSingleRun(List<Long> productIds, String viewer, Long userId, LocalDateTime updateTime) {
        List<Product> beforeProducts = productMapper.selectBatchIds(productIds);
        int successCount = productMapper.batchUpdateViewerByIdsAndCreateUserId(productIds, viewer, userId, updateTime);
        for (Product item : beforeProducts) {
            if (item != null && userId.equals(item.getCreateUserId())) {
                productMapper.deleteProductViewers(item.getId());
                syncProductToEsAfterCommit(item.getId());
            }
        }
        evictShopProductListCache(userId);

        // 更新记录小于参数时 回滚数据
        if (successCount < productIds.size()) {
            log.error("[批量设置可见性] 单批更新失败 - 用户ID: {}, 更新数量: {}, ID列表: {}", userId, successCount, productIds);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "批量设置可见性失败");
        }
        List<Long> activeIds = beforeProducts.stream()
                .filter(product -> product != null && userId.equals(product.getCreateUserId()))
                .filter(product -> Integer.valueOf(1).equals(product.getStatus()))
                .map(Product::getId)
                .collect(Collectors.toList());
        publishShopStatBatchChange(userId, activeIds, 0L, 0L, true);
    }


    private String getUserOpenid(Long userId) {
        try {
            if (userId == null) return null;
            User user = userMapper.selectById(userId);
            return user != null ? user.getOpenid() : null;
        } catch (Exception e) {
            log.warn("获取用户openid失败, userId={}", userId);
            return null;
        }
    }

    // 1. 重命名自定义方法（避免冲突）
    private boolean executeBatchUpdate(List<Product> products) {
        if (products == null || products.isEmpty()) {
            return false;
        }

        try {
            // 分批更新，每批100条
            int batchSize = 100;
            for (int i = 0; i < products.size(); i += batchSize) {
                int end = Math.min(i + batchSize, products.size());
                List<Product> batch = products.subList(i, end);

                // ✅ 正确调用父类方法
                boolean success = super.updateBatchById(batch, batchSize);
                if (!success) {
                    return false;
                }
            }
            return true;
        } catch (Exception e) {
            log.error("[批量更新] 批量更新异常", e);
            return false;
        }
    }

    /**
     * 检查并重置自动更新配置
     * 如果检测到 auto_update_config 相关字段有变化，则将变化的字段设置为 false
     */
    private void checkAndResetAutoUpdateConfig(Product existingProduct, Product product) {
        try {
            String existingConfigJson = existingProduct.getAutoUpdateConfig();

            // 如果原始配置为空，创建一个默认配置对象
            Product.AutoUpdateConfig existingConfig;
            if (StrUtil.isBlank(existingConfigJson)) {
                existingConfig = new Product.AutoUpdateConfig();
            } else {
                existingConfig = JSONUtil.toBean(existingConfigJson, Product.AutoUpdateConfig.class);
                if (existingConfig == null) {
                    existingConfig = new Product.AutoUpdateConfig();
                }
            }

            // 检查商品名称 - 仅当原始配置不为 false 且值有变化时，才设置为 false
            if (!Boolean.FALSE.equals(existingConfig.getName()) &&
                    !strEquals(existingProduct.getName(), product.getName())) {
                existingConfig.setName(false);
            }

            // 检查价格 - 仅当原始配置不为 false 且值有变化时，才设置为 false
            if (!Boolean.FALSE.equals(existingConfig.getPrice()) &&
                    (!strEquals(existingProduct.getPrice(), product.getPrice()) ||
                            !strEquals(existingProduct.getPrice1(), product.getPrice1()) ||
                            !strEquals(existingProduct.getPrice2(), product.getPrice2()) ||
                            !strEquals(existingProduct.getPrice3(), product.getPrice3()) ||
                            !strEquals(existingProduct.getPrice4(), product.getPrice4()))
            ) {
                existingConfig.setPrice(false);
            }

            // 检查重量 - 仅当原始配置不为 false 且值有变化时，才设置为 false
            if (!Boolean.FALSE.equals(existingConfig.getWeight()) &&
                    !bigDecimalEquals(existingProduct.getWeight(), product.getWeight())) {
                existingConfig.setWeight(false);
            }

            // 检查条形码 - 仅当原始配置不为 false 且值有变化时，才设置为 false
            if (!Boolean.FALSE.equals(existingConfig.getBarcode()) &&
                    !strEquals(existingProduct.getBarcode(), product.getBarcode())) {
                existingConfig.setBarcode(false);
            }

            // 检查规格列表 - 仅当原始配置不为 false 且值有变化时，才设置为 false
            if (!Boolean.FALSE.equals(existingConfig.getSpecList()) &&
                    !strEquals(existingProduct.getSpecList(), product.getSpecList())) {
                existingConfig.setSpecList(false);
            }

            // 检查图片列表 - 仅当原始配置不为 false 且值有变化时，才设置为 false
            if (!Boolean.FALSE.equals(existingConfig.getImageList()) &&
                    !strEquals(existingProduct.getImageDocIds(), product.getImageDocIds())
            ) {
                existingConfig.setImageList(false);
            }

            // 检查库存 - 仅当原始配置不为 false 且值有变化时，才设置为 false
            if (!Boolean.FALSE.equals(existingConfig.getInventory()) &&
                    !Objects.equals(existingProduct.getInventory(), product.getInventory())) {
                existingConfig.setInventory(false);
            }

            // 检查详情列表 - 仅当原始配置不为 false 且值有变化时，才设置为 false
            if (!Boolean.FALSE.equals(existingConfig.getDetailList()) &&
                    !strEquals(existingProduct.getDetailDocIds(), product.getDetailDocIds())
            ) {
                existingConfig.setDetailList(false);
            }

            // 检查商品描述 - 仅当原始配置不为 false 且值有变化时，才设置为 false
            if (!Boolean.FALSE.equals(existingConfig.getDescription()) &&
                    !strEquals(existingProduct.getDescription(), product.getDescription())) {
                existingConfig.setDescription(false);
            }

            // 检查货号 - 仅当原始配置不为 false 且值有变化时，才设置为 false
            if (!Boolean.FALSE.equals(existingConfig.getProductCode()) &&
                    !strEquals(existingProduct.getProductCode(), product.getProductCode())) {
                existingConfig.setProductCode(false);
            }

            // 检查分类列表 - 仅当原始配置不为 false 且值有变化时，才设置为 false
            if (!Boolean.FALSE.equals(existingConfig.getCategoryList()) &&
                    !strEquals(existingProduct.getCategoryList(), product.getCategoryList())) {
                existingConfig.setCategoryList(false);
            }

            // 更新商品的 autoUpdateConfig
            product.setAutoUpdateConfig(JSONUtil.toJsonStr(existingConfig));
        } catch (Exception e) {
            log.error("检查自动更新配置失败 - 商品ID: {}", product.getId(), e);
            // 发生异常时不中断更新流程
        }
    }

    /**
     * 比较两个字符串是否相等
     * 对于空字符串 和 null 进行模糊处理
     *
     * @param str1
     * @param str2
     * @return
     */
    private boolean strEquals(String str1, String str2) {
        if (StrUtil.isBlank(str1) && StrUtil.isBlank(str2)) {
            return true;
        }
        return StrUtil.equals(str1, str2);
    }

    /**
     * 比较两个字符串是否相等
     * 对于空字符串 和 null 进行模糊处理
     *
     * @param b1
     * @param b2
     * @return
     */
    private boolean bigDecimalEquals(BigDecimal b1, BigDecimal b2) {

        if (b1 == null || b1.compareTo(BigDecimal.ZERO) == 0) {
            b1 = BigDecimal.ZERO;
        }
        if (b2 == null || b2.compareTo(BigDecimal.ZERO) == 0) {
            b2 = BigDecimal.ZERO;
        }

        return b1.compareTo(b2) == 0;
    }

    @Override
    public ProductPageResult productListIndexAll(Integer page, Integer size, Long userId, Boolean lite) {

        // 1. 从数据库获取商品（按价格排序），使用 Page 对象进行分页
        Page<Product> pageParam = new Page<>(page, size);

        // 查询关注id列表
        LambdaQueryWrapper<UserFollow> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.
                select(UserFollow::getFollowingId).
                eq(UserFollow::getFollowerId, userId).
                eq(UserFollow::getStatus, 1);
        List<UserFollow> followingUsers = userFollowMapper.selectList(queryWrapper);

        if (followingUsers.isEmpty()) {
            return new ProductPageResult(
                    page,
                    size,
                    0L,
                    new ArrayList<>()
            );
        }

        List<Long> followingUserIds = followingUsers.stream().map(UserFollow::getFollowingId).collect(Collectors.toList());

        pageParam.setSearchCount(false);

        List<String> productIds = productMapper.selectProductIdsByCreateUserIdList(pageParam, followingUserIds);
        if (productIds.isEmpty()) {
            return new ProductPageResult(
                    page,
                    size,
                    0L,
                    new ArrayList<>()
            );
        }

        List<Product> products = productMapper.selectProductsByIds(productIds);

        attachSpecStocksFromProductSpecOrInventory(products);

        boolean liteMode = Boolean.TRUE.equals(lite);
        if (!liteMode) {
            // 3. 为每个商品计算显示价
            productPriceService.calculateDisplayPrices(products, userId);

            // 4. 如果有其他业务逻辑
            enrichCategoriesForProducts(products, userId);
        }

        String baseDomain = getCachedBaseDomain();

        applyDocImagesToProducts(products, baseDomain);
        if (!liteMode) {
            enrichVipIconUrls(products, baseDomain);
            enrichAgentIconUrls(products);
        }

        return new ProductPageResult(
                page,
                size,
                0L,
                products
        );
    }

    @Override
    public List<Product> batchGetProductsByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return new ArrayList<>();
        }
        List<Product> products = productMapper.selectBatchIds(ids);
        applyDocImagesToProducts(products, getCachedBaseDomain());
        return products;
    }

    /** 本人商品专用增强绕开逻辑删除及 HTTP 可读过滤，不查询用户隐私、ES 或写入数据。 */
    @Override
    public List<Map<String, Object>> enhanceCleanupProducts(List<Product> products, Long currentUserId) {
        if (currentUserId == null) {
            throw new BusinessException(401, "未登录");
        }
        if (products == null || products.isEmpty()) {
            return Collections.emptyList();
        }
        if (products.stream().anyMatch(p -> p == null || !currentUserId.equals(p.getCreateUserId()))) {
            throw new BusinessException(403, "只能查看本人商品");
        }

        List<Long> productIds = products.stream().map(Product::getId).collect(Collectors.toList());
        Map<Long, List<ProductSpec>> specs = productSpecMapper.selectByProductIds(productIds).stream()
                .collect(Collectors.groupingBy(ProductSpec::getProductId));
        Set<Long> docIds = new HashSet<>();
        Set<Long> categoryIds = new HashSet<>();
        for (Product product : products) {
            if (product.getMainImageDocId() != null && !hasStoredTransferMain(product)) {
                docIds.add(product.getMainImageDocId());
            }
            if (!hasStoredTransferImages(product, false)) {
                parseNullableDocIds(product.getImageDocIds()).stream()
                        .filter(id -> id != null && id > 0).forEach(docIds::add);
            }
            collectCategoryIdsFromJson(product.getCategoryList(), categoryIds);
        }
        Map<Long, String> docUrls = docIds.isEmpty() ? Collections.emptyMap()
                : sysDocService.resolveAccessUrlByIds(docIds, getCachedBaseDomain());
        Map<Long, String> categoryNames = new HashMap<>();
        if (!categoryIds.isEmpty()) {
            for (Map<String, Object> category : productCategoryMapper.selectByIds(new ArrayList<>(categoryIds))) {
                categoryNames.put(((Number) category.get("id")).longValue(), (String) category.get("category_name"));
            }
        }
        for (Product product : products) {
            // 已删除商品可能没有规格行，保留原规格投影；有规格时复用店铺库存汇总逻辑。
            if (specs.containsKey(product.getId())) {
                populateSpecs(product, specs.get(product.getId()));
            }
            populateCategories(product, categoryNames);
            // 引用转存保留原 URL/可空 ID；普通商品按有效文档恢复，删除的共享文档不能由旧 URL 复活。
            if (product.getMainImageDocId() != null && !hasStoredTransferMain(product)) {
                product.setMainImage(docUrls.get(product.getMainImageDocId()));
            }
            boolean hasImageDocIds = parseNullableDocIds(product.getImageDocIds()).stream()
                    .anyMatch(id -> id != null && id > 0);
            if (!hasStoredTransferImages(product, false) && hasImageDocIds) {
                List<String> images = mapDocIdsToUrls(product.getImageDocIds(), docUrls);
                product.setImageList(JSONUtil.toJsonStr(images));
                if (!StringUtils.hasText(product.getMainImage()) && !images.isEmpty()) {
                    product.setMainImage(images.get(0));
                }
            }
            // 无有效文档 ID 的外部搬家商品保留原媒体；展示集合始终不读取或裁剪 cleanupDocs。
        }
        // 同一店主的 40 个商品共用一次用户标签查询，避免逐商品计算详情价导致 N+1 慢查询。
        productPriceService.calculateDetailPrices(products, currentUserId);
        enrichShareTime(products, currentUserId);
        applyListThumbnailUrls(products, SHOP_LIST_THUMBNAIL_WIDTH);

        // 固定字段白名单避免直接序列化 Product；品牌沿用店铺以 name 表达的语义。
        List<String> fields = Arrays.asList("id", "createUserId", "name", "description", "createTime", "updateTime",
                "isPinned", "status", "deleted", "mainImage", "mainImageDocId", "imageList", "imageDocIds",
                "mainImageThumbnail", "imageListThumbnail", "price", "price1", "price2", "price3", "price4",
                "priceType", "price1Type", "price2Type", "price3Type", "price4Type", "priceVisible", "price1Visible",
                "price2Visible", "price3Visible", "price4Visible", "priceRangeType", "priceRule", "showPriceRange",
                "displayPrice", "displayPriceLabel", "specList", "specDetailList", "inventory", "categoryList",
                "categoryId", "categoryNames", "sourceList", "barcode", "productCode", "weight", "remark", "remarkType",
                "remarkVisible", "deliveryMethod", "fixedPrice", "shareTime");
        List<Map<String, Object>> result = new ArrayList<>();
        for (Product product : products) {
            org.springframework.beans.BeanWrapper bean = new org.springframework.beans.BeanWrapperImpl(product);
            Map<String, Object> display = new LinkedHashMap<>();
            for (String field : fields) {
                display.put(field, bean.getPropertyValue(field));
            }
            display.put("brand", product.getName());
            result.add(display);
        }
        return result;
    }

    @Override
    public boolean shareProduct(Long userId, Long productId) {
        return shareProduct(userId, productId, null);
    }

    @Override
    public boolean shareProduct(Long userId, Long productId, String shareTarget) {
        // 1. 校验商品存在
        Product product = productMapper.selectById(productId);
        if (product == null || product.getDeleted() != null && product.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "商品不存在");
        }

        // 2. 写入分享记录（同一用户同一商品只保留最新时间）
        productShareRecordMapper.insertOrUpdate(userId, productId);
        // 3. 追加分享埋点（share_log）：统计“分享人数/分享次数/朋友圈分享/微信分享”的真实数据源
        //    注意：埋点内部已 try/catch，失败不影响分享主流程
        productShareLogService.recordProductShare(userId, productId, shareTarget);
        log.info("[商品分享] userId={}, productId={}", userId, productId);

        return true;
    }
}
