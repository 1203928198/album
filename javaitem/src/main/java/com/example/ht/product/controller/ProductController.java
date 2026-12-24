package com.example.ht.product.controller;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.stream.Collectors;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;

import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.config.ElasticsearchConfig;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.dto.ProductImageSearchDTO;
import com.example.ht.dto.ProductImageSearchResultDTO;
import com.example.ht.dto.ProductSearchQueryDTO;
import com.example.ht.dto.ProductSearchResultDTO;
import com.example.ht.exception.BusinessException;
import com.example.ht.product.dto.DynamicStatsDTO;
import com.example.ht.product.dto.ProductDetailDTO;
import com.example.ht.product.dto.ProductPageResult;
import com.example.ht.product.dto.ProductPushDTO;
import com.example.ht.product.dto.ProductRefreshRequest;
import com.example.ht.product.dto.ProductRequest;
import com.example.ht.product.dto.PushNewRequest;
import com.example.ht.product.dto.PushStatusDTO;
import com.example.ht.product.document.ProductDocument;
import com.example.ht.product.entity.Product;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.service.ProductEsService;
import com.example.ht.product.service.ProductPriceService;
import com.example.ht.product.service.ProductService;
import com.example.ht.product.service.ProductTransferService;
import com.example.ht.shopstat.dto.ShopStatDTO;
import com.example.ht.user.service.SysUserPrefService;
import com.example.ht.shopstat.service.ShopStatService;
import com.example.ht.shop.service.WxQrCodeService;
import com.example.ht.util.JwtUtil;

import cn.hutool.json.JSONUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 商品控制器
 *
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@RestController
@RequestMapping("/product")
@RequiredArgsConstructor
@Tag(name = "Product", description = "商品接口")
public class ProductController {
    private static final long DYNAMIC_STATS_CACHE_TTL_MILLIS = 60_000L;
    private static final ConcurrentMap<Long, CachedDynamicStats> DYNAMIC_STATS_CACHE = new ConcurrentHashMap<>();

    /**
     * 排序口径："按更新时间排序"的全局重排模式。
     * 列表式（风格4）在 updated 口径下左侧日期列改按"更新日期"（updateTime 的天）分天，
     * 排序全局按 updateTime 倒序完整重排（分组键与排序主键同源，日期组不会错乱），
     * 时间范围过滤也按 updateTime 字段。
     * 见 {@link ProductService#getMyShopProductsExcludePinnedByUpdateTime}。
     * 前端不传时（其它页面/风格/旧版本前端）走原有排序分支，行为完全不变。
     */
    private static final String SORT_SCOPE_UPDATE = "update";

    private final ProductMapper productMapper;
    @org.springframework.beans.factory.annotation.Autowired
    private com.example.ht.feedback.FeedbackCatalogSearch feedbackCatalogSearch;

    private final ProductService productService;

    private final ProductTransferService productTransferService;

    private final JwtUtil jwtUtil;

    private final ProductPriceService productPriceService;

    private final SysDocService sysDocService;

    private final ShopStatService shopStatService;

    private final WxQrCodeService wxQrCodeService;

    private final ElasticsearchConfig elasticsearchConfig;

    private final ProductEsService productEsService;

    private final SysUserPrefService sysUserPrefService;

    /**
     * 根据ID列表批量查询商品
     *
     * @param ids 商品ID列表（最多20个）
     * @return 商品列表
     */
    @PostMapping("/batchGetByIds")
    @Operation(summary = "根据ID列表批量查询商品")
    public Result<List<Product>> batchGetProductsByIds(@RequestBody List<String> ids) {
        try {
            if (ids == null || ids.isEmpty()) {
                return Result.error(400, "ID列表不能为空");
            }

            if (ids.size() > 20) {
                return Result.error(400, "ID列表最多支持20个");
            }

            List<Long> productIds = ids.stream()
                    .filter(StringUtils::hasText)
                    .map(Long::valueOf)
                    .collect(Collectors.toList());
            List<Product> products = productService.batchGetProductsByIds(productIds);
            return Result.success(200, "查询成功", products);

        } catch (NumberFormatException e) {
            log.error("批量查询商品失败, ID格式错误", e);
            return Result.error(400, "商品ID格式错误");
        } catch (Exception e) {
            log.error("批量查询商品失败", e);
            return Result.error(400, "批量查询商品失败: " + e.getMessage());
        }
    }

    /**
     * 添加商品
     *
     * @param request 商品请求
     * @param httpRequest HTTP请求
     * @return 添加结果
     */
    @PostMapping("/add")
    @Operation(summary = "添加商品")
    public Result<Long> addProduct(@Valid @RequestBody ProductRequest request, HttpServletRequest httpRequest) {
        try {
            // 从token中获取用户ID
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));

            // 添加商品
            Long productId = productService.addProduct(request, userId);

