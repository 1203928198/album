package com.example.ht.product.search;

import com.example.ht.config.ImageSearchClientConfig;
import com.example.ht.imagesearch.es.ImageSearchElasticsearchClient;
import com.example.ht.product.mapper.ImageSearchFactMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

@Service
@RequiredArgsConstructor
@Slf4j
public class ImageSearchAssociationResolver {

    private final ImageSearchFactMapper mapper;
    private final ImageSearchClientConfig config;
    private final ImageSearchElasticsearchClient elasticsearchClient;

    public List<ImageSearchFactCandidate> resolve(
            List<Long> embeddingIds,
            List<Long> ownerUserIds,
            int requestedUniqueProducts
    ) {
        if (embeddingIds == null || embeddingIds.isEmpty()
                || ownerUserIds == null || ownerUserIds.isEmpty()) {
            return new ArrayList<>();
        }

        String store = config.getAssociationStore() == null ? "mysql" : config.getAssociationStore();
        if ("es".equalsIgnoreCase(store)) {
            try {
                return capByProducts(
                        elasticsearchClient.searchAssociations(
                                embeddingIds,
                                ownerUserIds,
                                bounded(config.getAssociationRequestRowLimit(), 10000, 1, 10000)
                        ),
                        requestedUniqueProducts
                );
            } catch (RuntimeException e) {
                if (!Boolean.TRUE.equals(config.getElasticsearchFallbackEnabled())) {
                    throw e;
                }
                log.warn("ES 商品关联查询失败，自动回退 MySQL", e);
                return resolveMysql(embeddingIds, ownerUserIds, requestedUniqueProducts);
            }
        }
        List<ImageSearchFactCandidate> mysqlResult = resolveMysql(
                embeddingIds,
                ownerUserIds,
                requestedUniqueProducts
        );
        if ("shadow".equalsIgnoreCase(store) && shouldShadowCompare()) {
            compareShadow(mysqlResult, embeddingIds, ownerUserIds, requestedUniqueProducts);
        }
        return mysqlResult;
    }

    private List<ImageSearchFactCandidate> resolveMysql(
            List<Long> embeddingIds,
            List<Long> ownerUserIds,
            int requestedUniqueProducts
    ) {
        int embeddingBatchSize = bounded(config.getAssociationEmbeddingBatchSize(), 100, 1, 500);
        int ownerBatchSize = bounded(config.getAssociationOwnerBatchSize(), 500, 1, 500);
        int queryRowLimit = bounded(config.getAssociationQueryRowLimit(), 2000, 1, 2000);
        int requestRowLimit = bounded(config.getAssociationRequestRowLimit(), 10000, 1, 10000);
        int productLimit = Math.min(
                bounded(config.getAssociationTargetProductMax(), 500, 1, 500),
                Math.max(1, requestedUniqueProducts)
        );
        int queryBudget = Math.max(1, (requestRowLimit + queryRowLimit - 1) / queryRowLimit);
        int queries = 0;

        List<ImageSearchFactCandidate> result = new ArrayList<>();
        Set<Long> productIds = new LinkedHashSet<>();

        outer:
        for (int embeddingFrom = 0; embeddingFrom < embeddingIds.size(); embeddingFrom += embeddingBatchSize) {
            int embeddingTo = Math.min(embeddingIds.size(), embeddingFrom + embeddingBatchSize);
            List<Long> embeddingBatch = embeddingIds.subList(embeddingFrom, embeddingTo);
            for (int ownerFrom = 0; ownerFrom < ownerUserIds.size(); ownerFrom += ownerBatchSize) {
                int remainingRows = requestRowLimit - result.size();
                if (remainingRows <= 0) {
                    break outer;
                }
                if (queries >= queryBudget) {
                    break outer;
                }
                int ownerTo = Math.min(ownerUserIds.size(), ownerFrom + ownerBatchSize);
                queries++;
                List<ImageSearchFactCandidate> rows = mapper.selectByEmbeddingIds(
                        config.getAssociationTable(),
                        embeddingBatch,
                        ownerUserIds.subList(ownerFrom, ownerTo),
                        Math.min(queryRowLimit, remainingRows)
                );
                if (rows == null || rows.isEmpty()) {
                    continue;
                }
                int acceptedRows = Math.min(rows.size(), remainingRows);
                result.addAll(rows.subList(0, acceptedRows));
                for (ImageSearchFactCandidate row : rows.subList(0, acceptedRows)) {
                    if (row != null && row.getProductId() != null) {
                        productIds.add(row.getProductId());
                    }
                }
                if (productIds.size() >= productLimit) {
                    break outer;
                }
                if (result.size() >= requestRowLimit) {
                    break outer;
                }
            }
        }
        return result;
    }

    private List<ImageSearchFactCandidate> capByProducts(
            List<ImageSearchFactCandidate> rows,
            int requestedUniqueProducts
    ) {
        int productLimit = Math.min(
                bounded(config.getAssociationTargetProductMax(), 500, 1, 500),
                Math.max(1, requestedUniqueProducts)
        );
        List<ImageSearchFactCandidate> result = new ArrayList<>();
        Set<Long> productIds = new LinkedHashSet<>();
        if (rows == null) {
            return result;
        }
        for (ImageSearchFactCandidate row : rows) {
            result.add(row);
            if (row != null && row.getProductId() != null) {
                productIds.add(row.getProductId());
            }
            if (productIds.size() >= productLimit) {
                break;
            }
        }
        return result;
    }

    private boolean shouldShadowCompare() {
        int percent = bounded(config.getElasticsearchShadowSamplePercent(), 0, 0, 100);
        return percent > 0 && ThreadLocalRandom.current().nextInt(100) < percent;
    }

    private void compareShadow(
            List<ImageSearchFactCandidate> mysqlResult,
            List<Long> embeddingIds,
            List<Long> ownerUserIds,
            int requestedUniqueProducts
    ) {
        try {
            List<ImageSearchFactCandidate> esResult = capByProducts(
                    elasticsearchClient.searchAssociations(
                            embeddingIds,
                            ownerUserIds,
                            bounded(config.getAssociationRequestRowLimit(), 10000, 1, 10000)
                    ),
                    requestedUniqueProducts
            );
            Set<Long> mysqlProducts = productIds(mysqlResult);
            Set<Long> esProducts = productIds(esResult);
            if (!mysqlProducts.equals(esProducts)) {
                log.warn("ES shadow 对比不一致: mysqlProducts={}, esProducts={}", mysqlProducts, esProducts);
            }
        } catch (RuntimeException e) {
            log.warn("ES shadow 查询失败，MySQL 结果不受影响", e);
        }
    }

    private Set<Long> productIds(List<ImageSearchFactCandidate> rows) {
        Set<Long> result = new LinkedHashSet<>();
        if (rows != null) {
            for (ImageSearchFactCandidate row : rows) {
                if (row != null && row.getProductId() != null) {
                    result.add(row.getProductId());
                }
            }
        }
        return result;
    }

    private int bounded(Integer value, int fallback, int minimum, int maximum) {
        int resolved = value == null ? fallback : value;
        return Math.max(minimum, Math.min(maximum, resolved));
    }
}
