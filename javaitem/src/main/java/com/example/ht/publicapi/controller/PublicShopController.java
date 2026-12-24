package com.example.ht.publicapi.controller;

import com.example.ht.common.Result;
import com.example.ht.common.PageResult;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.dto.ProductImageSearchDTO;
import com.example.ht.dto.ProductImageSearchResultDTO;
import com.example.ht.dto.ProductSearchResultDTO;
import com.example.ht.exception.BusinessException;
import com.example.ht.newdata.entity.AdminPackage;
import com.example.ht.newdata.service.AdminPackageService;
import com.example.ht.product.dto.ProductDetailDTO;
import com.example.ht.product.dto.DynamicStatsDTO;
import com.example.ht.product.dto.ProductPageResult;
import com.example.ht.product.entity.Product;
import com.example.ht.product.entity.ProductCategory;
import com.example.ht.product.service.ProductCategoryService;
import com.example.ht.product.service.ProductPriceService;
import com.example.ht.product.service.ProductService;
import com.example.ht.publicapi.dto.PublicProductDetailDTO;
import com.example.ht.publicapi.dto.PublicShopBrandDTO;
import com.example.ht.publicapi.dto.PublicShopHomeDTO;
import com.example.ht.shop.dto.ShopHomeDTO;
import com.example.ht.shop.entity.ShopInfo;
import com.example.ht.shop.entity.ShopLinkHistory;
import com.example.ht.shop.mapper.ShopLinkHistoryMapper;
import com.example.ht.shop.mapper.ShopInfoMapper;
import com.example.ht.shop.service.ShopLinkDefaultConfigService;
import com.example.ht.shop.service.ShopBrandListConfigService;
import com.example.ht.shop.service.ShopLinkButtonLoginConfigService;
import com.example.ht.shop.service.ShopLinkIconResolver;
import com.example.ht.shop.service.ShopService;
import com.example.ht.shopstat.dto.ShopStatDTO;
import com.example.ht.shopstat.service.ShopStatService;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import java.util.HashMap;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.time.LocalDateTime;

/**
 * 公开店铺浏览接口（H5 短链匿名访问）
 *
 * <p>设计原则：</p>
 * <ul>
 *   <li><b>不暴露 userId</b> —— 所有公开接口以 shopLink 为索引，userId 仅服务端内部使用</li>
 *   <li><b>不影响现有接口</b> —— 老接口（{@code /shop/**}, {@code /product/**}）逻辑不变，本类只新增</li>
 *   <li><b>隐私店铺保护</b> —— 当 albumVisibility=1 且 needPassword=true 时，公开接口直接返 403</li>
 *   <li><b>字段脱敏</b> —— 通过 PublicXxxDTO 剥离店主身份字段、内部配置字段</li>
 * </ul>
 *
 * <p>未在 Spring Security 白名单中前，所有 {@code /public/**} 请求会走 JWT 校验，
 * 因此本类落地的同时必须更新 {@code SimpleSecurityConfig} 与
 * {@code JwtAuthenticationFilter#shouldSkipAuthentication}。</p>
 *
 * @author cascade
 * @since 2026-05-28
 */
@Slf4j
@Tag(name = "PublicShop", description = "公开店铺浏览接口（H5 短链匿名访问）")
@RestController
@RequestMapping("/public/shop")
@RequiredArgsConstructor
public class PublicShopController {
    @org.springframework.beans.factory.annotation.Autowired
    private com.example.ht.feedback.FeedbackCatalogSearch feedbackCatalogSearch;

    private static final long GUEST_IMAGE_SEARCH_MAX_SIZE = 5L * 1024 * 1024;

    /**
     * 排序口径：列表式（风格4）"按更新时间排序"的全局重排模式。
     * 日期列改按"更新日期"（updateTime 的天）分天，排序全局按 updateTime 倒序完整重排
     * （分组键与排序主键同源，日期组不会错乱），时间范围过滤也按 updateTime 字段，
     * 见 {@link ProductService#getMyShopProductsByUserIdWithEsByUpdateTime}。
     * 前端不传时（其它页面/风格/旧版本前端）走原有排序分支，行为完全不变。
     */
    private static final String SORT_SCOPE_UPDATE = "update";
    private final ShopService shopService;
    private final ShopInfoMapper shopInfoMapper;
    private final ProductService productService;
    private final ProductCategoryService productCategoryService;
    private final UserMapper userMapper;
    private final ShopLinkHistoryMapper shopLinkHistoryMapper;
    private final ShopStatService shopStatService;
    private final com.example.ht.shop.cache.ShopHomeSwrCacheService shopHomeSwrCacheService;
    private final ShopLinkDefaultConfigService shopLinkDefaultConfigService;
    private final ShopLinkButtonLoginConfigService shopLinkButtonLoginConfigService;
    private final ShopBrandListConfigService shopBrandListConfigService;
    private final ShopLinkIconResolver shopLinkIconResolver;
    /**
     * 店铺装修配置服务（需求三-9「列表头部复用店铺装修头部样式」）。
     *
     * <p>本类只做<b>只读</b>调用（{@link com.example.ht.shop.service.ShopDecorateService#getByShopId}），
     * 用于给公开主页补上 signBoard / moduleList，让没有 token 的 H5 访客页
     * （宝贝列表页等）也能复用店铺装修头部。</p>
     *
     * <p>用字段注入而非构造器参数：本类由 {@code @RequiredArgsConstructor} 生成构造器，
     * 往构造参数里加字段会牵动所有调用点（含单测），这里沿用类中既有的字段注入写法。</p>
     */
    @Autowired
    private com.example.ht.shop.service.ShopDecorateService shopDecorateService;
    /** 字段注入，避免改动 @RequiredArgsConstructor 参数列表触发 Lombok 编译异常 */
    @Autowired
    private ProductPriceService productPriceService;
    /**
     * 客户标签/供货商服务（2026-10-29 新增，供 {@link #suppliers} 复用）。
     *
     * <p>为什么要用它：店铺商品的「来源」候选就是"该店主商品挂过的供货商"，这条聚合逻辑
     * 已经在 {@code CustomerTagServiceImpl#getSuppliers(Long userId, ...)} 里实现，
     * 这里只换入参（店主 id 而不是登录用户 id），不重复写查询。</p>
     *
     * <p>同样用字段注入：本类构造器由 {@code @RequiredArgsConstructor} 生成，
     * 往构造参数里加字段会牵动所有调用点（含单测）。</p>
     */
    @Autowired
    private com.example.ht.customertag.service.CustomerTagService customerTagService;

    /**
     * 店主 VIP 图标解析依赖（需求7：店铺界面展示 VIP 标识）。
     *
     * <p>同样使用字段注入：本类由 {@code @RequiredArgsConstructor} 生成构造器，
     * 往构造参数里加字段会牵动所有调用点，这里保持既有写法不变。</p>
     */
    @Autowired
    private AdminPackageService adminPackageService;
    @Autowired
    private SysDocService sysDocService;

