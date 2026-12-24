package com.example.ht.storage.service;

import cn.hutool.core.io.FileUtil;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.exception.BusinessException;
import com.example.ht.product.entity.Product;
import com.example.ht.product.service.ProductService;
import com.example.ht.storage.dto.CleanupImageDTO;
import com.example.ht.storage.dto.CleanupProductPageDTO;
import com.example.ht.storage.mapper.StorageMapper;
import com.example.ht.storage.util.DocSizeEstimator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** 独立商品清理视图，不修改旧图片分页或其他清理分类。 */
@Service
@RequiredArgsConstructor
public class StorageCleanupProductService {
    private final StorageMapper storageMapper;
    private final ProductService productService;
    private final SysDocService sysDocService;

    /** 支持按商品维度清理的分类：商品图片 / 转存商品 / 搬家商品 */
    private static final Set<String> PRODUCT_CATEGORIES =
            new HashSet<>(Arrays.asList("user_delisted", "transferred", "moved"));

    /** 兼容既有调用：默认按「商品图片」口径分页。 */
    public CleanupProductPageDTO getCleanupProducts(Long userId, int page, int size, String sortType) {
        return getCleanupProducts(userId, page, size, sortType, "user_delisted");
    }

    public CleanupProductPageDTO getCleanupProducts(Long userId, int page, int size, String sortType,
                                                    String categoryType) {
        if (userId == null) {
            throw new BusinessException(401, "未登录");
        }
        if (page < 1 || size < 1 || size > 40
                || !("updated".equals(sortType) || "created".equals(sortType))) {
            throw new BusinessException(400, "page须大于等于1，size须为1-40，sortType仅支持updated或created");
        }
        // 分类只决定商品范围；文档集合仍是该商品的全部有效文档，与各分类的统计口径一致
        String resolvedCategory = (categoryType == null || categoryType.trim().isEmpty())
                ? "user_delisted" : categoryType.trim();
        if (!PRODUCT_CATEGORIES.contains(resolvedCategory)) {
            throw new BusinessException(400, "categoryType仅支持user_delisted、transferred、moved");
        }

        long offset = ((long) page - 1) * size;
        // 先分页取主键，再按主键回表；避免大 JSON 字段参与排序，也避免逐行相关子查询。
        List<Long> candidateIds = storageMapper.selectCleanupProductIds(
                userId, offset, size + 1, sortType, resolvedCategory);
        boolean hasMore = candidateIds.size() > size;
        List<Long> pageIds = new ArrayList<>(candidateIds.subList(0, Math.min(size, candidateIds.size())));
        if (pageIds.isEmpty()) {
            return new CleanupProductPageDTO(Collections.emptyList(), page, size, false);
        }

        Map<Long, Product> rowsById = new HashMap<>();
        for (Product row : storageMapper.selectCleanupProductsByIds(userId, pageIds)) {
            if (row != null && row.getId() != null) {
                rowsById.put(row.getId(), row);
            }
        }
        // 两次查询之间商品被并发删除时跳过该行，保持既有分页顺序不变。
        List<Product> products = new ArrayList<>(pageIds.size());
        for (Long productId : pageIds) {
            Product row = rowsById.get(productId);
            if (row != null) {
                products.add(row);
            }
        }
        if (products.isEmpty()) {
            return new CleanupProductPageDTO(Collections.emptyList(), page, size, false);
        }
        if (products.stream().anyMatch(product -> !userId.equals(product.getCreateUserId()))) {
            throw new BusinessException(403, "只能查看本人商品");
        }

        List<Long> productIds = products.stream().map(Product::getId).collect(Collectors.toList());
        List<CleanupProductPageDTO.DocRow> docs = storageMapper.selectCleanupDocsByProductIds(userId, productIds);
        Map<Long, Map<Long, CleanupImageDTO>> docsByProduct = new LinkedHashMap<>();
        for (Long productId : productIds) {
            docsByProduct.put(productId, new LinkedHashMap<>());
        }
        // 仅按单商品 docId 去重，共享文档可出现在多个商品，清理统计由前端全局去重。
        for (CleanupProductPageDTO.DocRow doc : docs) {
            Map<Long, CleanupImageDTO> productDocs = docsByProduct.get(doc.getProductId());
            if (productDocs != null && doc.getDocId() != null) {
                // 与实际清理统一使用真实 ext/MIME 估算，正数字节不变，null/0 按类型回填。
                doc.setSizeBytes(DocSizeEstimator.estimate(doc.getMimeType(), doc.getExt(), doc.getSizeBytes()));
                productDocs.putIfAbsent(doc.getDocId(), doc);
            }
        }
        List<Long> docIds = docsByProduct.values().stream().flatMap(value -> value.keySet().stream())
                .distinct().collect(Collectors.toList());
        Map<Long, String> urls = docIds.isEmpty() ? Collections.emptyMap()
                : sysDocService.resolveAccessUrlByIds(docIds);
        for (Map<Long, CleanupImageDTO> productDocs : docsByProduct.values()) {
            for (CleanupImageDTO doc : productDocs.values()) {
                doc.setThumbnailUrl(urls.get(doc.getDocId()));
                doc.setSizeDisplay(FileUtil.readableFileSize(doc.getSizeBytes()));
            }
        }

        // 展示增强不读取清理集合，不允许媒体裁剪或已删除商品过滤改变商品页。
        List<Map<String, Object>> displays = productService.enhanceCleanupProducts(products, userId);
        Map<Long, Map<String, Object>> displayById = displays.stream().collect(Collectors.toMap(
                display -> (Long) display.get("id"), display -> display));
        List<CleanupProductPageDTO.Item> items = new ArrayList<>();
        for (Long productId : productIds) {
            Map<String, Object> display = displayById.get(productId);
            if (display == null) {
                throw new IllegalStateException("商品清理展示增强不能减少商品行数");
            }
            items.add(new CleanupProductPageDTO.Item(display,
                    new ArrayList<>(docsByProduct.get(productId).values())));
        }
        return new CleanupProductPageDTO(items, page, size, hasMore);
    }
}
