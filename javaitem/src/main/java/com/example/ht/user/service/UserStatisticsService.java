package com.example.ht.user.service;

import com.example.ht.user.dto.UserStatisticsDTO;
import com.example.ht.user.dto.SellerStatisticsDTO;

/**
 * 用户统计服务接口
 *
 * @author ht
 * @since 2025-12-06
 */
public interface UserStatisticsService {

    /**
     * 获取用户统计数据
     *
     * @param userId 用户ID
     * @return 用户统计数据
     */
    UserStatisticsDTO getUserStatistics(Long userId);

    /**
     * 获取卖家统计数据
     *
     * @param userId 用户ID（卖家ID）
     * @return 卖家统计数据
     */
    SellerStatisticsDTO getSellerStatistics(Long userId);

    /**
     * 获取卖家统计数据（支持日期范围过滤）
     *
     * @param userId 用户ID（卖家ID）
     * @param dateRange 日期范围: today/yesterday/week/month/last7days/last30days/custom
     * @return 卖家统计数据
     */
    SellerStatisticsDTO getSellerStatistics(Long userId, String dateRange);

    /**
     * 获取卖家统计数据（支持自定义时间窗口）
     *
     * <p>时间窗统一支持：today 今日 / yesterday 昨日 / week|last7days 近7日 /
     * month|last30days 近30日 / custom 按 startDate~endDate（yyyy-MM-dd，含当天）。</p>
     *
     * @param userId    用户ID（卖家ID）
     * @param dateRange 日期范围标识，见上
     * @param startDate 自定义开始日期 yyyy-MM-dd（dateRange=custom 时必填）
     * @param endDate   自定义结束日期 yyyy-MM-dd（dateRange=custom 时必填）
     * @return 卖家统计数据
     */
    SellerStatisticsDTO getSellerStatistics(Long userId, String dateRange, String startDate, String endDate);
}