    /**
     * 按「自有域名」解析店铺（甲方第 1 条：绑定 http/https 自有域名后，访问该域名要显示该域名对应的店铺，
     * 而不是默认页/别的页面）。
     *
     * <p>背景：部署器给域名生成的 nginx 配置把整站反代到 H5 上游
     * （{@code certificate-deployer/main.go:249-287}），H5 侧原先只支持
     * "路径段 = 相册后缀"的店铺解析（{@code my-shop/App.vue:90-129}），
     * 裸域名访问（{@code http://<域名>/}，pathname 为空）时解析不出店铺，只能落到登录页/默认页。
     * 本接口补上"域名 → 店铺"这一步，H5 首屏据此 reLaunch 到对应店铺。</p>
     *
     * <p><b>生效门禁（甲方第 6 条）</b>：只有
     * {@code custom_domain_audit_status = APPROVED} 且 {@code custom_domain_deploy_status = ACTIVE}
     * 的绑定才返回店铺；未审核（PENDING）/被驳回（REJECTED）/部署中/已取消一律 404，
     * 即"未审核/被驳回不得替换访问入口"。协议必须与绑定记录一致（http 域名的 http 访问、
     * https 域名的 https 访问），避免出现"审核通过的是 http、却用 https 访问"的越权解析。</p>
     *
     * <p>返回字段：{@code shopLink}（相册后缀，H5 用它进入
     * {@code /subpages/user/user?from=share&shopLink=...}）、{@code shopName}、
     * {@code protocol}、{@code domain}。不返回 userId（与 {@code /public/**} 的脱敏约定一致）。</p>
     */
    @GetMapping("/by-domain/{domain}")
    @Operation(summary = "按自有域名解析店铺（自有域名落地页）")
    public Result<Map<String, Object>> byDomain(
            @PathVariable @Parameter(description = "自有域名（不含协议，可带端口）") String domain,
            @RequestParam(required = false) @Parameter(description = "访问协议：http/https")
            String protocol) {
        String clean = normalizeDomain(domain);
        if (clean == null) {
            return Result.error(400, "域名不能为空");
        }
        try {
            // 去掉端口（Host 头可能带端口，例如 21.100xc.top:8080）
            int portIdx = clean.indexOf(':');
            if (portIdx > 0) {
                clean = clean.substring(0, portIdx);
            }
            ShopInfo shop = shopInfoMapper.selectOne(new LambdaQueryWrapper<ShopInfo>()
                    .eq(ShopInfo::getCustomDomain, clean)
                    .last("limit 1"));
            if (shop == null) {
                return Result.error(404, "该域名没有绑定店铺");
            }
            if (!"APPROVED".equals(shop.getCustomDomainAuditStatus())
                    || !"ACTIVE".equals(shop.getCustomDomainDeployStatus())) {
                // 未审核通过/未部署成功：不得作为访问入口（甲方第 6 条）
                return Result.error(403, "该域名尚未审核通过或尚未部署生效");
            }
            String boundProtocol = "http".equalsIgnoreCase(shop.getCustomDomainProtocol()) ? "http" : "https";
            if (StringUtils.hasText(protocol) && !boundProtocol.equalsIgnoreCase(protocol.trim())) {
                return Result.error(404, "该域名绑定的协议是 " + boundProtocol + "，请用 "
                        + boundProtocol + "://" + clean + " 访问");
            }
            if (!StringUtils.hasText(shop.getShopLink())) {
                return Result.error(404, "店铺链接后缀未设置");
            }
            Map<String, Object> data = new HashMap<>();
            data.put("shopLink", shop.getShopLink());
            data.put("shopName", shop.getShopName());
            data.put("protocol", boundProtocol);
            data.put("domain", clean);
            return Result.success(data);
        } catch (Exception e) {
            log.error("按自有域名解析店铺失败 domain={}", clean, e);
            return Result.error(500, "解析失败");
        }
    }

    /** 归一化域名：去协议前缀/末尾斜杠/空白，转小写（与绑定侧同一口径） */
    private static String normalizeDomain(String domain) {
        if (domain == null) {
            return null;
        }
        String value = domain.trim().toLowerCase();
        if (value.startsWith("http://")) {
            value = value.substring(7);
        } else if (value.startsWith("https://")) {
            value = value.substring(8);
        }
        value = value.replaceAll("/+$", "");
        return value.isEmpty() ? null : value;
    }

    /**
     * 获取公开店铺主页
     *
     * @param shopLink 店铺短链后缀
     * @return 公开店铺主页 DTO
     */
    @GetMapping("/{shopLink}")
    @Operation(summary = "公开店铺主页（按短链）")
    public Result<PublicShopHomeDTO> home(
            @PathVariable @Parameter(description = "店铺短链后缀") String shopLink) {
        try {
            // 缓存完整公开主页（含 toPublicHome 转换结果），避免每次请求重复查询
            // shopLinkHistory / shop_info / sys_user（原 toPublicHome 固定 3 次 DB 查询）
            if (shopLink == null || shopLink.trim().isEmpty()) {
                return Result.error(400, "店铺链接不能为空");
            }
            String cacheKey = "public:" + shopLink.trim().toLowerCase();
            PublicShopHomeDTO cached = shopHomeSwrCacheService.get(cacheKey, PublicShopHomeDTO.class,
                    () -> buildPublicHome(shopLink));
            if (cached == null) {
                return Result.error(404, "店铺不存在");
            }
            return Result.success(cached);
        } catch (Exception e) {
            log.error("查询公开店铺主页失败 shopLink={}", shopLink, e);
            return Result.error(500, "查询失败");
        }
    }

    /**
     * 构建公开店铺主页（SWR 缓存的 loader：未命中或后台刷新时调用）。
     * 店铺不存在返回 null（不缓存空值）。
     */
    private PublicShopHomeDTO buildPublicHome(String shopLink) {
        ShopHomeDTO src = shopService.homeByLink(shopLink, null);
        if (src == null || src.getShopId() == null) {
            return null;
        }
        // 隐私店铺保护：相册不公开 + 需要密码 → 不缓存（每次重判，避免私密店铺信息泄漏）
        if (isPrivateShop(src)) {
            return null;
        }
        return toPublicHome(src, shopLink);
    }

    @GetMapping("/{shopLink}/stats/summary")
    @Operation(summary = "公开店铺头部统计摘要")
    public Result<Map<String, Object>> statsSummary(@PathVariable String shopLink) {
        try {
            ShopInfo shop = resolveShopInfoOrNull(shopLink);
            if (shop == null || shop.getId() == null) {
                return Result.error(404, "店铺不存在");
            }
            if (isPrivateShopOwner(shop.getUserId())) {
                return Result.error(403, "该店铺为私密店铺");
            }
            ShopStatDTO stats = shopStatService.getByShopId(shop.getId());
            Map<String, Object> summary = stats.toLegacySummary();
            // 商品总数统一从 ES 商品索引（products）取实测计数，替换会漂移的 shop_stat_view 预聚合值
            summary.put("totalDynamicCount", shopStatService.getShopProductTotal(shop.getUserId()));
            return Result.success(summary);
        } catch (Exception e) {
            log.error("查询公开店铺统计摘要失败 shopLink={}", shopLink, e);
            return Result.error(500, "查询失败");
        }
    }

    /**
     * 获取公开店铺品牌筛选列表（需求11.1-28「风格2 网格 + 品牌侧栏」）。
     *
     * <p>数据源是 {@code system_config} 表的 {@code shop_brand_list} 键（管理端「品牌筛选列表」维护），
     * 属于全站配置、与具体店铺无关，因此这里不按 shopLink 反查店铺：少一次 DB 查询，
     * 也不会因为"店铺不存在"让访客拿到非 200 响应。</p>
     *
     * <p>配置为空 / 非法 JSON / 查询异常 —— 一律返回<b>空数组</b>，绝不 500；
     * 前端拿到空数组即整条品牌栏不渲染。</p>
     *
     * @param shopLink 店铺短链后缀（仅为保持公开接口路径形态一致，不参与查询）
     * @return 品牌筛选列表（已按 sort 升序）
     */
    @GetMapping("/{shopLink}/brands")
    @Operation(summary = "公开店铺品牌筛选列表")
    public Result<List<PublicShopBrandDTO>> brands(
            @PathVariable @Parameter(description = "店铺短链后缀") String shopLink) {
        try {
            return Result.success(shopBrandListConfigService.getBrands());
        } catch (Exception e) {
            log.warn("[PublicShop] 查询品牌筛选列表失败，按空数组处理 shopLink={}", shopLink, e);
            return Result.success(Collections.emptyList());
        }
    }

