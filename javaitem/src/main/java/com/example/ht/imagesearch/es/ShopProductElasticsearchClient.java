package com.example.ht.imagesearch.es;

import com.example.ht.config.ImageSearchClientConfig;
import com.example.ht.product.entity.Product;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Read-only adapter for the product team's shop_product index. */
@Service
@RequiredArgsConstructor
public class ShopProductElasticsearchClient {

    private static final DateTimeFormatter MYSQL_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final List<String> SOURCE_FIELDS = Arrays.asList(
            "id", "product_id", "productId",
            "name", "description",
            "image_list", "imageList", "image_doc_ids", "imageDocIds",
            "viewer", "category_list", "categoryList", "barcode", "product_code", "productCode",
            "fixed_price", "fixedPrice", "price", "price_num", "priceNum", "price_type", "priceType",
            "price_users", "priceUsers",
            "price1", "price1_num", "price1Num", "price1_type", "price1Type", "price1_users", "price1Users",
            "price2", "price2_num", "price2Num", "price2_type", "price2Type", "price2_users", "price2Users",
            "price3", "price3_num", "price3Num", "price3_type", "price3Type", "price3_users", "price3Users",
            "price4", "price4_num", "price4Num", "price4_type", "price4Type", "price4_users", "price4Users",
            "price_range_type", "priceRangeType", "price_rule", "priceRule",
            "inventory", "main_image", "mainImage", "main_image_doc_id", "mainImageDocId",
            "spec_detail_list", "specDetailList", "status",
            "create_user_id", "createUserId", "seller_id", "sellerId",
            "create_time", "createTime", "update_time", "updateTime", "deleted"
    );
    private static final List<String> FILTER_SOURCE_FIELDS = Arrays.asList(
            "id", "product_id", "productId",
            "status", "deleted",
            "create_user_id", "createUserId", "seller_id", "sellerId",
            "category_list", "categoryList",
            "price", "price_num", "priceNum", "inventory",
            // 2026-10 新增：图搜过滤阶段真正依赖的"命中依据"字段。
            // 原因：ProductServiceImpl#filterImageSearchProducts 在内存里做关键词与来源过滤，
            // 而原投影只取了 id/status/价格/库存/category_list —— name、description、barcode、
            // product_code、source_list 都取不回来（永远为 null）。一旦 image-search.product-store
            // 切到 es，带关键词的图搜会被过滤成空结果（来源筛选其实已有同样隐患），
            // 且不报任何错、极难排查。这里把过滤依赖的字段补齐。
            "name",
            "description",
            "barcode",
            "product_code", "productCode",
            "source_list", "sourceList"
    );

    private final ImageSearchClientConfig config;
    private final ImageSearchElasticsearchClient elasticsearchClient;
    private final ObjectMapper objectMapper;
    private volatile long cachedProductCount = -1L;
    private volatile long productCountExpiresAt = 0L;

    public long countAllProductsCached() {
        long now = System.currentTimeMillis();
        if (cachedProductCount >= 0 && now < productCountExpiresAt) {
            return cachedProductCount;
        }
        synchronized (this) {
            now = System.currentTimeMillis();
            if (cachedProductCount >= 0 && now < productCountExpiresAt) {
                return cachedProductCount;
            }
            Map<String, Object> request = new LinkedHashMap<>();
            request.put("size", 0);
            request.put("track_total_hits", true);
            request.put("query", Collections.singletonMap("match_all", Collections.emptyMap()));
            JsonNode response = elasticsearchClient.searchIndex(config.getElasticsearchProductAlias(), request);
            JsonNode total = response.path("hits").path("total");
            long value = total.isObject() ? total.path("value").asLong(0L) : total.asLong(0L);
            int ttlSeconds = config.getElasticsearchProductCountCacheSeconds() == null
                    ? 60
                    : Math.max(10, Math.min(3600, config.getElasticsearchProductCountCacheSeconds()));
            cachedProductCount = value;
            productCountExpiresAt = now + ttlSeconds * 1000L;
            return value;
        }
    }

    public List<Product> findByIds(List<Long> productIds) {
        return findByIds(productIds, SOURCE_FIELDS);
    }

    /**
     * Reads only fields required to filter and paginate candidates. Full image
     * lists and descriptions are fetched later for the current result page.
     */
    public List<Product> findFilterProjectionByIds(List<Long> productIds) {
        return findByIds(productIds, FILTER_SOURCE_FIELDS);
    }

    private List<Product> findByIds(List<Long> productIds, List<String> sourceFields) {
        if (productIds == null || productIds.isEmpty()) {
            return new ArrayList<>();
        }
        Set<Long> ids = new LinkedHashSet<>();
        for (Long productId : productIds) {
            if (productId != null) {
                ids.add(productId);
            }
            if (ids.size() >= 1000) {
                break;
            }
        }
        if (ids.isEmpty()) {
            return new ArrayList<>();
        }

        List<Object> idQueries = new ArrayList<>();
        for (String idField : Arrays.asList("id", "product_id", "productId")) {
            idQueries.add(Collections.singletonMap("terms", Collections.singletonMap(idField, ids)));
        }
        Map<String, Object> bool = new LinkedHashMap<>();
        bool.put("should", idQueries);
        bool.put("minimum_should_match", 1);

        Map<String, Object> request = new LinkedHashMap<>();
        request.put("size", ids.size());
        request.put("track_total_hits", false);
        request.put("_source", sourceFields);
        request.put("query", Collections.singletonMap("bool", bool));

        JsonNode response = elasticsearchClient.searchIndex(config.getElasticsearchProductAlias(), request);
        List<Product> result = new ArrayList<>();
        for (JsonNode hit : response.path("hits").path("hits")) {
            JsonNode source = hit.path("_source");
            if (!source.isObject()) {
                continue;
            }
            Product product = toProduct(source);
            if (product.getId() != null && ids.contains(product.getId())) {
                result.add(product);
            }
        }
        return result;
    }

