package com.example.ht.service.impl.move;

import com.example.ht.dto.moveProducts.Product;
import com.example.ht.dto.moveProducts.Tag;
import com.example.ht.dto.moveProducts.TagGroup;
import com.example.ht.newdata.dto.ProductFetchConfigVO;
import com.example.ht.newdata.service.SystemConfigService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import okhttp3.FormBody;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductService {
    private static final long STORE_STATS_CACHE_TTL_MS = 5 * 60 * 1000L;
    private static final long FETCH_CONFIG_CACHE_TTL_MS = 60_000L;
    private static final List<DateTimeFormatter> SUPPORTED_DATE_TIME_FORMATTERS = Arrays.asList(
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
            DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm"),
            DateTimeFormatter.ISO_LOCAL_DATE_TIME
    );

    private static final String DEFAULT_API_BASE = "https://www.wecatalog.cn/album/personal/all"
            + "?startDate=&endDate=&slipType=1&requestDataType=";
    private static final String DEFAULT_NEW_API_BASE = "https://www.wecatalog.cn/album/personal/new"
            + "?startDate=&endDate=&slipType=1&requestDataType=";
    private static final String DEFAULT_TAGS_API = "https://www.wecatalog.cn/commodity/tags"
            + "?transLang=zh&hasVideo=0&hideUnCategorized=true&albumId=";
    private static final String DEFAULT_SEARCH_API_BASE = "https://www.wecatalog.cn/commoditysearch/api/v3/search/personal";
    private static final String DEFAULT_COOKIE = "token=Mzk4MDk3Q0E5RTZCN0I1MkYwMTYwNDlCQUNFNkQ5QzVFOEZCOTI1OEEwOTA2MDc0QzUzRTVCNDVDMTg1RTgzRTZBNTY1MTZDQTNFNDFCRkI2ODZGRTgxRjQxRDU3MEZD;"
            + " sajssdk_2015_cross_new_user=1;"
            + " sensorsdata2015jssdkcross=%7B%22distinct_id%22%3A%2219d06498a1a12e3-0308d971254b384-27604a30-329160-19d06498a1b19ef%22%2C%22first_id%22%3A%22%22%2C%22props%22%3A%7B%22%24latest_traffic_source_type%22%3A%22%E7%9B%B4%E6%8E%A5%E6%B5%81%E9%87%8F%22%2C%22%24latest_search_keyword%22%3A%22%E6%9C%AA%E5%8F%96%E5%88%B0%E5%80%BC_%E7%9B%B4%E6%8E%A5%E6%89%93%E5%BC%80%22%2C%22%24latest_referrer%22%3A%22%22%7D%2C%22identities%22%3A%22eyIkaWRlbnRpdHlfY29va2llX2lkIjoiMTlkMDY0OThhMWExMmUzLTAzMDhkOTcxMjU0YjM4NC0yNzYwNGEzMC0zMjkxNjAtMTlkMDY0OThhMWIxOWVmIn0%3D%22%2C%22history_login_id%22%3A%7B%22name%22%3A%22%22%2C%22value%22%3A%22%22%7D%2C%22%24device_id%22%3A%2219d06498a1a12e3-0308d971254b384-27604a30-329160-19d06498a1b19ef%22%7D";

    private final SystemConfigService systemConfigService;

    private final OkHttpClient httpClient = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build();

    private final OkHttpClient noRedirectClient = new OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build();

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Map<String, CachedStoreStats> storeStatsCache = new ConcurrentHashMap<>();

    private volatile ProductFetchConfigVO cachedFetchConfig;
    private volatile long fetchConfigExpireAt = 0;

    public String resolveStoreAlbumId(String storeUrl) throws IOException {
        String directAlbumId = tryExtractAlbumIdFromUrl(storeUrl);
        if (directAlbumId != null) {
            log.info("从URL直接提取到商家ID: {} <- {}", directAlbumId, storeUrl);
            return directAlbumId;
        }

        Request request = new Request.Builder()
                .url(storeUrl)
                .get()
                .addHeader("User-Agent", "Mozilla/5.0 (iPhone; CPU iPhone OS 18_5 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.5 Mobile/15E148 Safari/604.1")
                .addHeader("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .build();

        try (Response response = noRedirectClient.newCall(request).execute()) {
            String location = response.header("Location");
            if (location == null || location.isEmpty()) {
                throw new IOException("该链接未返回跳转地址，请确认链接是否正确");
            }
            log.info("解析商家链接 {} -> Location: {}", storeUrl, location);
            String path = location.contains("?") ? location.substring(0, location.indexOf("?")) : location;
            String[] parts = path.split("/");
            String albumId = parts[parts.length - 1];
            if (albumId.isEmpty()) {
                throw new IOException("无法从跳转地址中提取商家ID: " + location);
            }
            return albumId;
        }
    }

    private String tryExtractAlbumIdFromUrl(String storeUrl) {
        try {
            String hash = null;
            int hashIdx = storeUrl.indexOf('#');
            if (hashIdx >= 0 && hashIdx < storeUrl.length() - 1) {
                hash = storeUrl.substring(hashIdx + 1);
            }

            if (hash != null && hash.contains("/shop_detail/")) {
                String[] segments = hash.split("/");
                for (int i = 0; i < segments.length; i++) {
                    if ("shop_detail".equals(segments[i]) && i + 1 < segments.length) {
                        String id = segments[i + 1].trim();
                        if (!id.isEmpty()) {
                            return id;
                        }
                    }
                }
            }

            if (storeUrl.contains("szwego.com")) {
                int qIdx = storeUrl.indexOf('?');
                if (qIdx >= 0) {
                    String query = storeUrl.substring(qIdx + 1);
                    if (hashIdx >= 0) {
                        query = storeUrl.substring(qIdx + 1, hashIdx);
                    }
                    for (String param : query.split("&")) {
                        String[] kv = param.split("=", 2);
                        if (kv.length == 2 && "shop_id".equals(kv[0].trim())) {
                            String val = kv[1].trim();
                            if (!val.isEmpty()) {
                                return val;
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("从URL提取商家ID失败: {}, error={}", storeUrl, e.getMessage());
        }
        return null;
    }

    public ParseResult fetchProducts(String albumId, Long cursor, Long tagId) throws IOException {
        return fetchProducts(albumId, cursor, tagId, false);
    }

    public ProductFetchConfigVO getProductFetchConfig() {
        long now = System.currentTimeMillis();
        if (cachedFetchConfig != null && now < fetchConfigExpireAt) {
            return cachedFetchConfig;
        }
        ProductFetchConfigVO config = systemConfigService.getProductFetchConfig();
        if (config == null) {
            config = ProductFetchConfigVO.builder()
                    .apiBase(DEFAULT_API_BASE)
                    .newApiBase(DEFAULT_NEW_API_BASE)
                    .searchApiBase(DEFAULT_SEARCH_API_BASE)
                    .tagsApi(DEFAULT_TAGS_API)
                    .cookie(DEFAULT_COOKIE)
                    .build();
        }
        if (!hasText(config.getApiBase())) {
            config.setApiBase(DEFAULT_API_BASE);
        }
        if (!hasText(config.getNewApiBase())) {
            config.setNewApiBase(DEFAULT_NEW_API_BASE);
        }
        if (!hasText(config.getSearchApiBase())) {
            config.setSearchApiBase(DEFAULT_SEARCH_API_BASE);
        }
        if (!hasText(config.getTagsApi())) {
            config.setTagsApi(DEFAULT_TAGS_API);
        }
        if (!hasText(config.getCookie())) {
            config.setCookie(DEFAULT_COOKIE);
        }
        cachedFetchConfig = config;
        fetchConfigExpireAt = now + FETCH_CONFIG_CACHE_TTL_MS;
        return config;
    }

    public StoreInfo resolveStoreInfo(String storeUrl) throws IOException {
        String albumId = resolveStoreAlbumId(storeUrl);
        ParseResult parsed = fetchProducts(albumId, null, null);
        StoreInfo storeInfo = buildStoreInfo(albumId, parsed);
        storeInfo.setAlbumId(albumId);
        return storeInfo;
    }

    public StoreInfo buildStoreInfo(String albumId, ParseResult parsed) {
        StoreInfo storeInfo = parsed != null && parsed.getStoreInfo() != null ? parsed.getStoreInfo() : new StoreInfo();
        if (!hasText(storeInfo.getAlbumId())) {
            storeInfo.setAlbumId(albumId);
        }
        if (storeInfo.getNewItemCount() == null) {
            storeInfo.setNewItemCount(0);
        }
        if (storeInfo.getTotalItemCount() == null) {
            storeInfo.setTotalItemCount(0);
        }
        return storeInfo;
    }

    public Integer resolveAccurateNewItemCount(String albumId) {
        return resolveAccurateItemCount(albumId, true);
    }

    public Integer resolveAccurateItemCount(String albumId, boolean isNew) {
        if (!hasText(albumId)) {
            return 0;
        }

        long now = System.currentTimeMillis();
        CachedStoreStats cachedStats = storeStatsCache.get(albumId);
        if (cachedStats != null && cachedStats.getExpireAt() > now) {
            Integer cachedCount = isNew ? cachedStats.getNewItemCount() : cachedStats.getTotalItemCount();
            if (cachedCount != null) {
                return cachedCount;
            }
        }

        Integer accurateNewItemCount = cachedStats != null && cachedStats.getExpireAt() > now
                ? cachedStats.getNewItemCount()
                : null;
        Integer totalItemCount = cachedStats != null && cachedStats.getExpireAt() > now
                ? cachedStats.getTotalItemCount()
                : null;
        if (accurateNewItemCount == null) {
            accurateNewItemCount = countQueryProducts(albumId, null, true, null, null, null);
        }
        if (totalItemCount == null) {
            totalItemCount = countQueryProducts(albumId, null, false, null, null, null);
        }

        storeStatsCache.put(albumId, new CachedStoreStats(
                defaultCount(totalItemCount),
                defaultCount(accurateNewItemCount),
                now + STORE_STATS_CACHE_TTL_MS
        ));
        return isNew ? defaultCount(accurateNewItemCount) : defaultCount(totalItemCount);
    }

    public Integer resolveQueryItemCount(String albumId,
                                         Long tagId,
                                         boolean isNew,
                                         String title,
                                         String startDate,
                                         String endDate) {
        if (!hasText(albumId)) {
            return 0;
        }
        if (tagId == null && !hasText(title) && !hasText(startDate) && !hasText(endDate)) {
            return resolveAccurateItemCount(albumId, isNew);
        }
        Integer count = countQueryProducts(albumId, tagId, isNew, title, startDate, endDate);
        return defaultCount(count);
    }

    public StoreInfo resolveAccurateStoreInfo(String albumId, StoreInfo storeInfo) {
        StoreInfo target = storeInfo == null ? new StoreInfo() : storeInfo;
        if (!hasText(target.getAlbumId())) {
            target.setAlbumId(albumId);
        }
        target.setNewItemCount(resolveAccurateItemCount(albumId, true));
        target.setTotalItemCount(resolveAccurateItemCount(albumId, false));
        return target;
    }

    public ParseResult filterProducts(ParseResult parsed, String title, String startDate, String endDate) {
        if (parsed == null) {
            return new ParseResult(new ArrayList<>(), null, false, new StoreInfo());
        }
        if (!hasText(title) && !hasText(startDate) && !hasText(endDate)) {
            return parsed;
        }

        Long startTimestamp = parseTimeBoundary(startDate, true);
        Long endTimestamp = parseTimeBoundary(endDate, false);
        if (startTimestamp != null && endTimestamp != null && startTimestamp > endTimestamp) {
            throw new IllegalArgumentException("开始时间不能大于结束时间");
        }

        List<Product> filtered = new ArrayList<>();
        List<Product> items = parsed.items() == null ? Collections.emptyList() : parsed.items();
        for (Product product : items) {
            if (!matchesTitle(product, title)) {
                continue;
            }
            if (!matchesTimeRange(product, startTimestamp, endTimestamp)) {
                continue;
            }
            filtered.add(product);
        }
        return new ParseResult(filtered, parsed.nextCursor(), parsed.isLoadMore(), parsed.getStoreInfo());
    }

    public ParseResult fetchProducts(String albumId, Long cursor, Long tagId, boolean isNew) throws IOException {
        ProductFetchConfigVO config = getProductFetchConfig();
        String url = (isNew ? config.getNewApiBase() : config.getApiBase()) + "&albumId=" + albumId;
        boolean queryIsNew = isNew ? true : false;
        if(tagId != null){
            url = config.getApiBase();
            queryIsNew = false;
        }
        if (cursor != null && cursor > 0) {
            url += "&timestamp=" + cursor;
        }
        if (tagId != null) {
            url += "&tagUnion=false";
        }

        RequestBody body;
        if (tagId != null) {
            body = new FormBody.Builder()
                    .add("tagList", "[" + tagId + "]")
                    .build();
        } else {
            body = RequestBody.create("{}", MediaType.parse("application/json; charset=utf-8"));
        }

        Request.Builder requestBuilder = new Request.Builder()
                .url(url)
                .post(body)
                .addHeader("User-Agent", "Mozilla/5.0 (iPhone; CPU iPhone OS 18_5 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.5 Mobile/15E148 Safari/604.1")
                .addHeader("Accept", "application/json, text/plain, */*")
                .addHeader("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                .addHeader("Cookie", config.getCookie());
        if (tagId == null) {
            requestBuilder.addHeader("Content-Type", "application/json");
        }
        Request request = requestBuilder.build();

        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IOException("外部API请求失败，状态码: " + response.code());
            }
            String responseBody = response.body() != null ? response.body().string() : "{}";
            return parseProducts(responseBody, queryIsNew, cursor);
        }
    }

    public ParseResult searchProducts(String albumId, String personalTab, String searchValue,
                                      Long tagId, String startDate, String endDate, int page) throws IOException {
        ProductFetchConfigVO config = getProductFetchConfig();
        String url = config.getSearchApiBase();

        FormBody body = new FormBody.Builder()
                .add("albumId", albumId)
                .add("personalTab", hasText(personalTab) ? personalTab : "all")
                .add("searchValue", hasText(searchValue) ? searchValue : "")
                .add("sort", "")
                .add("isDefaultSort", "1")
                .add("startDate", hasText(startDate) ? startDate : "")
                .add("endDate", hasText(endDate) ? endDate : "")
                .add("shareType", "")
                .add("tagList", tagId != null ? "[" + tagId + "]" : "[]")
                .add("tagGroupId", "")
                .add("transLang", "zh")
                .add("page", String.valueOf(page))
                .add("timestamp", "")
                .add("requestDataType", "")
                .add("sourceId", "")
                .add("searchQueryType", "")
                .add("searchQuerySource", "")
                .build();

        Request request = new Request.Builder()
                .url(url)
                .post(body)
                .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:155.0) Gecko/20100101 Firefox/155.0")
                .addHeader("Accept", "application/json, text/plain, */*")
                .addHeader("Accept-Language", "zh-CN,zh;q=0.9,zh-TW;q=0.8,zh-HK;q=0.7,en-US;q=0.6,en;q=0.5")
                .addHeader("Content-Type", "application/x-www-form-urlencoded")
                .addHeader("x-wg-language", "zh")
                .addHeader("wego-albumid", "")
                .addHeader("wego-channel", "")
                .addHeader("wego-version", "")
                .addHeader("wego-staging", "0")
                .addHeader("wego-uuid", "")
                .addHeader("bundle_id", "")
                .addHeader("X-WG-TRACK-STAFF-ID", "")
                .addHeader("x-wg-module", "indsite_zh")
                .addHeader("Origin", "https://www.wecatalog.cn")
                .addHeader("Referer", "https://www.wecatalog.cn/weshop/search/" + albumId)
                .addHeader("Cookie", config.getCookie())
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IOException("搜索API请求失败，状态码: " + response.code());
            }
            String responseBody = response.body() != null ? response.body().string() : "{}";
            log.info("[搜索] 搜索请求成功, albumId={}, searchValue={}, tagId={}, page={}", albumId, searchValue, tagId, page);
            return parseProducts(responseBody, "new".equals(personalTab), null);
        }
    }

    public boolean hasSearchCondition(String title) {
        return hasText(title);
    }

    private ParseResult parseProducts(String json) throws IOException {
        return parseProducts(json, false, null);
    }

    private ParseResult parseProducts(String json, boolean isNew, Long currentCursor) throws IOException {
        List<Product> rawProducts = new ArrayList<>();
        JsonNode root = objectMapper.readTree(json);

        if (root.path("errcode").asInt(-1) != 0) {
            return new ParseResult(rawProducts, null, false, new StoreInfo());
        }

        JsonNode result = root.path("result");
        JsonNode itemsNode = result.path("items");
        if (!itemsNode.isArray()) {
            return new ParseResult(rawProducts, null, false, parseStoreInfo(result, null, isNew));
        }

        for (JsonNode item : itemsNode) {
            Product product = parseProductItem(item);
            if (product != null) {
                rawProducts.add(product);
            }
        }

        JsonNode pagination = result.path("pagination");
        boolean upstreamLoadMore = !pagination.isMissingNode() && pagination.path("isLoadMore").asBoolean(false);
        List<Product> products = filterProductsByCursor(rawProducts, currentCursor);
        Long nextCursor = resolveNextCursor(pagination, rawProducts, products, currentCursor, upstreamLoadMore);
        boolean isLoadMore = upstreamLoadMore && nextCursor != null;

        log.info("解析到 {} 件商品，cursor={}, isLoadMore={}, nextCursor={}",
                products.size(), currentCursor, isLoadMore, nextCursor);
        return new ParseResult(
                products,
                nextCursor,
                isLoadMore,
                parseStoreInfo(result, itemsNode.size() > 0 ? itemsNode.get(0) : null, isNew)
        );
    }

    private List<Product> filterProductsByCursor(List<Product> products, Long currentCursor) {
        if (products == null || products.isEmpty() || currentCursor == null || currentCursor <= 0) {
            return products == null ? Collections.emptyList() : products;
        }
        List<Product> filtered = new ArrayList<>(products.size());
        for (Product product : products) {
            Long timeStamp = product == null ? null : product.getTimeStamp();
            if (timeStamp == null || timeStamp <= 0 || timeStamp < currentCursor) {
                filtered.add(product);
            }
        }
        return filtered;
    }

    private Long resolveNextCursor(JsonNode pagination,
                                   List<Product> rawProducts,
                                   List<Product> filteredProducts,
                                   Long currentCursor,
                                   boolean upstreamLoadMore) {
        if (!upstreamLoadMore) {
            return null;
        }
        Long cursorFromPagination = readCursorCandidate(pagination, currentCursor);
        if (cursorFromPagination != null) {
            return cursorFromPagination;
        }
        Long cursorFromFiltered = findLastTimestamp(filteredProducts, currentCursor);
        if (cursorFromFiltered != null) {
            return cursorFromFiltered;
        }
        return findLastTimestamp(rawProducts, currentCursor);
    }

    private Long readCursorCandidate(JsonNode pagination, Long currentCursor) {
        if (pagination == null || pagination.isMissingNode()) {
            return null;
        }
        String[] fieldNames = {"nextCursor", "next_cursor", "cursor", "nextTimestamp", "next_timestamp", "timestamp"};
        for (String fieldName : fieldNames) {
            Long candidate = readPositiveLong(pagination.get(fieldName));
            if (isAdvancingCursor(candidate, currentCursor)) {
                return candidate;
            }
        }
        return null;
    }

    private Long findLastTimestamp(List<Product> products, Long currentCursor) {
        if (products == null || products.isEmpty()) {
            return null;
        }
        for (int i = products.size() - 1; i >= 0; i--) {
            Product product = products.get(i);
            Long candidate = product == null ? null : product.getTimeStamp();
            if (isAdvancingCursor(candidate, currentCursor)) {
                return candidate;
            }
        }
        return null;
    }

    private boolean isAdvancingCursor(Long candidate, Long currentCursor) {
        if (candidate == null || candidate <= 0) {
            return false;
        }
        if (currentCursor == null || currentCursor <= 0) {
            return true;
        }
        return candidate < currentCursor;
    }

    private Long readPositiveLong(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        if (node.isNumber()) {
            long value = node.asLong(0L);
            return value > 0 ? value : null;
        }
        String text = node.asText("").trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            long value = Long.parseLong(text);
            return value > 0 ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Product parseProductItem(JsonNode item) {
        String title = item.path("title").asText("").trim();

        Product product = new Product();
        product.setTitle(title);
        product.setTimeStamp(item.path("time_stamp").asLong(0));

        String time = item.path("time").asText("").trim();
        if (!time.isEmpty()) {
            product.setTime(time);
        }

        List<String> imgs = parseImgList(item.path("imgsSrc"));
        if (imgs.isEmpty()) {
            imgs = parseImgList(item.path("imgs"));
            imgs.replaceAll(url -> url.contains("?") ? url.substring(0, url.indexOf("?")) : url);
        }
        product.setImgs(imgs);

        String videoUrl = item.path("videoURL").asText(item.path("videoUrl").asText("")).trim();
        if (!videoUrl.isEmpty()) {
            product.setVideoUrl(videoUrl);
        }

        String price = parsePriceField(item, "itemNamePrice", "price", "itemPrice");
        if (price != null) {
            product.setPrice(price);
        }

        String detailUrl = buildDetailUrl(item);
        product.setId(resolveProductId(item, detailUrl, title, product.getTimeStamp()));
        if (!detailUrl.isEmpty()) {
            product.setDetailUrl(detailUrl);
        }

        List<Map<String, Object>> tags = new ArrayList<>();
        JsonNode tagsNode = item.path("tags");
        if (tagsNode.isArray()) {
            for (JsonNode tagNode : tagsNode) {
                Map<String, Object> tagMap = new LinkedHashMap<>();
                tagMap.put("tagId", tagNode.path("tagId").asLong(0));
                tagMap.put("tagName", tagNode.path("tagName").asText(""));
                tags.add(tagMap);
            }
        }
        product.setTags(tags);
        product.setSkus(parseSkuList(item.path("skus")));
        product.setIsTop(item.path("isTop").asInt());
        int inventory = item.path("inventory").asInt(item.path("stock").asInt(item.path("quantity").asInt(0)));
        if (inventory > 0) {
            product.setInventory(inventory);
        }

        String weight = item.path("weight").asText("").trim();
        if (!weight.isEmpty()) {
            product.setWeight(weight);
        }
        String barcode = item.path("barcode").asText(item.path("barCode").asText("")).trim();
        if (!barcode.isEmpty()) {
            product.setBarcode(barcode);
        }
        String productCode = item.path("productCode").asText(item.path("product_code").asText(item.path("goodsNo").asText(""))).trim();
        if (!productCode.isEmpty()) {
            product.setProductCode(productCode);
        }

        return product;
    }

    private List<Map<String, Object>> parseSkuList(JsonNode node) {
        List<Map<String, Object>> skus = new ArrayList<>();
        if (node == null || !node.isArray()) {
            return skus;
        }
        for (JsonNode skuNode : node) {
            Map<String, Object> skuMap = new LinkedHashMap<>();
            skuMap.put("name", skuNode.path("name").asText(""));
            skuMap.put("formatNum", skuNode.path("formatNum").asText(""));
            skuMap.put("img", skuNode.path("img").asText(""));
            skuMap.put("weight", skuNode.path("weight").asText(""));
            skuMap.put("status", skuNode.path("status").asInt(0));
            skuMap.put("id", skuNode.path("id").asText(""));
            skus.add(skuMap);
        }
        return skus;
    }

    private List<String> parseImgList(JsonNode node) {
        List<String> imgs = new ArrayList<>();
        if (node == null || !node.isArray()) {
            return imgs;
        }
        for (JsonNode img : node) {
            String url = img.asText("").trim();
            if (!url.isEmpty()) {
                imgs.add(url);
            }
        }
        return imgs;
    }

    private String parsePriceField(JsonNode item, String... fields) {
        for (String field : fields) {
            JsonNode node = item.path(field);
            if (node.isMissingNode() || node.isNull()) {
                continue;
            }
            String val = node.asText("").trim();
            if (!val.isEmpty() && !"0".equals(val) && !"0.0".equals(val)) {
                return val;
            }
        }
        return null;
    }

    private boolean matchesTitle(Product product, String title) {
        if (!hasText(title)) {
            return true;
        }
        String keyword = title.trim().toLowerCase(Locale.ROOT);
        String productTitle = product != null && product.getTitle() != null
                ? product.getTitle().toLowerCase(Locale.ROOT)
                : "";
        return productTitle.contains(keyword);
    }

    private boolean matchesTimeRange(Product product, Long startTimestamp, Long endTimestamp) {
        if (startTimestamp == null && endTimestamp == null) {
            return true;
        }
        Long productTimestamp = product == null ? null : product.getTimeStamp();
        if (productTimestamp == null || productTimestamp <= 0) {
            return false;
        }
        if (startTimestamp != null && productTimestamp < startTimestamp) {
            return false;
        }
        if (endTimestamp != null && productTimestamp > endTimestamp) {
            return false;
        }
        return true;
    }

    private Long parseTimeBoundary(String value, boolean startBoundary) {
        if (!hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.matches("\\d{13}")) {
            return Long.parseLong(trimmed);
        }
        if (trimmed.matches("\\d{10}")) {
            return Long.parseLong(trimmed) * 1000L;
        }
        try {
            return Instant.parse(trimmed).toEpochMilli();
        } catch (DateTimeParseException ignored) {
        }

        String normalized = trimmed.replace('/', '-');
        if (normalized.matches("\\d{4}-\\d{2}-\\d{2}")) {
            LocalDate date = LocalDate.parse(normalized, DateTimeFormatter.ofPattern("yyyy-MM-dd"));
            LocalDateTime dateTime = startBoundary ? date.atStartOfDay() : date.atTime(LocalTime.of(23, 59, 59));
            return toEpochMilli(dateTime);
        }
        for (DateTimeFormatter formatter : SUPPORTED_DATE_TIME_FORMATTERS) {
            try {
                return toEpochMilli(LocalDateTime.parse(trimmed, formatter));
            } catch (DateTimeParseException ignored) {
            }
            try {
                return toEpochMilli(LocalDateTime.parse(normalized, formatter));
            } catch (DateTimeParseException ignored) {
            }
        }
        throw new IllegalArgumentException("时间格式不正确，支持 yyyy-MM-dd、yyyy-MM-dd HH:mm:ss 或时间戳");
    }

    private long toEpochMilli(LocalDateTime dateTime) {
        return dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private String buildDetailUrl(JsonNode item) {
        String detailUrl = item.path("link").asText("").trim();
        if (detailUrl.isEmpty()) {
            detailUrl = item.path("href").asText("").trim();
        }
        if (detailUrl.isEmpty()) {
            return "";
        }
        if (detailUrl.startsWith("http://") || detailUrl.startsWith("https://")) {
            return detailUrl;
        }
        if (detailUrl.startsWith("/")) {
            return "https://www.wecatalog.cn" + detailUrl;
        }
        return "https://www.wecatalog.cn/" + detailUrl;
    }

    private String resolveProductId(JsonNode item, String detailUrl, String title, long timeStamp) {
        String goodsId = item.path("goods_id").asText("").trim();
        if (hasText(goodsId)) {
            return goodsId;
        }
        String itemId = item.path("id").asText("").trim();
        if (hasText(itemId)) {
            return itemId;
        }
        if (hasText(detailUrl)) {
            return detailUrl;
        }
        if (hasText(title) || timeStamp > 0) {
            return title + "_" + timeStamp;
        }
        return UUID.randomUUID().toString();
    }

    private StoreInfo parseStoreInfo(JsonNode result, JsonNode firstItem, boolean isNew) {
        StoreInfo storeInfo = new StoreInfo();
        JsonNode targetAlbum = result.path("targetAlbum");
        String storeName = targetAlbum.path("name").asText("").trim();
        if (storeName.isEmpty() && firstItem != null) {
            storeName = firstItem.path("shop_name").asText("").trim();
        }
        String storeAvatar = targetAlbum.path("icon").asText("").trim();
        if (storeAvatar.isEmpty() && firstItem != null) {
            storeAvatar = firstItem.path("user_icon").asText("").trim();
        }
        if (storeAvatar.contains("?")) {
            storeAvatar = storeAvatar.substring(0, storeAvatar.indexOf("?"));
        }
        storeInfo.setStoreName(storeName);
        storeInfo.setStoreAvatar(storeAvatar);

        Integer totalItemCount = readCount(targetAlbum, "totalItemCount");
        Integer newItemCount = readCount(targetAlbum, "newItemCount");

        if (isNew) {
            storeInfo.setNewItemCount(newItemCount);
            storeInfo.setTotalItemCount(totalItemCount);
        } else {
            storeInfo.setNewItemCount(newItemCount);
            storeInfo.setTotalItemCount(totalItemCount);
        }
        return storeInfo;
    }

    private Integer readCount(JsonNode node, String fieldName) {
        JsonNode countNode = node.path(fieldName);
        return countNode.isMissingNode() || countNode.isNull() ? null : countNode.asInt(0);
    }

    private Integer countQueryProducts(String albumId,
                                       Long tagId,
                                       boolean isNew,
                                       String title,
                                       String startDate,
                                       String endDate) {
        int total = 0;
        Set<String> uniqueProductIds = new HashSet<>();
        Long cursor = null;
        int page = 0;
        Long startTimestamp = parseTimeBoundary(startDate, true);
        Long endTimestamp = parseTimeBoundary(endDate, false);
        if (startTimestamp != null && endTimestamp != null && startTimestamp > endTimestamp) {
            throw new IllegalArgumentException("开始时间不能大于结束时间");
        }
        try {
            while (page < 200) {
                ParseResult result = fetchProducts(albumId, cursor, tagId, isNew);
                List<Product> items = result.items();
                if (items == null || items.isEmpty()) {
                    break;
                }
                for (Product product : items) {
                    if (!matchesTitle(product, title)) {
                        continue;
                    }
                    if (!matchesTimeRange(product, startTimestamp, endTimestamp)) {
                        continue;
                    }
                    if (uniqueProductIds.add(buildProductUniqueKey(product))) {
                        total++;
                    }
                }
                if (!result.isLoadMore() || result.nextCursor() == null) {
                    break;
                }
                cursor = result.nextCursor();
                page++;
            }
            return total;
        } catch (Exception e) {
            log.warn("统计查询商品数量失败, albumId={}, tagId={}, isNew={}, error={}",
                    albumId, tagId, isNew, e.getMessage());
            return null;
        }
    }

    private String buildProductUniqueKey(Product product) {
        if (product == null) {
            return UUID.randomUUID().toString();
        }
        if (hasText(product.getId())) {
            return product.getId();
        }
        if (hasText(product.getDetailUrl())) {
            return product.getDetailUrl();
        }
        String title = product.getTitle() == null ? "" : product.getTitle();
        Long timeStamp = product.getTimeStamp() == null ? 0L : product.getTimeStamp();
        return title + "_" + timeStamp;
    }

    private Integer countProducts(String albumId, boolean isNew) {
        int total = 0;
        Long cursor = null;
        int page = 0;
        try {
            while (page < 200) {
                ParseResult result = fetchProducts(albumId, cursor, null, isNew);
                List<Product> items = result.items();
                if (items == null || items.isEmpty()) {
                    break;
                }
                total += items.size();
                if (!result.isLoadMore() || result.nextCursor() == null) {
                    break;
                }
                cursor = result.nextCursor();
                page++;
            }
            return total;
        } catch (Exception e) {
            log.warn("统计店铺商品数量失败, albumId={}, isNew={}, error={}", albumId, isNew, e.getMessage());
            return null;
        }
    }

    private int defaultCount(Integer value) {
        return value == null ? 0 : value;
    }

    public TagResult fetchTags(String albumId) throws IOException {
        ProductFetchConfigVO config = getProductFetchConfig();
        Request request = new Request.Builder()
                .url(config.getTagsApi() + albumId)
                .get()
                .addHeader("User-Agent", "Mozilla/5.0 (iPhone; CPU iPhone OS 18_5 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.5 Mobile/15E148 Safari/604.1")
                .addHeader("Accept", "application/json, text/plain, */*")
                .addHeader("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                .addHeader("Cookie", config.getCookie())
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IOException("Tags API 请求失败，状态码: " + response.code());
            }
            String body = response.body() != null ? response.body().string() : "{}";
            return parseTagResult(body);
        }
    }

    private TagResult parseTagResult(String json) throws IOException {
        TagResult result = new TagResult();
        result.setTags(new ArrayList<>());
        result.setGroups(new ArrayList<>());

        JsonNode root = objectMapper.readTree(json);
        if (root.path("errcode").asInt(-1) != 0) {
            log.warn("Tags API 返回错误: {}", root.path("errmsg").asText());
            return result;
        }

        JsonNode resultNode = root.path("result");

        JsonNode allTagsNode = resultNode.path("allTags");
        if (allTagsNode.isArray()) {
            for (JsonNode node : allTagsNode) {
                Tag tag = new Tag();
                tag.setTagId(node.path("tagId").asLong());
                tag.setTagName(node.path("tagName").asText(""));
                tag.setItemCount(node.path("itemCount").asInt(0));
                String img = node.path("tagImage").asText("").trim();
                if (!img.isEmpty()) {
                    tag.setTagImage(img.contains("?") ? img.substring(0, img.indexOf("?")) : img);
                }
                result.getTags().add(tag);
            }
        }

        JsonNode tagGroupsNode = resultNode.path("tagGroups");
        if (tagGroupsNode.isArray()) {
            for (JsonNode node : tagGroupsNode) {
                TagGroup group = new TagGroup();
                group.setGroupId(node.path("groupId").asLong());
                group.setGroupName(node.path("groupName").asText(""));
                group.setTagCount(node.path("tagCount").asInt(0));
                List<Long> childrenTag = new ArrayList<>();
                JsonNode childrenNode = node.path("childrenTag");
                if (childrenNode.isArray()) {
                    for (JsonNode childId : childrenNode) {
                        childrenTag.add(childId.asLong());
                    }
                }
                group.setChildrenTag(childrenTag);
                result.getGroups().add(group);
            }
        }

        log.info("获取到 {} 个二级标签, {} 个一级分组", result.getTags().size(), result.getGroups().size());
        return result;
    }

    public static class ParseResult {
        private final List<Product> items;
        private final Long nextCursor;
        private final boolean isLoadMore;
        private final StoreInfo storeInfo;

        public ParseResult(List<Product> items, Long nextCursor, boolean isLoadMore, StoreInfo storeInfo) {
            this.items = items;
            this.nextCursor = nextCursor;
            this.isLoadMore = isLoadMore;
            this.storeInfo = storeInfo;
        }

        public List<Product> items() {
            return items;
        }

        public Long nextCursor() {
            return nextCursor;
        }

        public boolean isLoadMore() {
            return isLoadMore;
        }

        public StoreInfo getStoreInfo() {
            return storeInfo;
        }
    }

    @Data
    public static class StoreInfo {
        private String albumId;
        private String storeName;
        private String storeAvatar;
        private Integer newItemCount;
        private Integer totalItemCount;
    }

    @Data
    private static class CachedStoreStats {
        private final Integer totalItemCount;
        private final Integer newItemCount;
        private final long expireAt;
    }

    @Data
    public static class TagResult {
        private List<Tag> tags;
        private List<TagGroup> groups;
    }
}
