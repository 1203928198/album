package com.example.ht.product.service.impl;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.config.ElasticsearchConfig;
import com.example.ht.doc.entity.SysDoc;
import com.example.ht.doc.mapper.SysDocMapper;
import com.example.ht.product.document.ProductDocument;
import com.example.ht.product.entity.Product;
import com.example.ht.product.entity.ProductSourceUser;
import com.example.ht.product.entity.ProductSpec;
import com.example.ht.product.mapper.ProductSourceUserMapper;
import com.example.ht.product.mapper.ProductSpecMapper;
import com.example.ht.product.repository.ProductEsRepository;
import com.example.ht.product.service.ProductEsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.elasticsearch.BulkFailureException;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.mapping.IndexCoordinates;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.data.elasticsearch.core.query.FetchSourceFilter;
import org.springframework.data.elasticsearch.core.query.IndexQuery;
import org.springframework.data.elasticsearch.core.query.IndexQueryBuilder;
import org.springframework.data.elasticsearch.core.query.NativeSearchQuery;
import org.springframework.data.elasticsearch.core.query.NativeSearchQueryBuilder;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Service;
import org.elasticsearch.index.query.BoolQueryBuilder;
import org.elasticsearch.index.query.QueryBuilders;
import org.elasticsearch.index.query.MultiMatchQueryBuilder;
import org.elasticsearch.search.aggregations.AggregationBuilders;
import org.elasticsearch.search.aggregations.Aggregations;
import org.elasticsearch.search.aggregations.bucket.filter.Filter;
import org.elasticsearch.search.aggregations.bucket.terms.Terms;
import org.elasticsearch.search.aggregations.metrics.Max;
import org.springframework.data.elasticsearch.core.AggregationsContainer;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 商品 Elasticsearch 服务实现类
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductEsServiceImpl implements ProductEsService {

    private final ProductEsRepository productEsRepository;
    private final ElasticsearchOperations elasticsearchOperations;
    private final ElasticsearchConfig elasticsearchConfig;
    private final StringRedisTemplate redisTemplate;
    private final ProductSourceUserMapper productSourceUserMapper;
    private final ProductSpecMapper productSpecMapper;
    private final SysDocMapper sysDocMapper;
    private final com.example.ht.product.service.ProductCatalogProjection catalogProjection;
    private volatile boolean catalogMappingReady;

    private synchronized void ensureCatalogMapping() {
        if(catalogMappingReady)return;
        org.springframework.data.elasticsearch.core.IndexOperations index=elasticsearchOperations.indexOps(ProductDocument.class);
        if(!index.exists()&&!index.create()&&!index.exists())throw new IllegalStateException("商品索引创建失败");
        if(!index.putMapping(
                org.springframework.data.elasticsearch.core.document.Document.from(com.example.ht.product.service.ProductCatalogProjection.mapping())))
            throw new IllegalStateException("商品搜索映射更新失败");
        catalogMappingReady=true;
    }
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter ES_DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS");
    /** bulk 失败明细最多打印的条数（其余只记总数，避免百万级失败刷爆日志） */
    private static final int BULK_FAILURE_LOG_LIMIT = 5;
    /** 查询 sys_doc 媒体占用的单批 IN 数量，避免超长 SQL */
    private static final int DOC_MEDIA_QUERY_BATCH = 500;

    /**
     * 按创建时间范围过滤。
     *
     * <p>时间窗口一律以 createTime 为基准：updateTime 在存量数据上可能是导入/最后一次修改的时间，
     * 与 createTime 不在同一个日期窗口，用它过滤会查不到本窗口内创建的商品。</p>
     */
    private void applyCreateTimeRange(BoolQueryBuilder boolQuery, String startTime, String endTime) {
        if (StringUtils.isBlank(startTime) || StringUtils.isBlank(endTime)) {
            return;
        }
        try {
            LocalDateTime start = startTime.length() == 10
                    ? LocalDate.parse(startTime).atStartOfDay()
                    : LocalDateTime.parse(startTime, DATE_TIME_FORMATTER);
            LocalDateTime end = endTime.length() == 10
                    ? LocalDate.parse(endTime).atTime(23, 59, 59, 999_000_000)
                    : LocalDateTime.parse(endTime, DATE_TIME_FORMATTER);
            boolQuery.filter(QueryBuilders.rangeQuery("createTime")
                    .gte(start.format(ES_DATE_FORMATTER))
                    .lte(end.format(ES_DATE_FORMATTER)));
        } catch (Exception e) {
            log.warn("时间范围解析失败: startTime={}, endTime={}", startTime, endTime, e);
        }
    }

    @Override
    public void syncProduct(Product product) {

        try {
            ensureCatalogMapping();
            List<ProductSpec> specs = product.getId() == null ? null
                    : productSpecMapper.selectByProductId(product.getId());
            Map<Long, SysDoc> docMediaMap = loadDocMediaStats(collectMediaDocIds(product));
            ProductDocument document = convertToDocument(product, querySourceUserId(product.getId()), specs, docMediaMap);
            if (document == null) throw new IllegalStateException("商品ES投影转换失败");
            catalogProjection.apply(Collections.singletonList(product), Collections.singletonList(document), docMediaMap);
            productEsRepository.save(document);
            log.info("同步商品到ES成功: productId={}", product.getId());
        } catch (Exception e) {
            log.error("同步商品到ES失败: productId={}", product.getId(), e);
        }
    }

    @Override
    public void refreshProductIndex() {
        if (!elasticsearchConfig.isEnabled() || !elasticsearchConfig.isProductEnabled()) {
            log.debug("商品 ES 同步已禁用，跳过索引刷新");
            return;
        }
        try {
            elasticsearchOperations.indexOps(ProductDocument.class).refresh();
            log.debug("商品索引刷新完成，写入的文档已可被搜索");
        } catch (Exception e) {
            log.error("刷新商品索引失败（不影响分类变更本身，由兜底巡检补偿）", e);
        }
    }

    @Override
    public void syncProducts(List<Product> products) {
        try {
            syncProductsWithResult(products);
        } catch (Exception e) {
            log.error("批量同步商品到ES失败", e);
        }
    }

    @Override
    public ProductEsService.SyncResult syncProductsWithResult(List<Product> products) {
        int requested = products == null ? 0 : products.size();
        // 检查是否启用 ES 和商品 ES
        if (!elasticsearchConfig.isProductEnabled()) {
            log.debug("商品 ES 同步已禁用，跳过批量同步: count={}", requested);
            return ProductEsService.SyncResult.disabled(requested);
        }
        return doSyncProducts(products, requested);
    }

    /**
     * 批量同步的真实执行体：把「转换失败」与「bulk 单条失败」都收集成 failedIds 返回。
     *
     * <p><b>只有整批级别的失败才抛出</b>：连接 / IO 异常，以及 bulk 报告本批文档全部失败
     * （spring-data-elasticsearch 4.x 的行为是只要有一个 item 失败就抛
     * {@link BulkFailureException}，而不是返回失败项）。这类失败继续跑没有意义，
     * 交给调用方按「整批失败」处理。</p>
     *
     * <p><b>部分失败不抛</b>：否则已写入的那些会被调用方重复算成失败，反而制造新的虚高。</p>
     */
    private ProductEsService.SyncResult doSyncProducts(List<Product> products, int requested) {
        if (requested == 0) {
            return ProductEsService.SyncResult.of(0, Collections.<Long>emptySet());
        }
        ensureCatalogMapping();
        // 批量预查来源用户映射和规格详情，避免每个文档转换时的 N+1 查询
        List<Long> productIds = products.stream()
                .map(Product::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
        Map<Long, String> sourceUserIdMap = querySourceUserIdMap(productIds);
        Map<Long, List<ProductSpec>> specMap = productIds.isEmpty() ? Collections.emptyMap()
                : productSpecMapper.selectByProductIds(productIds).stream()
                        .collect(Collectors.groupingBy(ProductSpec::getProductId));
        // 媒体占用同样批量预查，避免逐商品回表 sys_doc
        Set<Long> allMediaDocIds = new LinkedHashSet<>();
        for (Product product : products) {
            allMediaDocIds.addAll(collectMediaDocIds(product));
        }
        Map<Long, SysDoc> docMediaMap = loadDocMediaStats(new ArrayList<>(allMediaDocIds));

        Set<Long> failedIds = new LinkedHashSet<>();
        List<ProductDocument> documents = new ArrayList<>(requested);
        for (Product product : products) {
            if (product == null || product.getId() == null) {
                // ID 缺失无法反查：计失败。放过去会被写成 _id="null" 的脏文档并互相覆盖
                failedIds.add(product == null ? null : product.getId());
                continue;
            }
            ProductDocument document = convertToDocument(
                    product, sourceUserIdMap.get(product.getId()), specMap.get(product.getId()), docMediaMap);
            if (document == null) {
                // 转换失败（异常日期 / 转换异常），convertToDocument 内部已打日志
                failedIds.add(product.getId());
                continue;
            }
            documents.add(document);
        }

        if (documents.isEmpty()) {
            log.warn("批量同步商品到ES：本批 {} 条全部未通过转换，计入失败", requested);
            return ProductEsService.SyncResult.of(requested, failedIds);
        }

        // Filter metadata is resolved in bounded batches during indexing, never during search.
        catalogProjection.apply(products, documents, docMediaMap);
        // 显式使用 ES Bulk API 批量写入
        List<IndexQuery> queries = documents.stream()
                .map(doc -> new IndexQueryBuilder()
                        .withId(String.valueOf(doc.getId()))
                        .withObject(doc)
                        .build())
                .collect(Collectors.toList());
        Long firstId = documents.get(0).getId();
        Long lastId = documents.get(documents.size() - 1).getId();
        try {
            elasticsearchOperations.bulkIndex(queries, IndexCoordinates.of("products"));
            log.info("批量同步商品到ES成功(Bulk API): count={}, ID范围=[{}, {}]", documents.size(), firstId, lastId);
            return ProductEsService.SyncResult.of(requested, failedIds);
        } catch (BulkFailureException e) {
            Map<String, String> failedDocuments = e.getFailedDocuments();
            int untrackedFailed = collectBulkFailedIds(failedDocuments, failedIds);
            logBulkFailures(failedDocuments);
            if (failedIds.size() + untrackedFailed >= requested) {
                log.error("批量同步商品到ES失败：本批 {} 条全部写入失败, ID范围=[{}, {}]", requested, firstId, lastId);
                throw e;
            }
            return ProductEsService.SyncResult.of(requested, failedIds, untrackedFailed);
        }
    }

    /**
     * 从 bulk 失败报告里反查商品ID并并入 failedIds。
     *
     * <p>{@code getFailedDocuments()} 的 key 就是提交时传进去的
     * {@code String.valueOf(doc.getId())}，因此可以直接反查。</p>
     *
     * @return 无法反查成商品ID的条数（理论为 0，单独计数以免破坏「requested = indexed + failed」）
     */
    private int collectBulkFailedIds(Map<String, String> failedDocuments, Set<Long> failedIds) {
        if (failedDocuments == null || failedDocuments.isEmpty()) {
            return 0;
        }
        int untracked = 0;
        for (String docId : failedDocuments.keySet()) {
            Long productId = parseProductId(docId);
            if (productId == null) {
                untracked++;
                continue;
            }
            failedIds.add(productId);
        }
        return untracked;
    }

    /** bulk 失败明细日志：只打前 {@link #BULK_FAILURE_LOG_LIMIT} 条 + 总数，避免百万级失败刷爆日志 */
    private void logBulkFailures(Map<String, String> failedDocuments) {
        if (failedDocuments == null || failedDocuments.isEmpty()) {
            return;
        }
        int printed = 0;
        for (Map.Entry<String, String> entry : failedDocuments.entrySet()) {
            if (printed >= BULK_FAILURE_LOG_LIMIT) {
                break;
            }
            log.error("Bulk写入商品失败项: docId={}, reason={}", entry.getKey(), entry.getValue());
            printed++;
        }
        log.error("Bulk写入商品存在失败项: failed={}", failedDocuments.size());
    }

    private Long parseProductId(String docId) {
        if (docId == null || docId.trim().isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(docId.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    public Page<ProductDocument> searchProductsByCategoryId(Long userId, Long categoryId, Integer page, Integer size) {
        Pageable pageable = PageRequest.of(
                page - 1,
                size,
                Sort.by(Sort.Order.desc("isPinned"), Sort.Order.desc("createTime"))
        );
        return productEsRepository.findByCreateUserIdAndCategoryIdAndDeletedAndStatus(
                userId,
                categoryId,
                0,
                1,
                pageable
        );
    }

    @Override
    public Page<ProductDocument> searchProductsByCategoryIdAndKeyword(Long userId, Long categoryId, String keyword, Integer page, Integer size) {
        Pageable pageable = PageRequest.of(
                page - 1,
                size,
                Sort.by(Sort.Order.desc("isPinned"), Sort.Order.desc("createTime"))
        );
        return productEsRepository.findByCreateUserIdAndCategoryIdAndDeletedAndStatusAndNameContainingOrDescriptionContaining(
                userId,
                categoryId,
                0,
                1,
                keyword,
                keyword,
                pageable
        );
    }

    @Override
    public Page<ProductDocument> searchProductsByCategoryIds(Long userId, Long categoryId, Integer page, Integer size) {
        Pageable pageable = PageRequest.of(
                page - 1,
                size,
                Sort.by(Sort.Order.desc("isPinned"), Sort.Order.desc("createTime"))
        );
        // 使用 categoryIds 字段模糊匹配，格式如 "1,2,3"
        // 查询时将 categoryId 转为字符串，匹配包含该 ID 的记录
        return productEsRepository.findByCreateUserIdAndCategoryIdsContainingAndDeletedAndStatus(
                userId,
                String.valueOf(categoryId),
                0,
                1,
                pageable
        );
    }

    @Override
    public Page<ProductDocument> searchProductsByCategoryIdsAndKeyword(Long userId, Long categoryId, String keyword, Integer page, Integer size) {
        Pageable pageable = PageRequest.of(
                page - 1,
                size,
                Sort.by(Sort.Order.desc("isPinned"), Sort.Order.desc("createTime"))
        );
        return productEsRepository.findByCreateUserIdAndCategoryIdsContainingAndDeletedAndStatusAndNameContainingOrDescriptionContaining(
                userId,
                String.valueOf(categoryId),
                0,
                1,
                keyword,
                keyword,
                pageable
        );
    }

    @Override
    public void deleteProduct(Long productId) {
        // 检查是否启用 ES 和商品 ES
        if (!elasticsearchConfig.isEnabled()) {
            log.debug("商品 ES 删除已禁用，跳过删除: productId={}", productId);
            return;
        }

        try {
            productEsRepository.deleteById(productId);
            log.info("从ES删除商品成功: productId={}", productId);
        } catch (Exception e) {
            log.error("从ES删除商品失败: productId={}", productId, e);
        }
    }

    @Override
    public void deleteProducts(List<Long> productIds) {
        // 检查是否启用 ES 和商品 ES
        if (!elasticsearchConfig.isEnabled()) {
            log.debug("商品 ES 删除已禁用，跳过批量删除: count={}", productIds.size());
            return;
        }

        try {
            productEsRepository.deleteAllById(productIds);
            log.info("批量从ES删除商品成功: count={}", productIds.size());
        } catch (Exception e) {
            log.error("批量从ES删除商品失败", e);
        }
    }

    @Override
    public Product convertToProduct(ProductDocument document) {
        Product product = new Product();
        product.setId(document.getId());
        product.setCreateUserId(document.getCreateUserId());
        // sourceUserId 已迁移至 sys_product_source_user 映射表，Product 实体不再持有该字段
        product.setName(document.getName());
        product.setDescription(document.getDescription());
        product.setMainImage(document.getMainImage());
        product.setImageList(document.getImageList());
        // ES 文档冗余 docId，供 enrichProductsConsolidated/applyDocImagesToProducts 解析图片 URL（本地上传商品 main_image 为空，图靠 docId 关联 sys_doc）
        product.setMainImageDocId(document.getMainImageDocId());
        product.setImageDocIds(document.getImageDocIds());
        product.setDetailDocIds(document.getDetailDocIds());
        product.setCategoryList(document.getCategoryList());
        product.setCategoryId(document.getCategoryId());
        product.setCategoryIds(document.getCategoryIds());
        product.setSourceList(document.getSourceList());
        product.setPrice(document.getPrice());
        product.setPriceNum(document.getPriceNum());
        product.setBarcode(document.getBarcode());
        product.setProductCode(document.getProductCode());
        product.setSearchCode(document.getSearchCode());
        product.setViewer(document.getViewer());
        product.setInventory(document.getInventory());
        // specDetailList 由同步时从 product_spec 组装后冗余，列表查询直接带出，避免回表
        product.setSpecDetailList(document.getSpecDetailList());
        product.setStatus(document.getStatus());
        product.setIsPinned(document.getIsPinned());
        product.setCreateTime(document.getCreateTime());
        product.setUpdateTime(document.getUpdateTime());
        product.setLastViewTime(document.getLastViewTime());
        product.setDeleted(document.getDeleted());
        // sourceUserId 已迁移至 sys_product_source_user 映射表，Product 实体不再持有该字段
        return product;
    }

    private ProductDocument convertToDocument(Product product) {
        List<ProductSpec> specs = product.getId() == null ? null : productSpecMapper.selectByProductId(product.getId());
        return convertToDocument(product, querySourceUserId(product.getId()), specs, null);
    }

    private ProductDocument convertToDocument(Product product, String sourceUserId) {
        List<ProductSpec> specs = product.getId() == null ? null : productSpecMapper.selectByProductId(product.getId());
        return convertToDocument(product, sourceUserId, specs, null);
    }

    /**
     * 转换商品到 ES 文档。
     *
     * @param specs 该商品的规格列表（可为 null/空），有规格时 specDetailList 存组装后的
     *              JSON（结构与接口 SpecDetailInfo 一致），inventory 取各规格库存合计，
     *              与 ProductServiceImpl 列表组装逻辑保持一致；无规格时保留 sys_product.inventory。
     * @param docMediaMap 媒体占用预查结果（docId → sys_doc 的 mime_type/size_bytes）；为 null 时本方法自行查询。
     */
    private ProductDocument convertToDocument(Product product, String sourceUserId, List<ProductSpec> specs,
                                              Map<Long, SysDoc> docMediaMap) {
        try {
            // 验证时间字段，过滤掉异常值
            if (!isValidDate(product.getCreateTime()) ||
                !isValidDate(product.getUpdateTime()) ||
                !isValidDate(product.getLastViewTime()) ||
                !isValidDate(product.getPushTime()) ||
                !isValidDate(product.getPushExpireTime())) {
                log.warn("商品包含异常日期，跳过同步: productId={}, createTime={}, updateTime={}, lastViewTime={}, pushTime={}, pushExpireTime={}",
                        product.getId(), product.getCreateTime(), product.getUpdateTime(), product.getLastViewTime(),
                        product.getPushTime(), product.getPushExpireTime());
                return null;
            }

            // 为 null 的 lastViewTime 设置默认值（使用 createTime）
            java.time.LocalDateTime lastViewTime = product.getLastViewTime();
            if (lastViewTime == null) {
                lastViewTime = product.getCreateTime();
            }

            // 有规格时：specDetailList 冗余组装 JSON（结构与接口 SpecDetailInfo 一致），
            // inventory 取各规格库存合计；规格库存均未设置时写 null（勿写成 0，否则详情会「无货」）
            // 无规格时保留 sys_product.inventory
            String specDetailList = buildSpecDetailJson(specs);
            Integer inventory = product.getInventory();
            if (specDetailList != null && specs != null) {
                boolean anyStockDefined = false;
                int totalStock = 0;
                for (ProductSpec spec : specs) {
                    if (spec != null && spec.getStock() != null) {
                        anyStockDefined = true;
                        totalStock += Math.max(0, spec.getStock());
                    }
                }
                inventory = anyStockDefined ? totalStock : null;
            }

            // 云空间统计口径：媒体占用按 docId 去重后汇总，文案按 UTF-8 字节数汇总
            List<Long> mediaDocIds = collectMediaDocIds(product);
            Map<Long, SysDoc> mediaMap = docMediaMap != null ? docMediaMap : loadDocMediaStats(mediaDocIds);
            MediaSizeStat mediaStat = summarizeMedia(mediaDocIds, mediaMap);
            long textBytes = utf8Length(product.getName()) + utf8Length(product.getDescription());

            return ProductDocument.builder()
                    .id(product.getId())
                    .createUserId(product.getCreateUserId())
                    .sourceUserId(sourceUserId)
                    .name(product.getName())
                    .description(product.getDescription())
                    .mainImage(product.getMainImage())
                    .imageList(product.getImageList())
                    .mainImageDocId(product.getMainImageDocId())
                    .imageDocIds(product.getImageDocIds())
                    .detailDocIds(product.getDetailDocIds())
                    .imageBytes(mediaStat.imageBytes)
                    .videoBytes(mediaStat.videoBytes)
                    .textBytes(textBytes)
                    .imageCount(mediaStat.imageCount)
                    .videoCount(mediaStat.videoCount)
                    .categoryList(product.getCategoryList())
                    .categoryId(product.getCategoryId())
                    .categoryIds(product.getCategoryIds())
                    .sourceList(product.getSourceList())
                    .sourceType(product.getSourceType())
                    .price(product.getPrice())
                    .priceNum(product.getPriceNum())
                    .barcode(product.getBarcode())
                    .productCode(product.getProductCode())
                    .productOldId(product.getProductOldId())
                    .inventory(inventory)
                    .weight(product.getWeight())
                    .specDetailList(specDetailList)
                    .status(product.getStatus())
                    .isPinned(product.getIsPinned())
                    .createTime(product.getCreateTime())
                    .relaCreateTime(product.getRelaCreateTime())
                    .updateTime(product.getUpdateTime())
                    .lastViewTime(lastViewTime)
                    .deleted(product.getDeleted())
                    .pushStatus(product.getPushStatus())
                    .pushTime(product.getPushTime())
                    .pushExpireTime(product.getPushExpireTime())
                    .build();
        } catch (Exception e) {
            log.error("转换商品到ES文档失败: productId={}", product.getId(), e);
            return null;
        }
    }

    /**
     * 收集商品关联的全部媒体 docId（主图 + 图片列表 + 详情图），已去重。
     */
    private List<Long> collectMediaDocIds(Product product) {
        Set<Long> docIds = new LinkedHashSet<>();
        if (product == null) {
            return new ArrayList<>();
        }
        if (product.getMainImageDocId() != null && product.getMainImageDocId() > 0) {
            docIds.add(product.getMainImageDocId());
        }
        docIds.addAll(parseDocIdJson(product.getImageDocIds()));
        docIds.addAll(parseDocIdJson(product.getDetailDocIds()));
        return new ArrayList<>(docIds);
    }

    /** 解析 sys_product.image_doc_ids / detail_doc_ids 的 JSON 数组，非法值忽略。 */
    private List<Long> parseDocIdJson(String json) {
        if (StringUtils.isBlank(json)) {
            return Collections.emptyList();
        }
        try {
            List<Long> parsed = JSONUtil.toList(json, Long.class);
            if (parsed == null || parsed.isEmpty()) {
                return Collections.emptyList();
            }
            List<Long> result = new ArrayList<>(parsed.size());
            for (Long docId : parsed) {
                if (docId != null && docId > 0) {
                    result.add(docId);
                }
            }
            return result;
        } catch (Exception e) {
            log.warn("商品媒体 docId 列表解析失败，跳过: {}", json);
            return Collections.emptyList();
        }
    }

    /** 批量查询 doc 的 mime_type / size_bytes，返回 docId → SysDoc（已软删除的由 SQL 过滤）。 */
    private Map<Long, SysDoc> loadDocMediaStats(List<Long> docIds) {
        if (docIds == null || docIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, SysDoc> result = new HashMap<>(docIds.size());
        for (int i = 0; i < docIds.size(); i += DOC_MEDIA_QUERY_BATCH) {
            List<Long> batch = docIds.subList(i, Math.min(i + DOC_MEDIA_QUERY_BATCH, docIds.size()));
            try {
                for (SysDoc doc : sysDocMapper.selectMediaStatsByIds(batch)) {
                    if (doc != null && doc.getId() != null) {
                        result.put(doc.getId(), doc);
                    }
                }
            } catch (Exception e) {
                log.warn("查询商品媒体占用失败，本批按 0 计: size={}", batch.size(), e);
            }
        }
        return result;
    }

    /** 按 mime_type 汇总图片/视频的字节数与张数，其余类型（含 mime 为空）不计入。 */
    private MediaSizeStat summarizeMedia(List<Long> docIds, Map<Long, SysDoc> docMediaMap) {
        MediaSizeStat stat = new MediaSizeStat();
        if (docIds == null || docIds.isEmpty() || docMediaMap == null || docMediaMap.isEmpty()) {
            return stat;
        }
        for (Long docId : docIds) {
            SysDoc doc = docMediaMap.get(docId);
            if (doc == null || doc.getMimeType() == null) {
                continue;
            }
            long size = doc.getSizeBytes() != null ? doc.getSizeBytes() : 0L;
            if (doc.getMimeType().startsWith("image/")) {
                stat.imageBytes += size;
                stat.imageCount++;
            } else if (doc.getMimeType().startsWith("video/")) {
                stat.videoBytes += size;
                stat.videoCount++;
            }
        }
        return stat;
    }

    /** 文案字节数，口径同 MySQL LENGTH()（按 UTF-8 编码字节）。 */
    private long utf8Length(String text) {
        return text == null ? 0L : text.getBytes(StandardCharsets.UTF_8).length;
    }

    /** 单个商品的媒体占用统计结果。 */
    private static final class MediaSizeStat {
        private long imageBytes;
        private int imageCount;
        private long videoBytes;
        private int videoCount;
    }

    /**
     * 组装规格详情 JSON 数组（结构与 ProductServiceImpl 列表组装的 SpecDetailInfo 一致）。
     *
     * @param specs 规格列表，为空或 null 返回 null（表示该商品无规格）
     */
    private String buildSpecDetailJson(List<ProductSpec> specs) {
        if (specs == null || specs.isEmpty()) {
            return null;
        }
        JSONArray array = new JSONArray();
        for (ProductSpec spec : specs) {
            if (spec == null) {
                continue;
            }
            JSONObject obj = new JSONObject(true);
            obj.set("specName", spec.getSpecName());
            obj.set("specValue", spec.getSpecValue());
            obj.set("subSpecName", spec.getSubSpecName());
            obj.set("subSpecValue", spec.getSubSpecValue());
            obj.set("price", spec.getPrice());
            obj.set("price1", spec.getPrice1());
            obj.set("price2", spec.getPrice2());
            obj.set("price3", spec.getPrice3());
            obj.set("price4", spec.getPrice4());
            obj.set("stock", spec.getStock());
            obj.set("weight", spec.getWeight());
            List<String> image = new ArrayList<>();
            if (spec.getImage() != null && !spec.getImage().isEmpty()) {
                try {
                    image = JSONUtil.toList(spec.getImage(), String.class);
                } catch (Exception e) {
                    log.warn("规格图片解析失败，使用空列表: specId={}, image={}", spec.getId(), spec.getImage());
                    image = new ArrayList<>();
                }
            }
            obj.set("image", image);
            array.add(obj);
        }
        return array.toString();
    }

    /**
     * 查询商品来源用户ID（来源：sys_product_source_user 映射表）
     */
    private String querySourceUserId(Long productId) {
        if (productId == null) {
            return null;
        }
        try {
            ProductSourceUser mapping = productSourceUserMapper.selectOne(
                    new LambdaQueryWrapper<ProductSourceUser>()
                            .eq(ProductSourceUser::getProductId, productId)
                            .last("LIMIT 1"));
            return mapping == null || mapping.getSourceUserId() == null
                    ? null : String.valueOf(mapping.getSourceUserId());
        } catch (Exception e) {
            log.warn("查询商品来源用户映射失败: productId={}", productId, e);
            return null;
        }
    }

    /**
     * 批量查询商品来源用户ID映射（避免批量同步时的 N+1 查询）
     */
    private Map<Long, String> querySourceUserIdMap(List<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Collections.emptyMap();
        }
        try {
            List<ProductSourceUser> mappings = productSourceUserMapper.selectList(
                    new LambdaQueryWrapper<ProductSourceUser>()
                            .in(ProductSourceUser::getProductId, productIds));
            Map<Long, String> map = new HashMap<>();
            for (ProductSourceUser m : mappings) {
                if (m.getSourceUserId() != null) {
                    map.put(m.getProductId(), String.valueOf(m.getSourceUserId()));
                }
            }
            return map;
        } catch (Exception e) {
            log.warn("批量查询商品来源用户映射失败: count={}", productIds.size(), e);
            return Collections.emptyMap();
        }
    }

    /**
     * 验证日期是否合法（1970-2100年之间）
     */
    private boolean isValidDate(java.time.LocalDateTime dateTime) {
        if (dateTime == null) {
            return true; // null值允许
        }
        try {
            int year = dateTime.getYear();
            return year >= 1970 && year <= 2100;
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public Page<ProductDocument> searchProductsList(
            List<Long> userIds,
            String keyword,
            String sortType,
            Boolean priceAscending,
            String startTime,
            String endTime,
            List<String> sourceList,
            List<String> categoryList,
            Integer page,
            Integer size
    ) {
        try {
            // 构建布尔查询
            BoolQueryBuilder boolQueryBuilder = QueryBuilders.boolQuery();

            // 1. 用户ID过滤
            if (userIds != null && !userIds.isEmpty()) {
                boolQueryBuilder.filter(QueryBuilders.termsQuery("createUserId", userIds));
            }

            // 2. 状态过滤：已发布且未删除
            boolQueryBuilder.filter(QueryBuilders.termQuery("status", 1));
            boolQueryBuilder.filter(QueryBuilders.termQuery("deleted", 0));

            // 3. 关键词搜索（多字段匹配，名称优先）
            if (StringUtils.isNotBlank(keyword)) {
                BoolQueryBuilder keywordQueryBuilder = QueryBuilders.boolQuery();

                // 3.1 条形码和商品编码精确匹配（权重最高，优先级最高）
                keywordQueryBuilder.should(QueryBuilders.termQuery("barcode", keyword).boost(20.0f));
                keywordQueryBuilder.should(QueryBuilders.termQuery("productCode", keyword).boost(20.0f));

                // 3.2 名称短语精确匹配（权重很高）
                keywordQueryBuilder.should(QueryBuilders.matchPhraseQuery("name", keyword).boost(15.0f));

                // 3.3 名称分词 AND 匹配（所有词都要出现）
                keywordQueryBuilder.should(QueryBuilders.matchQuery("name", keyword)
                        .operator(org.elasticsearch.index.query.Operator.AND)
                        .boost(10.0f));

                // 3.4 名称分词 OR 匹配（至少一个词出现）
                keywordQueryBuilder.should(QueryBuilders.matchQuery("name", keyword)
                        .operator(org.elasticsearch.index.query.Operator.OR)
                        .boost(5.0f));

                // 3.5 描述字段权重大幅降低，避免描述中偶然出现关键词的商品排前面
                keywordQueryBuilder.should(QueryBuilders.matchPhraseQuery("description", keyword).boost(2.0f));
                keywordQueryBuilder.should(QueryBuilders.matchQuery("description", keyword)
                        .operator(org.elasticsearch.index.query.Operator.AND)
                        .boost(1.0f));

                // 至少匹配一个条件
                keywordQueryBuilder.minimumShouldMatch(1);

                boolQueryBuilder.must(keywordQueryBuilder);
            }

            // 4. 时间范围过滤
            if (StringUtils.isNotBlank(startTime) && StringUtils.isNotBlank(endTime)) {
                try {
                    // 支持两种日期格式：yyyy-MM-dd 和 yyyy-MM-dd HH:mm:ss
                    LocalDateTime start;
                    LocalDateTime end;

                    if (startTime.length() == 10) {
                        // yyyy-MM-dd 格式，转换为当天开始时间
                        start = java.time.LocalDate.parse(startTime).atStartOfDay();
                    } else {
                        // yyyy-MM-dd HH:mm:ss 格式
                        start = LocalDateTime.parse(startTime, DATE_TIME_FORMATTER);
                    }

                    if (endTime.length() == 10) {
                        // yyyy-MM-dd 格式，转换为当天结束时间
                        end = java.time.LocalDate.parse(endTime).atTime(23, 59, 59, 999_000_000);
                    } else {
                        // yyyy-MM-dd HH:mm:ss 格式
                        end = LocalDateTime.parse(endTime, DATE_TIME_FORMATTER);
                    }

                    // 转换为 ES 需要的格式：yyyy-MM-dd'T'HH:mm:ss.SSS
                    DateTimeFormatter esFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS");
                    String startStr = start.format(esFormatter);
                    String endStr = end.format(esFormatter);

                    log.debug("时间范围查询: {} 到 {}", startStr, endStr);

                    boolQueryBuilder.filter(QueryBuilders.rangeQuery("createTime")
                            .gte(startStr)
                            .lte(endStr));
                } catch (Exception e) {
                    log.warn("时间范围解析失败: startTime={}, endTime={}", startTime, endTime, e);
                }
            }

            // 5. 来源过滤（sourceList 存的是"来源店铺 = 来源用户 id"）
            if (sourceList != null && !sourceList.isEmpty()) {
                BoolQueryBuilder sourceQueryBuilder = QueryBuilders.boolQuery();
                for (String source : sourceList) {
                    // 原实现：只查 sourceList.keyword 子字段。
                    sourceQueryBuilder.should(QueryBuilders.wildcardQuery("sourceList.keyword", "*" + source + "*"));
                    // 2026-10 新增：同时查 sourceList 本体。
                    // 原因：ProductDocument 里 sourceList 声明为 @Field(type = Text, fielddata = true)，
                    // 而索引是外部预建的（@Document(createIndex = false)），实际 mapping 里是否存在
                    // ".keyword" 子字段无法从代码确定。若不存在，上面那条 wildcard 会静默命中 0 条，
                    // 表现为"选了来源后列表直接变空"，且不报任何错误——排查成本极高。
                    // 这里追加一条打在本体上的等价查询，两条 should 满足其一即可命中（见下方
                    // minimumShouldMatch(1)），与 MySQL 侧"id OR shopId"的兼容思路一致：
                    // 只做追加、不删除原有分支，避免把已有的可用路径改坏。
                    sourceQueryBuilder.should(QueryBuilders.wildcardQuery("sourceList", "*" + source + "*"));
                }
                sourceQueryBuilder.minimumShouldMatch(1);
                boolQueryBuilder.filter(sourceQueryBuilder);
            }

            // 6. 分类过滤（categoryIds 是 keyword 类型，可以直接使用 wildcard）
            //
            // 【2026-10 变更：同时查 categoryList，与 MySQL 侧口径对齐】
            // 背景：商品只挂"二级分类"id，一级分类从未出现在商品上，因此"按一级分类筛选"需要
            // 由调用方（ProductServiceImpl#expandCategoryWithDescendants）先把一级分类展开成
            // "自身 + 全部子分类"的 id 列表，本方法只需保证"列表里任一 id 命中即算命中"
            // （下方 minimumShouldMatch(1) 正是 ANY 语义，与 SQL 的 JSON_OVERLAPS 一致）。
            //
            // 为什么追加 categoryList 分支：本索引由外部预建（@Document(createIndex=false)），
            // 不同时期写入的文档里分类信息可能只落在 categoryIds 或只落在 categoryList
            // 其中一个字段上（本地测试索引两者都有，线上需以真实 mapping 为准）。
            // 只查 categoryIds 时，一旦某类文档缺该字段就会静默命中 0 条、表现为"列表是空的"，
            // 排查成本极高。这里按该文件既有的"只追加、不删减"原则再加一条等价查询。
            if (categoryList != null && !categoryList.isEmpty()) {
                BoolQueryBuilder categoryQueryBuilder = QueryBuilders.boolQuery();
                for (String category : categoryList) {
                    categoryQueryBuilder.should(QueryBuilders.wildcardQuery("categoryIds", "*" + category + "*"));
                    categoryQueryBuilder.should(QueryBuilders.wildcardQuery("categoryList", "*" + category + "*"));
                }
                categoryQueryBuilder.minimumShouldMatch(1);
                boolQueryBuilder.filter(categoryQueryBuilder);
            }

            // 7. 构建排序（使用 Spring Data Sort）
            Sort.Order pinnedOrder = Sort.Order.desc("isPinned");
            Sort.Order sortOrder;

            // 根据排序类型添加排序
            if ("price".equalsIgnoreCase(sortType)) {
                sortOrder = Boolean.TRUE.equals(priceAscending) ?
                        Sort.Order.asc("priceNum") :
                        Sort.Order.desc("priceNum");
            } else if ("time".equalsIgnoreCase(sortType)) {
                sortOrder = Boolean.TRUE.equals(priceAscending) ?
                        Sort.Order.asc("createTime") :
                        Sort.Order.desc("createTime");
            } else {
                // 综合排序：默认按更新时间降序
                sortOrder = Sort.Order.desc("updateTime");
            }

            Sort sort = Sort.by(pinnedOrder, sortOrder);


            // 8. 构建查询
            NativeSearchQueryBuilder queryBuilder = new NativeSearchQueryBuilder()
                    .withQuery(boolQueryBuilder)
                    .withPageable(PageRequest.of(page - 1, size, sort));

            NativeSearchQuery query = queryBuilder.build();

            // 打印完整的查询信息用于调试（降为 debug：关注流列表会对每个用户各查一次 ES，串行日志量随用户数成倍放大）
            log.debug("==================== ES查询详情 ====================");
            log.debug("userIds: {}", userIds);
            log.debug("keyword: {}", keyword);
            log.debug("sortType: {}", sortType);
            log.debug("priceAscending: {}", priceAscending);
            log.debug("startTime: {}, endTime: {}", startTime, endTime);
            log.debug("sourceList: {}", sourceList);
            log.debug("categoryList: {}", categoryList);
            log.debug("page: {}, size: {}", page, size);
            log.debug("ES Query DSL: {}", boolQueryBuilder.toString());
            log.debug("ES Sort: {}", sort);
            log.debug("==================================================");

            // 9. 执行查询
            SearchHits<ProductDocument> searchHits = elasticsearchOperations.search(query, ProductDocument.class);

            log.debug("ES查询结果: 总数={}, 当前页数据量={}", searchHits.getTotalHits(), searchHits.getSearchHits().size());

            // 10. 转换结果
            List<ProductDocument> documents = searchHits.getSearchHits().stream()
                    .map(SearchHit::getContent)
                    .collect(Collectors.toList());

            // 11. 返回分页结果
            return PageableExecutionUtils.getPage(
                    documents,
                    PageRequest.of(page - 1, size),
                    searchHits::getTotalHits
            );

        } catch (Exception e) {
            log.error("ES查询商品列表失败", e);
            throw new RuntimeException("ES查询失败", e);
        }
    }

    @Override
    public java.util.Map<Long, Long> countProductsByCategoryIds(Long userId, java.util.List<Long> categoryIds) {
        java.util.Map<Long, Long> resultMap = new java.util.HashMap<>();

        if (categoryIds == null || categoryIds.isEmpty()) {
            return resultMap;
        }

        try {
            // 为每个分类ID统计商品数量
            for (Long categoryId : categoryIds) {
                BoolQueryBuilder boolQuery = QueryBuilders.boolQuery();

                // 用户ID条件
                boolQuery.must(QueryBuilders.termQuery("userId", userId));

                // 分类ID条件（在categoryIds数组中）
                boolQuery.must(QueryBuilders.termQuery("categoryIds", categoryId));

                // 构建查询（只需要count，不需要实际数据）
                NativeSearchQuery query = new NativeSearchQueryBuilder()
                        .withQuery(boolQuery)
                        .withPageable(PageRequest.of(0, 1)) // 只要count，不需要数据
                        .build();

                // 执行查询获取总数
                SearchHits<ProductDocument> searchHits = elasticsearchOperations.search(query, ProductDocument.class);
                long count = searchHits.getTotalHits();

                resultMap.put(categoryId, count);
            }

            log.debug("批量统计分类商品数量完成，userId={}, categoryIds={}, result={}", userId, categoryIds, resultMap);
            return resultMap;

        } catch (Exception e) {
            log.error("批量统计分类商品数量失败，userId={}, categoryIds={}", userId, categoryIds, e);
            // 返回空map，不抛异常，避免影响主流程
            return resultMap;
        }
    }

    @Override
    public Page<ProductDocument> searchProductsByUserIds(List<Long> userIds, Integer page, Integer size) {
        try {
            // 构建查询条件
            BoolQueryBuilder boolQuery = QueryBuilders.boolQuery();

            // 用户ID条件（多个用户ID）
            boolQuery.must(QueryBuilders.termsQuery("createUserId", userIds));

            // 只查询未删除且上架的商品
            boolQuery.must(QueryBuilders.termQuery("deleted", 0));
            boolQuery.must(QueryBuilders.termQuery("status", 1));

            // 排序：置顶优先 -> 创建时间倒序
            Sort sort = Sort.by(
                    Sort.Order.desc("isPinned"),
                    Sort.Order.desc("createTime")
            );

            // 分页参数（ES的页码从0开始）
            Pageable pageable = PageRequest.of(page - 1, size, sort);

            // 构建查询
            NativeSearchQuery query = new NativeSearchQueryBuilder()
                    .withQuery(boolQuery)
                    .withPageable(pageable)
                    .build();

            log.debug("ES查询关注用户商品: userIds={}, page={}, size={}", userIds, page, size);

            // 执行查询
            SearchHits<ProductDocument> searchHits = elasticsearchOperations.search(query, ProductDocument.class);

            log.debug("ES查询关注用户商品成功: 总数={}, 当前页数据量={}", searchHits.getTotalHits(), searchHits.getSearchHits().size());

            // 转换结果
            List<ProductDocument> documents = searchHits.getSearchHits().stream()
                    .map(SearchHit::getContent)
                    .collect(Collectors.toList());

            // 返回分页结果
            return PageableExecutionUtils.getPage(
                    documents,
                    pageable,
                    searchHits::getTotalHits
            );

        } catch (Exception e) {
            log.error("ES查询关注用户商品失败: userIds={}, page={}, size={}", userIds, page, size, e);
            throw new RuntimeException("ES查询失败", e);
        }
    }

    @Override
    public List<Long> getSupplierIdsByUserId(Long userId) {
        // 尝试从缓存读取
        String cacheKey = "product:suppliers:" + userId;
        try {
            String cachedJson = redisTemplate.opsForValue().get(cacheKey);
            if (StringUtils.isNotBlank(cachedJson)) {
                List<Long> cachedIds = JSONUtil.toList(cachedJson, Long.class);
                log.debug("从缓存读取供应商ID: userId={}, count={}", userId, cachedIds.size());
                return cachedIds;
            }
        } catch (Exception e) {
            log.warn("读取供应商ID缓存失败，继续查询: userId={}", userId, e);
        }

        List<Long> result;
        // 优先从映射表 sys_product_source_user 查询（供应商追溯新增数据源）
        try {
            result = productSourceUserMapper.selectSupplierIdsByUserId(userId);
            log.debug("映射表查询用户商品供应商成功: userId={}, 供应商数量={}", userId, result.size());
        } catch (Exception e) {
            // 映射表查询失败，降级到原有 ES 查询逻辑
            log.warn("映射表查询供应商失败，降级ES查询: userId={}", userId, e);
            result = querySupplierIdsFromEs(userId);
        }

        // 写入缓存（30分钟过期）
        try {
            String jsonResult = JSONUtil.toJsonStr(result);
            redisTemplate.opsForValue().set(cacheKey, jsonResult, 30, java.util.concurrent.TimeUnit.MINUTES);
            log.debug("供应商ID写入缓存: userId={}, ttl=30min", userId);
        } catch (Exception e) {
            log.warn("供应商ID写入缓存失败，不影响业务: userId={}", userId, e);
        }

        return result;
    }

    /**
     * 原有 ES 查询供应商逻辑（映射表查询失败时降级使用）
     *
     * @param userId 用户ID
     * @return 供应商ID列表（已去重）
     */
    private List<Long> querySupplierIdsFromEs(Long userId) {
        try {
            // 构建查询条件
            BoolQueryBuilder boolQuery = QueryBuilders.boolQuery();

            // 用户ID条件
            boolQuery.must(QueryBuilders.termQuery("createUserId", userId));

            // 只查询未删除的商品
            boolQuery.must(QueryBuilders.termQuery("deleted", 0));

            // sourceUserId 字段不为空
            boolQuery.must(QueryBuilders.existsQuery("sourceUserId"));

            // 构建查询，只需要 sourceUserId 字段
            NativeSearchQuery query = new NativeSearchQueryBuilder()
                    .withQuery(boolQuery)
                    .withSourceFilter(new org.springframework.data.elasticsearch.core.query.FetchSourceFilter(
                            new String[]{"sourceUserId"}, null))
                    .withPageable(PageRequest.of(0, 10000)) // 查询足够多的数据
                    .build();

            log.debug("ES查询用户商品供应商: userId={}", userId);

            // 执行查询
            SearchHits<ProductDocument> searchHits = elasticsearchOperations.search(query, ProductDocument.class);

            // 提取所有 sourceUserId 中的供应商ID并去重
            Set<Long> supplierIds = new HashSet<>();
            for (SearchHit<ProductDocument> hit : searchHits.getSearchHits()) {
                ProductDocument doc = hit.getContent();
                String sourceUserId = doc.getSourceUserId();

                if (StringUtils.isNotBlank(sourceUserId)) {
                    try {
                        supplierIds.add(Long.parseLong(sourceUserId));
                    } catch (NumberFormatException e) {
                        log.warn("解析 sourceUserId 失败: productId={}, sourceUserId={}", doc.getId(), sourceUserId, e);
                    }
                }
            }

            List<Long> result = new ArrayList<>(supplierIds);
            log.debug("ES查询用户商品供应商成功: userId={}, 供应商数量={}", userId, result.size());
            return result;

        } catch (Exception e) {
            log.error("ES查询用户商品供应商失败: userId={}", userId, e);
            // ES查询失败时返回空列表，不抛异常
            return new ArrayList<>();
        }
    }

    @Override
    public List<ProductDocument> getLatestProducts(Long userId, Integer limit) {
        try {
            log.debug("ES查询店铺最新商品: userId={}, limit={}", userId, limit);

            BoolQueryBuilder boolQuery = QueryBuilders.boolQuery()
                    .must(QueryBuilders.termQuery("createUserId", userId))
                    .must(QueryBuilders.termQuery("status", 1));

            Pageable pageable = PageRequest.of(0, limit, Sort.by(Sort.Direction.DESC, "createTime"));

            NativeSearchQuery searchQuery = new NativeSearchQueryBuilder()
                    .withQuery(boolQuery)
                    .withPageable(pageable)
                    .build();

            SearchHits<ProductDocument> searchHits = elasticsearchOperations.search(searchQuery, ProductDocument.class);

            List<ProductDocument> products = searchHits.getSearchHits().stream()
                    .map(SearchHit::getContent)
                    .collect(Collectors.toList());

            log.debug("ES查询店铺最新商品成功: userId={}, 查询到{}个商品", userId, products.size());

            return products;

        } catch (Exception e) {
            log.error("ES查询店铺最新商品失败: userId=, limit={}", userId, limit, e);
            return new ArrayList<>();
        }
    }

    @Override
    public Page<ProductDocument> searchNewProducts(Integer page, Integer size) {
        try {
            log.debug("ES查询新上架商品: page={}, size={}", page, size);

            BoolQueryBuilder boolQuery = QueryBuilders.boolQuery()
                    .must(QueryBuilders.termQuery("status", 1))
                    .must(QueryBuilders.termQuery("deleted", 0));

            Pageable pageable = PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "createTime"));

            NativeSearchQuery searchQuery = new NativeSearchQueryBuilder()
                    .withQuery(boolQuery)
                    .withPageable(pageable)
                    .build();

            SearchHits<ProductDocument> searchHits = elasticsearchOperations.search(searchQuery, ProductDocument.class);

            List<ProductDocument> products = searchHits.getSearchHits().stream()
                    .map(SearchHit::getContent)
                    .collect(Collectors.toList());

            log.debug("ES查询新上架商品成功: 总数={}, 当前页数据量={}", searchHits.getTotalHits(), products.size());

            return PageableExecutionUtils.getPage(products, pageable, searchHits::getTotalHits);

        } catch (Exception e) {
            log.error("ES查询新上架商品失败: page={}, size={}", page, size, e);
            throw new RuntimeException("ES查询新上架商品失败", e);
        }
    }

    @Override
    public long countTodayPushProducts(Long userId, String todayStart, String todayEnd) {
        try {
            log.debug("ES统计今日推送商品: userId={}, todayStart={}, todayEnd={}", userId, todayStart, todayEnd);

            LocalDateTime startTime = LocalDateTime.parse(todayStart, DATE_TIME_FORMATTER);
            LocalDateTime endTime = LocalDateTime.parse(todayEnd, DATE_TIME_FORMATTER);

            BoolQueryBuilder boolQuery = QueryBuilders.boolQuery()
                    .must(QueryBuilders.termQuery("createUserId", userId))
                    .must(QueryBuilders.termQuery("pushStatus", 1))
                    .must(QueryBuilders.rangeQuery("pushTime")
                            .gte(startTime)
                            .lte(endTime));

            NativeSearchQuery searchQuery = new NativeSearchQueryBuilder()
                    .withQuery(boolQuery)
                    .build();

            SearchHits<ProductDocument> searchHits = elasticsearchOperations.search(searchQuery, ProductDocument.class);

            long count = searchHits.getTotalHits();
            log.debug("ES统计今日推送商品成功: userId={}, count={}", userId, count);

            return count;

        } catch (Exception e) {
            log.error("ES统计今日推送商品失败: userId={}, todayStart={}, todayEnd={}", userId, todayStart, todayEnd, e);
            throw new RuntimeException("ES统计今日推送商品失败", e);
        }
    }

    @Override
    public Page<ProductDocument> searchMyShopProducts(Long userId, String keyword,
                                                      String startTime, String endTime,
                                                      List<String> sourceList, List<String> categoryList,
                                                      Integer page, Integer size) {
        try {
            log.debug("ES查询我的店铺商品: userId={}, keyword={}, page={}, size=", userId, keyword, page, size);

            BoolQueryBuilder boolQuery = buildShopQuery(userId, keyword, startTime, endTime,
                    sourceList, categoryList, false);

            // 综合排序：置顶 > 更新时间(updateTime)倒序，编辑过的排前面；
            // 末尾补 createTime 作为决胜键，保证时间戳相同的商品分页顺序稳定（翻页不重复、不漏）。
            Sort sort = Sort.by(Sort.Order.desc("isPinned"), Sort.Order.desc("updateTime"),
                    Sort.Order.desc("createTime"));
            Pageable pageable = PageRequest.of(page - 1, size, sort);

            NativeSearchQuery searchQuery = new NativeSearchQueryBuilder()
                    .withQuery(boolQuery)
                    .withPageable(pageable)
                    .build();

            SearchHits<ProductDocument> searchHits = elasticsearchOperations.search(searchQuery, ProductDocument.class);

            List<ProductDocument> products = searchHits.getSearchHits().stream()
                    .map(SearchHit::getContent)
                    .collect(Collectors.toList());

            log.debug("ES查询我的店铺商品成功: userId={}, 总数={}, 当前页数据量={}", userId, searchHits.getTotalHits(), products.size());

            return PageableExecutionUtils.getPage(products, pageable, searchHits::getTotalHits);

        } catch (Exception e) {
            log.error("ES查询我的店铺商品失败: userId={}, keyword={}", userId, keyword, e);
            throw new RuntimeException("ES查询我的店铺商品失败", e);
        }
    }

    @Override
    public Page<ProductDocument> searchMyShopProductsExcludePinned(Long userId, String keyword,
                                                                  String startTime, String endTime,
                                                                  List<String> sourceList, List<String> categoryList,
                                                                  Integer page, Integer size,
                                                                  boolean orderByCreated) {
        try {
            log.debug("ES查询店铺商品(排除置顶): userId={}, page={}, size={}", userId, page, size);

            BoolQueryBuilder boolQuery = buildExcludePinnedQuery(userId, keyword, startTime, endTime,
                    sourceList, categoryList, false);

            // 已排除置顶，无需再按 isPinned 排序。
            // orderByCreated=true：按创建时间(createTime)倒序 —— 列表式（带左侧日期列）专用，
            // false：按更新时间(updateTime)倒序，编辑过的排前面。
            // 末尾补 createTime 作为决胜键（主键已是 createTime 时不重复追加），
            // 避免时间戳相同的商品跨页顺序漂移（翻页不重复、不漏）。
            Sort sort = orderByCreated
                    ? Sort.by(Sort.Order.desc("createTime"))
                    : Sort.by(Sort.Order.desc("updateTime"), Sort.Order.desc("createTime"));
            Pageable pageable = PageRequest.of(page - 1, size, sort);

            NativeSearchQuery searchQuery = new NativeSearchQueryBuilder()
                    .withQuery(boolQuery)
                    .withPageable(pageable)
                    .build();

            SearchHits<ProductDocument> searchHits = elasticsearchOperations.search(searchQuery, ProductDocument.class);

            List<ProductDocument> products = searchHits.getSearchHits().stream()
                    .map(SearchHit::getContent)
                    .collect(Collectors.toList());

            log.debug("ES查询店铺商品(排除置顶)成功: userId={}, 总数={}, 当前页={}", userId, searchHits.getTotalHits(), products.size());

            return PageableExecutionUtils.getPage(products, pageable, searchHits::getTotalHits);

        } catch (Exception e) {
            log.error("ES查询店铺商品(排除置顶)失败: userId={}, keyword={}", userId, keyword, e);
            throw new RuntimeException("ES查询店铺商品(排除置顶)失败", e);
        }
    }

    @Override
    public Page<ProductDocument> searchMyShopProductsExcludePinnedByUpdateTime(Long userId, String keyword,
                                                                              String startTime, String endTime,
                                                                              List<String> sourceList, List<String> categoryList,
                                                                              Integer page, Integer size) {
        try {
            log.debug("ES查询店铺商品(排除置顶/更新时间): userId={}, page={}, size={}", userId, page, size);

            // 时间范围过滤按 updateTime：与"按更新时间排序"的语义一致
            BoolQueryBuilder boolQuery = buildExcludePinnedQuery(userId, keyword, startTime, endTime,
                    sourceList, categoryList, true);

            // 已排除置顶，无需再按 isPinned 排序。
            // 全局按 updateTime 倒序完整重排（日期列分组键=更新日期，与排序主键同源，组序不会错乱）；
            // 末尾补 createTime 作为决胜键，避免时间戳相同的商品跨页顺序漂移（翻页不重复、不漏）。
            Sort sort = Sort.by(Sort.Order.desc("updateTime"), Sort.Order.desc("createTime"));
            Pageable pageable = PageRequest.of(page - 1, size, sort);

            NativeSearchQuery searchQuery = new NativeSearchQueryBuilder()
                    .withQuery(boolQuery)
                    .withPageable(pageable)
                    .build();

            SearchHits<ProductDocument> searchHits = elasticsearchOperations.search(searchQuery, ProductDocument.class);

            List<ProductDocument> products = searchHits.getSearchHits().stream()
                    .map(SearchHit::getContent)
                    .collect(Collectors.toList());

            log.debug("ES查询店铺商品(排除置顶/更新时间)成功: userId={}, 总数={}, 当前页={}", userId, searchHits.getTotalHits(), products.size());

            return PageableExecutionUtils.getPage(products, pageable, searchHits::getTotalHits);

        } catch (Exception e) {
            log.error("ES查询店铺商品(排除置顶/更新时间)失败: userId={}, keyword={}", userId, keyword, e);
            throw new RuntimeException("ES查询店铺商品（排除置顶/更新时间）失败", e);
        }
    }

    /**
     * 构建店铺商品（含置顶）查询条件：{@link #searchMyShopProducts} 与
     * {@link #searchMyShopProductsByUpdateTime} 共用。
     */
    private BoolQueryBuilder buildShopQuery(Long userId, String keyword,
                                            String startTime, String endTime,
                                            List<String> sourceList, List<String> categoryList,
                                            boolean rangeOnUpdateTime) {
        BoolQueryBuilder boolQuery = QueryBuilders.boolQuery()
                .must(QueryBuilders.termQuery("createUserId", userId))
                .must(QueryBuilders.termQuery("status", 1))
                .must(QueryBuilders.termQuery("deleted", 0));
        appendShopFilters(boolQuery, keyword, startTime, endTime, sourceList, categoryList, rangeOnUpdateTime);
        return boolQuery;
    }

    /**
     * 构建"排除置顶"的店铺商品查询条件：{@link #searchMyShopProductsExcludePinned} 与
     * {@link #searchMyShopProductsExcludePinnedByUpdateTime} 共用。
     */
    private BoolQueryBuilder buildExcludePinnedQuery(Long userId, String keyword,
                                                     String startTime, String endTime,
                                                     List<String> sourceList, List<String> categoryList,
                                                     boolean rangeOnUpdateTime) {
        BoolQueryBuilder boolQuery = QueryBuilders.boolQuery()
                .must(QueryBuilders.termQuery("createUserId", userId))
                .must(QueryBuilders.termQuery("status", 1))
                .must(QueryBuilders.termQuery("deleted", 0))
                // 排除置顶：置顶商品由 /product/user/{userId}/pinned 单独下发
                .mustNot(QueryBuilders.termQuery("isPinned", 1));
        appendShopFilters(boolQuery, keyword, startTime, endTime, sourceList, categoryList, rangeOnUpdateTime);
        return boolQuery;
    }

    /**
     * 店铺商品查询的公共过滤条件：关键词 / 时间范围 / 来源 / 分类。
     *
     * @param rangeOnUpdateTime 时间范围过滤字段：false=按 createTime（按发布时间排序口径，
     *                          与前端日期列分天基准一致）；true=按 updateTime（按更新时间排序口径，
     *                          "点进某个更新日期要能查到那天的商品"）。
     */
    private void appendShopFilters(BoolQueryBuilder boolQuery, String keyword,
                                   String startTime, String endTime,
                                   List<String> sourceList, List<String> categoryList,
                                   boolean rangeOnUpdateTime) {
        // 关键词搜索
        if (StringUtils.isNotBlank(keyword)) {
            MultiMatchQueryBuilder multiMatchQuery = QueryBuilders.multiMatchQuery(keyword, "name", "description")
                    .type(MultiMatchQueryBuilder.Type.BEST_FIELDS)
                    .minimumShouldMatch("75%");
            boolQuery.must(multiMatchQuery);
        }

        if (rangeOnUpdateTime) {
            applyUpdateTimeRange(boolQuery, startTime, endTime);
        } else {
            applyCreateTimeRange(boolQuery, startTime, endTime);
        }

        // 来源筛选
        if (sourceList != null && !sourceList.isEmpty()) {
            BoolQueryBuilder sourceQuery = QueryBuilders.boolQuery();
            for (String source : sourceList) {
                sourceQuery.should(QueryBuilders.wildcardQuery("sourceList", "*" + source + "*"));
            }
            sourceQuery.minimumShouldMatch(1);
            boolQuery.must(sourceQuery);
        }

        // 分类筛选
        if (categoryList != null && !categoryList.isEmpty()) {
            BoolQueryBuilder categoryQuery = QueryBuilders.boolQuery();
            for (String category : categoryList) {
                categoryQuery.should(QueryBuilders.wildcardQuery("categoryList", "*" + category + "*"));
            }
            categoryQuery.minimumShouldMatch(1);
            boolQuery.must(categoryQuery);
        }
    }

    /**
     * 按 updateTime 范围过滤（"按更新时间排序"口径：点进某个更新日期，要能查到那天更新过的商品）。
     */
    private void applyUpdateTimeRange(BoolQueryBuilder boolQuery, String startTime, String endTime) {
        if (StringUtils.isBlank(startTime) || StringUtils.isBlank(endTime)) {
            return;
        }
        try {
            LocalDateTime start = startTime.length() == 10
                    ? LocalDate.parse(startTime).atStartOfDay()
                    : LocalDateTime.parse(startTime, DATE_TIME_FORMATTER);
            LocalDateTime end = endTime.length() == 10
                    ? LocalDate.parse(endTime).atTime(23, 59, 59, 999_000_000)
                    : LocalDateTime.parse(endTime, DATE_TIME_FORMATTER);
            boolQuery.filter(QueryBuilders.rangeQuery("updateTime")
                    .gte(start.format(ES_DATE_FORMATTER)).lte(end.format(ES_DATE_FORMATTER)));
        } catch (Exception e) {
            log.warn("时间范围解析失败(updateTime): startTime={}, endTime={}", startTime, endTime, e);
        }
    }

    @Override
    public Page<ProductDocument> searchMyShopProductsByUpdateTime(Long userId, String keyword,
                                                                 String startTime, String endTime,
                                                                 List<String> sourceList, List<String> categoryList,
                                                                 Integer page, Integer size) {
        try {
            log.debug("ES查询我的店铺商品(更新时间): userId={}, page={}, size={}", userId, page, size);

            // 时间范围过滤按 updateTime：与"按更新时间排序"的语义一致
            BoolQueryBuilder boolQuery = buildShopQuery(userId, keyword, startTime, endTime,
                    sourceList, categoryList, true);

            // 置顶优先 → 全局 updateTime 倒序 → createTime 决胜（防跨页漂移）。
            // 日期列分组键=更新日期，与排序主键同源，日期组顺序不会错乱。
            Sort sort = Sort.by(Sort.Order.desc("isPinned"), Sort.Order.desc("updateTime"),
                    Sort.Order.desc("createTime"));
            Pageable pageable = PageRequest.of(page - 1, size, sort);

            NativeSearchQuery searchQuery = new NativeSearchQueryBuilder()
                    .withQuery(boolQuery)
                    .withPageable(pageable)
                    .build();

            SearchHits<ProductDocument> searchHits = elasticsearchOperations.search(searchQuery, ProductDocument.class);

            List<ProductDocument> products = searchHits.getSearchHits().stream()
                    .map(SearchHit::getContent)
                    .collect(Collectors.toList());

            log.debug("ES查询我的店铺商品(更新时间)成功: userId={}, 总数={}, 当前页数据量={}",
                    userId, searchHits.getTotalHits(), products.size());

            return PageableExecutionUtils.getPage(products, pageable, searchHits::getTotalHits);

        } catch (Exception e) {
            log.error("ES查询我的店铺商品(更新时间)失败: userId={}, keyword={}", userId, keyword, e);
            throw new RuntimeException("ES查询我的店铺商品（更新时间）失败", e);
        }
    }

    @Override
    public long countMyShopProducts(Long userId, String keyword,
                                   String startTime, String endTime,
                                   List<String> sourceList, List<String> categoryList) {
        try {
            log.debug("ES统计我的店铺商品: userId={}, keyword={}", userId, keyword);

            BoolQueryBuilder boolQuery = QueryBuilders.boolQuery()
                    .must(QueryBuilders.termQuery("createUserId", userId))
                    .must(QueryBuilders.termQuery("status", 1))
                    .must(QueryBuilders.termQuery("deleted", 0));

            // 关键词搜索
            if (StringUtils.isNotBlank(keyword)) {
                MultiMatchQueryBuilder multiMatchQuery = QueryBuilders.multiMatchQuery(keyword, "name", "description")
                        .type(MultiMatchQueryBuilder.Type.BEST_FIELDS)
                        .minimumShouldMatch("75%");
                boolQuery.must(multiMatchQuery);
            }

            applyCreateTimeRange(boolQuery, startTime, endTime);

            // 来源筛选
            if (sourceList != null && !sourceList.isEmpty()) {
                BoolQueryBuilder sourceQuery = QueryBuilders.boolQuery();
                for (String source : sourceList) {
                    sourceQuery.should(QueryBuilders.wildcardQuery("sourceList", "*" + source + "*"));
                }
                sourceQuery.minimumShouldMatch(1);
                boolQuery.must(sourceQuery);
            }

            // 分类筛选
            //
            // 【2026-10 变更】与列表查询（searchMyShopProducts / appendShopFilters）保持完全一致：
            // ① 入参 categoryList 已由 ProductServiceImpl 展开为"所选分类 + 全部子分类"的 id 列表；
            // ② 这里再追加 categoryIds 分支，避免部分文档只写了该字段时统计恒为 0。
            // 两处口径必须同步修改，否则会出现"列表有商品、但'共N条'是 0"的错位。
            if (categoryList != null && !categoryList.isEmpty()) {
                BoolQueryBuilder categoryQuery = QueryBuilders.boolQuery();
                for (String category : categoryList) {
                    categoryQuery.should(QueryBuilders.wildcardQuery("categoryList", "*" + category + "*"));
                    categoryQuery.should(QueryBuilders.wildcardQuery("categoryIds", "*" + category + "*"));
                }
                categoryQuery.minimumShouldMatch(1);
                boolQuery.must(categoryQuery);
            }

            NativeSearchQuery searchQuery = new NativeSearchQueryBuilder()
                    .withQuery(boolQuery)
                    .build();

            SearchHits<ProductDocument> searchHits = elasticsearchOperations.search(searchQuery, ProductDocument.class);

            long count = searchHits.getTotalHits();
            log.debug("ES统计我的店铺商品成功: userId={}, count={}", userId, count);

            return count;

        } catch (Exception e) {
            log.error("ES统计我的店铺商品失败: userId={}, keyword={}", userId, keyword, e);
            throw new RuntimeException("ES统计我的店铺商品失败", e);
        }
    }

    @Override
    public Page<ProductDocument> searchPinnedProducts(Long userId, Integer page, Integer size) {
        try {
            log.debug("ES查询用户置顶商品: userId={}, page={}, size={}", userId, page, size);

            BoolQueryBuilder boolQuery = QueryBuilders.boolQuery()
                    .must(QueryBuilders.termQuery("createUserId", userId))
                    .must(QueryBuilders.termQuery("status", 1))
                    .must(QueryBuilders.termQuery("deleted", 0))
                    .must(QueryBuilders.termQuery("isPinned", 1));

            // 置顶列表按更新时间倒序（置顶操作会刷新update_time，最近置顶的排在前面）
            Sort sort = Sort.by(Sort.Order.desc("updateTime"));
            Pageable pageable = PageRequest.of(page - 1, size, sort);

            NativeSearchQuery searchQuery = new NativeSearchQueryBuilder()
                    .withQuery(boolQuery)
                    .withPageable(pageable)
                    .build();

            SearchHits<ProductDocument> searchHits = elasticsearchOperations.search(searchQuery, ProductDocument.class);

            List<ProductDocument> products = searchHits.getSearchHits().stream()
                    .map(SearchHit::getContent)
                    .collect(Collectors.toList());

            log.debug("ES查询用户置顶商品成功: userId={}, 总数={}, 当前页数据量={}", userId, searchHits.getTotalHits(), products.size());

            return PageableExecutionUtils.getPage(products, pageable, searchHits::getTotalHits);

        } catch (Exception e) {
            log.error("ES查询用户置顶商品失败: userId={}", userId, e);
            throw new RuntimeException("ES查询用户置顶商品失败", e);
        }
    }

    @Override
    public Map<String, ProductDocument> findMigratedProducts(List<String> productOldIds, Long userId) {
        if (!elasticsearchConfig.isProductEnabled() || !elasticsearchConfig.isEnabled()) {
            return Collections.emptyMap();
        }
        if (productOldIds == null || productOldIds.isEmpty() || userId == null) {
            return Collections.emptyMap();
        }
        try {
            BoolQueryBuilder boolQuery = QueryBuilders.boolQuery()
                    .must(QueryBuilders.termsQuery("productOldId", productOldIds))
                    .must(QueryBuilders.termQuery("createUserId", userId))
                    .must(QueryBuilders.termQuery("deleted", 0));

            NativeSearchQuery query = new NativeSearchQueryBuilder()
                    .withQuery(boolQuery)
                    .withPageable(PageRequest.of(0, Math.min(productOldIds.size(), 1000)))
                    .build();

            SearchHits<ProductDocument> searchHits = elasticsearchOperations.search(query, ProductDocument.class);

            Map<String, ProductDocument> result = new HashMap<>();
            for (SearchHit<ProductDocument> hit : searchHits.getSearchHits()) {
                ProductDocument doc = hit.getContent();
                if (doc.getProductOldId() != null) {
                    result.put(doc.getProductOldId(), doc);
                }
            }
            log.debug("ES查询已搬家商品: userId={}, 查询数={}, 命中数={}", userId, productOldIds.size(), result.size());
            return result;
        } catch (Exception e) {
            log.error("ES查询已搬家商品失败: userId={}", userId, e);
            return Collections.emptyMap();
        }
    }

    // ==================== 店铺数据统计（小程序端「数据统计」页） ====================

    @Override
    public Map<Long, Long> countProductsByCategoryIdTerms(Long userId) {
        Map<Long, Long> result = new LinkedHashMap<>();
        if (userId == null) {
            return result;
        }
        if (!isProductEsUsable()) {
            // null = ES 不可用（调用方可据此降级到 MySQL）；空 Map = 查询成功但没有分类数据
            return null;
        }
        try {
            BoolQueryBuilder boolQuery = QueryBuilders.boolQuery()
                    .must(QueryBuilders.termQuery("createUserId", userId))
                    .must(QueryBuilders.termQuery("deleted", 0));

            NativeSearchQuery query = new NativeSearchQueryBuilder()
                    .withQuery(boolQuery)
                    .addAggregation(AggregationBuilders.terms("byCategory").field("categoryId").size(200))
                    .withPageable(PageRequest.of(0, 1))
                    .build();

            SearchHits<ProductDocument> hits = elasticsearchOperations.search(query, ProductDocument.class);
            Terms terms = extractTerms(hits, "byCategory");
            if (terms == null) {
                return result;
            }
            // 先收集再按商品数倒序，保证前端展示顺序稳定（ES 桶默认按 docCount 倒序，但显式排序更安全）
            List<Map.Entry<Long, Long>> buckets = new ArrayList<>();
            for (Terms.Bucket bucket : terms.getBuckets()) {
                Number key = bucket.getKeyAsNumber();
                if (key == null) {
                    continue;
                }
                long categoryId = key.longValue();
                if (categoryId <= 0) {
                    continue;
                }
                buckets.add(new AbstractMap.SimpleEntry<>(categoryId, bucket.getDocCount()));
            }
            buckets.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));
            for (Map.Entry<Long, Long> entry : buckets) {
                result.put(entry.getKey(), entry.getValue());
            }
            log.debug("[shop-data-stats] 分类商品数聚合完成: userId={}, 分类数={}", userId, result.size());
            return result;
        } catch (Exception e) {
            log.warn("[shop-data-stats] 分类商品数聚合失败: userId={}", userId, e);
            return null;
        }
    }

    @Override
    public Map<String, Long> countNewAndUpdated(Long userId) {
        Map<String, Long> result = new LinkedHashMap<>();
        result.put("newToday", 0L);
        result.put("new7d", 0L);
        result.put("new30d", 0L);
        result.put("updatedToday", 0L);
        result.put("updated7d", 0L);
        result.put("updated30d", 0L);
        if (userId == null) {
            return result;
        }
        if (!isProductEsUsable()) {
            // null = ES 不可用（调用方可据此降级到 MySQL）
            return null;
        }
        try {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime todayStart = now.toLocalDate().atStartOfDay();
            LocalDateTime weekStart = now.minusDays(7);
            LocalDateTime monthStart = now.minusDays(30);
            // 索引 products 的 createTime / updateTime mapping 为 date_hour_minute_second_millis
            // （yyyy-MM-dd'T'HH:mm:ss.SSS，无时区）。若直接把 LocalDateTime 交给 ES 客户端，会被序列化成带 'Z' 的
            // ISO 串（如 2026-10-03T00:00:00.000Z），严格格式解析失败（400 parse_exception）导致整条查询失败。
            // 因此显式格式化为与索引一致、且与同文件其它时间范围查询一致的字符串。
            String todayStartStr = todayStart.format(ES_DATE_FORMATTER);
            String weekStartStr = weekStart.format(ES_DATE_FORMATTER);
            String monthStartStr = monthStart.format(ES_DATE_FORMATTER);

            BoolQueryBuilder boolQuery = QueryBuilders.boolQuery()
                    .must(QueryBuilders.termQuery("createUserId", userId))
                    .must(QueryBuilders.termQuery("deleted", 0));

            NativeSearchQuery query = new NativeSearchQueryBuilder()
                    .withQuery(boolQuery)
                    // 新品：createTime 落在窗口内
                    .addAggregation(AggregationBuilders.filter("newToday",
                            QueryBuilders.rangeQuery("createTime").gte(todayStartStr)))
                    .addAggregation(AggregationBuilders.filter("new7d",
                            QueryBuilders.rangeQuery("createTime").gte(weekStartStr)))
                    .addAggregation(AggregationBuilders.filter("new30d",
                            QueryBuilders.rangeQuery("createTime").gte(monthStartStr)))
                    // 更新：updateTime 落在窗口内，且 createTime 早于窗口起点（排除窗口内新建后未再修改的商品）
                    .addAggregation(AggregationBuilders.filter("updatedToday",
                            QueryBuilders.boolQuery()
                                    .must(QueryBuilders.rangeQuery("updateTime").gte(todayStartStr))
                                    .must(QueryBuilders.rangeQuery("createTime").lt(todayStartStr))))
                    .addAggregation(AggregationBuilders.filter("updated7d",
                            QueryBuilders.boolQuery()
                                    .must(QueryBuilders.rangeQuery("updateTime").gte(weekStartStr))
                                    .must(QueryBuilders.rangeQuery("createTime").lt(weekStartStr))))
                    .addAggregation(AggregationBuilders.filter("updated30d",
                            QueryBuilders.boolQuery()
                                    .must(QueryBuilders.rangeQuery("updateTime").gte(monthStartStr))
                                    .must(QueryBuilders.rangeQuery("createTime").lt(monthStartStr))))
                    .withPageable(PageRequest.of(0, 1))
                    .build();

            SearchHits<ProductDocument> hits = elasticsearchOperations.search(query, ProductDocument.class);
            Aggregations aggregations = extractAggregations(hits);
            if (aggregations == null) {
                return result;
            }
            for (String key : result.keySet()) {
                Filter filter = aggregations.get(key);
                result.put(key, filter == null ? 0L : filter.getDocCount());
            }
            log.debug("[shop-data-stats] 新品/更新统计完成: userId={}, result={}", userId, result);
            return result;
        } catch (Exception e) {
            log.warn("[shop-data-stats] 新品/更新统计失败: userId={}", userId, e);
            return null;
        }
    }

    @Override
    public Long countMyProductsExact(Long userId) {
        if (userId == null) {
            return 0L;
        }
        if (!isProductEsUsable()) {
            // null = ES 不可用（调用方可据此降级到 MySQL）
            return null;
        }
        try {
            BoolQueryBuilder boolQuery = QueryBuilders.boolQuery()
                    .must(QueryBuilders.termQuery("createUserId", userId))
                    .must(QueryBuilders.termQuery("status", 1))
                    .must(QueryBuilders.termQuery("deleted", 0));
            NativeSearchQuery query = new NativeSearchQueryBuilder()
                    .withQuery(boolQuery)
                    .build();
            return elasticsearchOperations.count(query, ProductDocument.class);
        } catch (Exception e) {
            log.warn("[shop-data-stats] 商品总数统计失败: userId={}", userId, e);
            return null;
        }
    }

    @Override
    public Long countMyProductsAllStatusExact(Long userId) {
        if (userId == null) {
            return 0L;
        }
        if (!isProductEsUsable()) {
            // null = ES 不可用（调用方据此显示「-」，不降级查库）
            return null;
        }
        try {
            BoolQueryBuilder boolQuery = QueryBuilders.boolQuery()
                    .must(QueryBuilders.termQuery("createUserId", userId))
                    .must(QueryBuilders.termQuery("deleted", 0));
            NativeSearchQuery query = new NativeSearchQueryBuilder()
                    .withQuery(boolQuery)
                    .build();
            return elasticsearchOperations.count(query, ProductDocument.class);
        } catch (Exception e) {
            log.warn("[shop-data-stats] 全部未删除商品数统计失败: userId={}", userId, e);
            return null;
        }
    }

    /** 「已同步」查询条件：本人 + 未删除（+ 可选 id 上界，见接口注释）。 */
    @Override
    public Long countSyncedProducts(Long userId, Long maxProductId) {
        if (userId == null) {
            return 0L;
        }
        if (!isProductEsUsable()) {
            // null = ES 不可用（调用方可据此区分「0 条」与「查不了」）
            return null;
        }
        try {
            BoolQueryBuilder boolQuery = QueryBuilders.boolQuery()
                    .must(QueryBuilders.termQuery("createUserId", userId))
                    .must(QueryBuilders.termQuery("deleted", 0));
            if (maxProductId != null) {
                boolQuery.must(QueryBuilders.rangeQuery("id").lte(maxProductId));
            }
            NativeSearchQuery query = new NativeSearchQueryBuilder()
                    .withQuery(boolQuery)
                    .build();
            // count API：不受 track_total_hits 默认 1 万上限影响
            return elasticsearchOperations.count(query, ProductDocument.class);
        } catch (Exception e) {
            log.warn("[es-sync-stats] 已同步总数统计失败: userId={}, maxProductId={}", userId, maxProductId, e);
            return null;
        }
    }

    @Override
    public List<Long> searchSyncedProductIds(Long userId, Long maxProductId, String keyword, int from, int size) {
        if (userId == null || size <= 0 || from < 0 || from % size != 0) {
            return Collections.emptyList();
        }
        if (!isProductEsUsable()) {
            return null;
        }
        try {
            BoolQueryBuilder boolQuery = QueryBuilders.boolQuery()
                    .must(QueryBuilders.termQuery("createUserId", userId))
                    .must(QueryBuilders.termQuery("deleted", 0));
            if (maxProductId != null) {
                boolQuery.must(QueryBuilders.rangeQuery("id").lte(maxProductId));
            }
            if (StringUtils.isNotBlank(keyword)) {
                boolQuery.must(QueryBuilders.multiMatchQuery(keyword, "name", "description")
                        .type(MultiMatchQueryBuilder.Type.BEST_FIELDS)
                        .minimumShouldMatch("75%"));
            }
            Pageable pageable = PageRequest.of(from / size, size, Sort.by(Sort.Order.desc("id")));
            NativeSearchQuery query = new NativeSearchQueryBuilder()
                    .withQuery(boolQuery)
                    .withSourceFilter(new FetchSourceFilter(new String[]{"id"}, null))
                    .withPageable(pageable)
                    .build();
            SearchHits<ProductDocument> hits = elasticsearchOperations.search(query, ProductDocument.class);
            List<Long> ids = new ArrayList<>(hits.getSearchHits().size());
            for (SearchHit<ProductDocument> hit : hits) {
                Object id = hit.getId();
                if (id != null) {
                    ids.add(Long.valueOf(String.valueOf(id)));
                }
            }
            return ids;
        } catch (Exception e) {
            log.warn("[es-sync-stats] 已同步+关键词 商品 id 分页查询失败: userId={}, from={}, size={}, keyword={}",
                    userId, from, size, keyword, e);
            return null;
        }
    }

    @Override
    public Long countSyncedProducts(Long userId, Long maxProductId, String keyword) {
        if (userId == null) {
            return 0L;
        }
        if (!isProductEsUsable()) {
            return null;
        }
        try {
            BoolQueryBuilder boolQuery = QueryBuilders.boolQuery()
                    .must(QueryBuilders.termQuery("createUserId", userId))
                    .must(QueryBuilders.termQuery("deleted", 0));
            if (maxProductId != null) {
                boolQuery.must(QueryBuilders.rangeQuery("id").lte(maxProductId));
            }
            if (StringUtils.isNotBlank(keyword)) {
                boolQuery.must(QueryBuilders.multiMatchQuery(keyword, "name", "description")
                        .type(MultiMatchQueryBuilder.Type.BEST_FIELDS)
                        .minimumShouldMatch("75%"));
            }
            NativeSearchQuery query = new NativeSearchQueryBuilder().withQuery(boolQuery).build();
            return elasticsearchOperations.count(query, ProductDocument.class);
        } catch (Exception e) {
            log.warn("[es-sync-stats] 已同步+关键词 总数统计失败: userId={}, keyword={}", userId, keyword, e);
            return null;
        }
    }

    @Override
    public List<Long> searchSyncedProductIds(Long userId, Long maxProductId, int from, int size) {
        if (userId == null || size <= 0 || from < 0) {
            return Collections.emptyList();
        }
        if (!isProductEsUsable()) {
            return null;
        }
        try {
            BoolQueryBuilder boolQuery = QueryBuilders.boolQuery()
                    .must(QueryBuilders.termQuery("createUserId", userId))
                    .must(QueryBuilders.termQuery("deleted", 0));
            if (maxProductId != null) {
                boolQuery.must(QueryBuilders.rangeQuery("id").lte(maxProductId));
            }

            // from 必须是 size 的整数倍（调用方按批递增），用 page = from / size 表达绝对偏移
            Pageable pageable = PageRequest.of(from / size, size, Sort.by(Sort.Order.desc("id")));
            NativeSearchQuery query = new NativeSearchQueryBuilder()
                    .withQuery(boolQuery)
                    // 只回 _id（下面只用 hit.getId()）：带完整 _source 时 500 条响应约 600KB，
                    // 实测客户端 104ms；不带 _source 只有 33KB / 71ms
                    .withSourceFilter(new FetchSourceFilter(new String[]{"id"}, null))
                    .withPageable(pageable)
                    .build();

            SearchHits<ProductDocument> hits = elasticsearchOperations.search(query, ProductDocument.class);
            List<Long> ids = new ArrayList<>(hits.getSearchHits().size());
            for (SearchHit<ProductDocument> hit : hits) {
                // 与 findExistingInEs 同一取法：文档 id 即商品 id
                Object id = hit.getId();
                if (id != null) {
                    ids.add(Long.valueOf(String.valueOf(id)));
                }
            }
            return ids;
        } catch (Exception e) {
            log.warn("[es-sync-stats] 已同步商品 id 分页查询失败: userId={}, from={}, size={}",
                    userId, from, size, e);
            return null;
        }
    }

    @Override
    public List<ProductDocument> searchSyncedProducts(Long userId, Long maxProductId, int from, int size) {
        if (userId == null || size <= 0 || from < 0 || from % size != 0) {
            return Collections.emptyList();
        }
        if (!isProductEsUsable()) {
            return null;
        }
        try {
            BoolQueryBuilder boolQuery = QueryBuilders.boolQuery()
                    .must(QueryBuilders.termQuery("createUserId", userId))
                    .must(QueryBuilders.termQuery("deleted", 0));
            if (maxProductId != null) {
                boolQuery.must(QueryBuilders.rangeQuery("id").lte(maxProductId));
            }

            // 刻意不加 source filter：整行展示字段都取自文档，带 _source 才能不回 DB 取整行
            Pageable pageable = PageRequest.of(from / size, size, Sort.by(Sort.Order.desc("id")));
            NativeSearchQuery query = new NativeSearchQueryBuilder()
                    .withQuery(boolQuery)
                    .withPageable(pageable)
                    .build();

            SearchHits<ProductDocument> hits = elasticsearchOperations.search(query, ProductDocument.class);
            List<ProductDocument> docs = new ArrayList<>(hits.getSearchHits().size());
            for (SearchHit<ProductDocument> hit : hits) {
                ProductDocument doc = hit.getContent();
                if (doc == null) {
                    doc = new ProductDocument();
                }
                // 文档 id 即商品 id（与 findExistingInEs / searchSyncedProductIds 同一取法）。
                // 以 _id 为权威来源补齐，避免实体里的 id 为 null 时下游拿不到主键。
                Object esId = hit.getId();
                if (esId != null) {
                    doc.setId(Long.valueOf(String.valueOf(esId)));
                }
                if (doc.getId() == null) {
                    continue;
                }
                docs.add(doc);
            }
            return docs;
        } catch (Exception e) {
            log.warn("[es-sync-stats] 已同步商品文档分页查询失败: userId={}, from={}, size={}",
                    userId, from, size, e);
            return null;
        }
    }

    /** 商品 ES 是否可用（总开关 + 商品索引开关）。 */
    private boolean isProductEsUsable() {
        return elasticsearchConfig != null
                && elasticsearchConfig.isEnabled()
                && elasticsearchConfig.isProductEnabled();
    }

    /**
     * 从查询结果中取原生聚合结果。
     *
     * <p>Spring Data Elasticsearch 4.x 的 {@code SearchHits#getAggregations()} 返回的是
     * {@code AggregationsContainer<?>}，需再调一次 {@code aggregations()} 才是原生 {@code Aggregations}。</p>
     */
    private Aggregations extractAggregations(SearchHits<ProductDocument> hits) {
        if (hits == null) {
            return null;
        }
        AggregationsContainer<?> container = hits.getAggregations();
        if (container == null) {
            return null;
        }
        Object aggregations = container.aggregations();
        return aggregations instanceof Aggregations ? (Aggregations) aggregations : null;
    }

    /** 从查询结果中取指定名称的 terms 聚合。 */
    private Terms extractTerms(SearchHits<ProductDocument> hits, String name) {
        Aggregations aggregations = extractAggregations(hits);
        return aggregations == null ? null : aggregations.get(name);
    }

    // ==================== ES 采集兜底巡检：ES 侧水位 ====================

    @Override
    public Long maxId() {
        return extractMaxLong("id");
    }

    @Override
    public LocalDateTime maxUpdateTime() {
        return extractMaxDate("updateTime");
    }

    /**
     * 取 ES 指定字段的 max 聚合值（原始 double）。
     *
     * <p>只用 {@code size=0} + 一个 max 聚合，走 doc_values，代价极低，可每 60s 调用；
     * <b>不做 COUNT</b>（百万级 COUNT 会成为负担）。</p>
     *
     * <p>索引为空时 ES 返回 {@code null} / {@code NaN}，这里统一归一为 {@code null}，
     * 由调用方区分「ES 无数据」与「水位值本身为 0」。</p>
     */
    private Double maxAggValue(String field) {
        if (!isProductEsUsable()) {
            return null;
        }
        try {
            NativeSearchQuery query = new NativeSearchQueryBuilder()
                    .withQuery(QueryBuilders.matchAllQuery())
                    .addAggregation(AggregationBuilders.max("watermark").field(field))
                    .withPageable(PageRequest.of(0, 1))
                    .build();
            SearchHits<ProductDocument> hits = elasticsearchOperations.search(query, ProductDocument.class);
            Aggregations aggregations = extractAggregations(hits);
            if (aggregations == null) {
                return null;
            }
            Max max = aggregations.get("watermark");
            if (max == null) {
                return null;
            }
            double value = max.getValue();
            if (Double.isNaN(value) || Double.isInfinite(value)) {
                return null;
            }
            return value;
        } catch (Exception e) {
            log.warn("[es-fallback] 取 ES products.{} 水位失败", field, e);
            return null;
        }
    }

    /** long 型字段的水位（如 id）。 */
    private Long extractMaxLong(String field) {
        Double value = maxAggValue(field);
        return value == null ? null : value.longValue();
    }

    /** ES 按 UTC 存本地时间，按 UTC 还原即得原墙钟，避免按 JVM 时区还原与 MySQL 错位误报「ES 超前」。 */
    private LocalDateTime extractMaxDate(String field) {
        Double value = maxAggValue(field);
        if (value == null) {
            return null;
        }
        return LocalDateTime.ofInstant(
                java.time.Instant.ofEpochMilli(value.longValue()),
                java.time.ZoneOffset.UTC);
    }
}
