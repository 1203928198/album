package com.example.ht.productsync.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.product.entity.Product;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.productsync.entity.ProductSyncBatch;
import com.example.ht.productsync.entity.ProductSyncRecord;
import com.example.ht.productsync.mapper.ProductSyncBatchMapper;
import com.example.ht.productsync.mapper.ProductSyncRecordMapper;
import com.example.ht.productsync.service.ProductSyncStatsService;
import com.example.ht.user.entity.User;
import com.example.ht.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 产品同步统计查询实现。
 *
 * <p>概览统计基于 {@code product_sync_record} / {@code product_sync_batch}
 * 实时聚合，统计口径：成功/失败/待同步记录数、新增/更新/下架类型数、
 * 运行中/等待中/已完成任务数，以及同步水位（最后同步ID、最后同步时间等）。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductSyncStatsServiceImpl implements ProductSyncStatsService {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE_ONLY = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final ProductSyncRecordMapper recordMapper;
    private final ProductSyncBatchMapper batchMapper;
    private final ProductMapper productMapper;
    private final UserService userService;

    /** 统计快照时间（refresh 时更新），用于展示 snapshotUpdateTime */
    private volatile LocalDateTime snapshotTime;

    @Override
    public Map<String, Object> overview(Long serviceId, String dateType, String startDate, String endDate) {
        TimeRange range = resolveTimeRange(dateType, startDate, endDate);
        Map<String, Object> result = new LinkedHashMap<>();

        // 总产品数：同步对象总量（包含已删除，需同步到 ES 移除）
        long totalProducts = productMapper.countAllIncludeDeleted(null);
        result.put("totalProducts", totalProducts);

        long success = recordMapper.countByStatus(serviceId, ProductSyncRecord.STATUS_SUCCESS, range.start, range.end);
        long pending = recordMapper.countByStatus(serviceId, ProductSyncRecord.STATUS_PENDING, range.start, range.end);
        long failed = recordMapper.countByStatus(serviceId, ProductSyncRecord.STATUS_FAILED, range.start, range.end);
        result.put("successProducts", success);
        result.put("pendingProducts", pending);
        result.put("failedProducts", failed);

        // 成功率：成功数 /（成功数+失败数），保留 1 位小数
        double successRate = (success + failed) > 0
                ? Math.round(success * 1000.0 / (success + failed)) / 10.0 : 0.0;
        result.put("successRate", successRate);

        // 新增/更新/下架
        Map<String, Object> typeStats = new LinkedHashMap<>();
        typeStats.put("createdProducts", recordMapper.countByType(serviceId, ProductSyncRecord.TYPE_CREATE, range.start, range.end));
        typeStats.put("updatedProducts", recordMapper.countByType(serviceId, ProductSyncRecord.TYPE_UPDATE, range.start, range.end));
        typeStats.put("removedProducts", recordMapper.countByType(serviceId, ProductSyncRecord.TYPE_REMOVE, range.start, range.end));
        result.put("typeStats", typeStats);

        List<Map<String, Object>> categoryRaw = recordMapper.countByCategoryAndStatus(serviceId, range.start, range.end);
        Map<Object, Map<String, Object>> categoryStatsMap = new LinkedHashMap<>();
        for (Map<String, Object> row : categoryRaw) {
            Object cid = row.get("categoryId") == null ? "uncategorized" : row.get("categoryId");
            categoryStatsMap.computeIfAbsent(cid, k -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("categoryId", cid);
                m.put("categoryName", cid == null || "uncategorized".equals(cid) ? "未分类" : "分类-" + cid);
                m.put("total", 0L);
                m.put("success", 0L);
                m.put("pending", 0L);
                m.put("failed", 0L);
                return m;
            });
            String st = String.valueOf(row.get("status"));
            long cnt = ((Number) row.get("cnt")).longValue();
            Map<String, Object> slot = categoryStatsMap.get(cid);
            slot.put("total", ((Number) slot.get("total")).longValue() + cnt);
            if (ProductSyncRecord.STATUS_SUCCESS.equals(st)) {
                slot.put("success", ((Number) slot.get("success")).longValue() + cnt);
            } else if (ProductSyncRecord.STATUS_PENDING.equals(st)) {
                slot.put("pending", ((Number) slot.get("pending")).longValue() + cnt);
            } else if (ProductSyncRecord.STATUS_FAILED.equals(st)) {
                slot.put("failed", ((Number) slot.get("failed")).longValue() + cnt);
            }
        }
        result.put("categoryStats", new ArrayList<>(categoryStatsMap.values()));

        // 任务状态
        result.put("runningTasks", batchMapper.countByStatus(serviceId, ProductSyncBatch.STATUS_RUNNING, range.start, range.end));
        result.put("pendingTasks", batchMapper.countByStatus(serviceId, ProductSyncBatch.STATUS_PENDING, range.start, range.end));
        result.put("completedTasks", batchMapper.countByStatus(serviceId, ProductSyncBatch.STATUS_COMPLETED, range.start, range.end));

        // 水位
        result.put("lastSyncId", recordMapper.maxId(serviceId, range.start, range.end));
        result.put("lastSyncTime", recordMapper.maxSyncTime(serviceId, range.start, range.end));
        LocalDateTime lastUpdate = recordMapper.maxUpdateTime(serviceId, range.start, range.end);
        result.put("lastUpdateTime", lastUpdate);
        LocalDateTime snapshot = snapshotTime != null ? snapshotTime : lastUpdate;
        result.put("snapshotUpdateTime", snapshot);
        result.put("stateUpdateTime", snapshot);
        // 实时增量同步，无计划任务
        result.put("nextSyncTime", null);
        return result;
    }

    @Override
    public Map<String, Object> records(Long serviceId, int page, int size, String keyword, Long shopId,
                                       String status, String syncType, String dateType,
                                       String startDate, String endDate) {
        TimeRange range = resolveTimeRange(dateType, startDate, endDate);
        LambdaQueryWrapper<ProductSyncRecord> wrapper = new LambdaQueryWrapper<>();
        if (serviceId != null) {
            wrapper.eq(ProductSyncRecord::getServiceId, serviceId);
        }
        if (hasText(status)) {
            wrapper.eq(ProductSyncRecord::getSyncStatus, status);
        }
        if (hasText(syncType)) {
            wrapper.eq(ProductSyncRecord::getSyncType, syncType);
        }
        if (shopId != null) {
            wrapper.eq(ProductSyncRecord::getShopId, shopId);
        }
        if (hasText(keyword)) {
            Long keywordId = parseLong(keyword.trim());
            wrapper.and(w -> {
                boolean first = true;
                if (keywordId != null) {
                    w.eq(ProductSyncRecord::getProductId, keywordId);
                    first = false;
                }
                if (hasText(keyword.trim())) {
                    if (!first) {
                        w.or();
                    }
                    w.like(ProductSyncRecord::getProductName, keyword.trim())
                            .or()
                            .like(ProductSyncRecord::getShopName, keyword.trim());
                }
            });
        }
        if (range.start != null) {
            wrapper.ge(ProductSyncRecord::getSyncTime, range.start);
        }
        if (range.end != null) {
            wrapper.le(ProductSyncRecord::getSyncTime, range.end);
        }
        wrapper.orderByDesc(ProductSyncRecord::getSyncTime)
                .orderByDesc(ProductSyncRecord::getId);

        Page<ProductSyncRecord> pageResult = recordMapper.selectPage(new Page<>(page, size), wrapper);

        List<ProductSyncRecord> rawRecords = pageResult.getRecords();
        Set<Long> shopIds = rawRecords.stream()
                .map(ProductSyncRecord::getShopId)
                .filter(id -> id != null && id > 0)
                .collect(Collectors.toSet());

        Map<Long, User> userMap = new HashMap<>();
        if (!shopIds.isEmpty()) {
            userMap = userService.listByIds(shopIds).stream()
                    .collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a));
        }

        List<Map<String, Object>> enriched = new ArrayList<>();
        for (ProductSyncRecord r : rawRecords) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", r.getId());
            item.put("serviceId", r.getServiceId());
            item.put("productId", r.getProductId());
            item.put("productName", r.getProductName());
            item.put("shopId", r.getShopId());
            item.put("shopName", r.getShopName());
            item.put("syncType", r.getSyncType());
            item.put("syncStatus", r.getSyncStatus());
            item.put("syncTime", r.getSyncTime());
            item.put("errorType", r.getErrorType());
            item.put("errorMessage", r.getErrorMessage());
            item.put("createTime", r.getCreateTime());
            item.put("updateTime", r.getUpdateTime());

            User seller = r.getShopId() != null ? userMap.get(r.getShopId()) : null;
            if (seller != null) {
                item.put("sellerNickname", seller.getNickname());
                item.put("sellerAvatar", seller.getAvatarUrl() != null ? seller.getAvatarUrl() : seller.getAvatarName());
            } else {
                item.put("sellerNickname", null);
                item.put("sellerAvatar", null);
            }
            enriched.add(item);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("records", enriched);
        data.put("total", pageResult.getTotal());
        return data;
    }

    @Override
    public Map<String, Object> tasks(Long serviceId, int page, int size, String type, String status,
                                     String dateType, String startDate, String endDate) {
        TimeRange range = resolveTimeRange(dateType, startDate, endDate);
        LambdaQueryWrapper<ProductSyncBatch> wrapper = new LambdaQueryWrapper<>();
        if (serviceId != null) {
            wrapper.eq(ProductSyncBatch::getServiceId, serviceId);
        }
        if (hasText(type)) {
            wrapper.eq(ProductSyncBatch::getBatchType, type);
        }
        if (hasText(status)) {
            wrapper.eq(ProductSyncBatch::getBatchStatus, status);
        }
        if (range.start != null) {
            wrapper.ge(ProductSyncBatch::getStartTime, range.start);
        }
        if (range.end != null) {
            wrapper.le(ProductSyncBatch::getStartTime, range.end);
        }
        wrapper.orderByDesc(ProductSyncBatch::getStartTime)
                .orderByDesc(ProductSyncBatch::getId);

        Page<ProductSyncBatch> pageResult = batchMapper.selectPage(new Page<>(page, size), wrapper);
        List<Map<String, Object>> records = pageResult.getRecords().stream().map(b -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("taskId", b.getId());
            m.put("type", b.getBatchType());
            m.put("status", b.getBatchStatus());
            m.put("totalCount", b.getTotalCount());
            m.put("successCount", b.getSuccessCount());
            m.put("failedCount", b.getFailedCount());
            m.put("startTime", b.getStartTime());
            m.put("endTime", b.getEndTime());
            m.put("errorMessage", b.getErrorMessage());
            return m;
        }).collect(Collectors.toList());

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("records", records);
        data.put("total", pageResult.getTotal());
        return data;
    }

    @Override
    public Map<String, Object> refresh(Long serviceId, String dateType, String startDate, String endDate) {
        snapshotTime = LocalDateTime.now();
        return overview(serviceId, dateType, startDate, endDate);
    }

    // ==================== 内部方法 ====================

    private boolean hasText(String s) {
        return s != null && !s.trim().isEmpty();
    }

    private Long parseLong(String s) {
        try {
            return Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private TimeRange resolveTimeRange(String dateType, String startDate, String endDate) {
        if (dateType == null || dateType.isEmpty() || "total".equalsIgnoreCase(dateType)) {
            return new TimeRange(null, null);
        }
        LocalDate today = LocalDate.now();
        switch (dateType.toLowerCase()) {
            case "today":
                return new TimeRange(today.atStartOfDay(), LocalDateTime.now());
            case "yesterday":
                return new TimeRange(today.minusDays(1).atStartOfDay(), today.atStartOfDay().minusNanos(1));
            case "last7days":
                return new TimeRange(today.minusDays(6).atStartOfDay(), LocalDateTime.now());
            case "last30days":
                return new TimeRange(today.minusDays(29).atStartOfDay(), LocalDateTime.now());
            case "custom":
            default:
                return new TimeRange(parseDateTime(startDate), parseDateTime(endDate));
        }
    }

    private LocalDateTime parseDateTime(String text) {
        if (!hasText(text)) {
            return null;
        }
        try {
            String trimmed = text.trim();
            if (trimmed.length() <= 10) {
                return LocalDate.parse(trimmed, DATE_ONLY).atStartOfDay();
            }
            return LocalDateTime.parse(trimmed, DATE_TIME);
        } catch (Exception e) {
            log.warn("解析时间失败: {}", text);
            return null;
        }
    }

    /** 统计时间范围，start/end 可为 null 表示不限制 */
    private static final class TimeRange {
        private final LocalDateTime start;
        private final LocalDateTime end;

        private TimeRange(LocalDateTime start, LocalDateTime end) {
            this.start = start;
            this.end = end;
        }
    }
}