package com.example.ht.storage.service;

import com.example.ht.product.document.ProductDocument;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.elasticsearch.index.query.QueryBuilders;
import org.elasticsearch.search.aggregations.AggregationBuilders;
import org.elasticsearch.search.aggregations.Aggregations;
import org.elasticsearch.search.aggregations.bucket.filter.Filter;
import org.elasticsearch.search.aggregations.metrics.Sum;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.elasticsearch.core.AggregationsContainer;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.data.elasticsearch.core.query.FetchSourceFilter;
import org.springframework.data.elasticsearch.core.query.NativeSearchQuery;
import org.springframework.data.elasticsearch.core.query.NativeSearchQueryBuilder;
import org.springframework.stereotype.Service;

/**
 * 云空间概览的 ES 统计。
 *
 * 数据来源为商品索引 products 上冗余的 imageBytes / videoBytes / textBytes /
 * imageCount / videoCount（由 ProductEsServiceImpl 写入文档时按 sys_doc 汇总）。
 *
 * 口径：只统计被商品引用的文件，孤立文件不计；同一文件被多个商品引用会重复计入。
 * 存量商品需重跑全量同步补齐字段，否则聚合为 0。
 *
 * 可用性：exists(imageBytes) 覆盖率 100% 才可采信（见 {@link StorageBytesStats#isComplete()}），
 * 否则调用方回退 MySQL。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StorageEsStatsService {

    private final ElasticsearchOperations elasticsearchOperations;

    /**
     * 汇总某用户的云空间占用（图片 / 视频 / 文案）。
     *
     * ES 连接异常时直接抛异常（不做 MySQL 降级）；数据是否可采信看
     * {@link StorageBytesStats#isComplete()}。
     */
    public StorageBytesStats sumUserStorage(Long userId) {
        NativeSearchQuery query = new NativeSearchQueryBuilder()
                .withQuery(QueryBuilders.boolQuery()
                        .filter(QueryBuilders.termQuery("createUserId", userId))
                        .filter(QueryBuilders.termQuery("deleted", 0)))
                .addAggregation(AggregationBuilders.sum("imageBytes").field("imageBytes"))
                .addAggregation(AggregationBuilders.sum("videoBytes").field("videoBytes"))
                .addAggregation(AggregationBuilders.sum("textBytes").field("textBytes"))
                .addAggregation(AggregationBuilders.sum("imageCount").field("imageCount"))
                .addAggregation(AggregationBuilders.sum("videoCount").field("videoCount"))
                // 回填覆盖率：命中 exists(imageBytes) 的文档数
                .addAggregation(AggregationBuilders.filter("filled",
                        QueryBuilders.existsQuery("imageBytes")))
                .withTrackTotalHits(true)
                .withSourceFilter(new FetchSourceFilter(new String[]{"id"}, null))
                .withPageable(PageRequest.of(0, 1))
                .build();

        SearchHits<ProductDocument> hits;
        try {
            hits = elasticsearchOperations.search(query, ProductDocument.class);
        } catch (Exception e) {
            log.error("云空间概览 ES 聚合失败: userId={}", userId, e);
            throw new IllegalStateException("云空间统计查询失败", e);
        }

        Aggregations aggregations = extractAggregations(hits);
        StorageBytesStats stats = StorageBytesStats.builder()
                .imageBytes(sum(aggregations, "imageBytes"))
                .videoBytes(sum(aggregations, "videoBytes"))
                .textBytes(sum(aggregations, "textBytes"))
                .imageCount((int) sum(aggregations, "imageCount"))
                .videoCount((int) sum(aggregations, "videoCount"))
                .productCount(hits != null ? Math.max(0L, hits.getTotalHits()) : 0L)
                .filledProductCount(filterCount(aggregations, "filled"))
                .build();
        log.debug("云空间概览 ES 聚合结果: userId={}, {}", userId, stats);
        return stats;
    }

    private Aggregations extractAggregations(SearchHits<ProductDocument> hits) {
        if (hits == null) {
            return null;
        }
        AggregationsContainer<?> container = hits.getAggregations();
        if (container == null) {
            return null;
        }
        Object value = container.aggregations();
        return value instanceof Aggregations ? (Aggregations) value : null;
    }

    private long sum(Aggregations aggregations, String name) {
        if (aggregations == null) {
            return 0L;
        }
        Sum sum = aggregations.get(name);
        return sum == null ? 0L : Math.round(sum.getValue());
    }

    private long filterCount(Aggregations aggregations, String name) {
        if (aggregations == null) {
            return 0L;
        }
        Filter filter = aggregations.get(name);
        return filter == null ? 0L : filter.getDocCount();
    }

    /**
     * 用户云空间占用聚合结果。
     */
    @Data
    @Builder
    public static class StorageBytesStats {
        /** 图片占用字节数 */
        private long imageBytes;
        /** 视频占用字节数 */
        private long videoBytes;
        /** 文案占用字节数（商品名称 + 描述，UTF-8） */
        private long textBytes;
        /** 图片张数 */
        private int imageCount;
        /** 视频个数 */
        private int videoCount;
        /** 参与统计的商品数（已删除商品不计） */
        private long productCount;
        /** 已回填 imageBytes 字段的商品数 */
        private long filledProductCount;

        /** 已用总空间 = 图片 + 视频 + 文案 */
        public long totalBytes() {
            return imageBytes + videoBytes + textBytes;
        }

        /**
         * ES 数据是否完整可用（全部商品文档都已回填新字段）。
         *
         * 没有商品时也返回 false：交由 MySQL 计算（结果同样是 0，但口径一致）。
         */
        public boolean isComplete() {
            return productCount > 0 && filledProductCount >= productCount;
        }
    }
}