            return Result.success(200, "商品添加成功", productId);

        } catch (BusinessException e) {
            log.error("商品添加失败", e);
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("商品添加失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 生成商品小程序码
     *
     * @param productId 商品ID
     * @param page      小程序页面路径（可选，默认为商品详情页）
     * @return base64 小程序码
     */
    @GetMapping("/{productId}/qrcode")
    @Operation(summary = "生成商品小程序码", description = "返回 base64 格式，可传入 page 参数指定跳转页面")
    public Result<String> getProductQrCode(
            @PathVariable Long productId,
            @RequestParam(value = "page", required = false) String page,
            HttpServletRequest httpRequest) {
        try {
            String token = extractToken(httpRequest);
            if (token == null) return Result.error(401, "未登录");
            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));

            // 默认跳转商品详情页
            if (!StringUtils.hasText(page)) {
                page = "subpages/shop/productDetail/productDetail";
            }

            // scene 携带分享者ID和商品ID
            String scene = "userId=" + userId + "&id=" + productId;
            byte[] bytes = wxQrCodeService.generateProductQrCodeBytes(page, scene);
            String base64 = java.util.Base64.getEncoder().encodeToString(bytes);
            return Result.success(200, "生成成功", "data:image/png;base64," + base64);
        } catch (BusinessException e) {
            log.error("生成商品小程序码失败", e);
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("生成商品小程序码失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 分享商品
     *
     * @param productId   商品ID
     * @param shareTarget 分享目标（可空）：WECHAT/MOMENTS/QQ/QZONE/WEIBO，用于统计朋友圈/微信分享次数
     * @return 分享结果
     */
    @PostMapping("/{productId}/share")
    @Operation(summary = "分享商品", description = "用户分享商品后记录分享时间与分享目标（用于分享人数/朋友圈分享等统计）")
    public Result<Boolean> shareProduct(
            @PathVariable Long productId,
            @RequestParam(value = "shareTarget", required = false) String shareTarget,
            HttpServletRequest httpRequest) {
        try {
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }
            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));

            boolean success = productService.shareProduct(userId, productId, shareTarget);
            return Result.success(200, "分享成功", success);
        } catch (BusinessException e) {
            log.error("商品分享失败", e);
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("商品分享失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 更新商品
     *
     * @param id 商品ID
     * @param request 商品请求
     * @param httpRequest HTTP请求
     * @return 更新结果
     */
    @PostMapping("/update/{id}")
    @Operation(summary = "更新商品")
    public Result<Boolean> updateProduct(@PathVariable Long id, @Valid @RequestBody ProductRequest request, HttpServletRequest httpRequest) {
        try {
            // 从token中获取用户ID
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));

            // 更新商品
            boolean success = productService.updateProduct(id, request, userId);

            if (success) {
                return Result.success(200, "商品更新成功", true);
            } else {
                return Result.error(400, "商品更新失败");
            }

        } catch (Exception e) {
            log.error("商品更新失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 删除商品
     *
     * @param id 商品ID
     * @param httpRequest HTTP请求
     * @return 删除结果
     */
    @PostMapping("/delete/{id}")
    @Operation(summary = "删除商品")
    public Result<Boolean> deleteProduct(@PathVariable Long id, HttpServletRequest httpRequest) {
        try {
            // 从token中获取用户ID
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));

            // 删除商品
            boolean success = productService.deleteProduct(id, userId);

            if (success) {
                return Result.success(200, "商品删除成功", true);
            } else {
                return Result.error(400, "商品删除失败");
            }

        } catch (Exception e) {
            log.error("商品删除失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 根据用户ID查询商品列表 - 支持综合、上新、价格排序（带分页）
     * Lite 版本
     */
    @GetMapping("/userLite/{userId}")
    @Operation(summary = "根据用户ID查询商品列表",
            description = "支持综合、上新、价格排序，带分页")
    public Result<ProductPageResult> getProductsByUserIdLite(
            @PathVariable Long userId,
            @RequestParam(value = "sortType", defaultValue = "comprehensive") String sortType,
            @RequestParam(value = "endTime", defaultValue = "") String endTime,
            @RequestParam(value = "startTime", defaultValue = "") String startTime,
            @RequestParam(value = "sourceList", defaultValue = "") String sourceList,
            @RequestParam(value = "categoryList", defaultValue = "") String categoryList,
            @RequestParam(value = "priceAscending", defaultValue = "true") Boolean priceAscending,
            @RequestParam(value = "keyword", defaultValue = "") String keyword,
            @RequestParam(value = "page", defaultValue = "1") Integer page,
            @RequestParam(value = "size", defaultValue = "20") Integer size,
            HttpServletRequest httpRequest) {
        try {
            // 参数验证
            if (userId == null || userId <= 0) {
                return Result.error(400, "用户ID参数错误");
            }

            // 分页参数验证
            if (page <= 0) page = 1;
            if (size <= 0) size = 20;
            if (size > 500) size = 500; // 限制最大500条

            log.info("[商品查询] 用户ID：{}，排序类型：{}，关键词：{}，页码：{}，大小：{}",
                    userId, sortType, keyword, page, size);

            Long currentUserId = null;
            String token = extractToken(httpRequest);
            if (token != null) {
                try {
                    currentUserId = Long.valueOf(jwtUtil.getUserIdFromToken(token));
                } catch (Exception ignored) {
                    currentUserId = null;
                }
            }

            keyword = normalizeKeyword(keyword);
            sourceList = normalizeFilter(sourceList);
            categoryList = normalizeFilter(categoryList);

            ProductPageResult pageResult;
            ProductPageResult feedbackResult = feedbackCatalogSearch == null ? null : feedbackCatalogSearch.requested(userId, currentUserId, false);
            if (feedbackResult != null) return Result.success(feedbackResult);
            switch (sortType.toLowerCase()) {
                case "new":
                    // 上新：今天创建的商品，置顶优先 → 创建时间倒序
                    // ES 优先，失败自动降级数据库查询
                    pageResult = productService.getNewProductsWithEs(
                            userId, currentUserId, keyword,
                            startTime, endTime, sourceList, categoryList,
                            page, size);
                    break;
                case "price":
                    // 价格排序：置顶优先 → 价格排序 → 创建时间倒序
                    // ES 优先，失败自动降级数据库查询
                    pageResult = productService.getProductsByPriceWithEs(
                            userId, currentUserId, keyword, priceAscending,
                            startTime, endTime, sourceList, categoryList,
                            page, size);
                    break;
                case "created":
                    // 按发布时间排序：与「上新」同一份 ES 查询（置顶优先 + 创建时间倒序）
                    pageResult = productService.getNewProductsWithEs(
                            userId, currentUserId, keyword,
                            startTime, endTime, sourceList, categoryList,
                            page, size);
                    break;
                case "updated":
                    // 按更新时间排序：与「综合」同一份 ES 查询（置顶优先 + 更新时间倒序）
                    pageResult = productService.getMyShopProductsByUserIdLiteWithEs(
                            userId, currentUserId, keyword, startTime, endTime, sourceList, categoryList, page, size);
                    break;
                case "comprehensive":
                case "time":
                default:
                    // 综合排序：置顶优先 → 创建时间倒序
                    // ES 优先，失败自动降级数据库查询
                    pageResult = productService.getMyShopProductsByUserIdLiteWithEs(
                            userId, currentUserId, keyword, startTime, endTime, sourceList, categoryList, page, size);
                    break;
            }

            log.info("[商品查询] 查询成功，共{}条商品", pageResult.getTotal());
            return Result.success(200, "查询成功", pageResult);

        } catch (Exception e) {
            log.error("查询用户商品列表失败", e);
            return Result.error(400, "查询失败: " + e.getMessage());
        }
    }

    /**
     * 根据用户ID查询商品列表 - 支持综合、上新、价格排序（带分页）
     */
    @GetMapping("/user/{userId}")
    @Operation(summary = "根据用户ID查询商品列表",
            description = "支持综合、上新、价格排序，带分页")
    public Result<ProductPageResult> getProductsByUserId(
            @PathVariable Long userId,
            @RequestParam(value = "sortType", defaultValue = "comprehensive") String sortType,
            @RequestParam(value = "endTime", defaultValue = "") String endTime,
            @RequestParam(value = "startTime", defaultValue = "") String startTime,
            @RequestParam(value = "sourceList", defaultValue = "") String sourceList,
            @RequestParam(value = "categoryList", defaultValue = "") String categoryList,
            @RequestParam(value = "priceAscending", defaultValue = "true") Boolean priceAscending,
            @RequestParam(value = "keyword", defaultValue = "") String keyword,
            @RequestParam(value = "brand", required = false) String brand,
            @RequestParam(value = "page", defaultValue = "1") Integer page,
            @RequestParam(value = "size", defaultValue = "20") Integer size,
            @RequestParam(value = "excludePinned", defaultValue = "false") Boolean excludePinned,
            @RequestParam(value = "sortScope", required = false) String sortScope,
            HttpServletRequest httpRequest) {
        try {
            // 参数验证
            if (userId == null || userId <= 0) {
                return Result.error(400, "用户ID参数错误");
            }

            // 分页参数验证
            if (page <= 0) page = 1;
            if (size <= 0) size = 20;
            if (size > 500) size = 500; // 限制最大500条

            log.info("[商品查询] 用户ID：{}，排序类型：{}，关键词：{}，页码：{}，大小：{}",
                    userId, sortType, keyword, page, size);

            Long currentUserId = null;
            String token = extractToken(httpRequest);
            if (token != null) {
                try {
                    currentUserId = Long.valueOf(jwtUtil.getUserIdFromToken(token));
                } catch (Exception ignored) {
                    currentUserId = null;
                }
            }

            keyword = normalizeKeyword(keyword);
            sourceList = normalizeFilter(sourceList);
            categoryList = normalizeFilter(categoryList);
            // 需求11.1-28：品牌筛选（可选）。空 → service 侧归一为 null，SQL 与老版本完全一致。
            brand = normalizeFilter(brand);

            ProductPageResult pageResult;
            ProductPageResult feedbackResult = feedbackCatalogSearch == null ? null : feedbackCatalogSearch.requested(userId, currentUserId, false);
            if (feedbackResult != null) return Result.success(feedbackResult);
            switch (sortType.toLowerCase()) {
                case "new":
                    // 上新：今天创建的商品，置顶优先 → 创建时间倒序
                    // ES 优先，失败自动降级数据库查询
                    pageResult = productService.getNewProductsWithEs(
                            userId, currentUserId, keyword,
                            startTime, endTime, sourceList, categoryList,
                            brand, page, size);
                    break;
                case "price":
                    // 价格排序：置顶优先 → 价格排序 → 创建时间倒序
                    // ES 优先，失败自动降级数据库查询
                    pageResult = productService.getProductsByPriceWithEs(
                            userId, currentUserId, keyword, priceAscending,
                            startTime, endTime, sourceList, categoryList,
                            brand, page, size);
                    break;
                case "created":
                    // 按发布时间排序：置顶优先 + 创建时间倒序。
                    // 此时走"排除置顶 + 创建时间倒序"口径，排序基准与前端日期列保持一致。
                    pageResult = Boolean.TRUE.equals(excludePinned)
                            ? productService.getMyShopProductsExcludePinnedByCreated(
                                    userId, currentUserId, keyword, startTime, endTime, sourceList, categoryList,
                                    brand, page, size)
                            : productService.getNewProductsWithEs(
                                    userId, currentUserId, keyword,
                                    startTime, endTime, sourceList, categoryList,
                                    brand, page, size);
                    break;
                case "updated":
                    // 按更新时间排序：与「综合」同一份 ES 查询（置顶优先 + 更新时间倒序）
                    if (Boolean.TRUE.equals(excludePinned)) {
                        // 列表式（风格4）在 updated 口径下日期列改按"更新日期"分天、时间范围过滤按 updateTime，
                        // 排序全局按 updateTime 倒序完整重排 —— 由前端显式传 sortScope=update 触发；
                        // 不传则保持原有口径（createTime 范围过滤）。
                        pageResult = SORT_SCOPE_UPDATE.equalsIgnoreCase(sortScope)
                                ? productService.getMyShopProductsExcludePinnedByUpdateTime(
                                        userId, currentUserId, keyword, startTime, endTime, sourceList, categoryList,
                                        brand, page, size)
                                : productService.getMyShopProductsExcludePinned(
                                        userId, currentUserId, keyword, startTime, endTime, sourceList, categoryList,
                                        brand, page, size);
                    } else {
                        pageResult = SORT_SCOPE_UPDATE.equalsIgnoreCase(sortScope)
                                ? productService.getMyShopProductsByUserIdWithEsByUpdateTime(
                                        userId, currentUserId, keyword, startTime, endTime, sourceList, categoryList,
                                        brand, page, size)
                                : productService.getMyShopProductsByUserIdWithEs(
                                        userId, currentUserId, keyword, startTime, endTime, sourceList, categoryList,
                                        brand, page, size);
                    }
                    break;
                case "comprehensive":
                default:
                    // 综合排序：置顶优先 → 创建时间倒序；ES 优先，失败自动降级数据库查询。
                    // excludePinned=true 时只返回非置顶商品（只走 ES、不降级 MySQL）：置顶商品改由 /pinned 单独分页下发给
                    // 置顶区，避免置顶挤占分页坑位、导致普通区每页条数达不到管理端配置值。
                    pageResult = Boolean.TRUE.equals(excludePinned)
                            ? productService.getMyShopProductsExcludePinned(
                                    userId, currentUserId, keyword, startTime, endTime, sourceList, categoryList,
                                    brand, page, size)
                            : productService.getMyShopProductsByUserIdWithEs(
                                    userId, currentUserId, keyword, startTime, endTime, sourceList, categoryList,
                                    brand, page, size);
                    break;
            }

            log.info("[商品查询] 查询成功，共{}条商品", pageResult.getTotal());
            return Result.success(200, "查询成功", pageResult);

        } catch (Exception e) {
            log.error("查询用户商品列表失败", e);
            return Result.error(400, "查询失败: " + e.getMessage());
        }
    }

    /**
     * 根据用户ID查询商品列表总数 - 支持综合、上新、价格排序（带分页）
     */
    @GetMapping("/user/{userId}/count")
    @Operation(summary = "根据用户ID查询商品列表",
            description = "支持综合、上新、价格排序，带分页")
    public Result<Long> countProductsByUserId(
            @PathVariable Long userId,
            @RequestParam(value = "sortType", defaultValue = "comprehensive") String sortType,
            @RequestParam(value = "endTime", defaultValue = "") String endTime,
            @RequestParam(value = "startTime", defaultValue = "") String startTime,
            @RequestParam(value = "sourceList", defaultValue = "") String sourceList,
            @RequestParam(value = "categoryList", defaultValue = "") String categoryList,
            @RequestParam(value = "priceAscending", defaultValue = "true") Boolean priceAscending,
            @RequestParam(value = "keyword", defaultValue = "") String keyword,
            HttpServletRequest httpRequest) {
        try {
            // 参数验证
            if (userId == null || userId <= 0) {
                return Result.error(400, "用户ID参数错误");
            }

            log.info("[商品总数] 用户ID：{}，排序类型：{}，关键词：{}",
                    userId, sortType, keyword);

            Long currentUserId = null;
            String token = extractToken(httpRequest);
            if (token != null) {
                try {
                    currentUserId = Long.valueOf(jwtUtil.getUserIdFromToken(token));
                } catch (Exception ignored) {
                    currentUserId = null;
                }
            }

            // ES 优先，失败自动降级数据库查询
            long total = productService.countMyShopProductsByUserIdWithEs(
                        userId, currentUserId, keyword, startTime, endTime, sourceList, categoryList);

            log.info("[商品总数] 查询成功，共{}条商品", total);
            return Result.success(200, "查询成功", total);

        } catch (Exception e) {
            log.error("查询用户商品列表总数失败", e);
            return Result.error(400, "查询失败: " + e.getMessage());
        }
    }

    /**
     * 根据用户ID分页查询置顶商品列表
     */
    @GetMapping("/user/{userId}/pinned")
    @Operation(summary = "根据用户ID分页查询置顶商品列表",
            description = "查询已上架且置顶的商品，按更新时间倒序，带分页")
    public Result<ProductPageResult> getPinnedProductsByUserId(
            @PathVariable Long userId,
            @RequestParam(value = "page", defaultValue = "1") Integer page,
            @RequestParam(value = "size", defaultValue = "20") Integer size,
            HttpServletRequest httpRequest) {
        try {
            // 参数验证
            if (userId == null || userId <= 0) {
                return Result.error(400, "用户ID参数错误");
            }

            // 分页参数验证
            if (page <= 0) page = 1;
            if (size <= 0) size = 20;
            if (size > 500) size = 500; // 限制最大500条

            log.info("[置顶商品查询] 用户ID：{}，页码：{}，大小：{}", userId, page, size);

            Long currentUserId = null;
            String token = extractToken(httpRequest);
            if (token != null) {
                try {
                    currentUserId = Long.valueOf(jwtUtil.getUserIdFromToken(token));
                } catch (Exception ignored) {
                    currentUserId = null;
                }
            }

            ProductPageResult feedbackResult = feedbackCatalogSearch == null ? null : feedbackCatalogSearch.requested(userId,currentUserId,false);
            if(feedbackResult != null) return Result.success(feedbackResult);
            // 只走 ES（数据库只写不读：不再降级 MySQL）
            ProductPageResult pageResult = productService.getPinnedProductsByUserIdWithEs(
                    userId, currentUserId, page, size);

            log.info("[置顶商品查询] 查询成功，共{}条商品", pageResult.getTotal());
            return Result.success(200, "查询成功", pageResult);

        } catch (Exception e) {
            log.error("查询用户置顶商品列表失败", e);
            return Result.error(400, "查询失败: " + e.getMessage());
        }
    }

    @GetMapping("/user/{userId}/latest-images")
    @Operation(summary = "获取店铺最新商品图片", description = "按创建时间倒序取商品，每个商品取一张图，默认6张")
    public Result<List<String>> getLatestProductImagesByUserId(
            @PathVariable Long userId,
            @RequestParam(value = "limit", defaultValue = "6") Integer limit) {
        try {
            if (userId == null || userId <= 0) {
                return Result.error(400, "用户ID参数错误");
            }
            int safeLimit = limit == null ? 6 : limit;
            if (safeLimit <= 0) safeLimit = 6;
            if (safeLimit > 20) safeLimit = 20;

            // 优先通过 ES 查询店铺最新商品图片（索引 products）；仅当ES查询异常且开启"降级MySQL查询"开关时，才降级到数据库查询
            try {
                List<ProductDocument> latestDocs = productEsService.getLatestProducts(userId, safeLimit);
                List<String> esImages = new ArrayList<>();
                if (latestDocs != null) {
                    for (ProductDocument doc : latestDocs) {
                        if (doc == null) continue;
                        String img = pickFirstProductImage(productEsService.convertToProduct(doc));
                        if (img != null && !img.trim().isEmpty()) {
                            esImages.add(img.trim());
                        }
                    }
                }
                return Result.success(200, "查询成功", esImages);
            } catch (Exception e) {
                log.warn("ES查询店铺最新商品图片失败: userId={}", userId, e);
                if (elasticsearchConfig != null && !elasticsearchConfig.isMysqlFallbackEnabled()) {
                    // 降级开关关闭：不理会降级查询，向上抛出异常
                    throw new RuntimeException("ES查询店铺最新商品图片失败，且降级MySQL查询开关未开启", e);
                }
            }

            LambdaQueryWrapper<Product> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(Product::getCreateUserId, userId)
                    .eq(Product::getStatus, 1)
                    .orderByDesc(Product::getCreateTime)
                    .select(Product::getMainImage, Product::getMainImageDocId, Product::getImageList, Product::getImageDocIds, Product::getCreateTime)
                    .last("LIMIT " + safeLimit);

            List<Product> products = productMapper.selectList(queryWrapper);
            List<String> images = new ArrayList<>();
            for (Product product : products) {
                String img = pickFirstProductImage(product);
                if (img != null && !img.trim().isEmpty()) {
                    images.add(img.trim());
                }
            }

            return Result.success(200, "查询成功", images);
        } catch (Exception e) {
            log.error("查询店铺最新商品图片失败", e);
            return Result.error(400, "查询失败: " + e.getMessage());
        }
    }

    private String pickFirstProductImage(Product product) {
        if (product == null) return null;
        if (product.getMainImageDocId() != null) {
            String url = sysDocService.resolveAccessUrl(sysDocService.getById(product.getMainImageDocId()));
            if (url != null && !url.trim().isEmpty()) return url.trim();
        }
        String main = product.getMainImage();
        if (main != null && !main.trim().isEmpty()) return main;

        String imageDocIds = product.getImageDocIds();
        if (imageDocIds != null && !imageDocIds.trim().isEmpty()) {
            try {
                List<Long> docIds = JSONUtil.toList(JSONUtil.parseArray(imageDocIds), Long.class);
                if (docIds != null && !docIds.isEmpty()) {
                    Map<Long, String> urlMap = sysDocService.resolveAccessUrlByIds(docIds);
                    String first = urlMap.get(docIds.get(0));
                    if (first != null && !first.trim().isEmpty()) return first.trim();
                }
            } catch (Exception e) {
            }
        }

        String imageList = product.getImageList();
        if (imageList == null || imageList.trim().isEmpty()) return null;
        try {
            List<String> list = JSONUtil.toList(imageList, String.class);
            if (list == null || list.isEmpty()) return null;
            String first = list.get(0);
            return first == null ? null : first.trim();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 推送上新商品
     */
    @PostMapping("/push/new")
    @Operation(summary = "推送上新商品",
            description = "一天只能推送一次，最多10个商品")
    public Result<Boolean> pushNewProducts(
            @RequestBody PushNewRequest request,
            HttpServletRequest httpRequest) {
        try {
            // 从token中获取用户ID
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));

            // 推送上新
            boolean success = productService.pushProductsForNew(
                    userId,
                    request.getProductIds(),
                    request.getVisibility(),
                    request.getCustomerIds()
            );

            if (success) {
                return Result.success(200, "推送上新成功", true);
            } else {
                return Result.error(400, "推送上新失败");
            }

        } catch (BusinessException e) {
            log.error("推送上新失败", e);
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("推送上新失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 获取今日推送状态
     */
    @GetMapping("/push/status")
    @Operation(summary = "获取今日推送状态")
    public Result<PushStatusDTO> getPushStatus(HttpServletRequest httpRequest) {
        try {
            long startTimeMillis = System.currentTimeMillis();
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));

            PushStatusDTO status = productService.getTodayPushStatus(userId);

            return Result.success(200, "查询成功", status);

        } catch (Exception e) {
            log.error("获取今日推送状态失败", e);
            return Result.error(400, "查询失败");
        }
    }


    /**
     * 获取我的推送动态列表
     */
    @GetMapping("/my/push/list")
    @Operation(summary = "获取我的推送动态列表")
    public Result<List<ProductPushDTO>> getMyPushList(
            @RequestParam(value = "page", defaultValue = "1") Integer page,
            @RequestParam(value = "size", defaultValue = "20") Integer size,
            HttpServletRequest httpRequest) {
        try {
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));

            List<ProductPushDTO> pushList = productService.getMyPushList(userId, page, size);

            return Result.success(200, "查询成功", pushList);

        } catch (Exception e) {
            log.error("获取我的推送列表失败", e);
            return Result.error(400, "查询失败");
        }
    }

    /**
     * 获取关注好友的推送动态列表
     */
    @GetMapping("/following/push/list")
    @Operation(summary = "获取关注好友的推送动态列表")
    public Result<List<ProductPushDTO>> getFollowingPushList(
            @RequestParam(value = "page", defaultValue = "1") Integer page,
            @RequestParam(value = "size", defaultValue = "20") Integer size,
            HttpServletRequest httpRequest) {
        try {
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));

            List<ProductPushDTO> pushList = productService.getFollowingPushList(userId, page, size);

            return Result.success(200, "查询成功", pushList);

        } catch (Exception e) {
            log.error("获取关注好友推送列表失败", e);
            return Result.error(400, "查询失败");
        }
    }

    /**
     * 获取商品动态统计
     */
    @GetMapping("/dynamic/stats")
    @Operation(summary = "获取商品动态统计",
            description = "统计全部动态数量（未删除商品，含下架）和今日动态数量（今日创建/更新的商品）")
    public Result<DynamicStatsDTO> getDynamicStats(HttpServletRequest httpRequest,
                                                    @RequestParam(required = false) Long userId) {
        try {
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long currentUserId = Long.valueOf(jwtUtil.getUserIdFromToken(token));
            if (userId == null) {
                userId = currentUserId;
            }

            ShopStatDTO shopStat = shopStatService.getByUserId(userId);
            DynamicStatsDTO statsDTO = new DynamicStatsDTO();
            // 商品总数统一从 ES 商品索引（products）取实测计数，替换会漂移的 shop_stat_view 预聚合值
            statsDTO.setTotalDynamicCount((int) shopStatService.getShopProductTotal(userId));
            statsDTO.setTodayDynamicCount(shopStat.getDynamicNum().intValue());

            return Result.success(200, "查询成功", statsDTO);

        } catch (Exception e) {
            log.error("查询商品动态统计失败", e);
            return Result.error(400, "查询失败");
        }
    }

    /**
     * 查询新上架商品列表（分页）
     * 按创建时间倒序排列，最新的商品排在前面
     *
     * @param page 页码，从1开始
     * @param size 每页大小
     * @return 商品列表
     */
    @GetMapping("/new")
    @Operation(summary = "查询新上架商品列表", description = "按创建时间倒序，支持分页")
    public Result<ProductPageResult> getNewProducts(
            @RequestParam(value = "page", defaultValue = "1") Integer page,
            @RequestParam(value = "size", defaultValue = "10") Integer size,
            HttpServletRequest httpRequest
    ) {
        try {
            // 从token中获取用户ID
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));
            // 参数验证
            if (page <= 0) page = 1;
            if (size <= 0) size = 20;
            if (size > 100) size = 100; // 限制最大100条

            ProductPageResult pageResult;
            // 调用Service查询新商品（ES 优先，失败自动降级数据库查询）
            pageResult = productService.getNewProductsPagedWithEs(page, size,userId);

            return Result.success(200, "查询成功", pageResult);

        } catch (Exception e) {
            log.error("查询新上架商品失败", e);
            return Result.error(400, "查询失败: " + e.getMessage());
        }
    }

    /**
     * 查询当前用户的商品列表（带分页）
     *
     * @param httpRequest HTTP请求
     * @return 分页商品列表
     */
    @GetMapping("/my")
    @Operation(summary = "查询当前用户的商品列表",
            description = "支持关键词搜索：标题、简称、搜索码、货号，支持分页和排序")
    public Result<ProductPageResult> getMyProducts(
            HttpServletRequest httpRequest,
            @RequestParam(value = "keyword", defaultValue = "") String keyword,
            @RequestParam(value = "sortType", defaultValue = "comprehensive") String sortType,
            @RequestParam(value = "priceAscending", defaultValue = "true") Boolean priceAscending,
            @RequestParam(value = "page", defaultValue = "1") Integer page,
            @RequestParam(value = "size", defaultValue = "20") Integer size) {
        try {
            // 从token中获取用户ID
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));

            // 分页参数验证
            if (page <= 0) page = 1;
            if (size <= 0) size = 20;
            if (size > 100) size = 100; // 限制最大100条

            log.info("[我的商品查询] 用户ID：{}，排序类型：{}，关键词：{}，页码：{}，大小：{}",
                    userId, sortType, keyword, page, size);

            // 根据排序类型查询商品列表
            ProductPageResult pageResult;
            ProductPageResult feedbackResult = feedbackCatalogSearch == null ? null : feedbackCatalogSearch.requested(userId, userId, false);
            if (feedbackResult != null) return Result.success(feedbackResult);
            switch (sortType) {
                case "new":
                    // 上新：今天创建的商品，置顶优先 → 创建时间倒序
                    // ES 优先，失败自动降级数据库查询
                    pageResult = productService.getNewProductsWithEs(userId, userId, keyword, page, size);
                    break;
                case "price":
                    // 价格排序：置顶优先 → 价格排序 → 创建时间倒序
                    // ES 优先，失败自动降级数据库查询
                    pageResult = productService.getProductsByPriceWithEs(userId, userId, keyword, priceAscending, page, size);
                    break;
                case "comprehensive":
                default:
                    // 综合排序：置顶优先 → 创建时间倒序
                    // 需要调用新的分页方法，如果没有，可以使用默认时间范围
                    // ES 优先，失败自动降级数据库查询
                    pageResult = productService.getMyShopProductsByUserIdWithEs(
                            userId, userId, keyword, "", "", "", "", page, size);
                    break;
            }

            log.info("[我的商品查询] 查询成功，共{}条商品", pageResult.getTotal());
            return Result.success(200, "查询成功", pageResult);

        } catch (Exception e) {
            log.error("查询用户商品列表失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 查询当前用户的回收站商品列表（已下架）
     *
     * @param httpRequest HTTP请求
     * @return 已下架商品列表
     * @author ysg - 资深架构师
     * @since 2025-11-28
     */
    @GetMapping("/my/recycle")
    @Operation(summary = "查询当前用户的回收站商品列表", description = "查询已下架的商品（status=2）")
    public Result<List<Product>> getMyRecycleProducts(HttpServletRequest httpRequest,
                                                      @RequestParam(value = "keyword", defaultValue = "") String keyword,
                                                      @RequestParam(value = "page", defaultValue = "1") Integer page,
                                                      @RequestParam(value = "size", defaultValue = "20") Integer size) {
        try {
            // 从token中获取用户ID
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));

            // 查询已下架商品列表
            List<Product> products = productService.getUnpublishedProducts(userId, keyword, page, size);

            return Result.success(200, "查询成功", products);

        } catch (Exception e) {
            log.error("查询用户回收站商品列表失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 刷新商品排名
     *
     * @param id 商品ID
     * @param httpRequest HTTP请求
     * @return 刷新结果
     * @author ysg - 资深架构师
     * @since 2025-11-28
     */
    @PostMapping("/{id}/refresh")
    @Operation(summary = "刷新商品排名", description = "更新商品的update_time使商品排名靠前；传targetProductId+position可刷新至指定位置")
    public Result<Boolean> refreshProduct(@PathVariable Long id,
                                          @RequestBody(required = false) ProductRefreshRequest request,
                                          HttpServletRequest httpRequest) {
        try {
            // 从token中获取用户ID
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));

            // 刷新商品（request 为空时按常规刷新处理；sortType=created 时按发布时间口径写 create_time 并校验同组）
            boolean success = productService.refreshProduct(id, userId,
                    request != null ? request.getTargetProductId() : null,
                    request != null ? request.getPosition() : null,
                    request != null ? request.getSortType() : null);

            if (success) {
                return Result.success(200, "商品刷新成功", true);
            } else {
                return Result.error(400, "商品刷新失败");
            }

        } catch (Exception e) {
            log.error("商品刷新失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 查询商品列表
     *
     * @param request HTTP请求
     * @return 商品列表
     */
    @GetMapping("/list")
    @Operation(summary = "查询所有用户的商品列表", description = "支持关键词搜索：标题、简称、搜索码、货号")
    public Result<ProductPageResult> getlistProducts(HttpServletRequest request,
                                                     @RequestParam(value = "page", defaultValue = "1") Integer page,
                                                     @RequestParam(value = "size", defaultValue = "10") Integer size,
                                                     @RequestParam(value = "keyword", defaultValue = "") String keyword,
                                                     @RequestParam(value = "sortType", defaultValue = "comprehensive") String sortType,
                                                     @RequestParam(value = "priceAscending", defaultValue = "true") Boolean priceAscending,
                                                     @RequestParam(value = "startTime", defaultValue = "") String startTime,
                                                     @RequestParam(value = "endTime", defaultValue = "") String endTime,
                                                     @RequestParam(value = "sourceList", defaultValue = "") String sourceList,
                                                     @RequestParam(value = "categoryList", defaultValue = "") String categoryList,
                                                     @RequestParam(value = "includeSelf", defaultValue = "false") Boolean includeSelf) {
        try {
            // 从token中获取用户ID
            String token = extractToken(request);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));
            // 参数验证
            if (page <= 0) page = 1;
            if (size <= 0) size = 20;
            if (size > 100) size = 100; // 限制最大100条

            ProductPageResult pageResult;
            ProductPageResult feedbackResult = feedbackCatalogSearch == null ? null : feedbackCatalogSearch.requested(null, userId, true);
            if (feedbackResult != null) return Result.success(feedbackResult);
            // 查询用户商品列表（ES 优先，ES 开关关闭或查询异常时自动降级到数据库查询，原逻辑不变）
            pageResult = productService.getProductslistWithEs(
                    page, size, userId, keyword,
                    sortType, priceAscending,
                    startTime, endTime,
                    sourceList, categoryList,
                    includeSelf
            );

            return Result.success(200, "查询成功", pageResult);

        } catch (Exception e) {
            log.error("查询用户商品列表失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 根据分类查询商品列表
     *
     * @param categoryId 分类ID
     * @return 商品列表
     */
//    @GetMapping("/category/{categoryId}")
//    @Operation(summary = "根据分类查询商品列表")
//    public Result<List<Product>> getProductsByCategory(@PathVariable Long categoryId) {
//        try {
//            List<Product> products = productService.getProductsByCategory(categoryId);
//            return Result.success(200, "查询成功", products);
//
//        } catch (Exception e) {
//            log.error("根据分类查询商品失败", e);
//            return Result.error(400, e.getMessage());
//        }
//    }

    /**
     * 发布商品
     *
     * @param id 商品ID
     * @param httpRequest HTTP请求
     * @return 发布结果
     */
    @PostMapping("/{id}/publish")
    @Operation(summary = "发布商品")
    public Result<Boolean> publishProduct(@PathVariable Long id, HttpServletRequest httpRequest) {
        try {
            // 从token中获取用户ID
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));

            // 发布商品
            boolean success = productService.publishProduct(id, userId);

            if (success) {
                return Result.success(200, "商品发布成功", true);
            } else {
                return Result.error(400, "商品发布失败");
            }

        } catch (Exception e) {
            log.error("商品发布失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 下架商品
     *
     * @param id 商品ID
     * @param httpRequest HTTP请求
     * @return 下架结果
     */
    @PostMapping("/{id}/unpublish")
    @Operation(summary = "下架商品")
    public Result<Boolean> unpublishProduct(@PathVariable Long id, HttpServletRequest httpRequest) {
        try {
            // 从token中获取用户ID
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));

            // 下架商品
            boolean success = productService.unpublishProduct(id, userId);

            if (success) {
                return Result.success(200, "商品下架成功", true);
            } else {
                return Result.error(400, "商品下架失败");
            }

        } catch (Exception e) {
            log.error("商品下架失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 置顶商品
     *
     * @param id 商品ID
     * @param httpRequest HTTP请求
     * @return 下架结果
     */
    @PostMapping("/{id}/pin")
    @Operation(summary = "置顶商品")
    public Result<Integer> pinpublishProduct(@PathVariable Long id, HttpServletRequest httpRequest) {
        try {
            // 从token中获取用户ID
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));

            // 置顶商品
            boolean success = productService.pinProduct(id, userId);

            if (success) {
                // /pin 是 toggle 语义：快速连点时客户端本地的 isPinned 快照可能已过期，
                // 仅靠快照推断会让"提示文案"和"服务端真实状态"对不上。
                // 这里回写切换后的真实状态，客户端一律以该值为准。
                Product updated = productMapper.selectById(id);
                int pinned = (updated != null && updated.getIsPinned() != null && updated.getIsPinned() == 1) ? 1 : 0;
                return Result.success(200, pinned == 1 ? "商品置顶成功" : "商品已取消置顶", pinned);
            } else {
                return Result.error(400, "商品置顶失败");
            }

        } catch (Exception e) {
            log.error("商品下架失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 按条形码精确查找当前卖家商品（商家开单扫码用）
     */
    @GetMapping("/by-barcode")
    @Operation(summary = "按条形码查本店商品")
    public Result<Product> getProductByBarcode(@RequestParam String barcode, HttpServletRequest httpRequest) {
        try {
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }
            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));
            String code = barcode == null ? "" : barcode.trim();
            if (code.isEmpty()) {
                return Result.error(400, "条形码不能为空");
            }
            Product product = productMapper.selectOne(new LambdaQueryWrapper<Product>()
                    .eq(Product::getCreateUserId, userId)
                    .eq(Product::getBarcode, code)
                    .last("LIMIT 1"));
            if (product == null) {
                // 兼容货号
                product = productMapper.selectOne(new LambdaQueryWrapper<Product>()
                        .eq(Product::getCreateUserId, userId)
                        .eq(Product::getProductCode, code)
                        .last("LIMIT 1"));
            }
            if (product == null) {
                return Result.error(404, "未找到条码对应商品");
            }
            return Result.success(product);
        } catch (Exception e) {
            log.error("按条形码查商品失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 搜索商品
     *
     * @param queryDTO 搜索条件
     * @return 搜索结果
     */
    @GetMapping("/search")
    @Operation(summary = "搜索商品")
    public Result<PageResult<ProductSearchResultDTO>> searchProducts(@Valid ProductSearchQueryDTO queryDTO,
                                                                     @RequestParam(value = "kw", required = false) String kw,
                                                                     HttpServletRequest httpRequest) {
        try {
            // 兼容前端使用 kw 作为关键词参数名
            if ((queryDTO.getKeyword() == null || queryDTO.getKeyword().isEmpty()) && kw != null && !kw.isEmpty()) {
                queryDTO.setKeyword(kw);
            }

            Long currentUserId = null;
            String token = extractToken(httpRequest);
            if (token != null) {
                try {
                    currentUserId = Long.valueOf(jwtUtil.getUserIdFromToken(token));
                } catch (Exception ignored) {
                    currentUserId = null;
                }
            }

            PageResult<ProductSearchResultDTO> result = productService.searchProducts(queryDTO, currentUserId);
            return Result.success(200, "搜索成功", result);

        } catch (Exception e) {
            log.error("商品搜索失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 以图搜图
     *
     * @param image 上传的图片文件
     * @param keyword 关键词（标题/搜索码/货号模糊匹配，2026-10 新增，可为空）
     * @param category 分类筛选
     * @param minPrice 最低价格
     * @param maxPrice 最高价格
     * @param page 页码
     * @param size 每页大小
     * @param onlyInStock 是否只显示有库存商品
     * @return 搜索结果
     */
    @PostMapping("/searchByImage")
    @Operation(summary = "以图搜图")
    public Result<ProductImageSearchResultDTO> searchProductsByImage(
            @RequestParam("image") MultipartFile image,
            // 2026-10 新增：前端从搜索框点相机图标发起图搜时，会把搜索框里已输入的内容带过来。
            // 原实现没有这个参数，Spring 会把前端传的 keyword 静默丢弃，表现为"输入了关键词再搜图，关键词没生效"。
            // 这里保持 required=false + 空串兜底：老客户端不传时行为与之前完全一致。
            @RequestParam(value = "keyword", required = false) String keyword,
            // 【2026-10-29 新增】关键词未命中时是否回退为纯图搜（见 ProductImageSearchDTO#keywordFallback）。
            // 搜索页/搜图中心传 false：关键词没匹配到商品时返回空结果，而不是塞回全部相似商品。
            // required=false + 不设默认值：不传即 null → 服务端保持旧行为，老客户端与其它调用方不受影响。
            @RequestParam(value = "keywordFallback", required = false) Boolean keywordFallback,
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "minPrice", required = false) String minPrice,
            @RequestParam(value = "maxPrice", required = false) String maxPrice,
            @RequestParam(value = "page", defaultValue = "1") Integer page,
            @RequestParam(value = "size", defaultValue = "20") Integer size,
            @RequestParam("searchScope") String searchScope,
            @RequestParam(value = "targetUserId", required = false) Long targetUserId,
            @RequestParam(value = "candidateId", required = false) String candidateId,
            @RequestParam(value = "queryVariant", required = false) String queryVariant,
            @RequestParam(value = "similarityThreshold", defaultValue = "0.7") Double similarityThreshold,
            @RequestParam(value = "onlyInStock", defaultValue = "false") Boolean onlyInStock,
            // 图六：排序与筛选，参数名/默认值与列表接口保持一致（前端可直接复用同一套参数拼装）
            @RequestParam(value = "sortType", defaultValue = "comprehensive") String sortType,
            @RequestParam(value = "priceAscending", defaultValue = "true") Boolean priceAscending,
            @RequestParam(value = "startTime", defaultValue = "") String startTime,
            @RequestParam(value = "endTime", defaultValue = "") String endTime,
            @RequestParam(value = "sourceList", defaultValue = "") String sourceList,
            @RequestParam(value = "categoryList", defaultValue = "") String categoryList,
            HttpServletRequest httpRequest) {
        try {
            // 构建以图搜图请求DTO
            ProductImageSearchDTO imageSearchDTO = new ProductImageSearchDTO();
            imageSearchDTO.setImage(image);
            // 2026-10 新增：关键词与图片相似度是"且"的关系（先按图片召回，再要求命中关键词），
            // 空串统一规范化，避免前端传空串时拼出 LIKE '%%' 把条件稀释掉。
            imageSearchDTO.setKeyword(normalizeFilter(keyword));
            // 【2026-10-29 新增】如实透传"是否允许关键词未命中时回退纯图搜"：
            // null 表示调用方没提这个要求 → 服务端按旧逻辑（空结果时回退纯图搜）。
            imageSearchDTO.setKeywordFallback(keywordFallback);
            imageSearchDTO.setCategory(category);
            imageSearchDTO.setMinPrice(minPrice);
            imageSearchDTO.setMaxPrice(maxPrice);
            imageSearchDTO.setPage(page);
            imageSearchDTO.setSize(size);
            imageSearchDTO.setOnlyInStock(onlyInStock);
            imageSearchDTO.setSearchScope(searchScope);
            imageSearchDTO.setTargetUserId(targetUserId);
            imageSearchDTO.setCandidateId(candidateId);
            imageSearchDTO.setQueryVariant(queryVariant);
            imageSearchDTO.setSimilarityThreshold(similarityThreshold);
            imageSearchDTO.setSortType(sortType);
            imageSearchDTO.setPriceAscending(priceAscending);
            imageSearchDTO.setStartTime(normalizeFilter(startTime));
            imageSearchDTO.setEndTime(normalizeFilter(endTime));
            imageSearchDTO.setSourceList(normalizeFilter(sourceList));
            imageSearchDTO.setCategoryList(normalizeFilter(categoryList));

            Long currentUserId = null;
            String token = extractToken(httpRequest);
            if (token != null) {
                try {
                    currentUserId = Long.valueOf(jwtUtil.getUserIdFromToken(token));
                    imageSearchDTO.setCurrentUserId(currentUserId);
                } catch (Exception ignored) {
                    currentUserId = null;
                }
            }

            ProductImageSearchResultDTO result = productService.searchProductsByImage(imageSearchDTO);
            return Result.success(200, "以图搜图成功", result);

        } catch (BusinessException e) {
            log.warn("以图搜图业务失败: code={}, message={}", e.getCode(), e.getMessage());
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("以图搜图失败", e);
            return Result.error(500, "图片搜索失败，请稍后重试");
        }
    }

    @GetMapping("/detail/{id}")
    @Operation(summary = "根据ID查询商品详情")
    public Result<ProductDetailDTO> getProductDetailById(@PathVariable Long id, HttpServletRequest httpRequest) {
        try {
            ProductDetailDTO product = productService.getProductDetailById(id);
            if (product == null) {
                return Result.error(404, "商品不存在");
            }

            Long currentUserId = null;
            String token = extractToken(httpRequest);
            if (token != null) {
                try {
                    currentUserId = Long.valueOf(jwtUtil.getUserIdFromToken(token));
                } catch (Exception ignored) {
                    currentUserId = null;
                }
            }

            boolean isOwner = currentUserId != null && currentUserId.equals(product.getCreateUserId());
            if (!productService.canReadProduct(productService.getProductById(id), currentUserId)) return Result.error(403, "无权查看该商品");
            if (isOwner) {
                product.setViewerUserIds(productMapper.selectProductViewerIds(id));
                product.setViewerUsers(productMapper.selectProductViewerUsers(id));
            }
            Product entity = productService.getProductById(id);
            product.setPurchaseActionsVisible(productPriceService.hasPurchaseActions(entity, currentUserId));
            if (!isOwner) {
                product.setPrice(productPriceService.toVisitorPrice(entity, currentUserId));
                product.setPrice1(null);
                product.setPrice2(null);
                product.setPrice3(null);
                product.setPrice4(null);
            }

            return Result.success(200, "查询成功", product);
        } catch (Exception e) {
            log.error("查询商品详情失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 根据ID查询商品
     * 注意：此路由必须放在最后，避免路径冲突
     * 将拦截所有未匹配的 /product/{xxx} 请求
     *
     * @param id 商品ID
     * @return 商品信息
     */
    @GetMapping("/{id}")
    @Operation(summary = "根据ID查询商品")
    public Result<Product> getProductById(@PathVariable Long id, HttpServletRequest httpRequest) {
        try {
            Product product = productService.getProductById(id);
            if (product == null) {
                return Result.error(404, "商品不存在");
            }

            Long currentUserId = null;
            String token = extractToken(httpRequest);
            if (token != null) {
                try {
                    currentUserId = Long.valueOf(jwtUtil.getUserIdFromToken(token));
                } catch (Exception ignored) {
                    currentUserId = null;
                }
            }

            if (!productService.canReadProduct(product, currentUserId)) return Result.error(403, "无权查看该商品");
            boolean purchaseActionsVisible = productPriceService.hasPurchaseActions(product, currentUserId);
            product.setPurchaseActionsVisible(purchaseActionsVisible);
            // 抹价前先算店主购买价，避免 calculateDetailPrices 内 applyDetailVisibility 清掉字段后无法回填
            ProductPriceService.PriceDisplayInfo purchasePrice = purchaseActionsVisible
                    ? productPriceService.resolvePurchaseDisplayPrice(product)
                    : null;
            productPriceService.calculateDetailPrices(product, currentUserId);
            if (purchaseActionsVisible) {
                productPriceService.fillPurchaseDisplayPrice(product, purchasePrice);
            }

            // 详情页风格跟商品发布者，不跟当前访客（设置页切换只对自己的商品生效）
            product.setGoodDetailStyle(sysUserPrefService.getGoodDetailStyle(product.getCreateUserId()));
            // 详情页提前展示运费摘要（与结算页模板口径一致）
            productService.fillShippingSummaryOnProduct(product);

            return Result.success(200, "查询成功", product);

        } catch (Exception e) {
            log.error("查询商品失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 收藏/取消收藏商品
     * ✅ 新增接口: 前端统一使用POST /product/collect调用
     *
     * @param httpRequest HTTP请求
     * @return 收藏结果
     * @author ysg
     * @since 2025-12-13
     */
    @PostMapping("/collect")
    @Operation(summary = "收藏/取消收藏商品", description = "如果已收藏则取消收藏，未收藏则添加收藏")
    public Result<Boolean> toggleCollect(@RequestBody java.util.Map<String, Object> params, HttpServletRequest httpRequest) {
        try {
            // 从token中获取用户ID
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));

            // 从请求体中获取商品ID
            Long productId = null;
            if (params.get("productId") != null) {
                productId = Long.valueOf(params.get("productId").toString());
            }

            if (productId == null || productId <= 0) {
                return Result.error(400, "商品ID不能为空");
            }

            // 调用收藏服务
            boolean success = productService.toggleCollect(userId, productId);

            if (success) {
                return Result.success(200, "操作成功", true);
            } else {
                return Result.error(400, "操作失败");
            }

        } catch (Exception e) {
            log.error("收藏操作失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 一键转存商品到自己店铺
     * ✅ 新增接口: 复制他人商品到当前用户店铺
     *
     * @param params 请求参数 (productId)
     * @param httpRequest HTTP请求
     * @return 转存结果（返回新商品ID）
     * @author ysg
     * @since 2025-12-13
     */
    @PostMapping("/transfer")
    @Operation(summary = "一键转存商品")
    public Result<Long> transferProduct(@RequestBody Map<String, Object> params, HttpServletRequest httpRequest) {
        try {
            // 提取token
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));

            // 提取商品ID
            Long productId = null;
            if (params.get("productId") != null) {
                productId = Long.valueOf(params.get("productId").toString());
            }

            if (productId == null || productId <= 0) {
                return Result.error(400, "商品ID不能为空");
            }

            log.info("[商品转存] 用户ID: {}, 商品ID: {}", userId, productId);

            // 调用新的转存服务
            Long newProductId = productTransferService.transferSingle(userId, productId, params);

            if (newProductId != null && newProductId > 0) {
                return Result.success(200, "转存成功", newProductId);
            } else {
                return Result.error(400, "转存失败");
            }

        } catch (BusinessException e) {
            log.error("[商品转存] 业务异常", e);
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("[商品转存] 系统异常", e);
            return Result.error(500, "转存失败: " + e.getMessage());
        }
    }

    /**
     * 批量转存商品
     * ✅ 新增接口: 批量复制他人商品到当前用户店铺
     * @param httpRequest HTTP请求
     * @return 批量转存结果
     */
    /**
     * 批量转存商品
     */
    @PostMapping("/batch/transfer")
    @Operation(summary = "批量转存商品", description = "批量复制他人商品到自己的店铺，支持价格修改")
    public Result<Map<String, Object>> batchTransferProducts(
            @RequestBody Map<String, Object> params,
            HttpServletRequest httpRequest) {
        try {
            // 提取token
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));

            // 调用新的转存服务
            Map<String, Object> result = productTransferService.transferBatch(userId, params);

            int successCount = (int) result.get("successCount");
            int failedCount = (int) result.get("failedCount");

            if (failedCount == 0) {
                return Result.success(200, "批量转存成功", result);
            } else if (successCount == 0) {
                return Result.error(400, "批量转存失败");
            } else {
                return Result.success(200, "部分商品转存成功", result);
            }

        } catch (BusinessException e) {
            log.error("[批量转存] 业务异常", e);
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("[批量转存] 系统异常", e);
            return Result.error(500, "转存失败: " + e.getMessage());
        }
    }

    /**
     * 批量删除商品
     * ✅ 新增接口: 批量删除多个商品（逻辑删除）
     *
     * @param params 请求参数，包含productIds数组
     * @param httpRequest HTTP请求
     * @return 批量操作结果
     * @author ysg - 资深架构师
     * @since 2025-12-15
     */
    @PostMapping("/batch/delete")
    @Operation(summary = "批量删除商品", description = "批量逻辑删除多个商品，只能删除自己的商品")
    public Result<?> batchDeleteProducts(@RequestBody java.util.Map<String, Object> params, HttpServletRequest httpRequest) {
        try {
            // 从token中获取用户ID
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));

            // 从请求体中获取商品ID列表
            @SuppressWarnings("unchecked")
            List<Object> productIdObjs = (List<Object>) params.get("productIds");
            if (productIdObjs == null || productIdObjs.isEmpty()) {
                return Result.error(400, "商品ID列表不能为空");
            }

            // 转换为Long类型
            List<Long> productIds = new ArrayList<>();
            for (Object obj : productIdObjs) {
                productIds.add(Long.valueOf(obj.toString()));
            }

            // 批量删除商品
            java.util.Map<String, Object> result = productService.batchDeleteProducts(productIds, userId);

            int successCount = (int) result.get("successCount");
            int failedCount = (int) result.get("failedCount");

            if (failedCount == 0) {
                return Result.success(200, "批量删除成功", result);
            } else if (successCount == 0) {
                return Result.error(400, "批量删除失败");
            } else {
                return Result.success(200, "部分商品删除成功", result);
            }

        } catch (Exception e) {
            log.error("批量删除商品失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 批量发布商品
     * ✅ 新增接口: 批量发布多个商品（设置status=1）
     *
     * @param params 请求参数，包含productIds数组
     * @param httpRequest HTTP请求
     * @return 批量操作结果
     * @author ysg - 资深架构师
     * @since 2025-12-15
     */
    @PostMapping("/batch/publish")
    @Operation(summary = "批量发布商品", description = "批量发布多个商品，将status设置为1，只能发布自己的商品")
    public Result<?> batchPublishProducts(@RequestBody java.util.Map<String, Object> params, HttpServletRequest httpRequest) {
        try {
            // 从token中获取用户ID
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));

            // 从请求体中获取商品ID列表
            @SuppressWarnings("unchecked")
            List<Object> productIdObjs = (List<Object>) params.get("productIds");
            if (productIdObjs == null || productIdObjs.isEmpty()) {
                return Result.error(400, "商品ID列表不能为空");
            }

            // 转换为Long类型
            List<Long> productIds = new ArrayList<>();
            for (Object obj : productIdObjs) {
                productIds.add(Long.valueOf(obj.toString()));
            }

            // 批量发布商品
            java.util.Map<String, Object> result = productService.batchPublishProducts(productIds, userId);

            int successCount = (int) result.get("successCount");
            int failedCount = (int) result.get("failedCount");

            if (failedCount == 0) {
                return Result.success(200, "批量上架成功", result);
            } else if (successCount == 0) {
                return Result.error(400, "批量上架失败");
            } else {
                return Result.success(200, "部分商品上架成功", result);
            }

        } catch (Exception e) {
            log.error("批量发布商品失败", e);
            return Result.error(400, e.getMessage());
        }
    }


    /**
     * 批量更新商品分类
     */
    @PostMapping("/batch/update-category")
    @Operation(summary = "批量更新商品分类")
    public Result<?> batchUpdateCategory(@RequestBody java.util.Map<String, Object> params, HttpServletRequest httpRequest) {
        try {
            // 获取用户ID
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }
            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));

            // 获取商品ID列表
            @SuppressWarnings("unchecked")
            List<Object> productIdObjs = (List<Object>) params.get("productIds");
            if (productIdObjs == null || productIdObjs.isEmpty()) {
                return Result.error(400, "商品ID列表不能为空");
            }

            // 获取分类列表
            @SuppressWarnings("unchecked")
            List<Object> categoryObjs = (List<Object>) params.get("categoryList");

            // 转换为Long类型 - 商品ID
            List<Long> productIds = new ArrayList<>();
            for (Object obj : productIdObjs) {
                productIds.add(Long.valueOf(obj.toString()));
            }

            // 转换为分类对象
            List<Map<String, Object>> categoryList = new ArrayList<>();
            if (categoryObjs != null) {
                for (Object obj : categoryObjs) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> categoryMap = (Map<String, Object>) obj;
                    categoryList.add(categoryMap);
                }
            }

            // 调用Service
            java.util.Map<String, Object> result = productService.batchUpdateCategory(productIds, categoryList, userId);

            int successCount = (int) result.get("successCount");
            int failedCount = (int) result.get("failedCount");

            if (failedCount == 0) {
                return Result.success(200, "批量更新分类成功", result);
            } else {
                return Result.success(200, "部分商品分类更新成功", result);
            }

        } catch (Exception e) {
            log.error("批量更新商品分类失败", e);
            return Result.error(400, e.getMessage());
        }
    }


    /**
     * 批量下架商品
     * ✅ 新增接口: 批量下架多个商品（设置status=2）
     *
     * @param params 请求参数，包含productIds数组
     * @param httpRequest HTTP请求
     * @return 批量操作结果
     */
    @PostMapping("/batch/unpublish")
    @Operation(summary = "批量下架商品", description = "批量下架多个商品，将status设置为2，只能下架自己的商品")
    public Result<?> batchUnpublishProducts(@RequestBody java.util.Map<String, Object> params, HttpServletRequest httpRequest) {
        try {
            // 从token中获取用户ID
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));

            // 从请求体中获取商品ID列表
            @SuppressWarnings("unchecked")
            List<Object> productIdObjs = (List<Object>) params.get("productIds");
            if (productIdObjs == null || productIdObjs.isEmpty()) {
                return Result.error(400, "商品ID列表不能为空");
            }

            // 转换为Long类型
            List<Long> productIds = new ArrayList<>();
            for (Object obj : productIdObjs) {
                productIds.add(Long.valueOf(obj.toString()));
            }

            // 批量下架商品
            java.util.Map<String, Object> result = productService.batchUnpublishProducts(productIds, userId);

            int successCount = (int) result.get("successCount");
            int failedCount = (int) result.get("failedCount");

            if (failedCount == 0) {
                return Result.success(200, "批量下架成功", result);
            } else if (successCount == 0) {
                return Result.error(400, "批量下架失败");
            } else {
                return Result.success(200, "部分商品下架成功", result);
            }

        } catch (Exception e) {
            log.error("批量下架商品失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 批量设置商品可见性
     * ✅ 新增接口: 批量设置多个商品的可见性
     *
     * @param params 请求参数，包含productIds数组和viewer值
     * @param httpRequest HTTP请求
     * @return 批量操作结果
     */
    @PostMapping("/batch/set-viewer")
    @Operation(summary = "批量设置商品可见性", description = "批量设置多个商品的可见性，只能设置自己的商品")
    public Result<?> batchSetViewer(@RequestBody java.util.Map<String, Object> params, HttpServletRequest httpRequest) {
        try {
            // 从token中获取用户ID
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));

            // 从请求体中获取商品ID列表
            @SuppressWarnings("unchecked")
            List<Object> productIdObjs = (List<Object>) params.get("productIds");
            if (productIdObjs == null || productIdObjs.isEmpty()) {
                return Result.error(400, "商品ID列表不能为空");
            }

            // 获取viewer值
            String viewer = null;
            if (params.get("viewer") != null) {
                viewer = params.get("viewer").toString();
            }

            // 验证viewer值
            if (viewer == null || viewer.trim().isEmpty()) {
                return Result.error(400, "可见性设置不能为空");
            }

            // 转换为Long类型
            List<Long> productIds = new ArrayList<>();
            for (Object obj : productIdObjs) {
                productIds.add(Long.valueOf(obj.toString()));
            }

            // 批量设置商品可见性
            java.util.Map<String, Object> result = productService.batchSetViewer(productIds, viewer, userId);

            int successCount = (int) result.get("successCount");
            int failedCount = (int) result.get("failedCount");

            if (failedCount == 0) {
                return Result.success(200, "批量设置可见性成功", result);
            } else if (successCount == 0) {
                return Result.error(400, "批量设置可见性失败");
            } else {
                return Result.success(200, "部分商品可见性设置成功", result);
            }

        } catch (Exception e) {
            log.error("批量设置商品可见性失败", e);
            return Result.error(400, e.getMessage());
        }
    }
    /**
     * 从请求头中提取token
     *
     * @param request HTTP请求
     * @return token
     */
    private String extractToken(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        return null;
    }

    /**
     * 根据用户ID查询商品ID列表 - 支持综合、上新、价格排序
     */
    @GetMapping("/batch/productId/{userId}")
    @Operation(summary = "根据用户ID查询商品ID列表",
            description = "支持综合、上新、价格排序")
    public Result<List<String>> selectProductIdByUserId(
            @PathVariable Long userId,
            @RequestParam(value = "sortType", defaultValue = "comprehensive") String sortType,
            @RequestParam(value = "endTime", defaultValue = "") String endTime,
            @RequestParam(value = "startTime", defaultValue = "") String startTime,
            @RequestParam(value = "sourceList", defaultValue = "") String sourceList,
            @RequestParam(value = "categoryList", defaultValue = "") String categoryList,
            @RequestParam(value = "priceAscending", defaultValue = "true") Boolean priceAscending,
            @RequestParam(value = "keyword", defaultValue = "") String keyword,
            @RequestParam(value = "limitNum", defaultValue = "-1") Integer limitNum,
            HttpServletRequest httpRequest) {
        try {
            // 参数验证
            if (userId == null || userId <= 0) {
                return Result.error(400, "用户ID参数错误");
            }

            log.info("[商品ID查询] 用户ID：{}，排序类型：{}，关键词：{}",
                    userId, sortType, keyword);

            String startStr = null;
            String endStr = null;

            if (StringUtils.hasText(startTime) && StringUtils.hasText(endTime)) {
                try {
                    LocalDateTime start = LocalDate.parse(startTime).atStartOfDay();
                    LocalDateTime end = LocalDate.parse(endTime).atTime(23, 59, 59);
                    startStr = start.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
                    endStr = end.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
                } catch (Exception e) {
                    log.warn("[商品ID查询] 日期参数解析失败，startTime={}, endTime={}", startTime, endTime, e);
                }
            }

            keyword = normalizeKeyword(keyword);
            // 批量ID查询的 category/source 需与店铺列表 DB 查询口径一致：
            // 逗号串包装成 JSON 数组串（"5,7" -> "[5,7]"），供 SQL 中 JSON_OVERLAPS 匹配 JSON 源列
            categoryList = bracketFilterParam(categoryList);
            sourceList = bracketFilterParam(sourceList);

            List<String> resultList = productMapper.selectProductIdByUserIdForBatchManage(userId, keyword, startStr, endStr, sourceList, categoryList, limitNum);
            log.info("[商品ID查询] 查询成功，共{}条", resultList.size());
            return Result.success(200, "查询成功", resultList);

        } catch (Exception e) {
            log.error("查询用户商品ID列表失败", e);
            return Result.error(400, "查询失败: " + e.getMessage());
        }
    }
    private static final class CachedDynamicStats {
        private final DynamicStatsDTO statsDTO;
        private final long expireAt;
        private final LocalDate cacheDate;

        private CachedDynamicStats(DynamicStatsDTO statsDTO) {
            this.statsDTO = statsDTO;
            this.expireAt = System.currentTimeMillis() + DYNAMIC_STATS_CACHE_TTL_MILLIS;
            this.cacheDate = LocalDate.now();
        }

        private boolean isValid() {
            return System.currentTimeMillis() < expireAt && LocalDate.now().equals(cacheDate);
        }

        private DynamicStatsDTO getStatsDTO() {
            return statsDTO;
        }
    }


    /**
     * 查询商品列表
     *
     * @param request HTTP请求
     * @return 商品列表
     */
    @GetMapping("/list/index/all")
    public Result<ProductPageResult> productListIndexAll(HttpServletRequest request,
        @RequestParam(value = "page", defaultValue = "1") Integer page,
        @RequestParam(value = "size", defaultValue = "10") Integer size,
        @RequestParam(value = "lite", defaultValue = "false") Boolean lite
    ) {
        try {
            // 从token中获取用户ID
            String token = extractToken(request);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));

            // 参数验证
            if (page <= 0) page = 1;
            if (size <= 0) size = 20;
            if (size > 100) size = 100; // 限制最大100条

            ProductPageResult pageResult;
            // 查询用户商品列表（ES 优先，失败自动降级数据库查询）
            pageResult = productService.productListIndexAllWithEs(
                    page, size, userId, lite
            );
            return Result.success(200, "查询成功", pageResult);

        } catch (Exception e) {
            log.error("查询用户商品列表失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    private String normalizeFilter(String value) {
        return value == null ? "" : value;
    }

    /**
     * 将逗号分隔的筛选串包装成 JSON 数组串（如 "5,7" -> "[5,7]"；已含 "[" 则不重复包装），
     * 供批量商品ID查询等场景按 JSON_OVERLAPS 匹配 JSON 源列。
     */
    private String bracketFilterParam(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        return value.contains("[") ? value : "[" + value + "]";
    }

    private String normalizeKeyword(String keyword) {
        return keyword == null ? "" : keyword.trim();
    }
}
