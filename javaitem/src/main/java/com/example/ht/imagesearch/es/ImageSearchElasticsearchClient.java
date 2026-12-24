package com.example.ht.imagesearch.es;

import com.example.ht.config.ElasticsearchRestClientFactory;
import com.example.ht.config.ImageSearchClientConfig;
import com.example.ht.product.search.ImageSearchFactCandidate;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Minimal REST client so the Java 8 service does not depend on an ES client version. */
@Service
public class ImageSearchElasticsearchClient {

    private final ImageSearchClientConfig config;
    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate;

    public ImageSearchElasticsearchClient(ImageSearchClientConfig config, ObjectMapper objectMapper) {
        this.config = config;
        this.objectMapper = objectMapper;
        this.restTemplate = ElasticsearchRestClientFactory.create(config);
    }

    public boolean isHealthy() {
        try {
            JsonNode response = exchange("GET", "/_cluster/health", null, MediaType.APPLICATION_JSON);
            String status = response.path("status").asText();
            return "green".equals(status) || "yellow".equals(status);
        } catch (RuntimeException e) {
            return false;
        }
    }

    public synchronized void ensureAssociationIndex() {
        String alias = alias();
        try {
            // Works whether the customer exposes search_stat as a direct index or as an alias.
            exchange("HEAD", "/" + alias, null, MediaType.APPLICATION_JSON);
            return;
        } catch (RuntimeException ignored) {
            // The alias is created below. A concurrent creator is harmless.
        }
        String index = alias + "-v1";
        Map<String, Object> body = new LinkedHashMap<>();
        Map<String, Object> settings = new LinkedHashMap<>();
        settings.put("number_of_shards", 1);
        settings.put("number_of_replicas", 0);
        settings.put("refresh_interval", "5s");
        body.put("settings", settings);
        Map<String, Object> properties = new LinkedHashMap<>();
        for (String field : new String[]{"embedding_id", "index_id", "product_id", "owner_user_id", "doc_id"}) {
            properties.put(field, Collections.singletonMap("type", "long"));
        }
        for (String field : new String[]{"role", "source_type", "is_video", "doc_deleted", "embedding_status", "sync_status"}) {
            properties.put(field, Collections.singletonMap("type", "integer"));
        }
        for (String field : new String[]{"ext", "content_sha256", "qdrant_point_id", "error_type", "mime_type", "local_key", "cos_key", "oss_key"}) {
            properties.put(field, Collections.singletonMap("type", "keyword"));
        }
        properties.put("error_message", Collections.singletonMap("type", "text"));
        properties.put("original_name", Collections.singletonMap("type", "text"));
        for (String field : new String[]{"index_update_time", "doc_update_time", "sync_time", "last_attempt_time", "create_time", "update_time"}) {
            properties.put(field, Collections.singletonMap("type", "date"));
        }
        body.put("mappings", Collections.singletonMap("properties", properties));
        try {
            exchange("PUT", "/" + index, body, MediaType.APPLICATION_JSON);
        } catch (RuntimeException ignored) {
            // The backing index may already exist after a previous partial deployment.
        }
        Map<String, Object> aliasAction = new LinkedHashMap<>();
        aliasAction.put("index", index);
        aliasAction.put("alias", alias);
        Map<String, Object> aliases = Collections.singletonMap(
                "actions",
                Collections.singletonList(Collections.singletonMap("add", aliasAction))
        );
        try {
            exchange("POST", "/_aliases", aliases, MediaType.APPLICATION_JSON);
        } catch (RuntimeException e) {
            // Re-check to distinguish a concurrent success from a real failure.
            exchange("HEAD", "/_alias/" + alias, null, MediaType.APPLICATION_JSON);
        }
    }

