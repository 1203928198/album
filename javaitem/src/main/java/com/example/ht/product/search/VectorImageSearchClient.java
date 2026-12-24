package com.example.ht.product.search;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.example.ht.config.ImageSearchClientConfig;
import com.example.ht.config.ImageSearchRestTemplateProvider;
import com.example.ht.exception.BusinessException;
import com.example.ht.imagesearch.entity.ImageSearchServiceConfig;
import com.example.ht.imagesearch.service.ImageSearchServiceEndpointResolver;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@Slf4j
public class VectorImageSearchClient {

    private static final String SERVICE_UNAVAILABLE_MESSAGE = "图片搜索服务暂时不可用，请稍后重试";
    private static final String INVALID_RESPONSE_MESSAGE = "图片搜索服务响应异常，请稍后重试";
    /**
     * 需求8：上游"慢"不等于"服务不可用"。
     *
     * <p>2026-09-23 线上实测：搜图 Python 服务 /health 全绿（mysql_ok/qdrant_ok 均为 true），
     * 但空闲一段时间后的**首次**搜图，服务端自己记到 total_ms=37321（decode 8174ms / clip 3786ms /
     * qdrant 1523ms / es 2213ms，宿主机 swap 已用 3.6G），即"冷启动/换页"慢，而不是服务挂了。
     * 旧实现把 OkHttp 超时（callTimeout）和"连接被拒"合并成同一个 503
     * SERVICE_UNAVAILABLE_MESSAGE，于是甲方看到"图片搜索服务暂时不可用，请稍后重试"——
     * 文案与事实不符，且用户据此重试也得不到"这次是慢"的提示。这里把两者拆开。</p>
     */
    private static final String TIMEOUT_MESSAGE = "搜索超时，请重试";
    /**
     * 超时后重试次数：**0 = 不重试**。
     *
     * <p>原实现是 1（超时后立刻重发一次）。2026-09-30 现场实测后改成 0，理由有三条：</p>
     * <ol>
     *   <li><b>用户侧根本等不到重试结果</b>：小程序遮罩的上限是 8s
     *       （{@code IMAGE_SEARCH_ENTRY_TIMEOUT}），遮罩一关就提示「搜索超时，请重试」并作废本轮
     *       （页面用 requestId 丢弃后到的响应）。而 DB {@code timeout_ms} 当前是 15000，
     *       "超时 + 重试一次"最坏要 30s，这段时间用户早就看到失败并重新点了。</li>
     *   <li><b>它把一次失败放大成两倍等待</b>：单次超时已经等于 {@code timeout_ms}，
     *       重试后最坏 2×{@code timeout_ms}，只是让失败来得更晚。</li>
     *   <li><b>重试想解决的问题已经改由"保温"解决</b>：冷启动开销（模型换页、页缓存、
     *       Qdrant/ES 首连）现在由 Python 侧的周期保温消除（见 {@code tu/app/keep_warm.py}），
     *       不再需要靠"赌第二次是热的"。</li>
     * </ol>
     *
     * <p>保留这个常量（而不是删掉整段逻辑）是为了让"要不要重试"仍然是**一行可回退的开关**。</p>
     */
    private static final int TIMEOUT_RETRY_ATTEMPTS = 0;

    private final RestTemplate restTemplate;
    private final ImageSearchClientConfig config;
    private final ImageSearchServiceEndpointResolver endpointResolver;
    /**
     * 把管理端 DB 配置 {@code image_search_service_config.timeout_ms} 变成真正生效的客户端超时。
     *
     * <p>为 {@code null} 时（单元测试/手工构造走 3 参构造器）退回"固定超时"语义：
     * 所有请求都用上面注入的 {@link #restTemplate}，不读 DB。</p>
     */
    private final ImageSearchRestTemplateProvider restTemplateProvider;

    @Autowired
    public VectorImageSearchClient(
            @Qualifier("imageSearchRestTemplate") RestTemplate restTemplate,
            ImageSearchClientConfig config,
            ImageSearchServiceEndpointResolver endpointResolver,
            ImageSearchRestTemplateProvider restTemplateProvider
    ) {
        this.restTemplate = restTemplate;
        this.config = config;
        this.endpointResolver = endpointResolver;
        this.restTemplateProvider = restTemplateProvider;
    }

