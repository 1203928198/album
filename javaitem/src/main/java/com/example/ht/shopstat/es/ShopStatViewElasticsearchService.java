package com.example.ht.shopstat.es;

import com.example.ht.config.ElasticsearchRestClientFactory;
import com.example.ht.config.ImageSearchClientConfig;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * shop_stat_view 首页统计 ES 索引访问服务（与搜图 association 索引完全隔离）。
 *
 * <p><b>架构红线（预聚合方案）</b>：
 * <ul>
 *   <li>读路径（{@link #getUserStat}）只查 ES；查无 / 404 / ES 故障 / 超时
 *       <b>一律返回完整默认数据（全 0）</b>，<b>本服务自身禁止降级穿透 MySQL</b>、<b>不启用 Redis 缓存兜底</b>；</li>
 *   <li>写路径（预聚合定时任务 / 新商家异步初始化）由统计模块负责，本服务只提供索引与文档读写；</li>
 *   <li>索引 Mapping 内置完整定义（见 {@link #MAPPING_JSON}），启动/首次写入时自动创建<b>不存在的索引</b>，
 *       已有索引<b>不修改</b>；禁止 ES 动态推断字段建索引（{@code "dynamic": "strict"}）；</li>
 *   <li>查询超时由 {@code image-search.elasticsearch-read-timeout-ms} 控制（默认 1500ms），超时按故障处理返回默认数据。</li>
 * </ul>
 *
 * <p><b>关于降级</b>：本服务仍保持 fail-closed（不自行降级），但自 2026-09-19 起提供
 * {@link #getUserStatWithStatus(Long)}，把「是否真的取到文档」透出给调用方；
 * 由调用方（如「店铺统计」页的 {@code ShopDataStatsController}）按
 * {@code elasticsearch.mysql-fallback-enabled} 开关决定是否降级到 MySQL 主库。
 * 即：降级决策收敛在业务层一处，本服务不引入任何数据库依赖。</p>
 *
 * 监控：{@code es_error_count} 累计 ES 报错次数、{@code missing_doc_count} 累计查无文档次数，
 * 供 {@code ShopStatAlertService} 周期性告警；接口耗时由调用方记录。
 */
@Slf4j
@Service
public class ShopStatViewElasticsearchService {

    /** 完整索引 Mapping（与 doc/es/shop_stat_view.mapping.json 存档一致）。 */
    private static final String MAPPING_JSON = "{"
            + "\"settings\":{"
            + "\"number_of_shards\":1,"
            + "\"number_of_replicas\":0,"
            + "\"refresh_interval\":\"1s\""
            + "},"
            + "\"mappings\":{"
            + "\"dynamic\":\"strict\","
            + "\"properties\":{"
            + "\"fans_count\":{\"type\":\"long\"},"
            + "\"new_product_num\":{\"type\":\"long\"},"
            + "\"dynamic_num\":{\"type\":\"long\"},"
            + "\"product_total\":{\"type\":\"long\"},"
            + "\"popularity\":{\"type\":\"long\"},"
            + "\"popularity_base\":{\"type\":\"long\"},"
            + "\"shop_id\":{\"type\":\"long\"},"
            + "\"sync_time\":{\"type\":\"date\"}"
            + "}"
            + "}"
            + "}";

    /** 监控计数器：ES 请求报错累计。 */
    private final java.util.concurrent.atomic.AtomicLong esErrorCount = new java.util.concurrent.atomic.AtomicLong();
    /** 监控计数器：ES 查无文档累计。 */
    private final java.util.concurrent.atomic.AtomicLong missingDocCount = new java.util.concurrent.atomic.AtomicLong();
    /** 监控计数器：成功查询累计。 */
    private final java.util.concurrent.atomic.AtomicLong hitCount = new java.util.concurrent.atomic.AtomicLong();

    private final ImageSearchClientConfig config;
    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate;

    public ShopStatViewElasticsearchService(ImageSearchClientConfig config, ObjectMapper objectMapper) {
        this.config = config;
        this.objectMapper = objectMapper;
        this.restTemplate = ElasticsearchRestClientFactory.create(config);
    }

    /** 首页统计是否启用（未开启时查询走降级、同步跳过）。 */
    public boolean isEnabled() {
        return Boolean.TRUE.equals(config.getShopStatViewSyncEnabled());
    }

    /** 索引名。 */
    public String indexName() {
        return config.getShopStatViewIndex();
    }

    /** ES 报错累计（监控告警用）。 */
    public long getEsErrorCount() {
        return esErrorCount.get();
    }

    /** ES 查无文档累计（监控告警用）。 */
    public long getMissingDocCount() {
        return missingDocCount.get();
    }

    /** ES 命中累计（监控告警用）。 */
    public long getHitCount() {
        return hitCount.get();
    }

    /**
     * 确保索引存在（幂等，可重复调用）。
     *
     * <p>只对<b>不存在的索引</b>创建（HEAD 探测），已有索引绝不修改；
     * 创建时使用内置完整 Mapping（{@code dynamic: strict}），禁止 ES 自动推断字段。</p>
     */
    public synchronized boolean ensureIndex() {
        String index = indexName();
        try {
            exchange("HEAD", "/" + index, null, MediaType.APPLICATION_JSON);
            return true;
        } catch (RuntimeException ignored) {
            // 索引不存在，下面创建
        }
        try {
            exchangeRaw("PUT", "/" + index, MAPPING_JSON, MediaType.APPLICATION_JSON);
            log.info("shop_stat_view 索引已创建（内置 Mapping）: {}", index);
            return true;
        } catch (RuntimeException e) {
            // 并发创建可能已存在，忽略
            log.warn("shop_stat_view 索引创建（可能已存在）: {}", e.getMessage());
            return false;
        }
    }

    /**
     * upsert 单用户统计文档（_id=userId）。
     *
     * <p>预聚合写入路径：定时任务/增量链路调用。写入失败仅记日志并累计 ES 错误计数，
     * 不阻断统计主流程（红线只约束读路径，写失败降级为默认数据由读侧兜住）。</p>
     *
     * @param userId        店主 userId（文档 ID）
     * @param fansCount     粉丝数
     * @param newProductNum 今日上架数
     * @param dynamicNum    今日动态数
     * @param productTotal  商品总数
     * @param popularity    人气（不含基数）
     * @param popularityBase 人气基数
     * @param shopId        店铺 ID（冗余，便于对账）
     */
    public boolean upsertUserStat(Long userId, Long fansCount, Long newProductNum, Long dynamicNum,
                                  Long productTotal, Long popularity, Long popularityBase, Long shopId) {
        if (!isEnabled() || userId == null) {
            return true;
        }
        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("fans_count", safe(fansCount));
        doc.put("new_product_num", safe(newProductNum));
        doc.put("dynamic_num", safe(dynamicNum));
        doc.put("product_total", safe(productTotal));
        doc.put("popularity", safe(popularity));
        doc.put("popularity_base", safe(popularityBase));
        doc.put("shop_id", shopId);
        doc.put("sync_time", java.time.LocalDateTime.now().toString());
        try {
            String payload = objectMapper.writeValueAsString(doc);
            exchangeRaw("PUT", "/" + indexName() + "/_doc/" + userId, payload, MediaType.APPLICATION_JSON);
            log.debug("shop_stat_view upsert 成功: userId={}", userId);
            return true;
        } catch (Exception e) {
            esErrorCount.incrementAndGet();
            log.warn("shop_stat_view upsert 失败: userId={}", userId, e);
            return false;
        }
    }

    /**
     * 新商家异步初始化默认统计文档（需求：新商家由异步任务初始化 ES 文档，不靠用户访问生成）。
     *
     * <p>商家创建后由统计模块异步调用，写入一条全 0 基准文档，保证前端查询不会"查无文档"；
     * 后续由预聚合定时任务刷新真实值。文档已存在则跳过（不覆盖真实数据）。</p>
     *
     * @param userId 店主 userId
     * @param shopId 店铺 ID
     */
    public void initUserStat(Long userId, Long shopId) {
        if (!isEnabled() || userId == null) {
            return;
        }
        try {
            JsonNode existing = exchange("GET", "/" + indexName() + "/_doc/" + userId, null, MediaType.APPLICATION_JSON);
            if (existing.path("found").asBoolean(false)) {
                return;
            }
        } catch (RuntimeException e) {
            esErrorCount.incrementAndGet();
            log.warn("shop_stat_view 初始化前探测失败: userId={}", userId, e);
            return;
        }
        upsertUserStat(userId, 0L, 0L, 0L, 0L, 0L, 0L, shopId);
        log.info("shop_stat_view 新商家初始化文档: userId={}, shopId={}", userId, shopId);
    }

    /**
     * 按 userId 单点查询统计（_id 直查）。
     *
     * <p><b>红线</b>：ES 查无（404/found=false）/ 未启用 / 故障 / 超时 ——
     * 一律返回<b>完整默认数据（全 0）</b>，绝不回查 MySQL、不读 Redis 缓存兜底。</p>
     *
     * @return 文档字段 Map；始终包含 userId/fansCount/newProductNum/dynamicNum/productTotal/popularity/popularityBase
     */
    public Map<String, Object> getUserStat(Long userId) {
        Map<String, Object> result = defaultStat(userId);
        if (!isEnabled() || userId == null) {
            return result;
        }
        try {
            JsonNode response = exchange("GET", "/" + indexName() + "/_doc/" + userId, null, MediaType.APPLICATION_JSON);
            if (!response.path("found").asBoolean(false)) {
                missingDocCount.incrementAndGet();
                return result;
            }
            JsonNode source = response.path("_source");
            hitCount.incrementAndGet();
            return toStat(userId, source);
        } catch (org.springframework.web.client.HttpClientErrorException.NotFound e) {
            // 文档不存在（404）→ 返回默认，不算 ES 故障
            missingDocCount.incrementAndGet();
            log.debug("shop_stat_view 文档不存在（404）: userId={}", userId);
            return result;
        } catch (Exception e) {
            esErrorCount.incrementAndGet();
            log.warn("shop_stat_view 查询失败，返回默认数据: userId={}", userId, e);
            return result;
        }
    }

    /**
     * 按 userId 单点查询统计，并透出「是否真的取到文档」。
     *
     * <p>与 {@link #getUserStat} 的唯一区别是返回 {@link ShopStatRead}：
     * 调用方可据此判断是否需要降级到 MySQL 主库兜底，而 {@link #getUserStat} 本身仍保持 fail-closed。</p>
     *
     * <p><b>hit=false 涵盖</b>：未启用 / 未登录态下 userId 为空 / 文档不存在（found=false）/
     * 索引不存在（404）/ ES 连接失败或超时。这几种情况都需要业务侧兜底，
     * 因此这里<b>不再细分</b>「查无」与「故障」，只统一给 hit=false。</p>
     *
     * @return 永不返回 null；未命中时 {@code data} 为完整默认数据（全 0）
     */
    public ShopStatRead getUserStatWithStatus(Long userId) {
        Map<String, Object> result = defaultStat(userId);
        if (!isEnabled() || userId == null) {
            return new ShopStatRead(false, result);
        }
        try {
            JsonNode response = exchange("GET", "/" + indexName() + "/_doc/" + userId, null, MediaType.APPLICATION_JSON);
            if (!response.path("found").asBoolean(false)) {
                missingDocCount.incrementAndGet();
                return new ShopStatRead(false, result);
            }
            JsonNode source = response.path("_source");
            hitCount.incrementAndGet();
            return new ShopStatRead(true, toStat(userId, source));
        } catch (org.springframework.web.client.HttpClientErrorException.NotFound e) {
            // 文档 / 索引不存在（404）→ 不算 ES 故障，但需要业务侧兜底
            missingDocCount.incrementAndGet();
            log.debug("shop_stat_view 文档不存在（404）: userId={}", userId);
            return new ShopStatRead(false, result);
        } catch (Exception e) {
            esErrorCount.incrementAndGet();
            log.warn("shop_stat_view 查询失败: userId={}", userId, e);
            return new ShopStatRead(false, result);
        }
    }

    /**
     * 按 userId 批量查询统计（{@code POST /{index}/_mget} 一次取回）。
     *
     * <p><b>为什么需要它</b>：{@link #getUserStatWithStatus(Long)} 是单用户 GET，
     * 管理端「用户经营总览」列表每页 20 行就是 20 次 HTTP 往返；这里合并为 1 次。</p>
     *
     * <p><b>hit 语义与单用户版一致</b>：{@code found=false}（文档不存在 / 索引不存在 /
     * 故障 / 超时 / 未启用）一律 {@code hit=false}，此时 {@code data} 为全 0 默认值。
     * 但调用方<b>还应</b>再用 {@link #isUsable(ShopStatRead)} 判一次可用性 —— 见该方法的说明。</p>
     *
     * <p>本方法<b>不抛异常</b>：未启用 / 入参为空 / 请求异常时返回空 Map，
     * 调用方按「该批全部未命中」处理即可（与 fail-closed 红线一致，不在此处降级查库）。</p>
     *
     * @param userIds 用户 id 集合（调用方应按页传入，建议 ≤100；内部会去重保序）
     * @return userId → {@link ShopStatRead}；请求失败时为空 Map
     */
    public Map<Long, ShopStatRead> getUserStatsByIds(Collection<Long> userIds) {
        Map<Long, ShopStatRead> result = new LinkedHashMap<>();
        if (!isEnabled() || userIds == null || userIds.isEmpty()) {
            return result;
        }
        List<Map<String, Object>> docs = new ArrayList<>();
        for (Long id : new LinkedHashSet<>(userIds)) {
            if (id == null) {
                continue;
            }
            Map<String, Object> doc = new LinkedHashMap<>();
            doc.put("_id", String.valueOf(id));
            docs.add(doc);
        }
        if (docs.isEmpty()) {
            return result;
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("docs", docs);
        try {
            String payload = objectMapper.writeValueAsString(body);
            JsonNode response = exchangeRaw("POST", "/" + indexName() + "/_mget",
                    payload, MediaType.APPLICATION_JSON);
            for (JsonNode docNode : response.path("docs")) {
                Long userId = parseLong(docNode.path("_id").asText());
                if (userId == null) {
                    continue;
                }
                if (!docNode.path("found").asBoolean(false)) {
                    missingDocCount.incrementAndGet();
                    result.put(userId, new ShopStatRead(false, defaultStat(userId)));
                    continue;
                }
                hitCount.incrementAndGet();
                result.put(userId, new ShopStatRead(true, toStat(userId, docNode.path("_source"))));
            }
        } catch (Exception e) {
            esErrorCount.incrementAndGet();
            log.warn("shop_stat_view 批量查询失败（按未命中处理）, size={}", docs.size(), e);
        }
        return result;
    }

    /**
     * 「可用」判定：命中 <b>且</b> 至少一个指标 &gt; 0。
     *
     * <p><b>为什么不能只看 found</b>：ES 里存在「新商家初始化写入的全 0 基线文档」
     * （{@link #initUserStat} → {@code upsertUserStat(0,0,0,0,0,0)}）。若只按 found 判定为可用，
     * 这类用户会永远显示 0 且永不降级到主库取真实值。</p>
     *
     * <p>该规则与「店铺统计」页（{@code ShopDataStatsController}）里的同名校验语义一致，
     * 此处抽成静态方法供批量场景复用，避免两处口径漂移。</p>
     */
    public static boolean isUsable(ShopStatRead read) {
        if (read == null || !read.isHit()) {
            return false;
        }
        Map<String, Object> data = read.getData();
        if (data == null) {
            return false;
        }
        for (String key : new String[]{"productTotal", "newProductNum", "dynamicNum",
                "popularity", "popularityBase", "fansCount"}) {
            Object value = data.get(key);
            if (value instanceof Number && ((Number) value).longValue() > 0) {
                return true;
            }
        }
        return false;
    }

    /**
     * 单用户统计读取结果：{@code hit=false} 表示未命中（查无 / 故障 / 超时 / 未启用），
     * 此时 {@code data} 为全 0 默认值，调用方应改用其它数据源兜底。
     */
    public static class ShopStatRead {
        private final boolean hit;
        private final Map<String, Object> data;

        ShopStatRead(boolean hit, Map<String, Object> data) {
            this.hit = hit;
            this.data = data;
        }

        public boolean isHit() {
            return hit;
        }

        public Map<String, Object> getData() {
            return data;
        }
    }

    /**
     * 删除单用户统计文档（如用户注销/店铺删除）。
     */
    public void deleteUserStat(Long userId) {
        if (!isEnabled() || userId == null) {
            return;
        }
        try {
            exchange("DELETE", "/" + indexName() + "/_doc/" + userId, null, MediaType.APPLICATION_JSON);
            log.debug("shop_stat_view 删除成功: userId={}", userId);
        } catch (Exception e) {
            esErrorCount.incrementAndGet();
            log.warn("shop_stat_view 删除失败: userId={}", userId, e);
        }
    }

    /** 完整默认数据（全 0 结构，与 ES 文档字段一一对应）。 */
    private Map<String, Object> defaultStat(Long userId) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("userId", userId);
        result.put("fansCount", 0L);
        result.put("newProductNum", 0L);
        result.put("dynamicNum", 0L);
        result.put("productTotal", 0L);
        result.put("popularity", 0L);
        result.put("popularityBase", 0L);
        return result;
    }

    private long safe(Long value) {
        return value == null ? 0L : value;
    }

    /** 把 ES {@code _source} 映射为统一的字段 Map（单点查询与批量查询共用，避免两处漂移）。 */
    private Map<String, Object> toStat(Long userId, JsonNode source) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("userId", userId);
        result.put("fansCount", source.path("fans_count").asLong(0L));
        result.put("newProductNum", source.path("new_product_num").asLong(0L));
        result.put("dynamicNum", source.path("dynamic_num").asLong(0L));
        result.put("productTotal", source.path("product_total").asLong(0L));
        result.put("popularity", source.path("popularity").asLong(0L));
        result.put("popularityBase", source.path("popularity_base").asLong(0L));
        return result;
    }

    /** {@code _mget} 返回的 {@code _id} 是字符串（即使原值是数字），这里统一解析为 Long。 */
    private Long parseLong(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        try {
            return Long.valueOf(text.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private JsonNode exchange(String method, String path, Object body, MediaType mediaType) {
        try {
            String payload = body == null ? null : objectMapper.writeValueAsString(body);
            return exchangeRaw(method, path, payload, mediaType);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("serialize ES request failed: " + method + " " + path, e);
        }
    }

    private JsonNode exchangeRaw(String method, String path, String payload, MediaType mediaType) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(mediaType);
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
}