    public List<ImageSearchFactCandidate> searchAssociations(
            List<Long> embeddingIds,
            List<Long> ownerUserIds,
            int rowLimit
    ) {
        if (embeddingIds == null || embeddingIds.isEmpty() || ownerUserIds == null || ownerUserIds.isEmpty()) {
            return new ArrayList<>();
        }
        Map<String, Object> bool = new LinkedHashMap<>();
        List<Object> filters = new ArrayList<>();
        List<Long> validEmbeddingIds = new ArrayList<>();
        Map<Long, Integer> embeddingRanks = new LinkedHashMap<>();
        for (Long embeddingId : embeddingIds) {
            if (embeddingId != null && !embeddingRanks.containsKey(embeddingId)) {
                embeddingRanks.put(embeddingId, embeddingRanks.size());
                validEmbeddingIds.add(embeddingId);
            }
        }
        if (validEmbeddingIds.isEmpty()) {
            return new ArrayList<>();
        }
        filters.add(Collections.singletonMap("terms", Collections.singletonMap("embedding_id", validEmbeddingIds)));
        filters.add(Collections.singletonMap("terms", Collections.singletonMap("owner_user_id", ownerUserIds)));
        filters.add(term("doc_deleted", 0));
        filters.add(term("sync_status", 1));
        bool.put("filter", filters);

        Map<String, Object> request = new LinkedHashMap<>();
        request.put("size", Math.max(1, Math.min(10000, rowLimit)));
        request.put("track_total_hits", false);
        request.put("_source", java.util.Arrays.asList(
                "embedding_id",
                "index_id",
                "product_id",
                "owner_user_id",
                "doc_id",
                "role",
                "doc_deleted",
                "sync_status"
        ));
        request.put("query", Collections.singletonMap("bool", bool));
        List<Object> sort = new ArrayList<>();
        sort.add(Collections.singletonMap("product_id", "asc"));
        sort.add(Collections.singletonMap("index_id", "asc"));
        request.put("sort", sort);

        JsonNode response = exchange("POST", "/" + alias() + "/_search", request, MediaType.APPLICATION_JSON);
        List<ImageSearchFactCandidate> result = new ArrayList<>();
        for (JsonNode hit : response.path("hits").path("hits")) {
            JsonNode source = hit.path("_source");
            ImageSearchFactCandidate row = new ImageSearchFactCandidate();
            row.setEmbeddingId(longOrNull(source, "embedding_id"));
            row.setIndexId(longOrNull(source, "index_id"));
            row.setProductId(longOrNull(source, "product_id"));
            row.setOwnerUserId(longOrNull(source, "owner_user_id"));
            row.setDocId(longOrNull(source, "doc_id"));
            row.setRole(intOrNull(source, "role"));
            row.setDocDeleted(intOrNull(source, "doc_deleted"));
            row.setSyncStatus(intOrNull(source, "sync_status"));
            result.add(row);
        }
        result.sort((left, right) -> {
            int leftRank = embeddingRanks.getOrDefault(left.getEmbeddingId(), Integer.MAX_VALUE);
            int rightRank = embeddingRanks.getOrDefault(right.getEmbeddingId(), Integer.MAX_VALUE);
            int byRank = Integer.compare(leftRank, rightRank);
            if (byRank != 0) {
                return byRank;
            }
            int byProduct = compareNullableLong(left.getProductId(), right.getProductId());
            return byProduct != 0 ? byProduct : compareNullableLong(left.getIndexId(), right.getIndexId());
        });
        return result;
    }

    private int compareNullableLong(Long left, Long right) {
        if (left == right) {
            return 0;
        }
        if (left == null) {
            return 1;
        }
        if (right == null) {
            return -1;
        }
        return left.compareTo(right);
    }

    public void bulkUpsert(List<ProjectionDocument> documents) {
        if (documents == null || documents.isEmpty()) {
            return;
        }
        StringBuilder ndjson = new StringBuilder();
        for (ProjectionDocument document : documents) {
            try {
                Map<String, Object> metadata = new LinkedHashMap<>();
                metadata.put("_index", alias());
                metadata.put("_id", String.valueOf(document.getIndexId()));
                ndjson.append(objectMapper.writeValueAsString(Collections.singletonMap(
                        "index",
                        metadata
                ))).append('\n');
                ndjson.append(objectMapper.writeValueAsString(document.asMap())).append('\n');
            } catch (Exception e) {
                throw new IllegalStateException("serialize ES bulk document failed", e);
            }
        }
        validateBulk(exchangeRaw("POST", "/_bulk", ndjson.toString(), MediaType.parseMediaType("application/x-ndjson")));
    }

    public void bulkDelete(List<Long> indexIds) {
        if (indexIds == null || indexIds.isEmpty()) {
            return;
        }
        StringBuilder ndjson = new StringBuilder();
        for (Long indexId : indexIds) {
            if (indexId == null) {
                continue;
            }
            try {
                Map<String, Object> metadata = new LinkedHashMap<>();
                metadata.put("_index", alias());
                metadata.put("_id", String.valueOf(indexId));
                ndjson.append(objectMapper.writeValueAsString(
                        Collections.singletonMap("delete", metadata)
                )).append('\n');
            } catch (Exception e) {
                throw new IllegalStateException("serialize ES bulk delete failed", e);
            }
        }
        if (ndjson.length() > 0) {
            validateBulk(exchangeRaw("POST", "/_bulk", ndjson.toString(), MediaType.parseMediaType("application/x-ndjson")));
        }
    }

