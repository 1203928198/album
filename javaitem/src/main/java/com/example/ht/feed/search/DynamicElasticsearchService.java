package com.example.ht.feed.search;

import com.example.ht.config.ElasticsearchRestClientFactory;
import com.example.ht.config.ImageSearchClientConfig;
import com.example.ht.feed.dto.UserDynamicDTO;
import com.example.ht.feed.entity.UserDynamic;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** ES 存储和游标查询服务。仅负责全部动态流，不与商品图片索引、店铺统计索引混用。 */
@Slf4j
@Service
public class DynamicElasticsearchService {

    private static final MediaType NDJSON = MediaType.parseMediaType("application/x-ndjson");
    private static final DateTimeFormatter ES_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final DynamicFeedSearchProperties properties;
    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate;
    private final String elasticsearchUrl;

    public DynamicElasticsearchService(DynamicFeedSearchProperties properties,
                                       ImageSearchClientConfig imageSearchClientConfig,
                                       ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.restTemplate = ElasticsearchRestClientFactory.create(imageSearchClientConfig);
        String configuredUrl = imageSearchClientConfig.getElasticsearchUrl();
        this.elasticsearchUrl = configuredUrl != null && configuredUrl.endsWith("/")
                ? configuredUrl.substring(0, configuredUrl.length() - 1) : configuredUrl;
    }

    public boolean isSyncEnabled() {
        return properties.isEsSyncEnabled();
    }

    public boolean isReadEnabled() {
        return properties.isEsReadEnabled();
    }

    public int maxPageSize() {
        return Math.max(1, Math.min(properties.getMaxPageSize(), 200));
    }

    public synchronized boolean ensureIndex() {
        try {
            exchange("HEAD", "/" + properties.getEsIndex(), null, MediaType.APPLICATION_JSON);
            return true;
        } catch (RuntimeException ignored) {
            // 索引不存在，下面幂等创建
        }
        try {
            exchangeRaw("PUT", "/" + properties.getEsIndex(), mappingJson(), MediaType.APPLICATION_JSON);
            log.info("动态 ES 索引已创建: {}", properties.getEsIndex());
            return true;
        } catch (RuntimeException e) {
            log.warn("动态 ES 索引创建失败: {}", e.getMessage());
            return false;
        }
    }

    public boolean upsert(UserDynamic dynamic) {
        if (dynamic == null || dynamic.getId() == null) {
            return true;
        }
        if (!ensureIndex()) {
            return false;
        }
        try {
            exchangeRaw("PUT", "/" + properties.getEsIndex() + "/_doc/" + dynamic.getId(),
                    objectMapper.writeValueAsString(toDocument(dynamic)), MediaType.APPLICATION_JSON);
            return true;
        } catch (Exception e) {
            log.warn("动态写入 ES 失败，dynamicId={}", dynamic.getId(), e);
            return false;
        }
    }

    public boolean delete(Long dynamicId) {
        if (dynamicId == null) {
            return true;
        }
        if (!ensureIndex()) {
            return false;
        }
        try {
            exchangeRaw("DELETE", "/" + properties.getEsIndex() + "/_doc/" + dynamicId,
                    null, MediaType.APPLICATION_JSON);
            return true;
        } catch (Exception e) {
            // ES 404 也代表目标状态已经达成
            if (e.getMessage() != null && e.getMessage().contains("404")) {
                return true;
            }
            log.warn("动态从 ES 删除失败，dynamicId={}", dynamicId, e);
            return false;
        }
    }

    /** 使用 bulk API 灌入全量数据，避免 1000 万条数据逐条 HTTP 往返。 */
    public boolean bulkUpsert(List<UserDynamic> dynamics) {
        if (dynamics == null || dynamics.isEmpty()) {
            return true;
        }
        if (!ensureIndex()) {
            return false;
        }
        StringBuilder body = new StringBuilder(dynamics.size() * 320);
        try {
            for (UserDynamic dynamic : dynamics) {
                if (dynamic == null || dynamic.getId() == null) {
                    continue;
                }
                Map<String, Object> action = new LinkedHashMap<>();
                Map<String, Object> index = new LinkedHashMap<>();
                index.put("_index", properties.getEsIndex());
                index.put("_id", String.valueOf(dynamic.getId()));
                action.put("index", index);
                body.append(objectMapper.writeValueAsString(action)).append('\n');
                body.append(objectMapper.writeValueAsString(toDocument(dynamic))).append('\n');
            }
            JsonNode response = exchange("POST", "/_bulk?refresh=false", body.toString(), NDJSON);
            if (response.path("errors").asBoolean(false)) {
                log.error("动态 ES bulk 灌入存在失败项: {}", response);
                return false;
            }
            return true;
        } catch (Exception e) {
            log.warn("动态 ES bulk 灌入失败，batchSize={}", dynamics.size(), e);
            return false;
        }
    }

