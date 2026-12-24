package com.example.ht.ocr.service.impl;

import com.example.ht.ocr.mapper.OcrRecordMapper;
import com.example.ht.ocr.service.OcrStatsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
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
@RequiredArgsConstructor
public class OcrStatsServiceImpl implements OcrStatsService {

    private final OcrRecordMapper ocrRecordMapper;

    private static final DateTimeFormatter DT_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DAY_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Override
    public Map<String, Object> overview() {
        Map<String, Object> result = new HashMap<>();

        Map<String, Object> totals = ocrRecordMapper.overviewTotals();
        result.put("pending", toInt(totals.get("pending")));
        result.put("recognized", toInt(totals.get("recognized")));
        result.put("failed", toInt(totals.get("failed")));

        Map<String, Object> typeRaw = ocrRecordMapper.overviewTypeStats();
        Map<String, Object> typeStats = new LinkedHashMap<>();
        typeStats.put("singleMove", toInt(typeRaw.get("singleMove")));
        typeStats.put("oneClickMove", toInt(typeRaw.get("oneClickMove")));
        typeStats.put("autoMove", toInt(typeRaw.get("autoMove")));
        result.put("typeStats", typeStats);

        Map<String, Object> ocrTypeRaw = ocrRecordMapper.overviewOcrTypeStats();
        Map<String, Object> ocrTypeStats = new LinkedHashMap<>();
        ocrTypeStats.put("contactProduct", toInt(ocrTypeRaw.get("contactProduct")));
        ocrTypeStats.put("descPriceMask", toInt(ocrTypeRaw.get("descPriceMask")));
        ocrTypeStats.put("descPriceExtract", toInt(ocrTypeRaw.get("descPriceExtract")));
        ocrTypeStats.put("descContactMask", toInt(ocrTypeRaw.get("descContactMask")));
        ocrTypeStats.put("imageContactMask", toInt(ocrTypeRaw.get("imageContactMask")));
        result.put("ocrTypeStats", ocrTypeStats);

        result.put("esAvailable", true);

        return result;
    }

    @Override
    public Map<String, Object> queryUsers(int page, int size, String keyword, String status,
                                           String startTime, String endTime) {
        int offset = Math.max(0, (page - 1)) * size;

        LocalDateTime startDt = parseDateTime(startTime);
        LocalDateTime endDt = parseDateTime(endTime);

        int total = ocrRecordMapper.selectUsersWithStatsCount(keyword, status, startDt, endDt);
        List<Map<String, Object>> records = ocrRecordMapper.selectUsersWithStats(
                offset, size, keyword, status, startDt, endDt);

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
        int offset = Math.max(0, (page - 1)) * size;

        int total = ocrRecordMapper.selectProductsWithUserCount(keyword, userId, productType, ocrType);
        List<Map<String, Object>> records = ocrRecordMapper.selectProductsWithUser(
                offset, size, keyword, userId, productType, ocrType);

        for (Map<String, Object> row : records) {
            row.put("updateTime", formatDateTime(row.get("updateTime")));
        }

        Map<String, Object> result = new HashMap<>();
        result.put("total", total);
        result.put("records", records);
        return result;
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