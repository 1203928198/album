package com.example.ht.productsync.service;

import java.util.Map;

/**
 * 产品同步统计查询
 */
public interface ProductSyncStatsService {

    /**
     * 同步概览统计
     *
     * @param serviceId 同步服务ID，为空统计全部
     * @param dateType  日期类型：total/today/yesterday/last7days/last30days/custom
     * @param startDate 自定义开始时间 yyyy-MM-dd HH:mm:ss
     * @param endDate   自定义结束时间 yyyy-MM-dd HH:mm:ss
     */
    Map<String, Object> overview(Long serviceId, String dateType, String startDate, String endDate);

    /**
     * 同步明细分页
     */
    Map<String, Object> records(Long serviceId, int page, int size, String keyword, Long shopId,
                                String status, String syncType, String dateType,
                                String startDate, String endDate);

    /**
     * 同步任务分页
     */
    Map<String, Object> tasks(Long serviceId, int page, int size, String type, String status,
                              String dateType, String startDate, String endDate);

    /**
     * 强制刷新统计快照
     */
    Map<String, Object> refresh(Long serviceId, String dateType, String startDate, String endDate);
}
