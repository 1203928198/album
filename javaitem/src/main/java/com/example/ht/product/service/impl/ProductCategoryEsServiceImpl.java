package com.example.ht.product.service.impl;

import com.example.ht.config.ElasticsearchConfig;
import com.example.ht.product.document.ProductCategoryDocument;
import com.example.ht.product.entity.ProductCategory;
import com.example.ht.product.repository.ProductCategoryEsRepository;
import com.example.ht.product.service.ProductCategoryEsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.elasticsearch.index.query.QueryBuilders;
import org.elasticsearch.search.aggregations.Aggregation;
import org.elasticsearch.search.aggregations.AggregationBuilders;
import org.elasticsearch.search.aggregations.Aggregations;
import org.elasticsearch.search.aggregations.bucket.terms.ParsedLongTerms;
import org.elasticsearch.search.aggregations.bucket.terms.Terms;
import org.elasticsearch.search.aggregations.bucket.filter.FiltersAggregator;
import org.elasticsearch.search.aggregations.bucket.filter.ParsedFilters;
import org.elasticsearch.search.aggregations.metrics.Max;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.elasticsearch.core.AggregationsContainer;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.IndexedObjectInformation;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.data.elasticsearch.core.mapping.IndexCoordinates;
import org.springframework.data.elasticsearch.core.query.IndexQuery;
import org.springframework.data.elasticsearch.core.query.IndexQueryBuilder;
import org.springframework.data.elasticsearch.core.query.NativeSearchQuery;
import org.springframework.data.elasticsearch.core.query.NativeSearchQueryBuilder;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 商品分类 ES 服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductCategoryEsServiceImpl implements ProductCategoryEsService {

    /**
     * 批量存在性判定的单批 id 上限。
     *
     * <p>走 {@code _mget}（{@code findAllById}），不受 ES {@code max_result_window}(10000) 限制；
     * 用 search 的 from/size 深分页在分类数超过 10000 时会直接报 {@code Result window is too large}。</p>
     */
    private static final int EXISTENCE_BATCH_SIZE = 5000;

    /** findAllIds search_after 翻页的页大小（文档 id 即分类 id，翻页只依赖文档数，不受 id 空洞影响）。 */
    private static final int FIND_ALL_IDS_PAGE_SIZE = 1000;

    /** findAllIds 单轮最多翻页数（防止异常数据量拖长巡检，超出则跳过本轮）。 */
    private static final int FIND_ALL_IDS_MAX_PAGES = 2000;

    private final ProductCategoryEsRepository categoryEsRepository;
    private final ElasticsearchConfig elasticsearchConfig;
    private final ElasticsearchOperations elasticsearchOperations;

    @Override
    public void syncCategories(List<ProductCategory> categories) {
        // 检查是否启用 ES 和分类 ES
        if (!elasticsearchConfig.isEnabled() || !elasticsearchConfig.isCategoryEnabled()) {
            log.debug("分类 ES 同步已禁用，跳过批量同步: count={}", categories == null ? 0 : categories.size());
            return;
        }
        if (categories == null || categories.isEmpty()) {
            return;
        }

        try {
            List<ProductCategoryDocument> documents = categories.stream()
                    .filter(category -> {
                        if (category.getId() == null) {
                            log.warn("跳过ID为null的分类: {}", category);
                            return false;
                        }
                        return true;
                    })
                    .map(this::convertToDocument)
                    .collect(Collectors.toList());

            if (!documents.isEmpty()) {
                // 显式使用 ES Bulk API 批量写入
                List<IndexQuery> queries = documents.stream()
                        .map(doc -> new IndexQueryBuilder()
                                .withId(String.valueOf(doc.getId()))
                                .withObject(doc)
                                .build())
                        .collect(Collectors.toList());

                List<IndexedObjectInformation> results = elasticsearchOperations.bulkIndex(queries, IndexCoordinates.of("product_category"));

                long failedCount = results.stream().filter(Objects::isNull).count();
                if (failedCount > 0) {
                    log.error("Bulk写入分类存在失败项: failed={}/{}", failedCount, results.size());
                    throw new RuntimeException("Bulk写入分类存在失败项: " + failedCount);
                }
                log.info("批量同步分类到ES成功(Bulk API): count={}", documents.size());
            }
        } catch (Exception e) {
            log.error("批量同步分类到ES失败", e);
            throw new RuntimeException("批量同步分类到ES失败: " + e.getMessage(), e);
        }
    }

    @Override
    public void syncCategory(ProductCategory category) {
        // 检查是否启用 ES 和分类 ES
        if (!elasticsearchConfig.isEnabled() || !elasticsearchConfig.isCategoryEnabled()) {
            log.debug("分类 ES 同步已禁用，跳过同步: categoryId={}", category == null ? null : category.getId());
            return;
        }

        if (category == null) {
            return;
        }

        try {
            ProductCategoryDocument document = convertToDocument(category);
            categoryEsRepository.save(document);
            log.debug("同步分类到ES成功，ID: {}", category.getId());
        } catch (Exception e) {
            log.error("同步分类到ES失败，ID: {}", category.getId(), e);
            throw new RuntimeException("同步分类到ES失败: " + e.getMessage(), e);
        }
    }

    @Override
    public void refreshCategoryIndex() {
        if (!elasticsearchConfig.isEnabled() || !elasticsearchConfig.isCategoryEnabled()) {
            log.debug("分类 ES 同步已禁用，跳过索引刷新");
            return;
        }
        try {
            elasticsearchOperations.indexOps(ProductCategoryDocument.class).refresh();
            log.debug("分类索引刷新完成，写入的文档已可被搜索");
        } catch (Exception e) {
            log.error("刷新分类索引失败（不影响分类增删改本身，由兜底巡检补偿）", e);
        }
    }

    @Override
    public List<ProductCategoryDocument> getCategoriesByLevel(Long userId, Integer level) {
        try {
            // 只查询启用状态的分类
            return categoryEsRepository.findByUserIdAndLevelAndStatusOrderBySortOrderAsc(userId, level, 1);
        } catch (Exception e) {
            log.error("从ES查询分类失败，userId: {}, level: {}", userId, level, e);
            throw new RuntimeException("从ES查询分类失败: " + e.getMessage(), e);
        }
    }

    @Override
    public List<ProductCategoryDocument> getCategoriesByUserId(Long userId) {
        try {
            return categoryEsRepository.findByUserIdOrderBySortOrderAsc(userId);
        } catch (Exception e) {
            log.error("从ES查询用户所有分类失败，userId: ", userId, e);
            throw new RuntimeException("从ES查询用户所有分类失败: " + e.getMessage(), e);
        }
    }

    @Override
    public Map<Long, String> getCategoryNamesByIds(Collection<Long> ids) {
        Map<Long, String> result = new HashMap<>();
        if (ids == null || ids.isEmpty()) {
            return result;
        }
        Set<Long> distinctIds = ids.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        if (distinctIds.isEmpty()) {
            return result;
        }
        if (!elasticsearchConfig.isEnabled()) {
            log.debug("分类 ES 未启用，跳过按 ID 查询分类名: count={}", distinctIds.size());
            return result;
        }
        try {
            Iterable<ProductCategoryDocument> documents = categoryEsRepository.findAllById(distinctIds);
            if (documents != null) {
                for (ProductCategoryDocument doc : documents) {
                    if (doc != null && doc.getId() != null && doc.getCategoryName() != null) {
                        result.put(doc.getId(), doc.getCategoryName());
                    }
                }
            }
            log.debug("ES 按 ID 查询分类名完成: 请求数={}, 命中数={}", distinctIds.size(), result.size());
        } catch (Exception e) {
            log.warn("ES 按 ID 查询分类名失败: ids={}", distinctIds, e);
        }
        return result;
    }

    @Override
    public Set<Long> findExistingIds(Collection<Long> ids) {
        if (!elasticsearchConfig.isEnabled() || !elasticsearchConfig.isCategoryEnabled()) {
            return null;
        }
        if (ids == null || ids.isEmpty()) {
            return new HashSet<>();
        }
        List<Long> distinct = ids.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList());
        try {
            Set<Long> existing = new HashSet<>();
            // 分批 _mget：分类数可能超过 max_result_window(10000)，不能用 search 深分页
            for (int i = 0; i < distinct.size(); i += EXISTENCE_BATCH_SIZE) {
                List<Long> chunk = distinct.subList(i, Math.min(i + EXISTENCE_BATCH_SIZE, distinct.size()));
                Iterable<ProductCategoryDocument> docs = categoryEsRepository.findAllById(chunk);
                if (docs == null) {
                    continue;
                }
                for (ProductCategoryDocument doc : docs) {
                    if (doc != null && doc.getId() != null) {
                        existing.add(doc.getId());
                    }
                }
            }
            return existing;
        } catch (Exception e) {
            // 查询失败 = 状态未知：返回 null 由调用方显示「分类索引不可用」，不降级数据库分类
            log.warn("[es-sync-stats] 批量查询分类索引存在性失败, size={}", distinct.size(), e);
            return null;
        }
    }

    @Override
    public Long countAll() {
        if (!elasticsearchConfig.isEnabled() || !elasticsearchConfig.isCategoryEnabled()) {
            return null;
        }
        try {
            return elasticsearchOperations.count(
                    new NativeSearchQueryBuilder().build(),
                    ProductCategoryDocument.class,
                    IndexCoordinates.of("product_category"));
        } catch (Exception e) {
            log.warn("统计ES分类文档数失败", e);
            return null;
        }
    }

    @Override
    public Set<Long> findAllIds() {
        if (!elasticsearchConfig.isEnabled() || !elasticsearchConfig.isCategoryEnabled()) {
            return null;
        }
        Set<Long> ids = new HashSet<>();
        try {
            // search_after 深翻页：翻页次数只与文档数相关，不受 id 空洞与 max_result_window(10000) 限制；
            // 文档 id 即分类 id，直接取 doc id，无需回查 _source
            List<Object> after = null;
            int page = 0;
            while (page < FIND_ALL_IDS_MAX_PAGES) {
                NativeSearchQueryBuilder builder = new NativeSearchQueryBuilder()
                        .withPageable(PageRequest.of(0, FIND_ALL_IDS_PAGE_SIZE))
                        .withSort(Sort.by(Sort.Direction.ASC, "id"));
                if (after != null) {
                    builder.withSearchAfter(after);
                }
                SearchHits<ProductCategoryDocument> hits =
                        elasticsearchOperations.search(builder.build(), ProductCategoryDocument.class);
                List<SearchHit<ProductCategoryDocument>> searchHits = hits.getSearchHits();
                if (searchHits.isEmpty()) {
                    // 枚举自然完成
                    return ids;
                }
                for (SearchHit<ProductCategoryDocument> hit : searchHits) {
                    try {
                        ids.add(Long.valueOf(hit.getId()));
                    } catch (NumberFormatException ignored) {
                    }
                }
                if (searchHits.size() < FIND_ALL_IDS_PAGE_SIZE) {
                    return ids;
                }
                after = new ArrayList<>(searchHits.get(searchHits.size() - 1).getSortValues());
                page++;
            }
            // 达到单轮翻页上限：返回已枚举部分（照样执行清洗，不清算为失败），下轮从头继续；
            // 本轮清掉的文档会移出索引，下轮翻页窗口自然前移，等价于断点续传
            log.warn("枚举ES分类文档id达到单轮翻页上限: maxPages={}, 本轮枚举={}条，剩余下轮继续",
                    FIND_ALL_IDS_MAX_PAGES, ids.size());
            return ids;
        } catch (Exception e) {
            // 查询失败时返回 null，本轮跳过对账
            log.warn("枚举ES分类文档id失败", e);
            return null;
        }
    }

    @Override
    public Map<Long, Long> countChildrenByParentIds(Long userId, List<Long> parentIds) {
        Map<Long, Long> result = new HashMap<>();
        if (userId == null || parentIds == null || parentIds.isEmpty()) {
            return result;
        }
        try {
            FiltersAggregator.KeyedFilter[] filters = parentIds.stream().filter(Objects::nonNull).distinct()
                    .map(id -> new FiltersAggregator.KeyedFilter(String.valueOf(id), parentQuery(id)))
                    .toArray(FiltersAggregator.KeyedFilter[]::new);
            if (filters.length == 0) return result;
            // 一次 filters 聚合覆盖多父级与未回填的单父级旧文档，同一分类在每个父级内仅计一次。
            NativeSearchQuery query = new NativeSearchQueryBuilder()
                    .withQuery(QueryBuilders.boolQuery()
                            .filter(QueryBuilders.termQuery("userId", userId))
                            .filter(QueryBuilders.termQuery("level", 2))
                            .filter(QueryBuilders.termQuery("status", 1)))
                    // 只要聚合结果：命中数据 size 取最小值 1（PageRequest 不允许 size < 1，写 0 会直接抛异常）
                    .withPageable(PageRequest.of(0, 1))
                    .addAggregation(AggregationBuilders.filters("children_by_parent", filters))
                    .build();

            SearchHits<ProductCategoryDocument> searchHits = elasticsearchOperations.search(query, ProductCategoryDocument.class);
            if (!searchHits.hasAggregations()) {
                return result;
            }
            AggregationsContainer<?> container = searchHits.getAggregations();
            Aggregations aggregations = (Aggregations) container.aggregations();
            ParsedFilters terms = aggregations.get("children_by_parent");
            if (terms == null) {
                return result;
            }
            for (org.elasticsearch.search.aggregations.bucket.filter.Filters.Bucket bucket : terms.getBuckets()) {
                result.put(Long.valueOf(bucket.getKeyAsString()), bucket.getDocCount());
            }
            log.debug("ES聚合统计二级分类数量成功，userId={}, parentCount={}", userId, result.size());
            return result;
        } catch (Exception e) {
            log.error("从ES聚合统计二级分类数量失败，userId: {}, parentIds: {}", userId, parentIds, e);
            throw new RuntimeException("从ES聚合统计二级分类数量失败: " + e.getMessage(), e);
        }
    }

    @Override
    public List<ProductCategoryDocument> getSubCategories(Long userId, Long parentId) {
        try {
            if (userId == null || parentId == null) return new ArrayList<>();
            List<ProductCategoryDocument> result = new ArrayList<>();
            List<Object> after = null;
            while (true) {
                NativeSearchQueryBuilder builder = new NativeSearchQueryBuilder()
                        .withQuery(QueryBuilders.boolQuery().filter(QueryBuilders.termQuery("userId", userId))
                                .filter(QueryBuilders.termQuery("level", 2)).filter(QueryBuilders.termQuery("status", 1))
                                .filter(parentQuery(parentId)))
                        .withPageable(PageRequest.of(0, 1000))
                        .withSort(Sort.by(Sort.Order.asc("sortOrder"), Sort.Order.asc("id")));
                if (after != null) builder.withSearchAfter(after);
                List<SearchHit<ProductCategoryDocument>> hits = elasticsearchOperations.search(builder.build(), ProductCategoryDocument.class).getSearchHits();
                for (SearchHit<ProductCategoryDocument> hit : hits) result.add(hit.getContent());
                if (hits.size() < 1000) return result;
                List<Object> next = new ArrayList<>(hits.get(hits.size()-1).getSortValues());
                if (next.isEmpty() || next.equals(after)) throw new IllegalStateException("分类查询游标未推进");
                after = next;
            }
        } catch (Exception e) {
            log.error("从ES查询子分类失败，userId: {}, parentId: {}", userId, parentId, e);
            throw new RuntimeException("从ES查询子分类失败: " + e.getMessage(), e);
        }
    }

    @Override
    public void deleteCategory(Long id) {
        // 检查是否启用 ES 和分类 ES
        if (!elasticsearchConfig.isEnabled() || !elasticsearchConfig.isCategoryEnabled()) {
            log.debug("分类 ES 删除已禁用，跳过删除: categoryId={}", id);
            return;
        }

        try {
            categoryEsRepository.deleteById(id);
            log.debug("从ES删除分类成功，ID: {}", id);
        } catch (Exception e) {
            log.error("从ES删除分类失败，ID: {}", id, e);
            throw new RuntimeException("从ES删除分类失败: " + e.getMessage(), e);
        }
    }

    @Override
    public void deleteCategories(List<Long> ids) {
        // 检查是否启用 ES 和分类 ES
        if (!elasticsearchConfig.isEnabled() || !elasticsearchConfig.isCategoryEnabled()) {
            log.debug("分类 ES 删除已禁用，跳过批量删除: count={}", ids.size());
            return;
        }
        if (ids == null || ids.isEmpty()) {
            return;
        }

        try {
            categoryEsRepository.deleteAllById(ids);
            log.info("批量从ES删除分类成功: count={}", ids.size());
        } catch (Exception e) {
            log.error("批量从ES删除分类失败", e);
            throw new RuntimeException("批量从ES删除分类失败: " + e.getMessage(), e);
        }
    }

    @Override
    public void deleteAll() {
        // 检查是否启用 ES 和分类 ES
        if (!elasticsearchConfig.isEnabled() || !elasticsearchConfig.isCategoryEnabled()) {
            log.debug("分类 ES 删除已禁用，跳过清空索引");
            return;
        }

        try {
            categoryEsRepository.deleteAll();
            log.info("清空ES分类索引成功");
        } catch (Exception e) {
            log.error("清空ES分类索引失败", e);
            throw new RuntimeException("清空ES分类索引失败: " + e.getMessage(), e);
        }
    }

    /**
     * 转换为 ES 文档
     */
    private ProductCategoryDocument convertToDocument(ProductCategory category) {
        ProductCategoryDocument document = new ProductCategoryDocument();
        document.setId(category.getId());
        document.setUserId(category.getUserId());
        document.setParentId(category.getParentId());
        java.util.Set<Long> parents = new java.util.LinkedHashSet<>();
        if (category.getParentIds() != null) {
            for (String raw : category.getParentIds().split(",")) {
                try { long id = Long.parseLong(raw.trim()); if (id > 0) parents.add(id); }
                catch (NumberFormatException ignored) { /* 兼容历史坏值，不中断整批同步 */ }
            }
        }
        if (category.getParentId() != null && category.getParentId() > 0) parents.add(category.getParentId());
        document.setParentIds(new ArrayList<>(parents));
        document.setCategoryName(category.getCategoryName());
        document.setCategoryIcon(category.getCategoryIcon());
        document.setSortOrder(category.getSortOrder());
        document.setLevel(category.getLevel());
        document.setStatus(category.getStatus());
        document.setCreateTime(category.getCreateTime());
        document.setUpdateTime(category.getUpdateTime());
        return document;
    }

    static org.elasticsearch.index.query.QueryBuilder parentQuery(Long parentId) {
        return QueryBuilders.boolQuery().minimumShouldMatch(1)
                .should(QueryBuilders.termQuery("parentIds", parentId))
                .should(QueryBuilders.boolQuery().mustNot(QueryBuilders.existsQuery("parentIds"))
                        .filter(QueryBuilders.termQuery("parentId", parentId)));
    }

    // ==================== ES 采集兜底巡检：ES 侧水位 ====================

    @Override
    public Long maxId() {
        return extractMaxLong("id");
    }

    @Override
    public java.time.LocalDateTime maxUpdateTime() {
        return extractMaxDate("updateTime");
    }

    /**
     * 取 ES 指定字段的 max 聚合值（原始 double）。
     *
     * <p>只用 {@code size=0} + 一个 max 聚合，走 doc_values，代价极低；
     * 索引为空时 ES 返回 {@code null} / {@code NaN}，这里统一归一为 {@code null}。</p>
     */
    private Double maxAggValue(String field) {
        if (!elasticsearchConfig.isEnabled() || !elasticsearchConfig.isCategoryEnabled()) {
            return null;
        }
        try {
            NativeSearchQuery query = new NativeSearchQueryBuilder()
                    .withQuery(QueryBuilders.matchAllQuery())
                    .addAggregation(AggregationBuilders.max("watermark").field(field))
                    .withPageable(PageRequest.of(0, 1))
                    .build();
            SearchHits<ProductCategoryDocument> searchHits =
                    elasticsearchOperations.search(query, ProductCategoryDocument.class);
            if (searchHits == null || !searchHits.hasAggregations()) {
                return null;
            }
            AggregationsContainer<?> container = searchHits.getAggregations();
            if (container == null) {
                return null;
            }
            Object raw = container.aggregations();
            if (!(raw instanceof Aggregations)) {
                return null;
            }
            Max max = ((Aggregations) raw).get("watermark");
            if (max == null) {
                return null;
            }
            double value = max.getValue();
            if (Double.isNaN(value) || Double.isInfinite(value)) {
                return null;
            }
            return value;
        } catch (Exception e) {
            // 不能返回 null：调用方约定 null 表示「索引为空」，返回 null 会把 ES 故障
            // 误判成「索引为空」而只告警、不补齐。这里如实抛出，由巡检捕获并标记为「异常」。
            throw new RuntimeException("取 ES product_category." + field + " 水位失败: " + e.getMessage(), e);
        }
    }

    /** long 型字段的水位（如 id）。 */
    private Long extractMaxLong(String field) {
        Double value = maxAggValue(field);
        return value == null ? null : value.longValue();
    }

    /** ES 按 UTC 存本地时间，按 UTC 还原即得原墙钟，避免按 JVM 时区还原与 MySQL 错位误报「ES 超前」。 */
    private java.time.LocalDateTime extractMaxDate(String field) {
        Double value = maxAggValue(field);
        if (value == null) {
            return null;
        }
        return java.time.LocalDateTime.ofInstant(
                java.time.Instant.ofEpochMilli(value.longValue()),
                java.time.ZoneOffset.UTC);
    }
}