    public void refresh() {
        try {
            exchange("POST", "/" + properties.getEsIndex() + "/_refresh", null, MediaType.APPLICATION_JSON);
        } catch (Exception e) {
            log.warn("动态 ES refresh 失败", e);
        }
    }

    public SearchPage search(String sortBy, String sortOrder, int requestedSize, String cursor) {
        int size = Math.max(1, Math.min(requestedSize, maxPageSize()));
        if (!ensureIndex()) {
            throw new IllegalStateException("动态 ES 索引不可用");
        }
        boolean hot = "hot".equalsIgnoreCase(sortBy);
        boolean ascending = "asc".equalsIgnoreCase(sortOrder);
        List<Map<String, Object>> sorts = new ArrayList<>();
        if (hot) {
            sorts.add(sort("like_count", ascending ? "asc" : "desc"));
        }
        sorts.add(sort("create_time", ascending ? "asc" : "desc"));
        sorts.add(sort("id", ascending ? "asc" : "desc"));

        Map<String, Object> query = new LinkedHashMap<>();
        query.put("size", size + 1);
        query.put("track_total_hits", false);
        query.put("_source", sourceFields());
        query.put("sort", sorts);
        if (cursor != null && !cursor.trim().isEmpty()) {
            try {
                query.put("search_after", decodeCursor(cursor, hot));
            } catch (Exception e) {
                throw new IllegalArgumentException("动态分页游标无效", e);
            }
        }

        try {
            JsonNode response = exchange("POST", "/" + properties.getEsIndex() + "/_search",
                    objectMapper.writeValueAsString(query), MediaType.APPLICATION_JSON);
            List<JsonNode> hits = new ArrayList<>();
            JsonNode hitNodes = response.path("hits").path("hits");
            if (hitNodes.isArray()) {
                hitNodes.forEach(hits::add);
            }
            boolean hasMore = hits.size() > size;
            if (hasMore) {
                hits = new ArrayList<>(hits.subList(0, size));
            }
            List<UserDynamicDTO> records = new ArrayList<>(hits.size());
            for (JsonNode hit : hits) {
                records.add(toDto(hit));
            }
            String nextToken = null;
            Long nextId = null;
            if (hasMore && !hits.isEmpty()) {
                JsonNode last = hits.get(hits.size() - 1);
                nextToken = encodeCursor(last.path("sort"));
                nextId = last.path("_source").path("id").asLong(0L);
            }
            return new SearchPage(records, nextToken, nextId);
        } catch (Exception e) {
            throw new IllegalStateException("动态 ES 查询失败", e);
        }
    }

    private Map<String, Object> toDocument(UserDynamic dynamic) {
        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("id", dynamic.getId());
        doc.put("user_id", dynamic.getUserId());
        doc.put("dynamic_type", dynamic.getDynamicType());
        doc.put("content", dynamic.getContent());
        doc.put("images", dynamic.getImages());
        doc.put("product_id", dynamic.getProductId());
        doc.put("like_count", safeInt(dynamic.getLikeCount()));
        doc.put("comment_count", safeInt(dynamic.getCommentCount()));
        doc.put("share_count", safeInt(dynamic.getShareCount()));
        doc.put("create_time", dynamic.getCreateTime() == null ? null : dynamic.getCreateTime().format(ES_TIME));
        return doc;
    }

    private UserDynamicDTO toDto(JsonNode hit) {
        JsonNode source = hit.path("_source");
        UserDynamicDTO dto = new UserDynamicDTO();
        dto.setId(longValue(source, "id", hit.path("_id").asLong()));
        dto.setUserId(longValue(source, "user_id", 0L));
        dto.setDynamicType(intValue(source, "dynamic_type"));
        dto.setContent(textValue(source, "content"));
        dto.setProductId(longValue(source, "product_id", null));
        dto.setLikeCount(intValue(source, "like_count"));
        dto.setCommentCount(intValue(source, "comment_count"));
        dto.setShareCount(intValue(source, "share_count"));
        dto.setImages(parseImages(textValue(source, "images")));
        dto.setCreateTime(parseTime(textValue(source, "create_time")));
        dto.setIsLiked(false);
        dto.setIsCollected(false);
        return dto;
    }

