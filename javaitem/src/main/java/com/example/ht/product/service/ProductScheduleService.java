package com.example.ht.product.service;

import com.example.ht.product.entity.ProductSchedule;

import java.util.List;

/**
 * 商品定时上下架服务（50.1-7）
 *
 * <p>写入（登记）由 ProductBatchManageService.batchScheduleProducts 完成；
 * 本服务负责"到期扫描 + 单条执行（含并发认领）"与商家侧查询/取消。
 * 扫描循环由 ProductScheduleScanTask 编排（保证 executeOne 经由 Spring 代理，事务生效）。</p>
 *
 * @author ht
 * @since 2026-09-04
 */
public interface ProductScheduleService {
    List<ProductSchedule> listByProduct(Long userId, Long productId);

    /**
     * 查询到期待执行任务ID（status=0 且 execute_time <= now，按计划时间升序）
     *
     * @param limit 单轮上限
     * @return 任务ID列表（可为空）
     */
    List<Long> findDueScheduleIds(int limit);

    /**
     * 执行单条定时任务（@Transactional）：认领(0→1) + 上/下架 + 置已执行(2)
     *
     * @param scheduleId 任务ID
     */
    void executeOne(Long scheduleId);

    /**
     * 商家查询自己的定时任务
     *
     * @param userId 商家ID
     * @param status 状态筛选（null-全部）
     * @param limit 数量上限（默认100）
     * @return 定时任务记录（按计划时间倒序）
     */
    List<ProductSchedule> listByUser(Long userId, Integer status, Integer limit);

    /**
     * 取消未执行的定时任务（仅能取消自己的待执行任务）
     *
     * @param userId 商家ID
     * @param scheduleIds 任务ID列表
     * @return 实际取消条数
     */
    int cancel(Long userId, List<Long> scheduleIds);
}
