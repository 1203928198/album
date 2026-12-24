package com.example.ht.service;

import com.example.ht.common.PageResult;
import com.example.ht.entity.BaseVisitCountAdjustLog;

/**
 * 店铺人气基数调整日志 Service
 *
 * @author ht
 * @since 2026-07-11
 */
public interface BaseVisitCountAdjustLogService {

    /**
     * 保存调整日志
     *
     * @param log 日志实体
     */
    boolean save(BaseVisitCountAdjustLog log);

    /**
     * 分页查询调整历史
     *
     * @param page    页码
     * @param size    每页数量
     * @param keyword 搜索关键词（店铺名/用户名/昵称）
     * @param userId 店主用户ID
     * @param startTime 开始时间，格式 yyyy-MM-dd HH:mm:ss
     * @param endTime 结束时间，格式 yyyy-MM-dd HH:mm:ss
     * @return 分页结果
     */
    PageResult<BaseVisitCountAdjustLog> pageHistory(int page, int size, String keyword,
                                                    Long userId, String startTime, String endTime);
}