    Product toProduct(JsonNode source) {
        Product product = new Product();
        product.setId(longValue(source, "id", "product_id", "productId"));
        product.setName(textValue(source, "name"));
        product.setDescription(textValue(source, "description"));
        product.setImageList(jsonTextValue(source, "image_list", "imageList"));
        product.setImageDocIds(jsonTextValue(source, "image_doc_ids", "imageDocIds"));
        product.setViewer(jsonTextValue(source, "viewer"));
        product.setCategoryList(jsonTextValue(source, "category_list", "categoryList"));
        product.setBarcode(textValue(source, "barcode"));
        product.setProductCode(textValue(source, "product_code", "productCode"));
        product.setFixedPrice(decimalValue(source, "fixed_price", "fixedPrice"));
        product.setPrice(textValue(source, "price"));
        product.setPriceNum(decimalValue(source, "price_num", "priceNum"));
        product.setPriceType(intValue(source, "price_type", "priceType"));
        product.setPriceUsers(jsonTextValue(source, "price_users", "priceUsers"));
        product.setPrice1(textValue(source, "price1"));
        product.setPrice1Num(decimalValue(source, "price1_num", "price1Num"));
        product.setPrice1Type(intValue(source, "price1_type", "price1Type"));
        product.setPrice1Users(jsonTextValue(source, "price1_users", "price1Users"));
        product.setPrice2(textValue(source, "price2"));
        product.setPrice2Num(decimalValue(source, "price2_num", "price2Num"));
        product.setPrice2Type(intValue(source, "price2_type", "price2Type"));
        product.setPrice2Users(jsonTextValue(source, "price2_users", "price2Users"));
        product.setPrice3(textValue(source, "price3"));
        product.setPrice3Num(decimalValue(source, "price3_num", "price3Num"));
        product.setPrice3Type(intValue(source, "price3_type", "price3Type"));
        product.setPrice3Users(jsonTextValue(source, "price3_users", "price3Users"));
        product.setPrice4(textValue(source, "price4"));
        product.setPrice4Num(decimalValue(source, "price4_num", "price4Num"));
        product.setPrice4Type(intValue(source, "price4_type", "price4Type"));
        product.setPrice4Users(jsonTextValue(source, "price4_users", "price4Users"));
        product.setPriceRangeType(textValue(source, "price_range_type", "priceRangeType"));
        product.setPriceRule(textValue(source, "price_rule", "priceRule"));
        product.setInventory(intValue(source, "inventory"));
        product.setMainImage(textValue(source, "main_image", "mainImage"));
        product.setMainImageDocId(longValue(source, "main_image_doc_id", "mainImageDocId"));
        product.setSpecDetailList(jsonTextValue(source, "spec_detail_list", "specDetailList"));
        product.setStatus(intValue(source, "status"));
        product.setCreateUserId(longValue(source, "create_user_id", "createUserId", "seller_id", "sellerId"));
        product.setCreateTime(dateTimeValue(source, "create_time", "createTime"));
        product.setUpdateTime(dateTimeValue(source, "update_time", "updateTime"));
        product.setDeleted(intValue(source, "deleted"));
        return product;
    }

    private JsonNode first(JsonNode source, String... names) {
        for (String name : names) {
            JsonNode value = source.get(name);
            if (value != null && !value.isNull()) {
                return value;
            }
        }
        return null;
    }

    private String textValue(JsonNode source, String... names) {
        JsonNode value = first(source, names);
        return value == null ? null : value.asText();
    }

    private String jsonTextValue(JsonNode source, String... names) {
        JsonNode value = first(source, names);
        if (value == null) {
            return null;
        }
        if (value.isTextual()) {
            return value.asText();
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("serialize shop_product field failed", e);
        }
    }

    private Long longValue(JsonNode source, String... names) {
        JsonNode value = first(source, names);
        if (value == null || !value.canConvertToLong()) {
            return value == null || !value.isTextual() ? null : parseLong(value.asText());
        }
        return value.asLong();
    }

    private Long parseLong(String value) {
        try {
            return Long.valueOf(value);
        } catch (Exception ignored) {
            return null;
        }
    }

    private Integer intValue(JsonNode source, String... names) {
        JsonNode value = first(source, names);
        if (value == null) {
            return null;
        }
        if (value.canConvertToInt()) {
            return value.asInt();
        }
        try {
            return Integer.valueOf(value.asText());
        } catch (Exception ignored) {
            return null;
        }
    }

    private BigDecimal decimalValue(JsonNode source, String... names) {
        JsonNode value = first(source, names);
        if (value == null) {
            return null;
        }
        try {
            return new BigDecimal(value.asText());
        } catch (Exception ignored) {
            return null;
        }
    }

    private LocalDateTime dateTimeValue(JsonNode source, String... names) {
        String value = textValue(source, names);
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String normalized = value.trim();
        try {
            return LocalDateTime.parse(normalized, DateTimeFormatter.ISO_DATE_TIME);
        } catch (Exception ignored) {
            try {
                return LocalDateTime.parse(normalized, MYSQL_TIME);
            } catch (Exception ignoredAgain) {
                return null;
            }
        }
    }
}
