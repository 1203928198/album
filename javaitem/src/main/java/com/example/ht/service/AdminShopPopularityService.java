package com.example.ht.service;

import com.example.ht.dto.ShopPopularityDTO;
import com.example.ht.dto.ShopPopularityPageDTO;
import com.example.ht.dto.ShopPopularityQueryDTO;
import com.example.ht.dto.ShopPopularityStatisticsDTO;

import java.util.Collection;
import java.util.Map;

/**
 * 管理端店铺人气服务。
 */
public interface AdminShopPopularityService {

    ShopPopularityPageDTO getPage(ShopPopularityQueryDTO query);

    ShopPopularityStatisticsDTO getStatistics(ShopPopularityQueryDTO query);

    ShopPopularityDTO getByUserId(Long userId);

    Map<Long, ShopPopularityDTO> getByUserIds(Collection<Long> userIds);
}