    /**
     * 获取公开店铺商品列表（分页 + 排序 + 关键字 + 时间/货源/分类筛选）
     */
    @GetMapping("/{shopLink}/products")
    @Operation(summary = "公开店铺商品列表（分页）")
    public Result<ProductPageResult> products(
            @PathVariable String shopLink,
            @RequestParam(value = "page", defaultValue = "1") Integer page,
            @RequestParam(value = "size", defaultValue = "10") Integer size,
            @RequestParam(value = "sortType", defaultValue = "comprehensive") String sortType,
            @RequestParam(value = "priceAscending", defaultValue = "true") Boolean priceAscending,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "startTime", defaultValue = "") String startTime,
            @RequestParam(value = "endTime", defaultValue = "") String endTime,
            @RequestParam(value = "sourceList", required = false) String sourceList,
            @RequestParam(value = "categoryList", required = false) String categoryList,
            @RequestParam(value = "brand", required = false) String brand,
            @RequestParam(value = "sortScope", required = false) String sortScope) {
        long t0 = System.currentTimeMillis();
        log.info("[PublicShop] products 进入 shopLink={} page={} size={}", shopLink, page, size);
        Long shopUserId = resolveShopUserIdOrNull(shopLink);
        log.info("[PublicShop] resolveShopUserIdOrNull 耗时={}ms shopUserId={}", System.currentTimeMillis() - t0, shopUserId);
        if (shopUserId == null) {
            return Result.error(404, "店铺不存在");
        }
        long t1 = System.currentTimeMillis();
        if (isPrivateShopByLink(shopLink)) {
            return Result.error(403, "该店铺为私密店铺");
        }
        log.info("[PublicShop] isPrivateShopByLink 耗时={}ms", System.currentTimeMillis() - t1);
        try {
            ProductPageResult feedbackResult = feedbackCatalogSearch == null ? null : feedbackCatalogSearch.requested(shopUserId, com.example.ht.security.SecurityUserUtil.currentUserIdOrNull(), false);
            if (feedbackResult != null) return Result.success(feedbackResult);
            long t2 = System.currentTimeMillis();
            if (sortType != null) {
                String normalizedKeyword = keyword == null ? "" : keyword.trim();
                String normalizedSourceList = normalizeFilter(sourceList);
                String normalizedCategoryList = normalizeFilter(categoryList);
                // 需求11.1-28：品牌筛选（可选）。空 → 交 null 给 service，SQL 与老版本完全一致。
                String normalizedBrand = normalizeFilter(brand);
                ProductPageResult result;
                switch (sortType.toLowerCase()) {
                    case "new":
                    case "created":
                        // new=上新（今天创建）；created=按发布时间。
                        // 两者同一份 ES 查询（置顶优先 + 创建时间倒序），与店主侧 /product/user/{userId} 的
                        // created 分支完全同源 —— 否则店主在店铺页配的排序对访客不生效。
                        // 统一走 ES（与店主侧同源），ES 侧不做 MySQL 降级
                        result = productService.getNewProductsWithEs(
                                shopUserId, com.example.ht.security.SecurityUserUtil.currentUserIdOrNull(), normalizedKeyword,
                                startTime, endTime, normalizedSourceList, normalizedCategoryList,
                                normalizedBrand, page, size);
                        break;
                    case "price":
                        // 统一走 ES（与店主侧同源），ES 侧不做 MySQL 降级
                        result = productService.getProductsByPriceWithEs(
                                shopUserId, com.example.ht.security.SecurityUserUtil.currentUserIdOrNull(), normalizedKeyword, priceAscending,
                                startTime, endTime, normalizedSourceList, normalizedCategoryList,
                                normalizedBrand, page, size);
                        break;
                    case "updated":
                    case "comprehensive":
                    case "time":
                    default:
                        // updated=按更新时间（店铺页排序弹窗的选项之一）；comprehensive=综合；time=时间轴定位弹窗。
                        // 三者同一份 ES 查询（置顶优先 + 更新时间倒序），与店主侧 updated/comprehensive 同源。
                        // 列表式（风格4）会额外带 sortScope=update：日期列改按"更新日期"分天、时间范围过滤按
                        // updateTime，排序全局按 updateTime 倒序完整重排（日期组不错乱、跨页组内顺序不打断）。
                        result = SORT_SCOPE_UPDATE.equalsIgnoreCase(sortScope)
                                ? productService.getMyShopProductsByUserIdWithEsByUpdateTime(
                                        shopUserId, com.example.ht.security.SecurityUserUtil.currentUserIdOrNull(), normalizedKeyword,
                                        startTime, endTime, normalizedSourceList, normalizedCategoryList,
                                        normalizedBrand, page, size)
                                : productService.getMyShopProductsByUserIdWithEs(
                                        shopUserId, com.example.ht.security.SecurityUserUtil.currentUserIdOrNull(), normalizedKeyword,
                                        startTime, endTime, normalizedSourceList, normalizedCategoryList,
                                        normalizedBrand, page, size);
                        break;
                }
                log.info("[PublicShop] products query 鑰楁椂={}ms total={}ms sortType={}", System.currentTimeMillis() - t2, System.currentTimeMillis() - t0, sortType);
                return Result.success(result);
            }
            // currentUserId=null：复用既有 service，匿名视角
            // 注意：sourceList/categoryList 必须规范化为 ""，避免触发 ProductMapper.xml 中 OGNL 的 null 漏判
            // （xml 中 <if test="source != '[]' and source != ''"> 没有 source != null 判断，
            //  传 null 会让 OGNL 返回 true 进入 LIKE CONCAT('%', null, '%') 分支，全表扫描 + 永远不匹配）
            ProductPageResult result = productService.getMyShopProductsByUserIdWithEs(
                    shopUserId, com.example.ht.security.SecurityUserUtil.currentUserIdOrNull(), keyword,
                    startTime, endTime, normalizeFilter(sourceList), normalizeFilter(categoryList),
                    normalizeFilter(brand), page, size);
            log.info("[PublicShop] getMyShopProductsByUserIdWithEs 耗时={}ms total={}ms", System.currentTimeMillis() - t2, System.currentTimeMillis() - t0);
            return Result.success(result);
        } catch (Exception e) {
            log.error("查询公开店铺商品列表失败 shopLink={}", shopLink, e);
            return Result.error(500, "查询失败");
        }
    }

    /**
     * 获取公开店铺动态统计（匿名/H5 短链）。
     *
     * <p>与小程序 /product/dynamic/stats 统计口径保持一致，但不要求登录。</p>
     */
    @GetMapping("/{shopLink}/dynamic/stats")
    @Operation(summary = "公开店铺动态统计")
    public Result<DynamicStatsDTO> dynamicStats(@PathVariable String shopLink) {
        Long shopUserId = resolveShopUserIdOrNull(shopLink);
        if (shopUserId == null) {
            return Result.error(404, "店铺不存在");
        }
        if (isPrivateShopByLink(shopLink)) {
            return Result.error(403, "该店铺为私密店铺");
        }
        try {
            ShopStatDTO stat = shopStatService.getByUserId(shopUserId);
            DynamicStatsDTO result = new DynamicStatsDTO();
            // 商品总数统一从 ES 商品索引（products）取实测计数，替换会漂移的 shop_stat_view 预聚合值
            result.setTotalDynamicCount((int) shopStatService.getShopProductTotal(shopUserId));
            result.setTodayDynamicCount(stat.getDynamicNum().intValue());
            return Result.success(200, "查询成功", result);
        } catch (Exception e) {
            log.error("查询公开店铺动态统计失败 shopLink={}", shopLink, e);
            return Result.error(500, "查询失败");
        }
    }

    /**
     * 获取公开店铺人气（匿名/H5 短链）。
     */
    @GetMapping("/{shopLink}/visit-count")
    @Operation(summary = "公开店铺访问总次数")
    public Result<Long> visitCount(@PathVariable String shopLink) {
        Long shopUserId = resolveShopUserIdOrNull(shopLink);
        if (shopUserId == null) {
            return Result.error(404, "店铺不存在");
        }
        if (isPrivateShopByLink(shopLink)) {
            return Result.error(403, "该店铺为私密店铺");
        }
        try {
            return Result.success(200, "查询成功",
                    shopStatService.getByUserId(shopUserId).getDisplayPopularity());
        } catch (Exception e) {
            log.error("查询公开店铺人气失败 shopLink={}", shopLink, e);
            return Result.error(500, "查询失败");
        }
    }

    /**
     * 获取公开店铺置顶商品列表（分页）。
     *
     * <p><b>需求背景（三-9「置顶商品 web 展示异常」）</b>：外链 Web 店铺的访客没有 token，
     * 前端置顶区原先调用的是店主侧 {@code GET /product/user/{userId}/pinned}，
     * 该接口既不在 {@link com.example.ht.security.JwtAuthenticationFilter} 的匿名白名单里，
     * 也不在 my-shop {@code utils/http.js} 的匿名白名单里 —— 匿名请求要么 401、要么被前端
     * 鉴权门卫直接拦下不发，结果 {@code pinnedProducts} 恒为空：
     * 置顶区只能靠"当前已加载的首屏列表里恰好带 isPinned 的几件"凑，超过一页的置顶看不到，
     * 点「加载全部商品」进入的置顶列表页（dateProducts?mode=pinned）更是直接空白。</p>
     *
     * <p><b>安全边界</b>（与同类公开接口完全一致，不新增暴露面）：</p>
     * <ul>
     *   <li>查询范围只能由 shopLink 解析出的 shopUserId 决定，调用方无法通过参数看别家店铺；</li>
     *   <li>店铺不存在返 404，私密店铺（相册设密）返 403，与 {@code /{shopLink}/products} 同口径；</li>
     *   <li>返回的仍是 {@link ProductPageResult}，只走店铺商品原有增强/脱敏链路，
     *       不额外下发店主私有字段；</li>
     *   <li>匿名视角 {@code currentUserId} 固定传 null，与 {@code /{shopLink}/products} 一致。</li>
     * </ul>
     *
     * <p><b>为什么不降级 MySQL</b>：与店主侧 {@code ProductController#/user/{userId}/pinned} 保持
     * 同一口径 —— 数据库只写不读，置顶查询只走 ES；ES 抖动时返回 500，前端已有兜底，
     * 表现为"置顶区暂不显示"，不会展示错误数据。</p>
     *
     * @param shopLink 店铺短链后缀（相册后缀）
     * @param page     页码，从 1 开始，非法值按 1 处理
     * @param size     每页条数，非法值按 10 处理，上限 500（与店主侧一致）
     * @return 置顶商品分页结果（无置顶商品时返回空列表而不是错误）
     */
    @GetMapping("/{shopLink}/pinned")
    @Operation(summary = "公开店铺置顶商品列表（分页）")
    public Result<ProductPageResult> pinned(
            @PathVariable @Parameter(description = "店铺短链后缀") String shopLink,
            @RequestParam(value = "page", defaultValue = "1") Integer page,
            @RequestParam(value = "size", defaultValue = "10") Integer size) {
        Long shopUserId = resolveShopUserIdOrNull(shopLink);
        if (shopUserId == null) {
            return Result.error(404, "店铺不存在");
        }
        if (isPrivateShopByLink(shopLink)) {
            return Result.error(403, "该店铺为私密店铺");
        }
        // 分页参数夹取：与 ProductController#getPinnedProductsByUserId 同一口径，
        // 避免 page=0 / size=0 或超大 size 打到 ES（空页 / 巨量回表）。
        int safePage = (page == null || page <= 0) ? 1 : page;
        int safeSize = (size == null || size <= 0) ? 10 : size;
        if (safeSize > 500) {
            safeSize = 500;
        }
        try {
            ProductPageResult result = productService.getPinnedProductsByUserIdWithEs(
                    shopUserId, null, safePage, safeSize);
            return Result.success(result);
        } catch (Exception e) {
            // 不把 ES 异常细节抛给匿名访客，只记录日志；前端按"置顶区暂不显示"兜底。
            log.error("[PublicShop] 查询公开店铺置顶商品失败 shopLink={}", shopLink, e);
            return Result.error(500, "查询失败");
        }
    }

    /**
     * 获取公开店铺商品总数
     */
    @GetMapping("/{shopLink}/products/count")
    @Operation(summary = "公开店铺商品总数")
    public Result<Long> productsCount(
            @PathVariable String shopLink,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "startTime", defaultValue = "") String startTime,
            @RequestParam(value = "endTime", defaultValue = "") String endTime,
            @RequestParam(value = "sourceList", required = false) String sourceList,
            @RequestParam(value = "categoryList", required = false) String categoryList) {
        long t0 = System.currentTimeMillis();
        log.info("[PublicShop] products/count 进入 shopLink={}", shopLink);
        Long shopUserId = resolveShopUserIdOrNull(shopLink);
        log.info("[PublicShop] count.resolveShopUserIdOrNull 耗时={}ms shopUserId={}", System.currentTimeMillis() - t0, shopUserId);
        if (shopUserId == null) {
            return Result.error(404, "店铺不存在");
        }
        long t1 = System.currentTimeMillis();
        if (isPrivateShopByLink(shopLink)) {
            return Result.error(403, "该店铺为私密店铺");
        }
        log.info("[PublicShop] count.isPrivateShopByLink 耗时={}ms", System.currentTimeMillis() - t1);
        try {
            long t2 = System.currentTimeMillis();
            // sourceList/categoryList 规范化为 ""，原因同 products 接口（避免 mapper xml OGNL null 漏判）
            long count = productService.countMyShopProductsByUserId(
                    shopUserId, com.example.ht.security.SecurityUserUtil.currentUserIdOrNull(), keyword,
                    startTime, endTime, normalizeFilter(sourceList), normalizeFilter(categoryList));
            log.info("[PublicShop] countMyShopProductsByUserId 耗时={}ms total={}ms", System.currentTimeMillis() - t2, System.currentTimeMillis() - t0);
            return Result.success(count);
        } catch (Exception e) {
            log.error("查询公开店铺商品总数失败 shopLink={}", shopLink, e);
            return Result.error(500, "查询失败");
        }
    }

    /**
     * 获取公开店铺分类树
     */
    @GetMapping("/{shopLink}/categories")
    @Operation(summary = "公开店铺分类树")
    public Result<List<ProductCategory>> categories(@PathVariable String shopLink) {
        Long shopUserId = resolveShopUserIdOrNull(shopLink);
        if (shopUserId == null) {
            return Result.error(404, "店铺不存在");
        }
        if (isPrivateShopByLink(shopLink)) {
            return Result.error(403, "该店铺为私密店铺");
        }
        try {
            List<ProductCategory> tree = productCategoryService.getCategoryTree(shopUserId);
            return Result.success(tree);
        } catch (Exception e) {
            log.error("查询公开店铺分类树失败 shopLink={}", shopLink, e);
            return Result.error(500, "查询失败");
        }
    }

    /**
     * 获取公开店铺的「来源」（供货商）候选列表
     *
     * <p><b>新增 2026-10-29｜筛选弹窗「来源」必须按被浏览店铺取数</b></p>
     *
     * <p>背景：小程序筛选弹窗的来源候选原本固定请求 {@code /customer/tag/suppliers}，
     * 那个接口只能按<b>登录用户</b>聚合来源（{@code sys_product_source_user} 按 user_id 查），
     * 于是访客在别人店铺里看到的来源全是自己的，选中后拿自己的供货商 id 去匹配这家店的商品
     * {@code sourceList}，必然筛空；匿名访客更是直接 401。</p>
     *
     * <p>口径：按 shopLink 解析出店主 userId，再复用
     * {@link com.example.ht.customertag.service.CustomerTagService#getSuppliers}
     * （该方法的入参本来就是"要按谁的 id 聚合"，内部走
     * {@code sys_product_source_user.selectSupplierIdsByUserId}），
     * 返回结构与 {@code /customer/tag/suppliers} 完全一致（list/total/page/size/totalPages），
     * 前端只需换 URL，无需适配。</p>
     *
     * <p>安全：不是新增数据暴露面 —— 同样的供货商 id 本来就在公开商品列表的商品
     * {@code sourceList} 字段里；这里只额外带上昵称/头像便于选择。
     * 私密店铺与商品列表同口径直接 403，避免绕过相册密码。</p>
     *
     * @param shopLink    店铺链接标识
     * @param page        页码，从 1 开始
     * @param size        每页条数（限制 1~50）
     * @param searchWords 昵称/账号关键词
     */
    @GetMapping("/{shopLink}/suppliers")
    @Operation(summary = "公开店铺来源（供货商）列表")
    public Result<?> suppliers(
            @PathVariable String shopLink,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "") String searchWords) {
        Long shopUserId = resolveShopUserIdOrNull(shopLink);
        if (shopUserId == null) {
            return Result.error(404, "店铺不存在");
        }
        if (isPrivateShopByLink(shopLink)) {
            return Result.error(403, "该店铺为私密店铺");
        }
        // 分页兜底：page 至少 1，size 限 1~50（getSuppliers 是"先全量聚合再内存分页"）
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 50);
        try {
            return customerTagService.getSuppliers(shopUserId, safePage, safeSize, searchWords);
        } catch (Exception e) {
            log.error("查询公开店铺来源列表失败 shopLink={}", shopLink, e);
            return Result.error(500, "查询失败");
        }
    }

    /**
     * 获取公开店铺商品详情
     *
     * <p>必须校验商品归属：商品的 createUserId 必须等于 shopLink 解析出的 shopUserId，
     * 否则即使知道 productId 也不该跨店铺访问。</p>
     */
    @GetMapping("/{shopLink}/products/{productId}")
    @Operation(summary = "公开店铺商品详情")
    public Result<PublicProductDetailDTO> productDetail(
            @PathVariable String shopLink,
            @PathVariable Long productId) {
        Long shopUserId = resolveShopUserIdOrNull(shopLink);
        if (shopUserId == null) {
            return Result.error(404, "店铺不存在");
        }
        if (isPrivateShopByLink(shopLink)) {
            return Result.error(403, "该店铺为私密店铺");
        }
        try {
            ProductDetailDTO src = productService.getProductDetailById(productId);
            if (src == null || src.getId() == null) {
                return Result.error(404, "商品不存在");
            }
            // 归属校验：商品必须属于该店铺
            if (src.getCreateUserId() == null || !src.getCreateUserId().equals(shopUserId)) {
                return Result.error(404, "商品不存在");
            }
            // 仅展示已上架（status=1）；其他状态对游客视为不存在
            if (src.getStatus() == null || src.getStatus() != 1) {
                return Result.error(404, "商品不存在");
            }
            Product entity = productService.getProductById(productId);
            if (entity == null || !productService.canReadProduct(entity, com.example.ht.security.SecurityUserUtil.currentUserIdOrNull())) return Result.error(404, "商品不存在");
            src.setPurchaseActionsVisible(productPriceService.hasPurchaseActions(entity, com.example.ht.security.SecurityUserUtil.currentUserIdOrNull()));
            src.setPrice(productPriceService.toVisitorPrice(entity, com.example.ht.security.SecurityUserUtil.currentUserIdOrNull()));
            src.setPrice1(null);
            src.setPrice2(null);
            src.setPrice3(null);
            src.setPrice4(null);
            return Result.success(toPublicDetail(src, shopLink));
        } catch (Exception e) {
            log.error("查询公开商品详情失败 shopLink={} productId={}", shopLink, productId, e);
            return Result.error(500, "查询失败");
        }
    }

    /**
     * 公开店铺以图搜图。
     *
     * <p>游客入口由后端按 shopLink 解析店主并强制限制搜索范围。
     * 单文件最大 5MB，不做业务次数限制。</p>
     *
     * <p>排序/筛选参数（图六）：{@code sortType}、{@code priceAscending}、{@code startTime}、
     * {@code endTime}、{@code sourceList}、{@code categoryList} 与主站
     * {@code POST /product/searchByImage} 同名同义，且复用同一套 Service 实现
     * （{@code ProductServiceImpl#searchProductsByImage}）；店铺范围仍由 shopLink 强制注入，
     * 调用方无法通过这些参数扩大可见商品集合。</p>
     *
     * <p>关键词（2026-10 新增）：{@code keyword} 与主站同名同义，只对"同一店铺内"的商品做
     * 标题/搜索码/货号收窄，不改变可见商品集合的边界。</p>
     */
    @PostMapping("/{shopLink}/search-by-image")
    @Operation(summary = "公开店铺以图搜图")
    public Result<ProductImageSearchResultDTO> searchByImage(
            @PathVariable String shopLink,
            @RequestParam("image") MultipartFile image,
            // 2026-10 新增：与主站 /product/searchByImage 的 keyword 同名同义，
            // 游客在店铺页用相机搜图时，搜索框里的内容同样要参与筛选。
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "page", defaultValue = "1") Integer page,
            @RequestParam(value = "size", defaultValue = "20") Integer size,
            @RequestParam(value = "candidateId", required = false) String candidateId,
            @RequestParam(value = "queryVariant", required = false) String queryVariant,
            @RequestParam(value = "similarityThreshold", defaultValue = "0.7") Double similarityThreshold,
            @RequestParam(value = "onlyInStock", defaultValue = "false") Boolean onlyInStock,
            // 图六：排序与筛选，参数名/默认值与主站 ProductController#searchProductsByImage 完全一致。
            // 此前公开店铺图搜只声明到 onlyInStock，店铺页发出的 sortType/priceAscending/startTime/
            // endTime/sourceList/categoryList 被 Spring 静默丢弃，导致店铺小分类/大分类/时间组筛选看似无效。
            // 安全边界：这里刻意不暴露 searchScope/targetUserId —— 搜索范围始终由 shopLink 解析出的
            // shopUserId 强制注入（见下方 setCurrentUserId/setSearchScope/setTargetUserId），
            // 新增参数只影响"同一店铺内"的筛选与排序，不改变可见商品集合的边界。
            @RequestParam(value = "sortType", defaultValue = "comprehensive") String sortType,
            @RequestParam(value = "priceAscending", defaultValue = "true") Boolean priceAscending,
            @RequestParam(value = "startTime", defaultValue = "") String startTime,
            @RequestParam(value = "endTime", defaultValue = "") String endTime,
            @RequestParam(value = "sourceList", defaultValue = "") String sourceList,
            @RequestParam(value = "categoryList", defaultValue = "") String categoryList) {
        Long shopUserId = resolveShopUserIdOrNull(shopLink);
        if (shopUserId == null) {
            return Result.error(404, "店铺不存在");
        }
        if (isPrivateShopByLink(shopLink)) {
            return Result.error(403, "该店铺为私密店铺");
        }
        if (image == null || image.isEmpty()) {
            return Result.error(400, "图片不能为空");
        }
        if (image.getSize() > GUEST_IMAGE_SEARCH_MAX_SIZE) {
            return Result.error(400, "图片不能超过5MB");
        }

        try {
            ProductImageSearchDTO dto = new ProductImageSearchDTO();
            dto.setImage(image);
            // 2026-10 新增：关键词透传（标题/搜索码/货号模糊匹配，与图片相似度"且"的关系）。
            // 与下方 sortType 等筛选一致先规范化为空串，非法/空值由 service 侧按"不筛选"降级。
            dto.setKeyword(normalizeFilter(keyword));
            dto.setCategory(category);
            dto.setPage(page);
            dto.setSize(size);
            dto.setSimilarityThreshold(similarityThreshold);
            dto.setOnlyInStock(onlyInStock);
            Long actualViewer = com.example.ht.security.SecurityUserUtil.currentUserIdOrNull();
            dto.setCurrentUserId(actualViewer);
            dto.setSearchScope("shop");
            dto.setTargetUserId(shopUserId);
            dto.setCandidateId(candidateId);
            dto.setQueryVariant(queryVariant);
            // 图六：排序/筛选透传，复用主站 /product/searchByImage 的同一套 Service 实现
            // （ProductServiceImpl#applyImageSearchSort / filterImageSearchProducts / JSON_OVERLAPS 时间窗），
            // 空串统一规范化，非法值由 service 侧解析失败后按"不筛选"降级，不抛 500。
            dto.setSortType(sortType);
            dto.setPriceAscending(priceAscending);
            dto.setStartTime(normalizeFilter(startTime));
            dto.setEndTime(normalizeFilter(endTime));
            dto.setSourceList(normalizeFilter(sourceList));
            dto.setCategoryList(normalizeFilter(categoryList));

            ProductImageSearchResultDTO result = productService.searchProductsByImage(dto);
            return Result.success(200, "以图搜图成功", result);
        } catch (BusinessException e) {
            log.warn("公开店铺以图搜图业务失败 shopLink={}, code={}, message={}",
                    shopLink, e.getCode(), e.getMessage());
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("公开店铺以图搜图失败 shopLink={}", shopLink, e);
            return Result.error(500, "图片搜索失败，请稍后重试");
        }
    }

    // ---------------- 内部辅助 ----------------

    /**
     * 根据 shopLink 解析 shopOwner 的 userId（不暴露给前端，仅供 service 调用）
     */
    private Long resolveShopUserIdOrNull(String shopLink) {
        ShopInfo info = resolveShopInfoOrNull(shopLink);
        return info == null ? null : info.getUserId();
    }

    private ShopInfo resolveShopInfoOrNull(String shopLink) {
        if (shopLink == null || shopLink.trim().isEmpty()) {
            return null;
        }
        String normalized = shopLink.trim().toLowerCase();
        ShopInfo info = shopInfoMapper.selectByLink(normalized);
        if (info == null) {
            info = shopLinkHistoryMapper.selectShopByHistoryLink(normalized);
        }
        return info;
    }

    /**
     * 隐私店铺判定：通过 homeByLink 拿 albumVisibility/needPassword
     *
     * <p>之所以不直接读 ShopInfo —— 这两个字段实际存在 user 表里，
     * ShopServiceImpl.buildHomeDTO 内部才会从 userMapper 取出。</p>
     */
    private boolean isPrivateShopByLink(String shopLink) {
        ShopInfo shop = resolveShopInfoOrNull(shopLink);
        return shop != null && isPrivateShopOwner(shop.getUserId());
    }

    private boolean isPrivateShopOwner(Long userId) {
        if (userId == null) {
            return false;
        }
        User owner = userMapper.selectById(userId);
        return owner != null
                && owner.getAlbumVisibility() != null
                && owner.getAlbumVisibility() == 1
                && owner.getAlbumPassword() != null
                && !owner.getAlbumPassword().isEmpty();
    }

    private boolean isPrivateShop(ShopHomeDTO dto) {
        Integer visibility = dto.getAlbumVisibility();
        Boolean needPassword = dto.getNeedPassword();
        return visibility != null && visibility == 1
                && Boolean.TRUE.equals(needPassword);
    }

    /**
     * 把可能为 null 的筛选参数规范化为空串。
     *
     * <p>仅服务于 ProductMapper.xml 中带有
     * {@code <if test="source != '[]' and source != ''">} / 同形 category 判断的查询语句 ——
     * 该 OGNL 表达式漏判了 null（{@code null != '[]'} 与 {@code null != ''} 均为 true），
     * 一旦传 null 进去，会拼出 {@code AND p.source_ids LIKE CONCAT('%', null, '%')}，
     * 触发全表扫描 + 永远不匹配，几十万行的店铺会卡到 60s+ 才返回空集合。
     * 在 controller 层拦截转 ""，可让 {@code source != ''} 命中而 if 整体为 false，跳过 LIKE 子句。</p>
     */
    private String normalizeFilter(String value) {
        return value == null ? "" : value;
    }

    /**
     * 该后缀的 shop_link_history 行是否有真实内容（4 字段全空视为"没有独立 SEO 配置"）。
     *
     * <p>用于区分两种情况：<br>
     * 1) 有内容 —— 这是该后缀自己的标题/图标配置，按它自己的值返回；<br>
     * 2) 全空 —— 多为 {@code ShopServiceImpl#saveShopLinkHistory} 为旧后缀补的空行，
     * 此时应保留 {@link ShopHomeDTO}（当前店铺链接的生效值）而不是把字段抹成 null。</p>
     */
    private static boolean hasAnyShopLinkMeta(ShopLinkHistory meta) {
        return meta != null && (StringUtils.hasText(meta.getLinkTitle())
                || StringUtils.hasText(meta.getLinkIcon())
                || StringUtils.hasText(meta.getLinkKeywords())
                || StringUtils.hasText(meta.getLinkDescription()));
    }

    private PublicShopHomeDTO toPublicHome(ShopHomeDTO src, String requestedShopLink) {
        PublicShopHomeDTO dto = new PublicShopHomeDTO();
        // 只 copy 我们声明的公开字段；canManage/allowUpdate/allowToggleStatus 不会被复制（PublicShopHomeDTO 没这些字段）
        BeanUtils.copyProperties(src, dto);
        // 需求11.1-21：链接店铺（相册网址 / 分享进店）的分享海报要显示"店主码"。
        // 【只读已存码，绝不触发生成】src.shopQrCode 由 ShopServiceImpl#buildHomeDTO 从
        // shop_info.shop_qr_code_doc_id（解析成 URL）/ shop_info.shop_qr_code 读出来的存量值，
        // 这里只是把它暴露给公开接口；本类<b>严禁</b>调用 wxQrCodeService.generateShopQrCodeBytes(...)，
        // 否则匿名可访问的 /public/** 就成了微信小程序码生成入口（配额/滥用风险）。
        // 存量为空时给 null，前端走"暂无法生成二维码"明确空态。
        // 注：BeanUtils.copyProperties 对同名字段本来就会自动复制，这里显式再赋一次是为了把
        // "只读已存码"这个契约写在暴露点上，同时把空白串统一收敛成 null。
        String ownerQrCode = src.getShopQrCode();
        dto.setShopQrCode(StringUtils.hasText(ownerQrCode) ? ownerQrCode.trim() : null);
        // 需求 8：公开主页后续既要补店主信息、又要读店铺级按钮模式，统一解析一次 ShopInfo，
        // 避免同一请求重复查 shop_info。解析失败不阻塞主页，按钮配置会自然降级到平台默认。
        ShopInfo resolvedShopInfo = null;
        try {
            String lookupLink = StringUtils.hasText(requestedShopLink) ? requestedShopLink : src.getShopLink();
            resolvedShopInfo = resolveShopInfoOrNull(lookupLink);
        } catch (Exception e) {
            log.warn("[PublicShop] 解析店铺信息失败，店主信息与店铺级按钮配置将降级 shopLink={}", requestedShopLink, e);
        }
        try {
            String normalizedLink = requestedShopLink == null ? "" : requestedShopLink.trim().toLowerCase();
            // 版本标记：本响应已带 requestedLink*（恒为非 null；null 字段会被 Jackson 全局
            // non_null 省略，前端无法用"字段存在性"判断后端是否升级，见 PublicShopHomeDTO 注释）
            dto.setRequestedLinkMetaProvided(Boolean.TRUE);
            ShopLinkDefaultConfigService.ShopLinkDefaults linkDefaults = shopLinkDefaultConfigService.getDefaults();
            ShopLinkHistory linkMeta = normalizedLink.isEmpty() ? null : shopLinkHistoryMapper.selectByShopLink(normalizedLink);
            // 需求16 修复：只有该后缀真的存在 SEO 内容时才覆盖。
            // 历史后缀可能是 saveShopLinkHistory 补的空行（4 字段全 null），
            // 若不加判断会把 BeanUtils 从 src 带过来的"当前店铺链接的生效值"整体抹成 null。
            if (linkMeta != null && hasAnyShopLinkMeta(linkMeta)) {
                // 需求11：商家为空回退管理端默认值（默认值也没有则 null）
                dto.setLinkTitle(linkDefaults.effectiveTitle(linkMeta.getLinkTitle()));
                dto.setLinkIcon(shopLinkIconResolver.resolve(linkDefaults.effectiveIcon(linkMeta.getLinkIcon())));
                dto.setLinkKeywords(linkDefaults.effectiveKeywords(linkMeta.getLinkKeywords()));
                dto.setLinkDescription(linkDefaults.effectiveDescription(linkMeta.getLinkDescription()));
            }
            // 甲方 2026-09-23「H5 打开显示标题不是配的链接标题」：额外回传"本次请求后缀上商家自填的值"
            // （不做管理端默认值回退）。H5 链接店铺页会把访客从"客户打开的后缀"跳到"店铺当前后缀"，
            // 跳转后页面按当前后缀重新取数，前端只有拿到这份"商家自填值"才能在跳转后继续用
            // 客户打开的那个后缀上配的标题，同时不会用默认值盖掉当前后缀上商家真配的值。
            if (linkMeta != null) {
                String requestedTitle = ShopLinkDefaultConfigService.trimToNull(linkMeta.getLinkTitle());
                String requestedIcon = ShopLinkDefaultConfigService.trimToNull(linkMeta.getLinkIcon());
                String requestedKeywords = ShopLinkDefaultConfigService.trimToNull(linkMeta.getLinkKeywords());
                String requestedDescription = ShopLinkDefaultConfigService.trimToNull(linkMeta.getLinkDescription());
                if (requestedTitle != null) {
                    dto.setRequestedLinkTitle(requestedTitle);
                }
                if (requestedIcon != null) {
                    dto.setRequestedLinkIcon(shopLinkIconResolver.resolve(requestedIcon));
                }
                if (requestedKeywords != null) {
                    dto.setRequestedLinkKeywords(requestedKeywords);
                }
                if (requestedDescription != null) {
                    dto.setRequestedLinkDescription(requestedDescription);
                }
            }
        } catch (Exception e) {
            log.warn("[PublicShop] 填充链接标题/图标失败 shopLink={}", requestedShopLink, e);
        }
        // 补 ownerNickname / ownerAvatar：通过 shopLink 反查 ShopInfo 拿 userId，再查 sys_user 取昵称头像。
        // 仅暴露这两个公开字段，绝不返回 userId/phone/openid 等敏感数据。
        // 任何一步失败都静默降级（前端会用占位头像/默认昵称），不阻塞主流程。
        try {
            if (src.getShopLink() != null && !src.getShopLink().isEmpty()) {
                // 复用上面已解析的店铺行；只有解析失败时才按当前后缀再兜底查一次。
                ShopInfo info = resolvedShopInfo != null ? resolvedShopInfo : resolveShopInfoOrNull(src.getShopLink());
                if (info != null && info.getUserId() != null) {
                    User owner = userMapper.selectById(info.getUserId());
                    if (owner != null) {
                        dto.setOwnerNickname(owner.getNickname());
                        dto.setOwnerAvatar(owner.getAvatarUrl());
                        // 需求7「店铺界面展示 VIP 标识」：分享链接/匿名访问同样需要会员标识。
                        // 只暴露布尔值与图标 URL，不返回套餐名、等级、到期时间等敏感信息。
                        dto.setOwnerIsVip(isVipActive(owner));
                        dto.setOwnerVipIconUrl(resolveOwnerVipIconUrl(owner));
                    }
                }
            }
        } catch (Exception e) {
            log.warn("[PublicShop] 填充店主信息失败 shopLink={}", src.getShopLink(), e);
        }
        // 需求11.1-26：访客按钮登录模式（模式1=需要登录 / 模式2=跳转我们自己的小程序对应界面）。
        // 需求 8：按当前店铺读取，优先级为 shop_info 覆盖 > system_config 平台默认 > 内置默认。
        // 该配置只对"访客侧"接口生效，ShopHomeDTO（店主侧）不返回这 3 个字段，
        // 所以 BeanUtils.copyProperties 不会写到这里；仍放在 copy 之后赋值，避免将来误覆盖。
        try {
            ShopLinkButtonLoginConfigService.ShopLinkButtonLoginConfig buttonLoginConfig =
                    shopLinkButtonLoginConfigService.getConfig(resolvedShopInfo);
            dto.setButtonLoginMode(buttonLoginConfig.getButtonLoginMode());
            dto.setButtonJumpAppId(buttonLoginConfig.getButtonJumpAppId());
            dto.setButtonJumpPaths(buttonLoginConfig.getButtonJumpPaths());
        } catch (Exception e) {
            // 配置读取异常时降级为模式1（老的"需要登录"行为），绝不因此让访客接口报错
            log.warn("[PublicShop] 填充访客按钮登录模式失败，降级为需要登录 shopLink={}", requestedShopLink, e);
            dto.setButtonLoginMode(ShopLinkButtonLoginConfigService.MODE_LOGIN_REQUIRED);
            dto.setButtonJumpAppId(ShopLinkButtonLoginConfigService.DEFAULT_JUMP_APP_ID);
            dto.setButtonJumpPaths(ShopLinkButtonLoginConfigService.builtInJumpPaths());
        }
        // 【新增 2026-10-23｜需求三-9「列表头部复用店铺装修头部样式」】
        // 补装修数据（signBoard / moduleList），供无 token 的 H5 访客页（宝贝列表页等）复用店铺门头。
        // 背景：装修配置原本只有 GET /shop/decorate/{shopId}，该接口需登录（匿名 401），
        //   访客拿不到门头数据 → 只能显示原生导航栏 + 搜索条，与店铺页装修门头两套。
        // 口径：
        //   · signBoard 在服务端解析成对象再下发（店铺页拿到的是字符串需自己 parse，这里省掉前端解析）；
        //   · moduleList 过滤掉 privacyType == "private" 的模块（店主设为不公开的模块），
        //     与前端 ShopDecorateView.vue 的可见性判断同口径，避免把私有模块泄漏给匿名访客；
        //   · 只读、无副作用；任何异常静默降级为 null/空数组，绝不影响主页其它字段与接口可用性。
        try {
            Long decorateShopId = resolvedShopInfo != null ? resolvedShopInfo.getUserId() : null;
            if (decorateShopId != null) {
                com.example.ht.shop.entity.ShopDecorate decorate =
                        shopDecorateService.getByShopId(decorateShopId);
                if (decorate != null) {
                    dto.setSignBoard(parseJsonToObject(decorate.getSignBoard()));
                    dto.setModuleList(filterPublicModules(parseJsonToArray(decorate.getModuleList())));
                }
            }
        } catch (Exception e) {
            log.warn("[PublicShop] 填充店铺装修数据失败，降级为不含门头 shopLink={}", requestedShopLink, e);
        }
        return dto;
    }

    /**
     * 把装修配置里的 JSON 字符串解析成对象（需求三-9）。
     *
     * <p>装修表 {@code shop_decorate} 的 signBoard / moduleList / splashPoster 都是
     * JSON 字符串列，公开接口下发给前端前统一在这里解析，避免每个调用页面各写一次 JSON.parse。
     * 空串 / null / 非法 JSON 一律返回 null，由调用方按"未配置"处理，绝不抛异常。</p>
     *
     * @param json 原始 JSON 字符串（可为 null/空）
     * @return 解析后的对象；解析不出来时 null
     */
    private Object parseJsonToObject(String json) {
        if (!StringUtils.hasText(json)) {
            return null;
        }
        try {
            return cn.hutool.json.JSONUtil.parse(json.trim());
        } catch (Exception e) {
            log.warn("[PublicShop] 解析装修 JSON 失败，按未配置处理", e);
            return null;
        }
    }

    /**
     * 把装修模块列表的 JSON 字符串解析成 List（需求三-9）。
     *
     * @param json 原始 JSON 数组字符串（可为 null/空）
     * @return 解析后的列表；解析不出来时返回空列表（不返回 null，前端无需判空）
     */
    private List<Object> parseJsonToArray(String json) {
        if (!StringUtils.hasText(json)) {
            return Collections.emptyList();
        }
        try {
            cn.hutool.json.JSONArray arr = cn.hutool.json.JSONUtil.parseArray(json.trim());
            if (arr == null || arr.isEmpty()) {
                return Collections.emptyList();
            }
            // 显式遍历取元素：JSONArray 的迭代器元素类型依赖内部实现，
            // 直接 new ArrayList<>(arr) 在部分 hutool 版本会触发类型/序列化告警，
            // 逐个 get() 出来放进 ArrayList 最稳（元素本身就是 JSONObject/JSONArray/基本类型）。
            List<Object> list = new java.util.ArrayList<>(arr.size());
            for (int i = 0; i < arr.size(); i++) {
                list.add(arr.get(i));
            }
            return list;
        } catch (Exception e) {
            log.warn("[PublicShop] 解析装修模块列表失败，按空列表处理", e);
            return Collections.emptyList();
        }
    }

    /**
     * 过滤掉店主设为「不公开」的装修模块（需求三-9）。
     *
     * <p>装修模块支持 {@code privacyType}：{@code private} = 仅店主可见，
     * 其它（含缺省）= 公开。公开接口是匿名可访问的，必须在这里剔除私有模块，
     * 口径与前端 {@code ShopDecorateView.vue#visibleModuleList}
     * （{@code pt === 'private' ? isMine : true}）保持一致。</p>
     *
     * @param modules 已解析的模块列表（可为 null）
     * @return 只含公开模块的列表；入参为空时返回空列表
     */
    private List<Object> filterPublicModules(List<Object> modules) {
        if (modules == null || modules.isEmpty()) {
            return Collections.emptyList();
        }
        List<Object> result = new java.util.ArrayList<>(modules.size());
        for (Object mod : modules) {
            if (!(mod instanceof cn.hutool.json.JSONObject)) {
                // 结构异常的元素（非对象）直接跳过，避免下发无法渲染的脏数据
                continue;
            }
            cn.hutool.json.JSONObject obj = (cn.hutool.json.JSONObject) mod;
            String privacyType = obj.getStr("privacyType");
            if (privacyType != null && "private".equalsIgnoreCase(privacyType.trim())) {
                continue;
            }
            result.add(obj);
        }
        return result;
    }

    /**
     * 判断店主当前是否为「有效 VIP」。
     *
     * <p>口径与 {@code MembershipServiceImpl#getCurrentMembership} 保持一致：
     * is_vip=1 且 vip_expire_time 晚于当前时间才算有效。
     * 不能只看 is_vip 标记，否则已过期但标记尚未清理的账号会在店铺页继续挂 VIP 标识。</p>
     *
     * @param owner 店主用户实体（调用方已保证非 null）
     * @return true=当前有效 VIP
     */
    private boolean isVipActive(User owner) {
        return owner.getIsVip() != null
                && owner.getIsVip() == 1
                && owner.getVipExpireTime() != null
                && owner.getVipExpireTime().isAfter(LocalDateTime.now());
    }

    /**
     * 解析店主的 VIP 套餐图标 URL（公开展示用）。
     *
     * <p>取值链路与 {@code UserProfileController#convertToDTO} 完全一致：
     * user.package_id → admin_package.icon_doc_id → sys_doc 可访问 URL。
     * 任一环节缺失或异常都返回 null，前端回退本地 /static/viptag.png，
     * 保证公开接口不因为图标问题报错或阻塞店铺页渲染。</p>
     *
     * @param owner 店主用户实体
     * @return 可直接用于 image src 的 URL；取不到时为 null
     */
    private String resolveOwnerVipIconUrl(User owner) {
        if (owner.getPackageId() == null) {
            return null;
        }
        try {
            AdminPackage adminPackage = adminPackageService.getById(owner.getPackageId());
            if (adminPackage == null || adminPackage.getIconDocId() == null) {
                return null;
            }
            return sysDocService.resolveAccessUrl(sysDocService.getById(adminPackage.getIconDocId()));
        } catch (Exception e) {
            // 图标解析失败只影响标识图片，不能影响店铺主页主流程
            log.warn("[PublicShop] 解析店主VIP图标失败 userId={}, packageId={}",
                    owner.getId(), owner.getPackageId(), e);
            return null;
        }
    }

    private PublicProductDetailDTO toPublicDetail(ProductDetailDTO src, String requestedShopLink) {
        PublicProductDetailDTO dto = new PublicProductDetailDTO();
        // 同名字段自动 copy；createUserId/viewer/hideDescPrice/autoFillPrice/hideContact/priceMarkup* 因目标 DTO 没声明，自然不会被 copy
        BeanUtils.copyProperties(src, dto);
        try {
            ShopInfo info = resolveShopInfoOrNull(requestedShopLink);
            if (info != null) {
                dto.setShopName(info.getShopName());
                dto.setShopLogo(info.getShopLogo());
                dto.setShopLink(info.getShopLink());
                if (info.getUserId() != null) {
                    User owner = userMapper.selectById(info.getUserId());
                    if (owner != null) {
                        dto.setOwnerNickname(owner.getNickname());
                        dto.setOwnerAvatar(owner.getAvatarUrl());
                    }
                }
            }
        } catch (Exception e) {
            log.warn("[PublicShop] 填充公开商品店铺信息失败 shopLink={} productId={}", requestedShopLink, src.getId(), e);
        }
        return dto;
    }
}
