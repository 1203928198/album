package com.example.ht.ocr.service.impl;

import com.example.ht.ocr.mapper.TransferOcrRecordMapper;
import com.example.ht.ocr.service.TransferOcrStatsService;
import com.example.ht.shop.service.ShopLinkDomainConfigService;
import java.net.URI;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class TransferOcrStatsServiceImpl implements TransferOcrStatsService {

    private final TransferOcrRecordMapper ocrRecordMapper;
    private final Executor statsQueryExecutor;
    private final ShopLinkDomainConfigService shopLinkDomainConfigService;

    public TransferOcrStatsServiceImpl(TransferOcrRecordMapper mapper) {
        this(mapper, Runnable::run);
    }

    public TransferOcrStatsServiceImpl(TransferOcrRecordMapper mapper, Executor statsQueryExecutor) {
        this(mapper, statsQueryExecutor, null);
    }

    @Autowired
    public TransferOcrStatsServiceImpl(TransferOcrRecordMapper mapper,
            @Qualifier("ocrStatsQueryExecutor") Executor statsQueryExecutor,
            ShopLinkDomainConfigService shopLinkDomainConfigService) {
        this.ocrRecordMapper = mapper;
        this.statsQueryExecutor = statsQueryExecutor;
        this.shopLinkDomainConfigService = shopLinkDomainConfigService;
    }


    private static final DateTimeFormatter DT_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DAY_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Override
    public Map<String, Object> overview() {
        Map<String, Object> result = new HashMap<>();

        /* 暂停图片调用统计，保留原代码。
        CompletableFuture<Map<String, Object>> callsQuery = CompletableFuture.supplyAsync(
                ocrRecordMapper::imageRecognitionCalls, statsQueryExecutor);
        */
        Map<String, Object> totals = ocrRecordMapper.overviewTotals();
        /*
        Map<String, Object> calls = callsQuery.join();
        result.put("imageCallCount", calls == null ? 0 : toInt(calls.get("imageCallCount")));
        result.put("imageRecognized", calls == null ? 0 : toInt(calls.get("imageRecognized")));
        result.put("imageFailed", calls == null ? 0 : toInt(calls.get("imageFailed")));
        */

        result.put("taskCount", toInt(totals.get("taskCount")));
        result.put("pending", toInt(totals.get("pending")));
        result.put("recognized", toInt(totals.get("recognized")));
        result.put("failed", toInt(totals.get("failed")));

        Map<String, Object> typeRaw = totals;
        Map<String, Object> typeStats = new LinkedHashMap<>();
        typeStats.put("singleTransfer", toInt(typeRaw.get("singleTransfer")));
        typeStats.put("batchTransfer", toInt(typeRaw.get("batchTransfer")));
        typeStats.put("autoTransfer", toInt(typeRaw.get("autoTransfer")));
        result.put("typeStats", typeStats);

        Map<String, Object> ocrTypeRaw = totals;
        Map<String, Object> ocrTypeStats = new LinkedHashMap<>();
        ocrTypeStats.put("contactProduct", toInt(ocrTypeRaw.get("contactProduct")));
        ocrTypeStats.put("descPriceMask", toInt(ocrTypeRaw.get("descPriceMask")));
        ocrTypeStats.put("descPriceExtract", toInt(ocrTypeRaw.get("descPriceExtract")));
        ocrTypeStats.put("descContactMask", toInt(ocrTypeRaw.get("descContactMask")));
        ocrTypeStats.put("imageContactMask", toInt(ocrTypeRaw.get("imageContactMask")));
        result.put("ocrTypeStats", ocrTypeStats);

        return result;
    }

    @Override
    public Map<String, Object> queryUsers(int page, int size, String keyword, String status,
                                           String startTime, String endTime) {
        size = Math.max(1, Math.min(size, 200));
        int offset = Math.max(0, page - 1) * size;

        LocalDateTime startDt = parseDateTime(startTime);
        LocalDateTime endDt = parseDateTime(endTime);

        int total = ocrRecordMapper.selectUsersWithStatsCount(keyword, status, startDt, endDt);
        List<Map<String, Object>> records = total == 0 ? java.util.Collections.emptyList()
                : ocrRecordMapper.selectUsersWithStats(offset, size, keyword, status, startDt, endDt);

        for (Map<String, Object> row : records) {
            row.put("pendingProducts", toInt(row.get("pendingProducts")));
            row.put("recognizedProducts", toInt(row.get("recognizedProducts")));
            row.put("failedProducts", toInt(row.get("failedProducts")));
            row.put("lastRecognizeTime", formatDateTime(row.get("lastRecognizeTime")));
        }

        Map<String, Object> result = new HashMap<>();
        result.put("total", total);
        result.put("records", records);
        return result;
    }

    @Override
    public Map<String, Object> queryProducts(int page, int size, String keyword, String userId,
                                              String productType, String ocrType) {
        return productsInternal(page,size,keyword,userId,productType,ocrType,true);
    }
    @Override public Map<String,Object> productPage(int page,int size,String keyword,String userId,String productType,String ocrType) {
        return productsInternal(page,size,keyword,userId,productType,ocrType,false);
    }
    @Override public Map<String,Object> productResults(Long taskId) {
        List<Map<String,Object>> details=ocrRecordMapper.selectProductResults(java.util.Collections.singletonList(taskId));
        return java.util.Collections.singletonMap("resultRecords",details==null?java.util.Collections.emptyList():details);
    }
    @Override public Map<String,Object> productPage(int page,int size,com.example.ht.ocrstats.ProductSearchFilter search) {
        return productsInternal(page,size,null,null,null,null,false,search);
    }
    private Map<String,Object> productsInternal(int page,int size,String keyword,String userId,String productType,String ocrType,boolean withDetails) {
        return productsInternal(page,size,keyword,userId,productType,ocrType,withDetails,null);
    }
    private Map<String,Object> productsInternal(int page,int size,String keyword,String userId,String productType,String ocrType,boolean withDetails,com.example.ht.ocrstats.ProductSearchFilter search) {
        size = Math.max(1, Math.min(size, 200));
        int offset = Math.max(0, page - 1) * size;

        CompletableFuture<Integer> totalQuery = withDetails ? CompletableFuture.supplyAsync(
                () -> ocrRecordMapper.selectProductsWithUserCount(keyword, userId, productType, ocrType),
                statsQueryExecutor) : CompletableFuture.completedFuture(null);
        List<Map<String, Object>> records = search == null ? ocrRecordMapper.selectProductsWithUser(
                offset, size, keyword, userId, productType, ocrType) : ocrRecordMapper.selectFilteredProductsWithUser(offset,size,search);

        completeSourceProductLinks(records);

        List<Long> taskIds = records.stream().map(row -> Long.valueOf(row.get("ocrTaskId").toString()))
                .collect(java.util.stream.Collectors.toList());
        Map<String, List<Map<String, Object>>> resultsByTask = new HashMap<>();
        if (withDetails && !taskIds.isEmpty()) {
            for (Map<String, Object> detail : ocrRecordMapper.selectProductResults(taskIds)) {
                Map<String, Object> result = new LinkedHashMap<>(detail);
                result.remove("taskId");
                result.put("recognizeTime", formatDateTime(detail.get("recognizeTime")));
                resultsByTask.computeIfAbsent(detail.get("taskId").toString(), key -> new java.util.ArrayList<>()).add(result);
            }
        }
        for (Map<String, Object> row : records) {
            row.put("updateTime", formatDateTime(row.get("updateTime")));
            row.put("resultRecords", resultsByTask.getOrDefault(row.get("ocrTaskId").toString(), java.util.Collections.emptyList()));
        }

        Map<String, Object> result = new HashMap<>();
        result.put("total", totalQuery.join());
        result.put("records", records);
        return result;
    }

    // 转存任务已持久化原商品ID。按平台现有分享路由组装地址，新旧任务共用，
    // 每页仅读取一次域名配置，不为每个商品或每张图片重复查询。
    private void completeSourceProductLinks(List<Map<String, Object>> records) {
        List<Map<String, Object>> missing = records.stream()
                .filter(row -> !isHttpUrl(row.get("productLink")))
                .filter(row -> sourceProductId(row) != null)
                .collect(java.util.stream.Collectors.toList());
        if (missing.isEmpty()) return;
        if (shopLinkDomainConfigService == null) {
            throw new IllegalStateException("OCR source link domain service is not configured");
        }
        String baseUrl = shopLinkDomainConfigService.getDefaultBaseUrl();
        if (!isHttpUrl(baseUrl)) {
            log.warn("[转存OCR统计] 平台分享域名未配置或无效，无法生成原商品链接");
            return;
        }
        URI base = URI.create(baseUrl.trim());
        if (base.getRawQuery() != null || base.getRawFragment() != null || base.getRawUserInfo() != null) {
            log.warn("[转存OCR统计] 平台分享域名含查询参数、片段或用户信息，无法生成原商品链接");
            return;
        }
        String prefix = baseUrl.trim().replaceAll("/+$", "")
                + "/#/subpages/shop/productDetail/productDetail?id=";
        for (Map<String, Object> row : missing) {
            row.put("productLink", prefix + sourceProductId(row));
        }
    }

    private static String sourceProductId(Map<String, Object> row) {
        Object value = row.get("sourceProductId");
        if (value == null) return null;
        String id = value.toString().trim();
        if (!id.matches("[1-9][0-9]{0,18}")) return null;
        try {
            return Long.parseLong(id) > 0 ? id : null;
        } catch (NumberFormatException invalidId) {
            return null;
        }
    }

    private static boolean isHttpUrl(Object value) {
        if (value == null) return false;
        try {
            URI uri = URI.create(value.toString().trim());
            return ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null && uri.getRawUserInfo() == null;
        } catch (IllegalArgumentException invalidUrl) {
            return false;
        }
    }

    @Override
    public Map<String, Object> trend(String granularity, String startDay, String endDay) {
        String g = StringUtils.hasText(granularity) ? granularity : "day";

        LocalDateTime startDt;
        LocalDateTime endDt;

        if (StringUtils.hasText(startDay)) {
            startDt = LocalDate.parse(startDay, DAY_FORMATTER).atStartOfDay();
        } else {
            startDt = LocalDate.now().minusDays(29).atStartOfDay();
        }
        if (StringUtils.hasText(endDay)) {
            endDt = LocalDate.parse(endDay, DAY_FORMATTER).atTime(LocalTime.MAX);
        } else {
            endDt = LocalDate.now().atTime(LocalTime.MAX);
        }

        List<Map<String, Object>> rawRows = ocrRecordMapper.selectTrend(g, startDt, endDt);

        List<Map<String, Object>> rows = new java.util.ArrayList<>();
        for (Map<String, Object> r : rawRows) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("timeLabel", r.get("timeLabel") != null ? r.get("timeLabel").toString() : "");
            row.put("total", toInt(r.get("total")));
            row.put("hit", toInt(r.get("hit")));
            row.put("fail", toInt(r.get("fail")));
            rows.add(row);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("rows", rows);
        result.put("granularity", g);
        return result;
    }

    private static int toInt(Object val) {
        if (val == null) return 0;
        if (val instanceof Number) return ((Number) val).intValue();
        return Integer.parseInt(val.toString());
    }

    private static LocalDateTime parseDateTime(String s) {
        if (!StringUtils.hasText(s)) return null;
        try {
            return LocalDateTime.parse(s, DT_FORMATTER);
        } catch (Exception e) {
            try {
                return LocalDate.parse(s, DAY_FORMATTER).atStartOfDay();
            } catch (Exception e2) {
                log.warn("无法解析日期: {}", s);
                return null;
            }
        }
    }

    private static String formatDateTime(Object val) {
        if (val == null) return null;
        if (val instanceof LocalDateTime) {
            return ((LocalDateTime) val).format(DT_FORMATTER);
        }
        return val.toString();
    }
}