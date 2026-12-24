package com.example.ht.controller;

import com.example.ht.common.Result;
import com.example.ht.config.ElasticsearchConfig;
import com.example.ht.dto.moveProducts.MoveRequest;
import com.example.ht.dto.moveProducts.Product;
import com.example.ht.product.document.ProductDocument;
import com.example.ht.product.service.ProductEsService;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.service.impl.move.MoveService;
import com.example.ht.service.impl.move.ProductService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/move")
@Slf4j
@Tag(name = "小程序搬家功能（素材采集）", description = "搬家功能（素材采集）相关接口")
public class BanjiaController {
    private final ProductService productService;
    private final MoveService moveService;
    private final ProductEsService productEsService;
    private final ElasticsearchConfig elasticsearchConfig;

    public BanjiaController(ProductService productService, MoveService moveService,
                            ProductEsService productEsService,
                            ElasticsearchConfig elasticsearchConfig) {
        this.productService = productService;
        this.moveService = moveService;
        this.productEsService = productEsService;
        this.elasticsearchConfig = elasticsearchConfig;
    }

    @GetMapping("/resolve-store")
    public Result<String> resolveStore(@RequestParam String url) {
        try {
            String albumId = productService.resolveStoreAlbumId(url);
            return Result.success(albumId);
        } catch (Exception e) {
            log.error("解析商家链接失败, url={}", url, e);
            return Result.error(e.getMessage());
        }
    }

    @GetMapping("/resolve-store-info")
    public Result<Map<String, Object>> resolveStoreInfo(@RequestParam String url) {
        try {
            ProductService.StoreInfo storeInfo = productService.resolveStoreInfo(url);
            Map<String, Object> data = new HashMap<>();
            data.put("albumId", storeInfo.getAlbumId());
            data.put("storeName", storeInfo.getStoreName());
            data.put("storeAvatar", storeInfo.getStoreAvatar());
            return Result.success(data);
        } catch (Exception e) {
            log.error("解析店铺信息失败, url={}", url, e);
            return Result.error(e.getMessage());
        }
    }

    @GetMapping("/products")
    public Result<Map<String, Object>> getProducts(
            @RequestParam String albumId,
            @RequestParam(required = false) Long cursor,
            @RequestParam(required = false) Long tagId,
            @RequestParam(required = false, defaultValue = "all") String listType,
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) Boolean migratedOnly,
            @RequestParam(required = false, defaultValue = "1") Integer page) {
        try {
            String normalizedListType = normalizeListType(listType);
            boolean isNewList = "new".equals(normalizedListType);

            ProductService.ParseResult parsed;
            if (productService.hasSearchCondition(title)) {
                parsed = productService.searchProducts(albumId, normalizedListType, title, tagId, startDate, endDate, page != null ? page : 1);
            } else {
                parsed = productService.fetchProducts(albumId, cursor, tagId, isNewList);
            }

            List<Product> items = parsed.items();
            if (items != null && !items.isEmpty()) {
                Long userId = SecurityUserUtil.currentUserIdOrNull();
                if (userId != null && elasticsearchConfig.isEnabled() && elasticsearchConfig.isProductEnabled()) {
                    List<String> productIds = items.stream()
                            .map(Product::getId)
                            .filter(id -> id != null && !id.trim().isEmpty())
                            .distinct()
                            .collect(Collectors.toList());

                    if (!productIds.isEmpty()) {
                        Map<String, ProductDocument> migratedMap =
                                productEsService.findMigratedProducts(productIds, userId);

                        for (Product item : items) {
                            if (item.getId() != null && migratedMap.containsKey(item.getId())) {
                                item.setMigrated(true);
                                ProductDocument doc = migratedMap.get(item.getId());
                                if (doc.getLastViewTime() != null) {
                                    item.setSyncTime(doc.getLastViewTime().format(
                                            java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
                                }
                            }
                        }
                    }
                }
            }
            if (Boolean.TRUE.equals(migratedOnly)) {
                List<Product> filtered = items.stream()
                        .filter(Product::isMigrated)
                        .collect(Collectors.toList());
                parsed = new ProductService.ParseResult(
                        filtered, parsed.nextCursor(), parsed.isLoadMore(), parsed.getStoreInfo());
            } else if (migratedOnly != null && !migratedOnly) {
                List<Product> filtered = items.stream()
                        .filter(item -> !item.isMigrated())
                        .collect(Collectors.toList());
                parsed = new ProductService.ParseResult(
                        filtered, parsed.nextCursor(), parsed.isLoadMore(), parsed.getStoreInfo());
            }
            ProductService.StoreInfo storeInfo = productService.buildStoreInfo(albumId, parsed);
            int currentPageCount = parsed.items() == null ? 0 : parsed.items().size();

            int newTotal = defaultCount(storeInfo.getNewItemCount());
            int allTotal = defaultCount(storeInfo.getTotalItemCount());

            int total;
            int apiTotalCount = isNewList ? newTotal : allTotal;
            total = apiTotalCount > 0 ? apiTotalCount : currentPageCount;

            Map<String, Object> data = new HashMap<>();
            data.put("data", parsed.items());
            data.put("total", total);
            data.put("listType", normalizedListType);
            data.put("listTypeLabel", isNewList ? "上新商品" : "全部商品");
            data.put("displayedCount", currentPageCount);
            data.put("currentPageCount", currentPageCount);
            data.put("newTotal", newTotal);
            data.put("allTotal", apiTotalCount);
            data.put("nextCursor", parsed.nextCursor());
            data.put("isLoadMore", parsed.isLoadMore());
            data.put("storeInfo", storeInfo);
            return Result.success(data);
        } catch (Exception e) {
            log.error("获取商品列表失败, albumId={}, tagId={}, listType={}, title={}, startDate={}, endDate={}",
                    albumId, tagId, listType, title, startDate, endDate, e);
            return Result.error(e.getMessage());
        }
    }

    @GetMapping("/tags")
    public Result<Map<String, Object>> getTags(@RequestParam String albumId) {
        try {
            ProductService.TagResult tagResult = productService.fetchTags(albumId);
            Map<String, Object> data = new HashMap<>();
            data.put("tags", tagResult.getTags());
            data.put("groups", tagResult.getGroups());
            return Result.success(data);
        } catch (Exception e) {
            log.error("获取分类标签失败, albumId={}", albumId, e);
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/move")
    public Result<String> startMove(@RequestBody MoveRequest request) {
        try {
            String sessionId = request.getSessionId();
            if (!hasText(sessionId)) {
                return Result.error("sessionId 不能为空");
            }
            if (request.getProducts() == null || request.getProducts().isEmpty()) {
                return Result.error("请至少选择一件商品");
            }
            log.info("收到搬家请求, sessionId={}, 商品数量={}", sessionId, request.getProducts().size());
            moveService.startMoving(sessionId, request);
            return Result.success("搬家任务已启动，请通过 WebSocket 监听进度");
        } catch (Exception e) {
            log.error("启动搬家任务失败", e);
            return Result.error(e.getMessage());
        }
    }

    private String normalizeListType(String listType) {
        if (listType == null) {
            return "all";
        }
        String normalized = listType.trim().toLowerCase(Locale.ROOT);
        if ("all".equals(normalized) || "new".equals(normalized)) {
            return normalized;
        }
        throw new IllegalArgumentException("listType 仅支持 all 或 new");
    }

    private static int defaultCount(Integer value) {
        return value == null ? 0 : value;
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}