    private List<String> parseImages(String images) {
        if (images == null || images.trim().isEmpty()) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(images, new TypeReference<List<String>>() { });
        } catch (Exception e) {
            log.debug("动态图片 JSON 解析失败", e);
            return Collections.emptyList();
        }
    }

    private LocalDateTime parseTime(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value, DateTimeFormatter.ISO_DATE_TIME);
        } catch (Exception ignored) {
            try {
                return OffsetDateTime.parse(value, DateTimeFormatter.ISO_DATE_TIME).toLocalDateTime();
            } catch (Exception ignoredAgain) {
                return null;
            }
        }
    }

    private Map<String, Object> sort(String field, String order) {
        Map<String, Object> spec = new HashMap<>();
        spec.put("order", order);
        if ("create_time".equals(field)) {
            spec.put("format", "strict_date_optional_time");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put(field, spec);
        return result;
    }

    private List<String> sourceFields() {
        List<String> fields = new ArrayList<>();
        Collections.addAll(fields, "id", "user_id", "dynamic_type", "content", "images", "product_id",
                "like_count", "comment_count", "share_count", "create_time");
        return fields;
    }

    String encodeCursor(JsonNode sortNode) throws JsonProcessingException {
        byte[] json = objectMapper.writeValueAsBytes(sortNode);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(json);
    }

    List<Object> decodeCursor(String cursor, boolean hot) throws Exception {
        byte[] decoded = Base64.getUrlDecoder().decode(cursor);
        List<Object> values = objectMapper.readValue(new String(decoded, StandardCharsets.UTF_8),
                new TypeReference<List<Object>>() { });
        int expected = hot ? 3 : 2;
        if (values.size() != expected) {
            throw new IllegalArgumentException("动态分页游标已失效");
        }
        return values;
    }

    private JsonNode exchange(String method, String path, Object body, MediaType mediaType) {
        try {
            String payload = body == null ? null : (body instanceof String ? (String) body : objectMapper.writeValueAsString(body));
            return exchangeRaw(method, path, payload, mediaType);
        } catch (Exception e) {
            throw new IllegalStateException("ES request serialize failed: " + method + " " + path, e);
        }
    }

    private JsonNode exchangeRaw(String method, String path, String payload, MediaType mediaType) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(mediaType);
        HttpEntity<String> entity = new HttpEntity<>(payload, headers);
        ResponseEntity<String> response = restTemplate.exchange(baseUrl() + path, HttpMethod.valueOf(method), entity, String.class);
        String value = response.getBody();
        try {
            return value == null || value.isEmpty() ? objectMapper.createObjectNode() : objectMapper.readTree(value);
        } catch (Exception e) {
            throw new IllegalStateException("ES response parse failed", e);
        }
    }

    private String mappingJson() {
        int shards = Math.max(1, Math.min(properties.getIndexShards(), 20));
        int replicas = Math.max(0, Math.min(properties.getIndexReplicas(), 3));
        return "{\"settings\":{\"number_of_shards\":" + shards
                + ",\"number_of_replicas\":" + replicas + ",\"refresh_interval\":\"1s\"},"
                + "\"mappings\":{\"dynamic\":\"strict\",\"properties\":{"
                + "\"id\":{\"type\":\"long\"},\"user_id\":{\"type\":\"long\"},"
                + "\"dynamic_type\":{\"type\":\"integer\"},"
                + "\"content\":{\"type\":\"text\",\"index\":false},"
                + "\"images\":{\"type\":\"keyword\",\"index\":false},"
                + "\"product_id\":{\"type\":\"long\"},\"like_count\":{\"type\":\"integer\"},"
                + "\"comment_count\":{\"type\":\"integer\"},\"share_count\":{\"type\":\"integer\"},"
                + "\"create_time\":{\"type\":\"date\",\"format\":\"strict_date_optional_time||yyyy-MM-dd'T'HH:mm:ss||epoch_millis\"}"
                + "}}}";
    }

    private String baseUrl() {
        return elasticsearchUrl;
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    private Long longValue(JsonNode node, String field, Long defaultValue) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? defaultValue : value.asLong();
    }

    private int intValue(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? 0 : value.asInt();
    }

    private String textValue(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }

    @Data
    public static class SearchPage {
        private final List<UserDynamicDTO> records;
        private final String nextPageToken;
        private final Long nextCursor;

        public SearchPage(List<UserDynamicDTO> records, String nextPageToken, Long nextCursor) {
            this.records = records;
            this.nextPageToken = nextPageToken;
            this.nextCursor = nextCursor;
        }
    }
}