    /**
     * 固定超时构造器：所有上游调用都使用传入的 {@link RestTemplate}（不解析 DB timeout_ms）。
     *
     * <p>保留给既有单元测试与手工构造使用；生产装配走 4 参 {@link Autowired} 构造器。</p>
     */
    public VectorImageSearchClient(
            RestTemplate restTemplate,
            ImageSearchClientConfig config,
            ImageSearchServiceEndpointResolver endpointResolver
    ) {
        this(restTemplate, config, endpointResolver, null);
    }

    public VectorSearchResult searchProducts(MultipartFile image, List<Long> targetUserIds, int topKProducts) {
        return searchProducts(image, targetUserIds, topKProducts, null);
    }

    public VectorSearchResult searchProducts(
            MultipartFile image,
            List<Long> targetUserIds,
            int topKProducts,
            String queryVariant
    ) {
        if (image == null || image.isEmpty()) {
            throw new BusinessException(400, "图片不能为空");
        }
        ImageSearchServiceConfig serviceConfig = resolveServiceConfig();

        int maxProducts = config.getTopKProductsMax() != null ? config.getTopKProductsMax() : 500;
        int kProducts = Math.max(1, Math.min(topKProducts, maxProducts));
        int kImages = config.getTopKImages() != null ? config.getTopKImages() : 200;

        String url = joinBaseAndPath(serviceConfig.getBaseUrl(), serviceConfig.getSearchProductsPath());
        UriComponentsBuilder builder = UriComponentsBuilder.fromHttpUrl(url)
                .queryParam("top_k_images", kImages)
                .queryParam("top_k_products", kProducts)
                .queryParam("product_status", 1);
        String selectedVariant = normalizeQueryVariant(queryVariant);
        if (selectedVariant != null) {
            builder.queryParam("query_variant", selectedVariant);
        }
        if (targetUserIds != null && !targetUserIds.isEmpty()) {
            String joined = targetUserIds.stream()
                    .filter(Objects::nonNull)
                    .map(String::valueOf)
                    .collect(Collectors.joining(","));
            if (StringUtils.hasText(joined)) {
                builder.queryParam("visible_user_ids", joined);
            }
        }

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        try {
            byte[] bytes = image.getBytes();
            ByteArrayResource imageResource = new ByteArrayResource(bytes) {
                @Override
                public String getFilename() {
                    String name = image.getOriginalFilename();
                    return StringUtils.hasText(name) ? name : "query.jpg";
                }
            };
            body.add("file", imageResource);
        } catch (Exception e) {
            throw new BusinessException(500, "读取图片失败: " + e.getMessage());
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        HttpEntity<MultiValueMap<String, Object>> request = new HttpEntity<>(body, headers);

        ResponseEntity<String> resp;
        long upstreamStartedAt = System.nanoTime();
        resp = postSearchRequest(builder.toUriString(), request, "图片搜索", resolveCallTimeoutMs(serviceConfig));
        long upstreamElapsedMs = (System.nanoTime() - upstreamStartedAt) / 1_000_000L;
        log.info("image_search_upstream path={} elapsedMs={} callTimeoutMs={} serverTiming={}",
                serviceConfig.getSearchProductsPath(),
                upstreamElapsedMs,
                resolveCallTimeoutMs(serviceConfig),
                resp.getHeaders().getFirst("Server-Timing"));

        String raw = resp.getBody();
        if (!StringUtils.hasText(raw)) {
            return new VectorSearchResult(
                    Collections.emptyList(),
                    Collections.emptyMap(),
                    Collections.emptyMap(),
                    Collections.emptyMap(),
                    Collections.emptyList()
            );
        }

        JSONObject obj;
        try {
            obj = JSONUtil.parseObj(raw);
        } catch (Exception e) {
            log.warn("图片搜索上游返回非 JSON 响应: url={}", url);
            throw new BusinessException(502, INVALID_RESPONSE_MESSAGE);
        }
        Integer upstreamCode = obj.getInt("code");
        Boolean upstreamOk = obj.getBool("ok");
        if ((upstreamCode != null && upstreamCode >= 400) || Boolean.FALSE.equals(upstreamOk)) {
            log.warn("图片搜索上游返回业务失败: code={}, url={}", upstreamCode, url);
            throw new BusinessException(503, SERVICE_UNAVAILABLE_MESSAGE);
        }
        JSONObject data = obj.getJSONObject("data");

        JSONArray productIdsArr = firstNonEmptyArray(
                obj.getJSONArray("product_ids"),
                data == null ? null : data.getJSONArray("product_ids")
        );
        JSONArray items = firstNonEmptyArray(
                obj.getJSONArray("items"),
                data == null ? null : data.getJSONArray("items")
        );

        List<Long> productIds = productIdsArr == null ? Collections.emptyList() : productIdsArr.toList(Long.class);
        Map<Long, Double> scoreByProductId = new HashMap<>();
        Map<Long, String> matchedImageUrlByProductId = new HashMap<>();
        Map<Long, Long> matchedDocIdByProductId = new HashMap<>();
        if (items != null) {
            for (Object it : items) {
                if (!(it instanceof JSONObject)) {
                    continue;
                }
                JSONObject item = (JSONObject) it;
                Long pid = item.getLong("product_id");
                Double score = item.getDouble("score");
                if (pid != null && score != null) {
                    scoreByProductId.put(pid, score);
                }
                if (pid != null) {
                    String matchedImageUrl = item.getStr("matched_image_url");
                    Long matchedDocId = item.getLong("matched_doc_id");
                    if (StringUtils.hasText(matchedImageUrl)) {
                        matchedImageUrlByProductId.put(pid, matchedImageUrl);
                    }
                    if (matchedDocId != null) {
                        matchedDocIdByProductId.put(pid, matchedDocId);
                    }
                }
            }
        }

        return new VectorSearchResult(
                productIds,
                scoreByProductId,
                matchedImageUrlByProductId,
                matchedDocIdByProductId,
                parseQueryVariants(obj, data)
        );
    }

    public List<ImageSearchEmbeddingCandidate> searchEmbeddings(MultipartFile image, int topK) {
        return searchEmbeddingsWithVariants(image, topK).getCandidates();
    }

    public EmbeddingSearchResult searchEmbeddingsWithVariants(MultipartFile image, int topK) {
        return searchEmbeddingsWithVariants(image, topK, null);
    }

    public EmbeddingSearchResult searchEmbeddingsWithVariants(
            MultipartFile image,
            int topK,
            String queryVariant
    ) {
        if (image == null || image.isEmpty()) {
            throw new BusinessException(400, "图片不能为空");
        }
        ImageSearchServiceConfig serviceConfig = resolveServiceConfig();
        int maxCandidates = config.getSearchCandidateMax() != null ? config.getSearchCandidateMax() : 500;
        int candidateCount = Math.max(1, Math.min(topK, maxCandidates));
        String embeddingsPath = endpointResolver.resolveEmbeddingsPath(serviceConfig);
        String url = joinBaseAndPath(serviceConfig.getBaseUrl(), embeddingsPath);
        String requestUrl = UriComponentsBuilder.fromHttpUrl(url)
                .queryParam("top_k", candidateCount)
                .queryParamIfPresent("query_variant", java.util.Optional.ofNullable(normalizeQueryVariant(queryVariant)))
                .toUriString();

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        try {
            byte[] bytes = image.getBytes();
            body.add("file", new ByteArrayResource(bytes) {
                @Override
                public String getFilename() {
                    String name = image.getOriginalFilename();
                    return StringUtils.hasText(name) ? name : "query.jpg";
                }
            });
        } catch (Exception e) {
            throw new BusinessException(500, "读取图片失败: " + e.getMessage());
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        ResponseEntity<String> response;
        long upstreamStartedAt = System.nanoTime();
        response = postSearchRequest(requestUrl, new HttpEntity<>(body, headers), "canonical图片搜索",
                resolveCallTimeoutMs(serviceConfig));
        long upstreamElapsedMs = (System.nanoTime() - upstreamStartedAt) / 1_000_000L;
        log.info("image_search_upstream path={} elapsedMs={} callTimeoutMs={} serverTiming={}",
                embeddingsPath,
                upstreamElapsedMs,
                resolveCallTimeoutMs(serviceConfig),
                response.getHeaders().getFirst("Server-Timing"));

        String raw = response.getBody();
        if (!StringUtils.hasText(raw)) {
            return new EmbeddingSearchResult(Collections.emptyList(), Collections.emptyList());
        }
        try {
            JSONObject root = JSONUtil.parseObj(raw);
            JSONObject data = root.getJSONObject("data");
            JSONArray candidates = root.getJSONArray("candidates");
            if (candidates == null && data != null) {
                candidates = data.getJSONArray("candidates");
            }
            if (candidates == null) {
                return new EmbeddingSearchResult(Collections.emptyList(), parseQueryVariants(root, data));
            }
            List<ImageSearchEmbeddingCandidate> result = new ArrayList<>();
            for (Object value : candidates) {
                if (!(value instanceof JSONObject)) {
                    continue;
                }
                JSONObject candidate = (JSONObject) value;
                Long embeddingId = candidate.getLong("embedding_id");
                Double score = candidate.getDouble("score");
                if (embeddingId != null && score != null) {
                    Double rawScore = candidate.getDouble("raw_score");
                    result.add(new ImageSearchEmbeddingCandidate(
                            embeddingId,
                            score,
                            rawScore == null ? score : rawScore
                    ));
                }
            }
            return new EmbeddingSearchResult(result, parseQueryVariants(root, data));
        } catch (Exception e) {
            log.warn("canonical图片搜索上游返回非预期 JSON: url={}", url);
            throw new BusinessException(502, INVALID_RESPONSE_MESSAGE);
        }
    }

    /**
     * 调用搜图上游，并把「慢」和「不可用」区分开（需求8）。
     *
     * <ul>
     *   <li>连接被拒/重置（服务真的没起来）→ 503 + {@link #SERVICE_UNAVAILABLE_MESSAGE}</li>
     *   <li>上游 502/503/504 → 503 + {@link #SERVICE_UNAVAILABLE_MESSAGE}</li>
     *   <li>上游其它 4xx/5xx → 502 + {@link #INVALID_RESPONSE_MESSAGE}</li>
     *   <li>客户端超时（OkHttp callTimeout / read timeout）→ 最多重试
     *       {@link #TIMEOUT_RETRY_ATTEMPTS} 次（当前为 0 = 不重试，见该常量注释），
     *       仍超时则 504 + {@link #TIMEOUT_MESSAGE}</li>
     * </ul>
     *
     * <p>重试安全性（供以后重新开启重试时参考）：搜图上游是只读检索
     * （/search/products、/search/embeddings），同一份 multipart 重发不会产生副作用；
     * 请求体是 {@link ByteArrayResource}，可被重复读取，因此重试本身是安全的 ——
     * 关掉它纯粹是因为用户侧等不到重试结果（前端遮罩 8s），不是因为有副作用。</p>
     *
     * @param logLabel 日志前缀，保留调用方原有的可区分文案（图片搜索 / canonical图片搜索）
     * @param callTimeoutMs 本次请求生效的总超时（毫秒）；{@code <= 0} 表示用注入客户端的固定超时
     */
    private ResponseEntity<String> postSearchRequest(
            String requestUrl,
            HttpEntity<MultiValueMap<String, Object>> request,
            String logLabel,
            int callTimeoutMs
    ) {
        // 按生效超时挑选客户端：管理端 timeout_ms 走这里才真正生效（见 ImageSearchRestTemplateProvider）。
        RestTemplate template = restTemplateProvider != null && callTimeoutMs > 0
                ? restTemplateProvider.restTemplate(callTimeoutMs)
                : restTemplate;
        int attempt = 0;
        while (true) {
            attempt += 1;
            long attemptStartedAt = System.nanoTime();
            try {
                return template.postForEntity(requestUrl, request, String.class);
            } catch (HttpStatusCodeException e) {
                int status = e.getStatusCode().value();
                log.warn("{}上游返回异常状态: status={}, url={}", logLabel, status, requestUrl);
                boolean unavailable = status == 502 || status == 503 || status == 504;
                throw new BusinessException(unavailable ? 503 : 502,
                        unavailable ? SERVICE_UNAVAILABLE_MESSAGE : INVALID_RESPONSE_MESSAGE);
            } catch (ResourceAccessException e) {
                long elapsedMs = (System.nanoTime() - attemptStartedAt) / 1_000_000L;
                if (isTimeoutFailure(e)) {
                    if (attempt <= TIMEOUT_RETRY_ATTEMPTS) {
                        log.warn("{}上游超时，重试 attempt={} elapsedMs={} url={}",
                                logLabel, attempt, elapsedMs, requestUrl);
                        continue;
                    }
                    // 上游没挂，只是这一轮太慢（冷启动/换页）。给准确文案，别让用户以为服务不可用。
                    log.warn("{}上游超时（已用尽重试，retryAttempts={}）: elapsedMs={} url={}",
                            logLabel, TIMEOUT_RETRY_ATTEMPTS, elapsedMs, requestUrl);
                    throw new BusinessException(504, TIMEOUT_MESSAGE);
                }
                log.warn("{}上游连接失败: url={}, type={}", logLabel, requestUrl, e.getClass().getSimpleName());
                throw new BusinessException(503, SERVICE_UNAVAILABLE_MESSAGE);
            } catch (RestClientException e) {
                log.warn("{}上游调用失败: url={}, type={}", logLabel, requestUrl, e.getClass().getSimpleName());
                throw new BusinessException(503, SERVICE_UNAVAILABLE_MESSAGE);
            }
        }
    }

    /**
     * 判断异常链上是不是「超时」。
     *
     * <p>OkHttp 的 callTimeout 抛 {@code InterruptedIOException("timeout")}，
     * connect/read 超时抛 {@code SocketTimeoutException}（它是 InterruptedIOException 的子类），
     * Spring 统一包成 {@code ResourceAccessException}。所以要沿 cause 链找。</p>
     */
    private static boolean isTimeoutFailure(Throwable error) {
        for (Throwable cursor = error; cursor != null; cursor = cursor.getCause()) {
            if (cursor instanceof java.io.InterruptedIOException) {
                return true;
            }
            String message = cursor.getMessage();
            if (message != null) {
                String lowered = message.toLowerCase(Locale.ROOT);
                if (lowered.contains("timeout") || lowered.contains("timed out")) {
                    return true;
                }
            }
        }
        return false;
    }

    private ImageSearchServiceConfig resolveServiceConfig() {
        try {
            return endpointResolver.resolveDefault();
        } catch (IllegalStateException e) {
            log.warn("解析动态搜图服务配置失败: {}", e.getMessage());
            throw new BusinessException(503, SERVICE_UNAVAILABLE_MESSAGE);
        }
    }

    /**
     * 本次请求生效的总超时（毫秒）。
     *
     * <p>优先级：DB {@code image_search_service_config.timeout_ms}
     * &gt; env {@code IMAGE_SEARCH_HTTP_CALL_TIMEOUT_MS} &gt; yml {@code image-search.http-call-timeout-ms}。
     * 没有 {@link ImageSearchRestTemplateProvider} 时返回 0，表示"用注入客户端的固定超时"。</p>
     */
    private int resolveCallTimeoutMs(ImageSearchServiceConfig serviceConfig) {
        return restTemplateProvider == null ? 0 : restTemplateProvider.resolveCallTimeoutMs(serviceConfig);
    }

    private static List<QueryVariant> parseQueryVariants(JSONObject root, JSONObject data) {
        JSONArray regions = firstNonEmptyArray(
                root.getJSONArray("query_variant_regions"),
                data == null ? null : data.getJSONArray("query_variant_regions")
        );
        if (regions == null || regions.isEmpty()) {
            return Collections.emptyList();
        }
        List<QueryVariant> result = new ArrayList<>();
        for (Object value : regions) {
            if (!(value instanceof JSONObject)) {
                continue;
            }
            JSONObject region = (JSONObject) value;
            String id = region.getStr("id");
            Integer left = region.getInt("left");
            Integer top = region.getInt("top");
            Integer right = region.getInt("right");
            Integer bottom = region.getInt("bottom");
            if (StringUtils.hasText(id) && left != null && top != null && right != null && bottom != null) {
                result.add(new QueryVariant(id, left, top, right, bottom));
            }
        }
        return result;
    }

    private static JSONArray firstNonEmptyArray(JSONArray... arrays) {
        for (JSONArray array : arrays) {
            if (array != null && !array.isEmpty()) {
                return array;
            }
        }
        for (JSONArray array : arrays) {
            if (array != null) {
                return array;
            }
        }
        return null;
    }

    private static String joinBaseAndPath(String baseUrl, String path) {
        String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        String value = path == null ? "" : path.trim();
        if (!value.startsWith("/")) {
            value = "/" + value;
        }
        return base + value;
    }

    private static String normalizeQueryVariant(String queryVariant) {
        if (!StringUtils.hasText(queryVariant)) {
            return null;
        }
        String selected = queryVariant.trim();
        if (!selected.matches("[A-Za-z0-9_-]{1,64}")) {
            throw new BusinessException(400, "候选图标识不合法");
        }
        return selected;
    }

    @Data
    public static class VectorSearchResult {
        private final List<Long> productIds;
        private final Map<Long, Double> scoreByProductId;
        private final Map<Long, String> matchedImageUrlByProductId;
        private final Map<Long, Long> matchedDocIdByProductId;
        private final List<QueryVariant> queryVariants;
    }

    @Data
    public static class EmbeddingSearchResult {
        private final List<ImageSearchEmbeddingCandidate> candidates;
        private final List<QueryVariant> queryVariants;
    }

    @Data
    public static class QueryVariant {
        private final String id;
        private final int left;
        private final int top;
        private final int right;
        private final int bottom;
    }
}
