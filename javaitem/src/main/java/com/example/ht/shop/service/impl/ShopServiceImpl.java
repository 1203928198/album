package com.example.ht.shop.service.impl;

import cn.hutool.json.JSONUtil;
import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
// 生成商品 Short Link 时需要校验商品存在性并抛出可读业务错误（本次需求新增）
import com.example.ht.common.ErrorCode;
import com.example.ht.exception.BusinessException;
import com.example.ht.doc.entity.SysDoc;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.product.entity.Product;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.service.ImageThumbnailService;
import com.example.ht.shop.dto.ShopBackgroundResource;
import com.example.ht.shop.dto.ShopHeaderDTO;
import com.example.ht.shop.dto.ShopHomeDTO;
// 批量短链结果（批量分享「链接分享 / 文案带链接」按商品逐条返回，见 generateShortLinks）
import com.example.ht.shop.dto.ShopShortLinkItemDTO;
import com.example.ht.shop.entity.ShopDecorate;
import com.example.ht.shop.entity.ShopDomainOperationLog;
import com.example.ht.shop.entity.ShopInfo;
import com.example.ht.shop.entity.ShopLinkHistory;
import com.example.ht.shop.mapper.ShopDecorateMapper;
import com.example.ht.shop.mapper.ShopDomainOperationLogMapper;
import com.example.ht.shop.mapper.ShopLinkHistoryMapper;
import com.example.ht.shop.mapper.ShopInfoMapper;
import com.example.ht.shop.service.CustomDomainAuditService;
import com.example.ht.shop.service.ShopLinkDefaultConfigService;
import com.example.ht.shop.service.ShopLinkDomainConfigService;
import com.example.ht.shop.service.ShopLinkIconResolver;
import com.example.ht.shop.service.ShopDomainDeployTaskService;
import com.example.ht.shop.service.ShopService;
import com.example.ht.shopstat.dto.ShopStatDTO;
import com.example.ht.shopstat.service.ShopStatService;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.example.ht.shop.service.ShopLinkValidationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ShopServiceImpl implements ShopService {
    private final ShopInfoMapper shopInfoMapper;
    private final ShopDecorateMapper shopDecorateMapper;
    private final ShopLinkHistoryMapper shopLinkHistoryMapper;
    private final ShopDomainOperationLogMapper shopDomainOperationLogMapper;
    private final ProductMapper productMapper;
    private final com.example.ht.shop.mapper.ShopRecommendProductMapper recommendMapper;
    private final ShopLinkValidationService linkValidationService;
    private final SysDocService sysDocService;
    private final com.example.ht.shop.service.WxQrCodeService wxQrCodeService;
    private final UserMapper userMapper;
    private final CustomDomainAuditService customDomainAuditService;
    private final ShopLinkDomainConfigService shopLinkDomainConfigService;
    private final ShopDomainDeployTaskService shopDomainDeployTaskService;
    private final ImageThumbnailService imageThumbnailService;
    private final ShopStatService shopStatService;
    private final com.example.ht.shop.cache.ShopHomeSwrCacheService shopHomeSwrCacheService;
    private final ShopLinkDefaultConfigService shopLinkDefaultConfigService;
    private final ShopLinkIconResolver shopLinkIconResolver;

    @Value("${file.upload.path:./uploads}")
    private String uploadPath;

    @Value("${shop.background.fallback-base-url:}")
    private String shopBackgroundFallbackBaseUrl;

    /** 店铺商品排序取值：created=按发布时间 / updated=按更新时间（与前端店铺页排序弹窗的两个选项一致） */
    private static final String PRODUCT_SORT_CREATED = "created";
    private static final String PRODUCT_SORT_UPDATED = "updated";

    /**
     * {@code shop_info.custom_domain_deploy_reason} 的列宽上限（varchar(1000)，
     * 严格模式下超长会直接抛 "Data too long"）。
     *
     * <p>【2026-10-31 自查补漏】商家解绑域名的分支要在该字段里拼接"上次部署失败原因"
     * （避免把部署器给出的 openssl 失败原因冲掉），因此需要按列宽做截断；
     * 与 {@code ShopDomainDeployTaskServiceImpl.DEPLOY_REASON_MAX_LEN} 保持同一口径。</p>
     */
    private static final int DEPLOY_REASON_MAX_LEN = 1000;


    @Override
    public ShopHomeDTO homeByLink(String link, Long currentUserId) {
        if (link == null || link.trim().isEmpty()) {
            // link 异常时直接构建（不缓存，避免 key 冲突）
            return buildHomeByLink(link, currentUserId);
        }
        String cacheKey = "home:" + link.trim().toLowerCase() + ":" + currentUserId;
        return shopHomeSwrCacheService.get(cacheKey, ShopHomeDTO.class,
                () -> buildHomeByLink(link, currentUserId));
    }

    /**
     * 店铺首页实际构建逻辑（SWR 缓存的 loader：未命中或后台刷新时调用）。
     */
    private ShopHomeDTO buildHomeByLink(String link, Long currentUserId) {
        long startTime = System.currentTimeMillis();
        String normalizedLink = link == null ? null : link.trim().toLowerCase();

        long t0 = System.currentTimeMillis();
        ShopInfo s = shopInfoMapper.selectByLink(normalizedLink);
        log.debug("[homeByLink] selectByLink耗时: {}ms", System.currentTimeMillis() - t0);

        if (s == null) {
            t0 = System.currentTimeMillis();
            s = shopLinkHistoryMapper.selectShopByHistoryLink(normalizedLink);
            log.debug("[homeByLink] selectShopByHistoryLink耗时: {}ms", System.currentTimeMillis() - t0);
        }

        ShopHomeDTO result = buildHomeDTO(s, currentUserId);
        log.info("[homeByLink] 总耗时: {}ms, link={}, found={}", System.currentTimeMillis() - startTime, normalizedLink, s != null);
        return result;
    }

    @Override
    public ShopHeaderDTO headerByUserId(Long userId) {
        if (userId == null) {
            return null;
        }
        ShopInfo shop = shopInfoMapper.selectOne(new QueryWrapper<ShopInfo>()
                .eq("user_id", userId)
                .last("limit 1"));
        return buildHeaderDTO(shop);
    }

    @Override
    public ShopHeaderDTO headerByLink(String link) {
        String normalizedLink = link == null ? null : link.trim().toLowerCase();
        if (normalizedLink == null || normalizedLink.isEmpty()) {
            return null;
        }
        ShopInfo shop = shopInfoMapper.selectByLink(normalizedLink);
        if (shop == null) {
            shop = shopLinkHistoryMapper.selectShopByHistoryLink(normalizedLink);
        }
        return buildHeaderDTO(shop);
    }

    @Override
    public ShopBackgroundResource backgroundByUserId(Long userId) {
        if (userId == null) {
            return null;
        }
        ShopInfo shop = shopInfoMapper.selectOne(new QueryWrapper<ShopInfo>()
                .eq("user_id", userId)
                .last("limit 1"));
        return buildBackgroundResource(shop);
    }

    @Override
    public ShopBackgroundResource backgroundByLink(String link) {
        String normalizedLink = link == null ? null : link.trim().toLowerCase();
        if (normalizedLink == null || normalizedLink.isEmpty()) {
            return null;
        }
        ShopInfo shop = shopInfoMapper.selectByLink(normalizedLink);
        if (shop == null) {
            shop = shopLinkHistoryMapper.selectShopByHistoryLink(normalizedLink);
        }
        return buildBackgroundResource(shop);
    }

    @Override
    public String generateShortLink(Long userId) {
        return generateShortLink(userId, null);
    }

    /**
     * 生成 Short Link（支持指定商品）。
     *
     * <p>需求：「修复小程序商品链接跳转聚合页」。改动前本方法把 pageUrl 写死成店铺页
     * `subpages/user/user?userId=x`，前端又在此之上拼了一串写死的小程序名称，
     * 导致每个商品复制出来都是同一条链接、点开只进聚合页。</p>
     *
     * <p>改动后：productId 有值时把 pageUrl 指向该商品详情页，由微信官方
     * genwxashortlink 返回真实短链（微信按 accessToken 识别小程序，无需名称）。</p>
     *
     * <p>归属口径：分享的落点应是被分享商品的**店主**店铺，而不是分享发起人。
     * 因此 pageUrl 里的 userId 优先取商品的 createUserId；商品上取不到时才回落到
     * 当前登录用户。这样店主分享自己的商品、或任何人分享别人的商品都能正确落店。</p>
     *
     * <p>边界：商品不存在/已删除时禁止生成（否则会得到一条指向不存在商品的短链），
     * 由调用方转成可读错误提示。</p>
     *
     * @param userId    当前登录用户ID（分享发起人），不能为空
     * @param productId 商品ID；为空则生成店铺链接（保持原行为）
     * @return Short Link
     */
    @Override
    public String generateShortLink(Long userId, Long productId) {
        if (userId == null) {
            throw new IllegalArgumentException("用户ID不能为空");
        }

        // 未指定商品：保持原有店铺链接行为，老调用方（ShareModal 复制链接）不受影响
        if (productId == null) {
            String title = "这家店超火你也来看看\uD83D\uDC49";
            String pageUrl = "subpages/user/user?userId=" + userId;
            return wxQrCodeService.generateShortLink(pageUrl, title);
        }

        Product product = productMapper.selectById(productId);
        if (product == null || (product.getDeleted() != null && product.getDeleted() == 1)) {
            throw new BusinessException(ErrorCode.PRODUCT_NOT_FOUND);
        }

        // 落点店主：优先商品创建人，取不到才回落到分享发起人
        Long shopOwnerId = product.getCreateUserId() != null ? product.getCreateUserId() : userId;
        String rawTitle = StringUtils.hasText(product.getName())
                ? product.getName()
                : (StringUtils.hasText(product.getDescription()) ? product.getDescription() : "商品详情");
        // 微信短链的 page_title 会展示在链接文案里，去掉换行并截断，避免标题过长被截得难看
        String title = rawTitle.replaceAll("[\\r\\n]+", " ").trim();
        if (title.length() > 20) {
            title = title.substring(0, 20);
        }

        String pageUrl = "subpages/shop/productDetail/productDetail?id=" + productId
                + "&userId=" + shopOwnerId
                + "&from=share";
        log.info("生成商品Short Link, userId={}, productId={}, shopOwnerId={}, pageUrl={}",
                userId, productId, shopOwnerId, pageUrl);
        return wxQrCodeService.generateShortLink(pageUrl, title);
    }

    /** 批量生成短链的单批上限：与批量分享页"一次最多勾选 60 个商品"对齐，防止被刷 */
    private static final int SHORT_LINK_BATCH_MAX = 60;

    /**
     * 批量生成短链的并发线程数。
     *
     * <p>取值理由：微信 {@code genwxashortlink} 单条冷启动约 200~800ms（命中 Redis 缓存则 ~0ms）。
     * 4 并发既能把 60 条冷启动的最坏耗时从 ~40s 压到 ~10s，又不至于把微信侧的调用频率打满；
     * 命中缓存时线程几乎无开销。必要时可通过系统属性调整，故不写死到代码逻辑里，
     * 但为避免引入额外配置项，这里按常量处理。</p>
     */
    private static final int SHORT_LINK_BATCH_THREADS = 4;

    /**
     * 单条任务的最长等待时间（秒）：超时只影响该条（视为失败），不拖死整批。
     */
    private static final long SHORT_LINK_TASK_TIMEOUT_SECONDS = 30L;

    /**
     * 批量生成商品 Short Link。
     *
     * <p>【2026-10-31 新增｜需求「修复小程序商品链接跳转聚合页；完善分享好友、朋友圈、微信收藏、
     * 复制链接能力」·批量分享路径】</p>
     *
     * <p><b>改动前的问题</b>：批量分享的「链接分享」只复制一串店铺个性后缀（如 {@code uv4f782y}），
     * 用户在微信里粘贴出来打不开任何页面；「文案带链接」勾选也早已失效（没有拼任何链接）。
     * 这次把链接口径统一到"逐商品短链"，落点是该商品的详情页，而不是店铺聚合页。</p>
     *
     * <p><b>实现要点</b>：</p>
     * <ol>
     *   <li><b>入参清洗</b>：去 null、去重、截断到 {@link #SHORT_LINK_BATCH_MAX}，保持前端提交顺序；</li>
     *   <li><b>并发生成</b>：固定线程池跑 {@link #generateShortLink(Long, Long)}，
     *       复用该方法里"商品归属店主 + 商品存在性校验 + pageUrl 拼接"的既有口径，
     *       保证批量与单条生成的链接<b>完全同构</b>（同一个商品在两条路径下短链落点一致）；</li>
     *   <li><b>单条失败隔离</b>：每条任务自己 try/catch，失败只写 {@code error} 不抛，
     *       避免"一个商品已删除导致整批链接都拿不到"；</li>
     *   <li><b>不引入事务</b>：本方法只是读商品 + 调微信接口，无写库操作，
     *       因此并发执行不会产生事务/连接绑定问题（MyBatis Mapper 本身线程安全）。</li>
     * </ol>
     *
     * <p><b>为什么不用 @Transactional</b>：一旦加上事务，线程池里的任务会跑在事务连接之外，
     * 反而容易出现"连接未持有"的隐蔽问题；这里无写操作，不需要事务。</p>
     *
     * @param userId     当前登录用户ID（分享发起人），不能为空
     * @param productIds 商品ID列表，可为空（返回空列表）
     * @return 与清洗后入参顺序一致的逐条结果；失败的条目保留在列表里，link 为空
     */
    @Override
    public List<ShopShortLinkItemDTO> generateShortLinks(Long userId, List<Long> productIds) {
        if (userId == null) {
            throw new IllegalArgumentException("用户ID不能为空");
        }
        // 1) 入参清洗：去 null → 去重（同一商品重复勾选只生成一次）→ 截断上限
        List<Long> ids = productIds == null
                ? Collections.emptyList()
                : productIds.stream()
                    .filter(Objects::nonNull)
                    .distinct()
                    .limit(SHORT_LINK_BATCH_MAX)
                    .collect(Collectors.toList());
        if (ids.isEmpty()) {
            return Collections.emptyList();
        }

        log.info("批量生成商品Short Link, userId={}, 条数={}", userId, ids.size());
        long startAt = System.currentTimeMillis();

        List<ShopShortLinkItemDTO> results = new ArrayList<>(ids.size());
        ExecutorService pool = Executors.newFixedThreadPool(Math.min(SHORT_LINK_BATCH_THREADS, ids.size()));
        try {
            List<Future<ShopShortLinkItemDTO>> futures = new ArrayList<>(ids.size());
            for (Long productId : ids) {
                futures.add(pool.submit(() -> {
                    ShopShortLinkItemDTO item = new ShopShortLinkItemDTO();
                    item.setProductId(productId);
                    try {
                        item.setLink(generateShortLink(userId, productId));
                    } catch (Exception e) {
                        // 单条失败只记录，不让整批失败：商品已删除 / 微信接口超时都会走到这里
                        item.setError(e.getMessage());
                        log.warn("批量生成Short Link单条失败, userId={}, productId={}, msg={}",
                                userId, productId, e.getMessage());
                    }
                    return item;
                }));
            }
            // 2) 按提交顺序收集结果，保证返回顺序与前端勾选顺序一致（前端按 productId 取链接，顺序其实不敏感，
            //    但固定顺序便于日志排查与后续可能的"按顺序逐条分享"）
            int index = 0;
            for (Future<ShopShortLinkItemDTO> future : futures) {
                Long productId = ids.get(index++);
                try {
                    results.add(future.get(SHORT_LINK_TASK_TIMEOUT_SECONDS, TimeUnit.SECONDS));
                } catch (Exception e) {
                    // 任务异常/超时：同样降级为"该条失败"，不能让整批 500
                    log.warn("批量生成Short Link任务读取失败(已降级), userId={}, productId={}", userId, productId, e);
                    ShopShortLinkItemDTO item = new ShopShortLinkItemDTO();
                    item.setProductId(productId);
                    item.setError("生成超时");
                    results.add(item);
                }
            }
        } finally {
            pool.shutdown();
        }

        long success = results.stream().filter(i -> StringUtils.hasText(i.getLink())).count();
        log.info("批量生成商品Short Link完成, userId={}, 成功={}/{}, 耗时={}ms",
                userId, success, results.size(), System.currentTimeMillis() - startAt);
        return results;
    }

    @Override
    public ShopHomeDTO homeMine(Long currentUserId) {
        if (currentUserId == null) return null;
        String cacheKey = "mine:" + currentUserId;
        return shopHomeSwrCacheService.get(cacheKey, ShopHomeDTO.class,
                () -> buildHomeMine(currentUserId));
    }

    /**
     * “我的店铺”实际构建逻辑（SWR 缓存的 loader：未命中或后台刷新时调用）。
     */
    private ShopHomeDTO buildHomeMine(Long currentUserId) {
        // 查询用户的店铺
        ShopInfo s = shopInfoMapper.selectOne(new QueryWrapper<ShopInfo>()
                .eq("user_id", currentUserId).last("limit 1"));

        // 如果店铺不存在，自动创建
        if (s == null) {
            s = createDefaultShop(currentUserId);
        }

        return buildHomeDTO(s, currentUserId);
    }

    /**
     * 为用户创建默认店铺
     */
    private ShopInfo createDefaultShop(Long userId) {
        // 查询用户信息
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new IllegalArgumentException("用户不存在");
        }

        ShopInfo shop = new ShopInfo();
        shop.setUserId(userId);
        shop.setShopName(user.getNickname() != null ?
                user.getNickname() + "的店铺" : "我的店铺");
        shop.setShopLogo(user.getAvatarUrl());
        shop.setShopStatus(1); // 营业中
        shop.setIsVerified(0);

        // 生成随机店铺链接
        String randomLink = generateRandomShopLink();
        shop.setShopLink(randomLink);

        // 设置默认主题
        shop.setTheme("default");

        shopInfoMapper.insert(shop);

        log.info("为用户创建默认店铺成功：userId={}, shopId={}, shopLink={}",
                userId, shop.getId(), randomLink);

        // 新商家异步初始化 ES 统计文档（需求1：不靠用户访问生成，由异步任务初始化）
        try {
            shopStatService.initShopStatForNewShop(userId, shop.getId());
        } catch (Exception e) {
            log.warn("新商家 ES 统计初始化调用失败，userId={}, shopId={}", userId, shop.getId(), e);
        }

        return shop;
    }

    private ShopHomeDTO buildHomeDTO(ShopInfo s, Long currentUserId) {
        if (s == null) return null;

        long buildStart = System.currentTimeMillis();
        long t0;

        boolean isOwner = currentUserId != null && currentUserId.equals(s.getUserId());
        ShopHomeDTO dto = new ShopHomeDTO();
        dto.setShopId(s.getId());
        dto.setShopName(s.getShopName());

        t0 = System.currentTimeMillis();
        if (s.getShopLogoDocId() != null) {
            dto.setShopLogo(sysDocService.resolveAccessUrl(sysDocService.getById(s.getShopLogoDocId())));
        } else {
            dto.setShopLogo(s.getShopLogo());
        }
        log.debug("[buildHomeDTO] shopLogo耗时: {}ms", System.currentTimeMillis() - t0);

        dto.setShopDesc(s.getShopDesc());
        dto.setStatus(s.getShopStatus());
        dto.setTheme(s.getTheme());
        // 商品排序：店铺页列表按此排序，店主与访客共用同一份配置
        dto.setProductSort(s.getProductSort());

        t0 = System.currentTimeMillis();
        if (s.getShopQrCodeDocId() != null) {
            dto.setShopQrCode(sysDocService.resolveAccessUrl(sysDocService.getById(s.getShopQrCodeDocId())));
        } else {
            dto.setShopQrCode(s.getShopQrCode());
        }
        log.debug("[buildHomeDTO] shopQrCode耗时: {}ms", System.currentTimeMillis() - t0);

        dto.setShopLink(s.getShopLink());

        t0 = System.currentTimeMillis();
        ShopLinkHistory linkMeta = shopLinkHistoryMapper.selectByShopLink(s.getShopLink());
        // 需求11：这里返回的是"生效值"——商家自己填了就取商家的，商家为空（null/空串）回退管理端默认值，
        // 默认值也没配则为 null。默认值只在此处回退，不写回 shop_link_history（库里始终存商家原值）。
        ShopLinkDefaultConfigService.ShopLinkDefaults linkDefaults = shopLinkDefaultConfigService.getDefaults();
        String merchantLinkTitle = linkMeta == null ? null : linkMeta.getLinkTitle();
        String merchantLinkIcon = linkMeta == null ? null : linkMeta.getLinkIcon();
        String merchantLinkKeywords = linkMeta == null ? null : linkMeta.getLinkKeywords();
        String merchantLinkDescription = linkMeta == null ? null : linkMeta.getLinkDescription();
        dto.setLinkTitle(linkDefaults.effectiveTitle(merchantLinkTitle));
        dto.setLinkIcon(shopLinkIconResolver.resolve(linkDefaults.effectiveIcon(merchantLinkIcon)));
        dto.setLinkKeywords(linkDefaults.effectiveKeywords(merchantLinkKeywords));
        dto.setLinkDescription(linkDefaults.effectiveDescription(merchantLinkDescription));
        log.debug("[buildHomeDTO] shopLinkHistory耗时: {}ms", System.currentTimeMillis() - t0);

        t0 = System.currentTimeMillis();
        ResolvedBanner resolvedBanner = resolvePreferredBanner(s);
        dto.setBanner(resolvedBanner.urls);
        dto.setBannerDocIds(resolvedBanner.docIds);
        log.debug("[buildHomeDTO] resolvePreferredBanner耗时: {}ms", System.currentTimeMillis() - t0);

        t0 = System.currentTimeMillis();
        dto.setProductsTopN(getRecommendProducts(s.getUserId()));
        log.debug("[buildHomeDTO] getRecommendProducts耗时: {}ms", System.currentTimeMillis() - t0);

        if (isOwner) {
            dto.setCanManage(true);
            dto.setAllowUpdate(true);
            dto.setAllowToggleStatus(true);
        }

        // 设置相册可见性信息（用于店铺访问拦截）
        t0 = System.currentTimeMillis();
        try {
            User shopOwner = userMapper.selectById(s.getUserId());
            if (shopOwner != null) {
                Integer visibility = shopOwner.getAlbumVisibility();
                dto.setAlbumVisibility(visibility != null ? visibility : 0);
                boolean hasPassword = shopOwner.getAlbumPassword() != null && !shopOwner.getAlbumPassword().isEmpty();
                dto.setNeedPassword(!isOwner && visibility != null && visibility == 1 && hasPassword);
            }
        } catch (Exception e) {
            log.warn("获取相册可见性失败，userId: {}", s.getUserId(), e);
            dto.setAlbumVisibility(0);
            dto.setNeedPassword(false);
        }
        log.debug("[buildHomeDTO] albumVisibility耗时: {}ms", System.currentTimeMillis() - t0);

        t0 = System.currentTimeMillis();
        fillShopStats(dto, s.getUserId());
        log.debug("[buildHomeDTO] fillShopStats耗时: {}ms", System.currentTimeMillis() - t0);

        log.info("[buildHomeDTO] 总耗时: {}ms, shopId={}", System.currentTimeMillis() - buildStart, s.getId());
        return dto;
    }

    private ShopHeaderDTO buildHeaderDTO(ShopInfo shop) {
        if (shop == null) {
            return null;
        }
        ShopHeaderDTO dto = new ShopHeaderDTO();
        dto.setShopId(shop.getId());
        dto.setOwnerUserId(shop.getUserId());
        dto.setShopName(shop.getShopName());
        dto.setShopDesc(shop.getShopDesc());
        dto.setShopLink(shop.getShopLink());
        dto.setTheme(shop.getTheme());

        if (shop.getShopLogoDocId() != null) {
            dto.setShopLogo(sysDocService.resolveAccessUrl(sysDocService.getById(shop.getShopLogoDocId())));
        } else {
            dto.setShopLogo(shop.getShopLogo());
        }

        User owner = userMapper.selectById(shop.getUserId());
        if (owner != null) {
            dto.setOwnerNickname(owner.getNickname());
            if (owner.getAvatarDocId() != null) {
                dto.setOwnerAvatar(sysDocService.resolveAccessUrl(sysDocService.getById(owner.getAvatarDocId())));
            } else {
                dto.setOwnerAvatar(owner.getAvatarUrl());
            }
        }

        ResolvedBanner banner = resolvePreferredBanner(shop);
        if (!banner.urls.isEmpty()) {
            String backgroundUrl = banner.urls.get(0);
            dto.setBackgroundUrl(backgroundUrl);
            // 【2026-10-29 修复｜店铺门头背景空白】
            // 原来这里下发的是 /api/files/thumb/720/images/... 缩略图地址，但图片服务
            // （本地 isc-imgserver 假 CDN、线上宝塔静态站点）只映射了 /api/files/images/，
            // 没有 /thumb/ 路由 → 该地址必然 404，门头背景一片空白。
            // 现直接给原图地址（客户端本来就会缓存），需要压缩时由图片服务/CDN 自行处理。
            dto.setBackgroundThumbnailUrl(backgroundUrl);
        }
        if (!banner.docIds.isEmpty()) {
            dto.setBackgroundDocId(banner.docIds.get(0));
        }
        return dto;
    }

    /**
     * 新装修表是当前唯一主数据源；旧 banner_json 仅用于兼容尚未迁移的店铺。
     */
    private ResolvedBanner resolvePreferredBanner(ShopInfo shop) {
        if (shop == null || shop.getUserId() == null) {
            return ResolvedBanner.empty();
        }

        long startTime = System.currentTimeMillis();
        try {
            long t0 = System.currentTimeMillis();
            ShopDecorate decorate = shopDecorateMapper.selectOne(new QueryWrapper<ShopDecorate>()
                    .eq("shop_id", shop.getUserId())
                    .last("limit 1"));
            log.debug("[resolvePreferredBanner] selectOne ShopDecorate耗时: {}ms", System.currentTimeMillis() - t0);

            if (decorate != null && decorate.getSignBoard() != null
                    && !decorate.getSignBoard().trim().isEmpty()) {
                t0 = System.currentTimeMillis();
                cn.hutool.json.JSONObject signBoard = JSONUtil.parseObj(decorate.getSignBoard());
                Long docId = signBoard.getLong("bgDocId");
                String url = null;
                if (docId != null) {
                    url = sysDocService.resolveAccessUrl(sysDocService.getById(docId));
                }
                if (url == null || url.trim().isEmpty()) {
                    url = signBoard.getStr("bgFilePath");
                }
                log.debug("[resolvePreferredBanner] 装修banner解析耗时: {}ms", System.currentTimeMillis() - t0);

                if (url != null && !url.trim().isEmpty()) {
                    List<Long> docIds = docId == null
                            ? Collections.<Long>emptyList()
                            : Collections.singletonList(docId);
                    return new ResolvedBanner(
                            Collections.singletonList(url.trim()),
                            docIds);
                }
            }
        } catch (Exception e) {
            log.warn("读取店铺装修背景失败，回退旧Banner: userId={}", shop.getUserId(), e);
        }

        long t0 = System.currentTimeMillis();
        ResolvedBanner legacy = resolveLegacyBanner(shop.getBannerJson());
        log.debug("[resolvePreferredBanner] resolveLegacyBanner耗时: {}ms", System.currentTimeMillis() - t0);
        log.debug("[resolvePreferredBanner] 总耗时: {}ms, userId={}", System.currentTimeMillis() - startTime, shop.getUserId());

        return legacy;
    }

    private ShopBackgroundResource buildBackgroundResource(ShopInfo shop) {
        if (shop == null) {
            return null;
        }

        ResolvedBanner banner = resolvePreferredBanner(shop);
        String sourceUrl = banner.urls.isEmpty() ? null : banner.urls.get(0);
        Long docId = banner.docIds.isEmpty() ? null : banner.docIds.get(0);
        SysDoc doc = docId == null ? null : sysDocService.getById(docId);

        String localKey = doc == null ? null : normalizeBackgroundLocalKey(doc.getLocalKey());
        if (!StringUtils.hasText(localKey)) {
            localKey = normalizeBackgroundLocalKey(sourceUrl);
        }

        Path localFile = resolveBackgroundFile(localKey);
        String contentType = doc == null ? null : doc.getMimeType();
        if ((!StringUtils.hasText(contentType) || !contentType.startsWith("image/")) && localFile != null) {
            try {
                contentType = Files.probeContentType(localFile);
            } catch (IOException ignore) {
                contentType = null;
            }
        }
        if (!StringUtils.hasText(contentType) || !contentType.startsWith("image/")) {
            contentType = inferImageContentType(localKey);
        }

        String version = docId == null
                ? "path-" + Integer.toHexString(String.valueOf(localKey).hashCode())
                : "doc-" + docId;
        if (localFile != null) {
            try {
                version += "-" + Files.size(localFile) + "-" + Files.getLastModifiedTime(localFile).toMillis();
            } catch (IOException ignore) {
                // ETag 仍可使用文档ID或路径版本，不影响图片返回。
            }
        }

        String fallbackUrl = buildBackgroundFallbackUrl(localKey, sourceUrl);
        if (localFile == null && !StringUtils.hasText(fallbackUrl)) {
            return null;
        }
        return new ShopBackgroundResource(localFile, contentType, fallbackUrl, version);
    }

    private Path resolveBackgroundFile(String localKey) {
        if (!StringUtils.hasText(localKey)) {
            return null;
        }
        Path root = Paths.get(uploadPath).toAbsolutePath().normalize();
        Path file = root.resolve(localKey).normalize();
        if (!file.startsWith(root) || !Files.isRegularFile(file)) {
            return null;
        }
        return file;
    }

    private String normalizeBackgroundLocalKey(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.trim().replace('\\', '/');
        String[] markers = {"/api/files/", "/files/", "/uploads/"};
        for (String marker : markers) {
            int markerIndex = normalized.indexOf(marker);
            if (markerIndex >= 0) {
                normalized = normalized.substring(markerIndex + marker.length());
                break;
            }
        }
        while (normalized.startsWith("./") || normalized.startsWith("/")) {
            normalized = normalized.startsWith("./")
                    ? normalized.substring(2)
                    : normalized.substring(1);
        }
        if (normalized.startsWith("uploads/")) {
            normalized = normalized.substring("uploads/".length());
        }
        if (!normalized.startsWith("images/") || normalized.contains("..")) {
            return null;
        }
        return normalized;
    }

    private String buildBackgroundFallbackUrl(String localKey, String sourceUrl) {
        if (StringUtils.hasText(shopBackgroundFallbackBaseUrl) && StringUtils.hasText(localKey)) {
            String base = shopBackgroundFallbackBaseUrl.trim();
            while (base.endsWith("/")) {
                base = base.substring(0, base.length() - 1);
            }
            return base + "/api/files/" + localKey;
        }
        if (StringUtils.hasText(sourceUrl) && sourceUrl.trim().startsWith("https://")) {
            return sourceUrl.trim();
        }
        return null;
    }

    private String inferImageContentType(String localKey) {
        String lower = localKey == null ? "" : localKey.toLowerCase();
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".gif")) return "image/gif";
        if (lower.endsWith(".webp")) return "image/webp";
        if (lower.endsWith(".bmp")) return "image/bmp";
        if (lower.endsWith(".svg")) return "image/svg+xml";
        return "image/jpeg";
    }

    private ResolvedBanner resolveLegacyBanner(String bannerJson) {
        try {
            cn.hutool.json.JSONArray bannerArr =
                    bannerJson == null ? null : JSONUtil.parseArray(bannerJson);
            if (bannerArr == null || bannerArr.isEmpty()) {
                return ResolvedBanner.empty();
            }
            List<Long> docIds = new java.util.ArrayList<>();
            List<String> urls = new java.util.ArrayList<>();
            boolean looksLikeDocIds = true;
            for (int i = 0; i < bannerArr.size(); i++) {
                Object value = bannerArr.get(i);
                if (value == null) {
                    continue;
                }
                if (value instanceof Number) {
                    docIds.add(((Number) value).longValue());
                    continue;
                }
                String text = String.valueOf(value).trim();
                if (text.isEmpty()) {
                    continue;
                }
                if (text.matches("^\\d+$")) {
                    try {
                        docIds.add(Long.parseLong(text));
                    } catch (Exception ignore) {
                        looksLikeDocIds = false;
                        urls.add(text);
                    }
                } else {
                    looksLikeDocIds = false;
                    urls.add(text);
                }
            }
            if (looksLikeDocIds && !docIds.isEmpty()) {
                java.util.Map<Long, String> urlMap = sysDocService.resolveAccessUrlByIds(docIds);
                List<String> resolvedUrls = new java.util.ArrayList<>();
                for (Long id : docIds) {
                    String url = urlMap.get(id);
                    if (url != null && !url.isEmpty()) {
                        resolvedUrls.add(url);
                    }
                }
                return new ResolvedBanner(resolvedUrls, docIds);
            }
            return new ResolvedBanner(urls, Collections.<Long>emptyList());
        } catch (Exception e) {
            return ResolvedBanner.empty();
        }
    }

    private static final class ResolvedBanner {
        private final List<String> urls;
        private final List<Long> docIds;

        private ResolvedBanner(List<String> urls, List<Long> docIds) {
            this.urls = urls == null ? Collections.<String>emptyList() : urls;
            this.docIds = docIds == null ? Collections.<Long>emptyList() : docIds;
        }

        private static ResolvedBanner empty() {
            return new ResolvedBanner(Collections.<String>emptyList(), Collections.<Long>emptyList());
        }
    }

    private void fillShopStats(ShopHomeDTO dto, Long userId) {
        if (dto == null || userId == null) {
            return;
        }

        long startTime = System.currentTimeMillis();
        try {
            ShopStatDTO stats = shopStatService.getByUserId(userId);
            // 商品总数统一从 ES 商品索引（products）取实测计数，替换会漂移的 shop_stat_view 预聚合值
            dto.setTotalDynamicCount((int) shopStatService.getShopProductTotal(userId));
            dto.setTodayDynamicCount(stats.getDynamicNum().intValue());
            dto.setShopVisitCount(stats.getDisplayPopularity());
            log.debug("[fillShopStats] 耗时: {}ms, userId={}", System.currentTimeMillis() - startTime, userId);
        } catch (Exception e) {
            log.warn("填充店铺统计失败，userId={}", userId, e);
            dto.setTotalDynamicCount(0);
            dto.setTodayDynamicCount(0);
            dto.setShopVisitCount(0L);
        }
    }

    /**
     * 获取店铺推荐商品TopN
     *
     * @param userId 用户ID
     * @return 推荐商品列表
     */
    private List<com.example.ht.shop.dto.ShopRecommendProductDTO> getRecommendProducts(Long userId) {
        if (userId == null) {
            return Collections.emptyList();
        }

        long startTime = System.currentTimeMillis();
        long t0;

        try {
            t0 = System.currentTimeMillis();
            List<com.example.ht.shop.entity.ShopRecommendProduct> recommendList =
                recommendMapper.selectByUserIdWithLimit(userId, 8);
            log.debug("[getRecommendProducts] selectByUserIdWithLimit耗时: {}ms, 数量={}", System.currentTimeMillis() - t0, recommendList.size());

            if (recommendList.isEmpty()) {
                return Collections.emptyList();
            }

            t0 = System.currentTimeMillis();
            List<Long> productIds = recommendList.stream()
                .map(com.example.ht.shop.entity.ShopRecommendProduct::getProductId)
                .collect(java.util.stream.Collectors.toList());

            com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Product> wrapper =
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
            wrapper.in(Product::getId, productIds)
                   .eq(Product::getStatus, 1);

            List<Product> products = productMapper.selectList(wrapper);
            log.debug("[getRecommendProducts] selectList products耗时: {}ms, 数量={}", System.currentTimeMillis() - t0, products.size());

            // 批量预加载所有商品的主图DocId，避免N+1查询
            t0 = System.currentTimeMillis();
            List<Long> mainImageDocIds = new java.util.ArrayList<>();
            for (Product p : products) {
                if (p.getMainImageDocId() != null) {
                    mainImageDocIds.add(p.getMainImageDocId());
                }
            }
            java.util.Map<Long, String> docIdUrlMap = mainImageDocIds.isEmpty()
                ? new java.util.HashMap<>()
                : sysDocService.resolveAccessUrlByIds(mainImageDocIds);
            log.debug("[getRecommendProducts] 批量resolveAccessUrlByIds耗时: {}ms, docId数量={}", System.currentTimeMillis() - t0, mainImageDocIds.size());

            t0 = System.currentTimeMillis();
            List<com.example.ht.shop.dto.ShopRecommendProductDTO> result = new java.util.ArrayList<>();

            for (com.example.ht.shop.entity.ShopRecommendProduct recommend : recommendList) {
                Product product = products.stream()
                    .filter(p -> p.getId().equals(recommend.getProductId()))
                    .findFirst()
                    .orElse(null);

                if (product != null) {
                    com.example.ht.shop.dto.ShopRecommendProductDTO dto = new com.example.ht.shop.dto.ShopRecommendProductDTO();
                    dto.setProductId(product.getId());
                    dto.setProductName(product.getName());
                    dto.setPrice(product.getPriceNum());
                    dto.setInventory(product.getInventory());
                    dto.setStatus(product.getStatus());
                    dto.setSort(recommend.getSort());

                    // 从预加载的Map中取，不再逐个查
                    String imageUrl = null;
                    if (product.getMainImageDocId() != null) {
                        imageUrl = docIdUrlMap.get(product.getMainImageDocId());
                    }
                    if (imageUrl == null) {
                        imageUrl = resolveFirstProductImageFallback(product);
                    }
                    dto.setProductImage(imageUrl);

                    result.add(dto);
                }
            }
            log.debug("[getRecommendProducts] 构建DTO耗时: {}ms, 有效数={}", System.currentTimeMillis() - t0, result.size());
            log.info("[getRecommendProducts] 总耗时: {}ms, userId={}, 推荐数={}, 有效数={}", System.currentTimeMillis() - startTime, userId, recommendList.size(), result.size());

            return result;

        } catch (Exception e) {
            log.error("获取店铺推荐商品失败: userId={}", userId, e);
            return Collections.emptyList();
        }
    }

    private String resolveFirstProductImageFallback(Product product) {
        if (product == null) {
            return null;
        }
        if (product.getImageDocIds() != null && !product.getImageDocIds().isEmpty()) {
            try {
                java.util.List<Long> docIds = cn.hutool.json.JSONUtil.toList(cn.hutool.json.JSONUtil.parseArray(product.getImageDocIds()), Long.class);
                if (!docIds.isEmpty()) {
                    java.util.Map<Long, String> urlMap = sysDocService.resolveAccessUrlByIds(docIds);
                    String first = urlMap.get(docIds.get(0));
                    if (first != null && !first.isEmpty()) {
                        return first;
                    }
                }
            } catch (Exception ignore) {}
        }
        try {
            if (product.getImageList() != null && !product.getImageList().isEmpty()) {
                java.util.List<String> imgs = cn.hutool.json.JSONUtil.parseArray(product.getImageList()).toList(String.class);
                if (!imgs.isEmpty()) {
                    return imgs.get(0);
                }
            }
        } catch (Exception ignore) {}
        return null;
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public void updateRecommendProducts(Long currentUserId, java.util.List<Long> recommendProductIds) {
        if (currentUserId == null) {
            throw new IllegalArgumentException("未登录");
        }

        try {
            // 先清空现有的推荐关系
            recommendMapper.deleteByUserId(currentUserId);

            if (recommendProductIds == null || recommendProductIds.isEmpty()) {
                log.debug("清空推荐商品: userId={}", currentUserId);
                return;
            }

            // 校验推荐商品数量限制
            if (recommendProductIds.size() > 20) {
                throw new IllegalArgumentException("推荐商品数量不能超过20个");
            }

            // 构建批量插入数据
            java.util.List<com.example.ht.shop.entity.ShopRecommendProduct> batchList = new java.util.ArrayList<>();
            int sort = 0;

            for (Long pid : recommendProductIds) {
                if (pid == null) {
                    continue;
                }

                com.example.ht.shop.entity.ShopRecommendProduct rec = new com.example.ht.shop.entity.ShopRecommendProduct();
                rec.setUserId(currentUserId);
                rec.setProductId(pid);
                rec.setSort(sort++);
                rec.setCreateTime(new java.util.Date());
                batchList.add(rec);
            }

            // 批量插入
            if (!batchList.isEmpty()) {
                int insertCount = recommendMapper.insertBatch(batchList);
                log.info("批量更新推荐商品: userId={}, 插入数量={}", currentUserId, insertCount);
            }

        } catch (Exception e) {
            log.error("批量更新推荐商品失败: userId={}", currentUserId, e);
            throw new RuntimeException("更新推荐商品失败: " + e.getMessage(), e);
        }
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public void clearRecommendProducts(Long currentUserId) {
        if (currentUserId == null) {
            throw new IllegalArgumentException("未登录");
        }

        try {
            int deleteCount = recommendMapper.deleteByUserId(currentUserId);
            log.info("清空推荐商品: userId={}, 删除数量={}", currentUserId, deleteCount);
        } catch (Exception e) {
            log.error("清空推荐商品失败: userId={}", currentUserId, e);
            throw new RuntimeException("清空推荐商品失败: " + e.getMessage(), e);
        }
    }

    @Override
    public com.example.ht.common.PageList<com.example.ht.shop.dto.ShopProductDTO> products(Long shopId, int page, int size, String sort, String kw) {
        if (shopId == null || page < 1 || size < 1 || size > 50) {
            return new com.example.ht.common.PageList<>(0, page, size, java.util.Collections.emptyList());
        }
        ShopInfo s = shopInfoMapper.selectById(shopId);
        if (s == null) {
            return new com.example.ht.common.PageList<>(0, page, size, java.util.Collections.emptyList());
        }
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Product> w = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
        w.eq(Product::getCreateUserId, s.getUserId())
         .eq(Product::getStatus, 1);
        if (kw != null && !kw.isEmpty()) {
            w.and(q -> q.like(Product::getName, kw)
                    .or().like(Product::getDescription, kw)
                    .or().like(Product::getBarcode, kw)
                    .or().like(Product::getProductCode, kw));
        }
        if ("price".equalsIgnoreCase(sort)) {
            w.orderByAsc(Product::getPrice);
        } else if ("sales".equalsIgnoreCase(sort)) {
            // 无销售字段，暂按创建时间倒序，可后续扩展
            w.orderByDesc(Product::getCreateTime);
        } else {
            w.orderByDesc(Product::getCreateTime);
        }
        com.baomidou.mybatisplus.extension.plugins.pagination.Page<Product> p = new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(page, size);
        com.baomidou.mybatisplus.core.metadata.IPage<Product> res = productMapper.selectPage(p, w);
        java.util.List<com.example.ht.shop.dto.ShopProductDTO> list = new java.util.ArrayList<>();
        for (Product prod : res.getRecords()) {
            com.example.ht.shop.dto.ShopProductDTO dto = new com.example.ht.shop.dto.ShopProductDTO();
            dto.setId(prod.getId());
            dto.setName(prod.getName());
            dto.setImage(resolveFirstProductImage(prod));
            dto.setPrice(prod.getPriceNum());
            dto.setInventory(prod.getInventory());
            list.add(dto);
        }
        return new com.example.ht.common.PageList<>(res.getTotal(), res.getCurrent(), res.getSize(), list);
    }

    private String resolveFirstProductImage(Product product) {
        if (product == null) {
            return null;
        }

        // mainImageDocId 的路径现在在 getRecommendProducts 中批量处理了
        // 这个方法只被 products() 列表用，也应该参照同样的批量模式优化
        if (product.getMainImageDocId() != null) {
            String url = sysDocService.resolveAccessUrl(sysDocService.getById(product.getMainImageDocId()));
            if (url != null && !url.isEmpty()) {
                return url;
            }
        }

        if (product.getImageDocIds() != null && !product.getImageDocIds().isEmpty()) {
            try {
                java.util.List<Long> docIds = cn.hutool.json.JSONUtil.toList(cn.hutool.json.JSONUtil.parseArray(product.getImageDocIds()), Long.class);
                if (!docIds.isEmpty()) {
                    java.util.Map<Long, String> urlMap = sysDocService.resolveAccessUrlByIds(docIds);
                    String first = urlMap.get(docIds.get(0));
                    if (first != null && !first.isEmpty()) {
                        return first;
                    }
                }
            } catch (Exception ignore) {}
        }

        try {
            if (product.getImageList() != null && !product.getImageList().isEmpty()) {
                java.util.List<String> imgs = cn.hutool.json.JSONUtil.parseArray(product.getImageList()).toList(String.class);
                if (!imgs.isEmpty()) {
                    return imgs.get(0);
                }
            }
        } catch (Exception ignore) {}

        return null;
    }

    @Override
    public void update(Long currentUserId, String shopName, String shopLogo, String shopDesc, java.util.List<String> banner, String theme, java.util.List<Long> recommendProductIds) {
        if (currentUserId == null) throw new IllegalArgumentException("未登录");
        ShopInfo s = shopInfoMapper.selectOne(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<ShopInfo>().eq("user_id", currentUserId).last("limit 1"));
        if (s == null) return;
        if (shopName != null) s.setShopName(shopName);
        if (shopLogo != null) s.setShopLogo(shopLogo);
        if (shopDesc != null) s.setShopDesc(shopDesc);
        if (banner != null) s.setBannerJson(cn.hutool.json.JSONUtil.toJsonStr(banner));
        if (theme != null) s.setTheme(theme);
        shopInfoMapper.updateById(s);
        // 推荐商品：使用事务管理的批量更新
        if (recommendProductIds != null) {
            updateRecommendProducts(currentUserId, recommendProductIds);
        }

        // 兼容旧装修入口：保存 banner 后立即生成首屏缩略图，避免首次进店同步压缩。
        ResolvedBanner updatedBanner = resolveLegacyBanner(s.getBannerJson());
        if (!updatedBanner.urls.isEmpty()) {
            imageThumbnailService.preGenerate(updatedBanner.urls.get(0), 720);
        }
    }

    @Override
    public void updateStatus(Long currentUserId, Integer status) {
        if (currentUserId == null) throw new IllegalArgumentException("未登录");
        if (status == null || (status != 0 && status != 1)) throw new IllegalArgumentException("状态错误");
        ShopInfo s = shopInfoMapper.selectOne(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<ShopInfo>().eq("user_id", currentUserId).last("limit 1"));
        if (s == null) return;
        s.setShopStatus(status);
        shopInfoMapper.updateById(s);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateWithValidation(Long currentUserId, String shopName, String shopLogo, Long shopLogoDocId, Long shopQrCodeDocId, String shopDesc,
                                     String shopLink, String linkTitle, String linkIcon, String linkKeywords, String linkDescription,
                                     String customDomain, String customDomainProtocol, Long customDomainCertDocId,
                                     Long customDomainPrivateKeyDocId, Boolean unbindDomain,
                                     List<String> banner, List<Long> bannerDocIds, String theme, String productSort, List<Long> recommendProductIds) {
        if (currentUserId == null) {
            throw new IllegalArgumentException("未登录");
        }

        ShopInfo shopInfo = shopInfoMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<ShopInfo>()
                        .eq("user_id", currentUserId).last("limit 1"));

        if (shopInfo == null) {
            throw new IllegalArgumentException("店铺不存在");
        }

        boolean themeOnly = theme != null
                && shopName == null && shopLogo == null && shopLogoDocId == null && shopQrCodeDocId == null
                && shopDesc == null && shopLink == null
                && linkTitle == null && linkIcon == null && linkKeywords == null && linkDescription == null
                && customDomain == null && customDomainProtocol == null
                && customDomainCertDocId == null && customDomainPrivateKeyDocId == null
                && (unbindDomain == null || !unbindDomain)
                && banner == null && bannerDocIds == null
                && productSort == null && recommendProductIds == null;
        if (themeOnly) {
            String nextTheme = theme.length() > 64 ? theme.substring(0, 64) : theme;
            boolean themeChanged = !nextTheme.equals(shopInfo.getTheme());
            if (themeChanged) {
                shopInfoMapper.update(null, new LambdaUpdateWrapper<ShopInfo>()
                        .eq(ShopInfo::getId, shopInfo.getId())
                        .set(ShopInfo::getTheme, nextTheme));
                evictShopHomeCache(shopInfo.getUserId(), shopInfo.getShopLink(), null);
                log.info("仅更新店铺主题: userId={}, shopId={}, theme={}", currentUserId, shopInfo.getId(), nextTheme);
            } else {
                log.info("店铺主题无变化: userId={}, theme={}", currentUserId, nextTheme);
            }
            return;
        }

        // 添加详细日志
        log.info("更新店铺: userId={}, 原域名={}, 新域名={}, 解绑标记={}",
                currentUserId, shopInfo.getCustomDomain(), customDomain, unbindDomain);

        // 处理店铺链接后缀
        String changedFromShopLink = null;
        if (shopLink != null && !shopLink.trim().isEmpty() && !shopLink.equals(shopInfo.getShopLink())) {
            String trimmedLink = shopLink.trim();
            ShopLinkValidationService.ValidationResult linkResult =
                    linkValidationService.validateShopLink(trimmedLink, currentUserId);
            if (!linkResult.isValid()) {
                throw new IllegalArgumentException(linkResult.getErrorMessage());
            }
            String oldShopLink = shopInfo.getShopLink();
            saveShopLinkHistory(shopInfo, oldShopLink);
            // 需求16 修复：后缀变更时把老后缀上的相册链接信息（标题/图标/关键字/描述）迁移到新后缀。
            // 否则读取侧一律按当前 shop_link 查历史表，新后缀没有行 → 刚保存的 4 个字段在店铺页/相册页全部变空。
            migrateShopLinkMetaIfAbsent(shopInfo, oldShopLink, trimmedLink);
            changedFromShopLink = oldShopLink;
            shopInfo.setShopLink(trimmedLink.toLowerCase());
            log.info("更新店铺链接后缀: {} -> {}", oldShopLink, trimmedLink);
        }

        boolean customDomainChanged = false;

        // 处理自定义域名
        if (unbindDomain != null && unbindDomain) {
            // 明确解绑域名
            if (shopInfo.getCustomDomain() != null) {
                String oldDomain = shopInfo.getCustomDomain();
                String oldProtocol = normalizeCustomDomainProtocol(shopInfo.getCustomDomainProtocol(), "https");
                // 【2026-10-31 自查补漏：解绑也要保留"上次部署失败原因"】
                // 背景：部署器回调失败时会把真实原因写进 custom_domain_deploy_reason
                // （例如 openssl pkey failed: Could not read key from ...，即"私钥框里放的是证书"）。
                // 但本分支不走 ShopDomainDeployTaskServiceImpl#cancelDeployForRejection，
                // 而是下面两行直接把原因写死成"商家解绑自定义域名，部署已取消"，
                // 于是解绑这条路上 openssl 原因照样被冲掉（与已修的驳回/重检路径口径不一致）。
                // 改法：进入前若部署状态是 DEPLOY_FAILED 且原原因非空，就把它拼在后面（列宽 1000 截断）。
                String previousDeployStatus = shopInfo.getCustomDomainDeployStatus();
                String previousDeployReason = shopInfo.getCustomDomainDeployReason();
                String unbindDeployReason = "商家解绑自定义域名，部署已取消";
                if ("DEPLOY_FAILED".equalsIgnoreCase(previousDeployStatus)
                        && StringUtils.hasText(previousDeployReason)) {
                    String extra = "；上次部署失败原因：" + previousDeployReason.trim();
                    int budget = DEPLOY_REASON_MAX_LEN - extra.length();
                    unbindDeployReason = (unbindDeployReason.length() > budget
                            ? unbindDeployReason.substring(0, Math.max(0, budget - 1)) + "…"
                            : unbindDeployReason) + extra;
                }
                // 甲方第 2 条：商家自主解绑时部署状态要一并「取消」——
                // enqueueRemoval 会先 cancelPending 取消已排队任务，再建 REMOVE 任务拆掉 nginx 入口；
                // 这里显式把部署状态写成 CANCELLED（原实现随后整块置 null，看不出"因解绑而取消"）。
                shopDomainDeployTaskService.enqueueRemoval(shopInfo);
                shopInfo.setCustomDomainDeployStatus("CANCELLED");
                shopInfo.setCustomDomainDeployReason(
                        unbindDeployReason.length() > DEPLOY_REASON_MAX_LEN
                                ? unbindDeployReason.substring(0, DEPLOY_REASON_MAX_LEN) : unbindDeployReason);
                shopInfo.setCustomDomainDeployTime(LocalDateTime.now());
                shopInfo.setCustomDomain(null);
                shopInfo.setCustomDomainProtocol(null);
                shopInfo.setCustomDomainCertDocId(null);
                shopInfo.setCustomDomainPrivateKeyDocId(null);
                shopInfo.setCustomDomainAuditStatus(null);
                shopInfo.setCustomDomainAuditReason(null);
                shopInfo.setCustomDomainAuditTime(null);
                customDomainChanged = true;
                log.info("解绑自定义域名: userId={}, 原域名={}", currentUserId, oldDomain);
                // 甲方第 8 条：历史记录写清"解绑的是哪个地址"（含协议，可读、可回溯）
                recordDomainOperation(shopInfo, "UNBIND", oldDomain,
                        "商家解绑自定义域名: " + oldProtocol + "://" + oldDomain);
            }
        } else if (customDomain != null) {
            // 绑定或更新域名
            String cleanDomain = customDomain.trim().toLowerCase();

            // 清理域名（移除协议前缀）
            if (cleanDomain.startsWith("http://")) {
                cleanDomain = cleanDomain.substring(7);
            } else if (cleanDomain.startsWith("https://")) {
                cleanDomain = cleanDomain.substring(8);
            }

            // 验证域名是否可用
            ShopLinkValidationService.ValidationResult domainResult =
                    linkValidationService.validateCustomDomain(cleanDomain, currentUserId);
            if (!domainResult.isValid()) {
                throw new IllegalArgumentException(domainResult.getErrorMessage());
            }

            String protocol = normalizeCustomDomainProtocol(customDomainProtocol, shopInfo.getCustomDomainProtocol());
            Long effectiveCertDocId = customDomainCertDocId;
            Long effectivePrivateKeyDocId = customDomainPrivateKeyDocId;
            if ("https".equals(protocol)) {
                if (effectiveCertDocId == null) {
                    effectiveCertDocId = shopInfo.getCustomDomainCertDocId();
                }
                if (effectivePrivateKeyDocId == null) {
                    effectivePrivateKeyDocId = shopInfo.getCustomDomainPrivateKeyDocId();
                }
                if (effectiveCertDocId == null) {
                    throw new IllegalArgumentException("HTTPS域名必须上传证书文件");
                }
                if (effectivePrivateKeyDocId == null) {
                    throw new IllegalArgumentException("HTTPS域名必须上传证书私钥文件");
                }
                validateCustomDomainCert(effectiveCertDocId, currentUserId);
                validateCustomDomainCert(effectivePrivateKeyDocId, currentUserId);
            } else {
                effectiveCertDocId = null;
                effectivePrivateKeyDocId = null;
            }

            boolean domainChanged = !cleanDomain.equals(shopInfo.getCustomDomain());
            boolean protocolChanged = !protocol.equals(normalizeCustomDomainProtocol(shopInfo.getCustomDomainProtocol(), "https"));
            boolean certChanged = !Objects.equals(effectiveCertDocId, shopInfo.getCustomDomainCertDocId());
            boolean privateKeyChanged = !Objects.equals(effectivePrivateKeyDocId, shopInfo.getCustomDomainPrivateKeyDocId());

            if (domainChanged || protocolChanged || certChanged || privateKeyChanged) {
                String oldDomain = shopInfo.getCustomDomain();
                // 甲方第 8 条：历史记录要能看出"这次到底改了什么"。
                // 只换协议（http↔https）时域名文本相同，原实现记成
                // "更换自定义域名: 21.100xc.top -> 21.100xc.top"，等于什么都没记；
                // 这里把旧/新值都写成含协议的完整地址，并注明变更类型。
                String oldProtocol = normalizeCustomDomainProtocol(
                        shopInfo.getCustomDomainProtocol(), "https");
                String oldAddress = StringUtils.hasText(oldDomain) ? oldProtocol + "://" + oldDomain : null;
                String newAddress = protocol + "://" + cleanDomain;
                String changeLabel;
                if (!StringUtils.hasText(oldDomain)) {
                    changeLabel = "商家绑定自定义域名";
                } else if (domainChanged) {
                    changeLabel = "更换自定义域名";
                } else if (protocolChanged) {
                    changeLabel = "更换自定义域名（协议变更 " + oldProtocol + " -> " + protocol + "）";
                } else {
                    changeLabel = "更换自定义域名（HTTPS 证书/私钥变更）";
                }
                // 甲方第 2/6 条：域名/协议/证书一旦变更，旧的审核结论与部署结论必须一起作废 ——
                // 否则"换域名后新域名还在待审"，而旧域名（或旧协议/旧证书）的 nginx 入口仍然生效，
                // 等于"未审核也生效"。这里先对旧配置做撤销：
                // 取消已在排队的部署任务 + 若已排队/已生效则补 REMOVE 任务拆掉旧入口。
                // 注意：必须在覆盖 customDomain 之前调用（拆的是旧域名）。
                if (StringUtils.hasText(oldDomain)) {
                    shopDomainDeployTaskService.cancelDeployForRejection(shopInfo,
                            "店铺更换自有域名/协议/证书，原配置部署已取消，等待重新审核");
                }
                shopInfo.setCustomDomain(cleanDomain);
                shopInfo.setCustomDomainProtocol(protocol);
                shopInfo.setCustomDomainCertDocId(effectiveCertDocId);
                shopInfo.setCustomDomainPrivateKeyDocId(effectivePrivateKeyDocId);
                shopInfo.setCustomDomainAuditStatus(CustomDomainAuditService.PENDING);
                shopInfo.setCustomDomainAuditReason("AUTO".equals(shopLinkDomainConfigService.getAuditMode())
                        ? "等待自动审核" : "等待管理员审核");
                shopInfo.setCustomDomainAuditTime(null);
                // 甲方第 2/6 条：换域名/换协议后重新进入待审，旧的部署结论一律作废，
                // 不允许留着上一次的 ACTIVE 让新域名"看起来已生效"。
                shopInfo.setCustomDomainDeployStatus(null);
                shopInfo.setCustomDomainDeployReason(null);
                shopInfo.setCustomDomainDeployTime(null);
                customDomainChanged = true;
                log.info("更新自定义域名: {} -> {}, protocol={}, certDocId={}",
                        oldDomain, cleanDomain, protocol, effectiveCertDocId);
                boolean isNewBind = !StringUtils.hasText(oldDomain);
                recordDomainOperation(
                        shopInfo,
                        isNewBind ? "BIND" : "CHANGE",
                        cleanDomain,
                        isNewBind
                                ? changeLabel + ": " + newAddress
                                : changeLabel + ": " + oldAddress + " -> " + newAddress
                );
            }
        }
        // 如果 customDomain 为 null 且 unbindDomain 为 false/null，表示不更新域名字段

        // 更新其他字段
        boolean needUpdate = false;

        if (shopName != null && !shopName.equals(shopInfo.getShopName())) {
            shopInfo.setShopName(shopName);
            needUpdate = true;
        }
        boolean linkTitleProvided = linkTitle != null;
        boolean linkIconProvided = linkIcon != null;
        boolean linkKeywordsProvided = linkKeywords != null;
        boolean linkDescriptionProvided = linkDescription != null;
        boolean linkMetaSaved = false;
        // trim 统一走 StringUtils.trimWhitespace：半角/全角空格（U+3000）都视为空白，
        // trim 后为空串 → 视为"清空"（存 null），保证"纯空格保存"= "清空保存" 行为一致
        if (linkTitleProvided) {
            String normalizedTitle = StringUtils.trimWhitespace(linkTitle);
            if (normalizedTitle.length() > 60) {
                throw new IllegalArgumentException("链接标题最多60个字符");
            }
            linkTitle = normalizedTitle.isEmpty() ? null : normalizedTitle;
        }
        if (linkIconProvided) {
            String normalizedIcon = StringUtils.trimWhitespace(linkIcon);
            if (normalizedIcon.length() > 500) {
                throw new IllegalArgumentException("链接图标地址过长");
            }
            linkIcon = normalizedIcon.isEmpty() ? null : normalizedIcon;
        }
        if (linkKeywordsProvided) {
            String normalizedKeywords = StringUtils.trimWhitespace(linkKeywords);
            if (normalizedKeywords.length() > 100) {
                throw new IllegalArgumentException("链接关键词最多100个字符");
            }
            linkKeywords = normalizedKeywords.isEmpty() ? null : normalizedKeywords;
        }
        if (linkDescriptionProvided) {
            String normalizedDescription = StringUtils.trimWhitespace(linkDescription);
            if (normalizedDescription.length() > 200) {
                throw new IllegalArgumentException("链接描述最多200个字符");
            }
            linkDescription = normalizedDescription.isEmpty() ? null : normalizedDescription;
        }
        if (linkTitleProvided || linkIconProvided || linkKeywordsProvided || linkDescriptionProvided) {
            // 需求16 修复：店铺链接后缀缺失时原实现直接 return，前端仍收到"保存成功"，
            // 但 4 个字段没有任何落库位置（读取侧按 shop_link 查），表现为"上传没生效"。
            // 这里改为显式报错（IllegalArgumentException → ShopController 返回 400 → 前端 toast），
            // 因为读取侧一律按 shop_link 定位记录，按店铺维度兜底存储需要再造一条读取链路，
            // 反而会出现"保存成功但读不回来"的隐蔽不一致；明确报错让商家先设置后缀更可靠。
            String metaShopLink = StringUtils.trimWhitespace(shopInfo.getShopLink());
            if (metaShopLink == null || metaShopLink.isEmpty()) {
                throw new IllegalArgumentException("店铺链接后缀未设置，请先设置店铺链接后缀再保存相册链接信息");
            }
            upsertShopLinkMeta(shopInfo, metaShopLink, linkTitle, linkIcon, linkKeywords, linkDescription,
                    linkTitleProvided, linkIconProvided, linkKeywordsProvided, linkDescriptionProvided);
            linkMetaSaved = true;
        }
        // 需求1（H5 链接店铺档口模式）：theme 变更（档口 ⇄ 经典）也必须让店铺首页 SWR 缓存
        // 立即失效。此前这里只覆盖"相册链接信息 / 店铺链接后缀"两类变更，theme 变更不清缓存，
        // 导致 /public/shop/{shopLink} 最长 30s（REFRESH_INTERVAL_SECONDS）仍返回旧 theme，
        // 客户打开链接看到的还是旧风格 —— 表现为"商家切了档口但客户还显示经典"。
        // 这里在 DB 落库前先算出「是否真的变了」，下面 setTheme 处复用同一标记，避免两处判断漂移。
        boolean themeChanged = theme != null && !theme.equals(shopInfo.getTheme());
        // 商品排序取值只允许前端店铺页的两个选项，非法值直接拒绝，避免脏值落库后前端读不出顺序
        if (productSort != null && !PRODUCT_SORT_CREATED.equals(productSort) && !PRODUCT_SORT_UPDATED.equals(productSort)) {
            throw new IllegalArgumentException("商品排序取值不合法: " + productSort);
        }
        // 商品排序随店铺公开资料下发（/public/shop/{shopLink} 的缓存里带着 productSort），变更后同样必须让
        boolean productSortChanged = productSort != null && !productSort.equals(shopInfo.getProductSort());
        // 保存相册链接信息、店铺链接后缀变更、theme 变更或商品排序变更时，都必须让店铺首页 SWR 缓存立即失效，
        // 否则 /public/shop/{shopLink} 与店铺首页最长 30s 仍返回旧值（会被当成"保存没生效"）。
        if (linkMetaSaved || changedFromShopLink != null || themeChanged || productSortChanged) {
            evictShopHomeCache(shopInfo.getUserId(), shopInfo.getShopLink(), changedFromShopLink);
        }
        if (shopLogoDocId != null && !shopLogoDocId.equals(shopInfo.getShopLogoDocId())) {
            com.example.ht.doc.entity.SysDoc doc = sysDocService.getById(shopLogoDocId);
            if (doc == null) {
                throw new IllegalArgumentException("店铺Logo资源不存在: " + shopLogoDocId);
            }
            if (doc.getOwnerUserId() != null && !currentUserId.equals(doc.getOwnerUserId())) {
                throw new IllegalArgumentException("无权使用该店铺Logo资源: " + shopLogoDocId);
            }
            shopInfo.setShopLogoDocId(shopLogoDocId);
            needUpdate = true;
        }
        if (shopQrCodeDocId != null && !shopQrCodeDocId.equals(shopInfo.getShopQrCodeDocId())) {
            com.example.ht.doc.entity.SysDoc doc = sysDocService.getById(shopQrCodeDocId);
            if (doc == null) {
                throw new IllegalArgumentException("店铺二维码资源不存在: " + shopQrCodeDocId);
            }
            if (doc.getOwnerUserId() != null && !currentUserId.equals(doc.getOwnerUserId())) {
                throw new IllegalArgumentException("无权使用该店铺二维码资源: " + shopQrCodeDocId);
            }
            shopInfo.setShopQrCodeDocId(shopQrCodeDocId);
            needUpdate = true;
        }
        if (shopDesc != null && !shopDesc.equals(shopInfo.getShopDesc())) {
            shopInfo.setShopDesc(shopDesc);
            needUpdate = true;
        }
        if (bannerDocIds != null) {
            for (Long docId : bannerDocIds) {
                if (docId == null) {
                    continue;
                }
                com.example.ht.doc.entity.SysDoc doc = sysDocService.getById(docId);
                if (doc == null) {
                    throw new IllegalArgumentException("Banner资源不存在: " + docId);
                }
                if (doc.getOwnerUserId() != null && !currentUserId.equals(doc.getOwnerUserId())) {
                    throw new IllegalArgumentException("无权使用该Banner资源: " + docId);
                }
            }
            String bannerJson = cn.hutool.json.JSONUtil.toJsonStr(bannerDocIds);
            if (!bannerJson.equals(shopInfo.getBannerJson())) {
                shopInfo.setBannerJson(bannerJson);
                needUpdate = true;
            }
        } else if (banner != null) {
            String bannerJson = cn.hutool.json.JSONUtil.toJsonStr(banner);
            if (!bannerJson.equals(shopInfo.getBannerJson())) {
                shopInfo.setBannerJson(bannerJson);
                needUpdate = true;
            }
        }
        if (themeChanged) {
            shopInfo.setTheme(theme.length() > 64 ? theme.substring(0, 64) : theme);
            needUpdate = true;
        }
        if (productSortChanged) {
            shopInfo.setProductSort(productSort);
            needUpdate = true;
        }

        // 检查是否有实际更新
        if (needUpdate || customDomainChanged || shopInfo.getShopLink() != null) {
            try {
                int rows = shopInfoMapper.updateById(shopInfo);
                log.info("更新店铺信息完成: userId={}, shopId={}, 影响行数={}, 新域名={}",
                        currentUserId, shopInfo.getId(), rows, shopInfo.getCustomDomain());
            } catch (Exception e) {
                log.error("更新店铺信息失败", e);
                throw e;
            }
        } else {
            log.info("店铺信息无变化，无需更新: userId={}", currentUserId);
        }

        if (customDomainChanged && shopInfo.getCustomDomain() != null
                && "AUTO".equals(shopLinkDomainConfigService.getAuditMode())) {
            customDomainAuditService.auditAndSave(shopInfo);
        }

        // 更新推荐商品
        if (recommendProductIds != null) {
            updateRecommendProducts(currentUserId, recommendProductIds);
        }

        // 兼容旧装修入口：保存 banner 后立即生成首屏缩略图，避免首次进店同步压缩。
        ResolvedBanner updatedBanner = resolveLegacyBanner(shopInfo.getBannerJson());
        if (!updatedBanner.urls.isEmpty()) {
            imageThumbnailService.preGenerate(updatedBanner.urls.get(0), 720);
        }
    }

    @Override
    public ShopLinkValidationService.ValidationResult validateShopLink(String shopLink, Long excludeUserId) {
        return linkValidationService.validateShopLink(shopLink, excludeUserId);
    }

    @Override
    public ShopLinkValidationService.ValidationResult validateCustomDomain(String customDomain, Long excludeUserId) {
        return linkValidationService.validateCustomDomain(customDomain, excludeUserId);
    }

    private String normalizeCustomDomainProtocol(String protocol, String fallback) {
        String value = protocol == null || protocol.trim().isEmpty() ? fallback : protocol;
        if (value == null || value.trim().isEmpty()) {
            return "https";
        }
        String normalized = value.trim().toLowerCase();
        if (!"http".equals(normalized) && !"https".equals(normalized)) {
            throw new IllegalArgumentException("自定义域名协议只能选择HTTP或HTTPS");
        }
        return normalized;
    }

    private void validateCustomDomainCert(Long docId, Long currentUserId) {
        com.example.ht.doc.entity.SysDoc doc = sysDocService.getById(docId);
        if (doc == null) {
            throw new IllegalArgumentException("HTTPS证书文件不存在: " + docId);
        }
        if (doc.getOwnerUserId() != null && !currentUserId.equals(doc.getOwnerUserId())) {
            throw new IllegalArgumentException("无权使用该HTTPS证书文件: " + docId);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String generateAndSaveQrCode(Long userId) {
        log.info("为用户生成店铺小程序码，userId: {}", userId);

        if (userId == null) {
            throw new IllegalArgumentException("用户ID不能为空");
        }

        // 1. 查询用户店铺信息
        ShopInfo shopInfo = shopInfoMapper.selectOne(
            new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<ShopInfo>()
                .eq("user_id", userId).last("limit 1"));

        if (shopInfo == null) {
            throw new IllegalArgumentException("店铺不存在");
        }

        // 2. 生成小程序码（跳转到店铺主页）
        String page = "subpages/user/user";  // 小程序店铺页
        byte[] qrCodeBytes = wxQrCodeService.generateShopQrCodeBytes(userId, page);
        String qrCodeUrl = saveShopQrCodeBytes(qrCodeBytes, userId);

        // 3. 保存小程序码URL到数据库
        shopInfo.setShopQrCode(qrCodeUrl);
        shopInfoMapper.updateById(shopInfo);

        log.info("店铺小程序码生成并保存成功，shopId: {}, qrCodeUrl: {}", shopInfo.getId(), qrCodeUrl);
        return qrCodeUrl;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String generateAndSaveQrCodeBase64(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("用户ID不能为空");
        }

        ShopInfo shopInfo = shopInfoMapper.selectOne(
            new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<ShopInfo>()
                .eq("user_id", userId).last("limit 1"));

        if (shopInfo == null) {
            throw new IllegalArgumentException("店铺不存在");
        }

        String page = "subpages/user/user";
        byte[] qrCodeBytes = wxQrCodeService.generateShopQrCodeBytes(userId, page);
        String savedPath = saveShopQrCodeBytes(qrCodeBytes, userId);

        shopInfo.setShopQrCode(savedPath);
        shopInfoMapper.updateById(shopInfo);

        String base64 = java.util.Base64.getEncoder().encodeToString(qrCodeBytes);
        return "data:image/png;base64," + base64;
    }

    private String saveShopQrCodeBytes(byte[] imageBytes, Long userId) {
        if (imageBytes == null || imageBytes.length == 0) {
            throw new IllegalArgumentException("二维码图片为空");
        }
        LocalDateTime now = LocalDateTime.now();
        String year = now.format(DateTimeFormatter.ofPattern("yyyy"));
        String month = now.format(DateTimeFormatter.ofPattern("MM"));
        String day = now.format(DateTimeFormatter.ofPattern("dd"));
        String fileName = IdUtil.simpleUUID() + ".png";

        Path baseDir = Paths.get(uploadPath).toAbsolutePath().normalize();
        Path targetDir = baseDir.resolve(Paths.get("qrcode", "user", String.valueOf(userId), year, month, day));

        try {
            Files.createDirectories(targetDir);
        } catch (IOException e) {
            throw new IllegalStateException("创建二维码目录失败: " + targetDir, e);
        }

        Path filePath = targetDir.resolve(fileName);
        try {
            Files.write(filePath, imageBytes, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        } catch (IOException e) {
            throw new IllegalStateException("保存二维码文件失败: " + filePath.toAbsolutePath(), e);
        }

        if (!Files.isRegularFile(filePath)) {
            throw new IllegalStateException("二维码文件不存在: " + filePath.toAbsolutePath());
        }

        return "/uploads/qrcode/user/" + userId + "/" + year + "/" + month + "/" + day + "/" + fileName;
    }

    @Override
    public String generateRandomShopLink() {
        log.info("生成唯一的随机店铺链接");

        // 第一个字符只能是字母（符合后端校验规则：^[a-zA-Z_][a-zA-Z0-9_]{2,19}$）
        String letters = "abcdefghijklmnopqrstuvwxyz";
        // 后续字符可以是字母或数字
        String alphanumeric = "abcdefghijklmnopqrstuvwxyz0123456789";
        StringBuilder randomLink = new StringBuilder();
        java.util.Random random = new java.util.Random();

        // 最多尝试10次生成唯一链接
        for (int attempt = 0; attempt < 10; attempt++) {
            randomLink.setLength(0);
            // 第一个字符必须是字母
            randomLink.append(letters.charAt(random.nextInt(letters.length())));
            // 后续7个字符可以是字母或数字
            for (int i = 1; i < 8; i++) {
                randomLink.append(alphanumeric.charAt(random.nextInt(alphanumeric.length())));
            }

            // 检查链接是否已被使用
            String linkToCheck = randomLink.toString();
            ShopInfo existingShop = shopInfoMapper.selectByLink(linkToCheck);
            ShopInfo existingHistoryShop = shopLinkHistoryMapper.selectShopByHistoryLink(linkToCheck);

            if (existingShop == null && existingHistoryShop == null) {
                log.info("生成随机店铺链接成功: {}", linkToCheck);
                return linkToCheck;
            }

            log.debug("链接 {} 已存在，尝试重新生成...", linkToCheck);
        }

        // 如果10次都失败，抛出异常
        throw new RuntimeException("生成唯一店铺链接失败，请重试");
    }

    private void saveShopLinkHistory(ShopInfo shopInfo, String oldShopLink) {
        if (shopInfo == null || shopInfo.getId() == null || shopInfo.getUserId() == null
                || oldShopLink == null || oldShopLink.trim().isEmpty()) {
            return;
        }
        String normalized = oldShopLink.trim().toLowerCase();
        Long count = shopLinkHistoryMapper.selectCount(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ShopLinkHistory>()
                .eq(ShopLinkHistory::getShopLink, normalized));
        if (count != null && count > 0) {
            return;
        }

        ShopLinkHistory history = new ShopLinkHistory();
        history.setShopId(shopInfo.getId());
        history.setUserId(shopInfo.getUserId());
        history.setShopLink(normalized);
        shopLinkHistoryMapper.insert(history);
    }

    /** 记录店铺自定义域名操作历史（需求11.1-10：绑定/解绑/更换域名，管理端留存） */
    private void recordDomainOperation(ShopInfo shopInfo, String action, String domainName, String remark) {
        if (shopInfo == null || shopInfo.getId() == null || shopInfo.getUserId() == null) {
            return;
        }
        try {
            ShopDomainOperationLog logEntry = new ShopDomainOperationLog();
            logEntry.setShopId(shopInfo.getId());
            logEntry.setUserId(shopInfo.getUserId());
            logEntry.setAction(action == null ? "UNBIND" : action);
            logEntry.setDomainName(domainName);
            logEntry.setOperator("merchant");
            logEntry.setRemark(remark);
            shopDomainOperationLogMapper.insert(logEntry);
        } catch (Exception e) {
            log.warn("记录域名操作历史失败: userId={}, action={}, domain={}, error={}",
                    shopInfo.getUserId(), action, domainName, e.getMessage());
        }
    }

    private void upsertShopLinkMeta(ShopInfo shopInfo, String shopLink, String linkTitle, String linkIcon,
                                    String linkKeywords, String linkDescription,
                                    boolean updateTitle, boolean updateIcon, boolean updateKeywords, boolean updateDescription) {
        if (shopInfo == null || shopInfo.getId() == null || shopInfo.getUserId() == null) {
            return;
        }
        // 需求16 修复：原来是"shopLink 为空就静默 return"，接口照样回 success，
        // 商家以为保存成功、实际没落库。这里改为显式失败，杜绝"静默不生效"。
        String normalizedShopLink = StringUtils.trimWhitespace(shopLink);
        if (normalizedShopLink == null || normalizedShopLink.isEmpty()) {
            throw new IllegalArgumentException("店铺链接后缀未设置，无法保存相册链接信息");
        }

        String normalized = normalizedShopLink.toLowerCase();
        ShopLinkHistory history = shopLinkHistoryMapper.selectByShopLink(normalized);
        if (history == null) {
            // 整行不存在：insert 一行。MyBatis-Plus 全局 insert-strategy=not_null 只会把 null 字段
            // 从 INSERT 列表里去掉（列本身仍走 DB 默认值 NULL），行照样插入，
            // 因此"4 个字段全清空且行不存在"也会落一行全 null 记录，读取侧读到 null 而不是报错。
            history = new ShopLinkHistory();
            history.setShopId(shopInfo.getId());
            history.setUserId(shopInfo.getUserId());
            history.setShopLink(normalized);
            if (updateTitle) {
                history.setLinkTitle(linkTitle);
            }
            if (updateIcon) {
                history.setLinkIcon(linkIcon);
            }
            if (updateKeywords) {
                history.setLinkKeywords(linkKeywords);
            }
            if (updateDescription) {
                history.setLinkDescription(linkDescription);
            }
            shopLinkHistoryMapper.insert(history);
            return;
        }

        // 已存在历史记录：使用显式 set 更新，允许把字段置空（null）以支持"清空后保存生效"
        // （updateById 默认 NOT_NULL 策略会跳过 null 字段，导致清空不生效）
        // MP 3.5.3.1 的 set(column, null) 生成的是占位参数（#{ew.paramNameValuePairs.MPGENVALn}）
        // 并把 null 放进参数表，最终绑定为 SQL NULL，不受全局 update-strategy=not_null 影响。
        LambdaUpdateWrapper<ShopLinkHistory> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(ShopLinkHistory::getId, history.getId());
        if (updateTitle) {
            updateWrapper.set(ShopLinkHistory::getLinkTitle, linkTitle);
        }
        if (updateIcon) {
            updateWrapper.set(ShopLinkHistory::getLinkIcon, linkIcon);
        }
        if (updateKeywords) {
            updateWrapper.set(ShopLinkHistory::getLinkKeywords, linkKeywords);
        }
        if (updateDescription) {
            updateWrapper.set(ShopLinkHistory::getLinkDescription, linkDescription);
        }
        shopLinkHistoryMapper.update(null, updateWrapper);
    }

    /**
     * 店铺链接后缀变更时，把老后缀上的相册链接信息（标题/图标/关键字/描述）迁移到新后缀。
     *
     * <p>背景：读取侧（{@code /shop/my-shop/link-info}、{@code /public/shop/{shopLink}}、{@code ShopHomeDTO}）
     * 统一以<b>当前 shop_link</b> 查 {@code shop_link_history}。原实现改后缀时只给老后缀补了一行空历史，
     * 新后缀没有任何行 → 商家此前保存的 4 个字段在新后缀上全部读不到（"上传了没生效"）。</p>
     *
     * <p>规则（2026-09-23 修订）：</p>
     * <ol>
     *   <li>老后缀没有内容 → 不迁移；</li>
     *   <li>新后缀没有行 → 整行复制（原行为）；</li>
     *   <li>新后缀**有行但没有内容**（该后缀当年是历史后缀时 saveShopLinkHistory 补的空行，
     *       或曾被清空）→ 按字段把老后缀的内容补进空字段（原实现在这里直接 return，
     *       导致"商家改回用过的后缀后，之前配的链接标题静默消失、H5 只剩管理端默认值"）；</li>
     *   <li>新后缀有自己的内容 → 保留它自己的配置，不覆盖正在使用的数据（原行为）。</li>
     * </ol>
     *
     * <p>迁移失败只打 warn，不阻断后缀变更主流程。</p>
     */
    private void migrateShopLinkMetaIfAbsent(ShopInfo shopInfo, String oldShopLink, String newShopLink) {
        if (shopInfo == null || shopInfo.getId() == null || shopInfo.getUserId() == null) {
            return;
        }
        String from = StringUtils.trimWhitespace(oldShopLink);
        String to = StringUtils.trimWhitespace(newShopLink);
        if (from == null || to == null) {
            return;
        }
        from = from.toLowerCase();
        to = to.toLowerCase();
        if (from.equals(to)) {
            return;
        }
        try {
            ShopLinkHistory source = shopLinkHistoryMapper.selectByShopLink(from);
            if (!hasAnyShopLinkMeta(source)) {
                return;
            }
            ShopLinkHistory target = shopLinkHistoryMapper.selectByShopLink(to);
            if (target == null) {
                ShopLinkHistory copy = new ShopLinkHistory();
                copy.setShopId(shopInfo.getId());
                copy.setUserId(shopInfo.getUserId());
                copy.setShopLink(to);
                copy.setLinkTitle(source.getLinkTitle());
                copy.setLinkIcon(source.getLinkIcon());
                copy.setLinkKeywords(source.getLinkKeywords());
                copy.setLinkDescription(source.getLinkDescription());
                shopLinkHistoryMapper.insert(copy);
                log.info("店铺链接后缀变更：相册链接信息已迁移 {} -> {}", from, to);
                return;
            }
            // 甲方 2026-09-23「H5 打开显示标题不是配的链接标题」修复：
            // 目标后缀已有行时，原实现"整段 return"（只看行在不在，不看行里有没有内容）。
            // 但该行往往是这个后缀当年作为历史后缀时由 saveShopLinkHistory 补出的**空行**
            // （见本方法上方注释），于是商家改回一个曾经用过的后缀时，"改后缀前配好的链接标题"
            // 静默消失：线上实测 shop_id=521 的当前后缀 uv4f782y 只剩当年迁移/保存留下的图标，
            // link_title 为 NULL，而它的历史后缀 rexkghy8 / ybt1ra7z 上还留着商家配的「你好」，
            // 结果 H5 打开这个相册网址只能显示管理端默认值「平台设置1」。
            // 现在：目标行**有内容**才保留它自己的配置（不覆盖正在使用的数据）；
            // 目标行**全空**则按字段补齐（只填空字段，不动已有值）。
            if (hasAnyShopLinkMeta(target)) {
                return;
            }
            LambdaUpdateWrapper<ShopLinkHistory> fillWrapper = new LambdaUpdateWrapper<>();
            fillWrapper.eq(ShopLinkHistory::getId, target.getId());
            boolean needFill = false;
            if (!StringUtils.hasText(target.getLinkTitle()) && StringUtils.hasText(source.getLinkTitle())) {
                fillWrapper.set(ShopLinkHistory::getLinkTitle, source.getLinkTitle());
                needFill = true;
            }
            if (!StringUtils.hasText(target.getLinkIcon()) && StringUtils.hasText(source.getLinkIcon())) {
                fillWrapper.set(ShopLinkHistory::getLinkIcon, source.getLinkIcon());
                needFill = true;
            }
            if (!StringUtils.hasText(target.getLinkKeywords()) && StringUtils.hasText(source.getLinkKeywords())) {
                fillWrapper.set(ShopLinkHistory::getLinkKeywords, source.getLinkKeywords());
                needFill = true;
            }
            if (!StringUtils.hasText(target.getLinkDescription()) && StringUtils.hasText(source.getLinkDescription())) {
                fillWrapper.set(ShopLinkHistory::getLinkDescription, source.getLinkDescription());
                needFill = true;
            }
            if (!needFill) {
                return;
            }
            shopLinkHistoryMapper.update(null, fillWrapper);
            log.info("店铺链接后缀变更：老后缀内容已补齐到空的目标后缀 {} -> {}", from, to);
        } catch (Exception e) {
            log.warn("店铺链接后缀变更：相册链接信息迁移失败 from={}, to={}, error={}", from, to, e.toString());
        }
    }

    /** 相册链接信息是否有商家实际填写的内容（4 个字段全空视为"无内容"，不参与迁移/覆盖）。 */
    private static boolean hasAnyShopLinkMeta(ShopLinkHistory meta) {
        return meta != null && (StringUtils.hasText(meta.getLinkTitle())
                || StringUtils.hasText(meta.getLinkIcon())
                || StringUtils.hasText(meta.getLinkKeywords())
                || StringUtils.hasText(meta.getLinkDescription()));
    }

    /**
     * 保存相册链接信息 / 店铺链接后缀变更 / theme（档口⇄经典）变更后，
     * 主动失效店铺首页 SWR 缓存（data/ts/refreshing 三类 key）。
     *
     * <p>失效范围只取确定的 key：{@code mine:{userId}}、{@code home:{link}:null}（匿名视角）、
     * {@code home:{link}:{userId}}（店主自身视角）、{@code public:{link}}（H5 公开页）。
     * 其它访客视角的 {@code home:{link}:{uid}} 不做前缀扫描（KEYS 线上代价过高），
     * 最多陈旧 30s 后由 SWR 自动重建。</p>
     *
     * <p>注意 {@code public:{link}} 是 H5 链接店铺（匿名访客）的实际命中 key，
     * theme 变更必须清它，客户才会立刻看到档口/经典切换结果。</p>
     */
    private void evictShopHomeCache(Long ownerUserId, String shopLink, String oldShopLink) {
        try {
            if (ownerUserId != null) {
                shopHomeSwrCacheService.evict("mine:" + ownerUserId);
            }
            String current = normalizeCacheShopLink(shopLink);
            String previous = normalizeCacheShopLink(oldShopLink);
            if (current != null) {
                if (ownerUserId != null) {
                    shopHomeSwrCacheService.evict("home:" + current + ":" + ownerUserId);
                }
                shopHomeSwrCacheService.evict("home:" + current + ":null", "public:" + current);
            }
            if (previous != null && !previous.equals(current)) {
                if (ownerUserId != null) {
                    shopHomeSwrCacheService.evict("home:" + previous + ":" + ownerUserId);
                }
                shopHomeSwrCacheService.evict("home:" + previous + ":null", "public:" + previous);
            }
        } catch (Exception e) {
            log.warn("保存相册链接信息后失效店铺首页缓存失败: userId={}, link={}, error={}",
                    ownerUserId, shopLink, e.toString());
        }
    }

    private static String normalizeCacheShopLink(String shopLink) {
        String normalized = StringUtils.trimWhitespace(shopLink);
        return (normalized == null || normalized.isEmpty()) ? null : normalized.toLowerCase();
    }

}