    private void validateBulk(JsonNode response) {
        if (response.path("errors").asBoolean(false)) {
            throw new IllegalStateException("ES bulk request contains failed items: " + response.path("items"));
        }
    }

    private Map<String, Object> term(String field, Object value) {
        return Collections.singletonMap("term", Collections.singletonMap(field, value));
    }

    private JsonNode exchange(String method, String path, Object body, MediaType mediaType) {
        try {
            String payload = body == null ? null : objectMapper.writeValueAsString(body);
            return exchangeRaw(method, path, payload, mediaType);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("serialize ES request failed", e);
        }
    }

    private JsonNode exchangeRaw(String method, String path, String payload, MediaType mediaType) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(mediaType);
            String username = trimToNull(config.getElasticsearchUsername());
            if (username != null) {
                headers.setBasicAuth(username, config.getElasticsearchPassword(), StandardCharsets.UTF_8);
            }
            HttpEntity<String> entity = new HttpEntity<>(payload, headers);
            ResponseEntity<String> response = restTemplate.exchange(
                    baseUrl() + path,
                    HttpMethod.valueOf(method),
                    entity,
                    String.class
            );
            String value = response.getBody();
            return value == null || value.isEmpty() ? objectMapper.createObjectNode() : objectMapper.readTree(value);
        } catch (Exception e) {
            throw new IllegalStateException("ES request failed: " + method + " " + path, e);
        }
    }

    private String baseUrl() {
        String value = config.getElasticsearchUrl();
        return value != null && value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }

    /** Execute a read-only search against another explicitly configured index/alias. */
    JsonNode searchIndex(String indexOrAlias, Map<String, Object> request) {
        return exchange(
                "POST",
                "/" + requireAlias(indexOrAlias) + "/_search",
                request,
                MediaType.APPLICATION_JSON
        );
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String alias() {
        return requireAlias(config.getElasticsearchAssociationAlias());
    }

    private String requireAlias(String value) {
        if (value == null || !value.matches("[a-z0-9._-]+")) {
            throw new IllegalStateException("invalid Elasticsearch index or alias");
        }
        return value;
    }

    private Long longOrNull(JsonNode node, String field) {
        return node.hasNonNull(field) ? node.get(field).asLong() : null;
    }

    private Integer intOrNull(JsonNode node, String field) {
        return node.hasNonNull(field) ? node.get(field).asInt() : null;
    }

    @Value
    public static class ProjectionDocument {
        Long embeddingId;
        Long indexId;
        Long productId;
        Long ownerUserId;
        Long docId;
        Integer role;
        Integer sourceType;
        String ext;
        Integer isVideo;
        Integer docDeleted;
        String contentSha256;
        Integer embeddingStatus;
        Integer syncStatus;
        String qdrantPointId;
        String indexUpdateTime;
        String docUpdateTime;
        String syncTime;
        String lastAttemptTime;
        String errorType;
        String errorMessage;
        String originalName;
        String mimeType;
        String localKey;
        String cosKey;
        String ossKey;
        String createTime;
        String updateTime;

        public Map<String, Object> asMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("embedding_id", embeddingId);
            value.put("index_id", indexId);
            value.put("product_id", productId);
            value.put("owner_user_id", ownerUserId);
            value.put("doc_id", docId);
            value.put("role", role);
            value.put("source_type", sourceType);
            value.put("ext", ext);
            value.put("is_video", isVideo);
            value.put("doc_deleted", docDeleted);
            value.put("content_sha256", contentSha256);
            value.put("embedding_status", embeddingStatus);
            value.put("sync_status", syncStatus);
            value.put("qdrant_point_id", qdrantPointId);
            value.put("index_update_time", indexUpdateTime);
            value.put("doc_update_time", docUpdateTime);
            value.put("sync_time", syncTime);
            value.put("last_attempt_time", lastAttemptTime);
            value.put("error_type", errorType);
            value.put("error_message", errorMessage);
            value.put("original_name", originalName);
            value.put("mime_type", mimeType);
            value.put("local_key", localKey);
            value.put("cos_key", cosKey);
            value.put("oss_key", ossKey);
            value.put("create_time", createTime);
            value.put("update_time", updateTime);
            return value;
        }
    }
}
