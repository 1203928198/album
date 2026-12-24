package com.example.ht.service.impl;

import com.example.ht.dto.ShopPopularityDTO;
import com.example.ht.dto.ShopPopularityPageDTO;
import com.example.ht.dto.ShopPopularityQueryDTO;
import com.example.ht.dto.ShopPopularityStatisticsDTO;
import com.example.ht.mapper.AdminShopPopularityMapper;
import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.service.AdminShopPopularityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理端店铺人气服务实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminShopPopularityServiceImpl implements AdminShopPopularityService {

    private static final String GLOBAL_DEFAULT_VISIT_COUNT_KEY = "global_default_visit_count";
    private static final int MAX_PAGE_SIZE = 100;

    private final AdminShopPopularityMapper popularityMapper;
    private final SystemConfigService systemConfigService;

    @Override
    public ShopPopularityPageDTO getPage(ShopPopularityQueryDTO query) {
        ShopPopularityQueryDTO normalizedQuery = normalizeQuery(query);
        int globalBaseVisitCount = getGlobalBaseVisitCount();
        long offset = (long) (normalizedQuery.getPage() - 1) * normalizedQuery.getSize();

        ShopPopularityStatisticsDTO statistics = normalizeStatistics(
                popularityMapper.selectStatistics(normalizedQuery, globalBaseVisitCount));
        List<ShopPopularityDTO> items = popularityMapper.selectPage(
                normalizedQuery, globalBaseVisitCount, offset, normalizedQuery.getSize());

        ShopPopularityPageDTO result = new ShopPopularityPageDTO();
        result.setItems(items);
        result.setTotal(statistics.getMerchantCount());
        result.setPage(normalizedQuery.getPage());
        result.setSize(normalizedQuery.getSize());
        result.setStatistics(statistics);
        return result;
    }

    @Override
    public ShopPopularityStatisticsDTO getStatistics(ShopPopularityQueryDTO query) {
        ShopPopularityQueryDTO normalizedQuery = normalizeQuery(query);
        return normalizeStatistics(popularityMapper.selectStatistics(
                normalizedQuery, getGlobalBaseVisitCount()));
    }

    @Override
    public ShopPopularityDTO getByUserId(Long userId) {
        if (userId == null) {
            return null;
        }
        return popularityMapper.selectByUserId(userId, getGlobalBaseVisitCount());
    }

    @Override
    public Map<Long, ShopPopularityDTO> getByUserIds(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyMap();
        }

        List<ShopPopularityDTO> list =
                popularityMapper.selectByUserIds(userIds, getGlobalBaseVisitCount());
        Map<Long, ShopPopularityDTO> result = new LinkedHashMap<>();
        for (ShopPopularityDTO item : list) {
            if (item != null && item.getUserId() != null) {
                result.put(item.getUserId(), item);
            }
        }
        return result;
    }

    private ShopPopularityQueryDTO normalizeQuery(ShopPopularityQueryDTO query) {
        ShopPopularityQueryDTO result = query == null ? new ShopPopularityQueryDTO() : query;
        result.setPage(result.getPage() == null || result.getPage() < 1 ? 1 : result.getPage());
        result.setSize(result.getSize() == null || result.getSize() < 1
                ? 20 : Math.min(result.getSize(), MAX_PAGE_SIZE));

        if (!StringUtils.hasText(result.getBaseSource())
                || (!"custom".equalsIgnoreCase(result.getBaseSource())
                && !"global".equalsIgnoreCase(result.getBaseSource()))) {
            result.setBaseSource("all");
        } else {
            result.setBaseSource(result.getBaseSource().toLowerCase());
        }

        if (!StringUtils.hasText(result.getSortDirection())
                || !"asc".equalsIgnoreCase(result.getSortDirection())) {
            result.setSortDirection("desc");
        } else {
            result.setSortDirection("asc");
        }

        if (!StringUtils.hasText(result.getKeyword())) {
            result.setKeyword(null);
        } else {
            result.setKeyword(result.getKeyword().trim());
        }
        return result;
    }

    private int getGlobalBaseVisitCount() {
        String value = systemConfigService.getConfigValueByKey(GLOBAL_DEFAULT_VISIT_COUNT_KEY);
        if (!StringUtils.hasText(value)) {
            return 0;
        }
        try {
            return Math.max(0, Integer.parseInt(value.trim()));
        } catch (NumberFormatException e) {
            log.warn("全局默认人气基数格式错误: {}", value);
            return 0;
        }
    }

    private ShopPopularityStatisticsDTO normalizeStatistics(ShopPopularityStatisticsDTO statistics) {
        ShopPopularityStatisticsDTO result =
                statistics == null ? new ShopPopularityStatisticsDTO() : statistics;
        result.setMerchantCount(defaultLong(result.getMerchantCount()));
        result.setCustomBaseMerchantCount(defaultLong(result.getCustomBaseMerchantCount()));
        result.setGlobalBaseMerchantCount(defaultLong(result.getGlobalBaseMerchantCount()));
        result.setConfiguredBaseTotal(defaultLong(result.getConfiguredBaseTotal()));
        result.setEffectiveBaseTotal(defaultLong(result.getEffectiveBaseTotal()));
        result.setRealVisitTotal(defaultLong(result.getRealVisitTotal()));
        result.setCurrentPopularityTotal(defaultLong(result.getCurrentPopularityTotal()));
        return result;
    }

    private long defaultLong(Long value) {
        return value == null ? 0L : value;
    }
}
