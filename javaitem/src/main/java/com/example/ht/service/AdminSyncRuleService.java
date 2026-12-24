package com.example.ht.service;

import com.example.ht.common.PageResult;
import com.example.ht.dto.AdminSyncRuleQueryDTO;
import com.example.ht.dto.AdminSyncRuleStatsVO;
import com.example.ht.dto.AdminSyncRuleVO;

/**
 * 管理后台 - 同步规则管理Service接口
 *
 * @author ht
 */
public interface AdminSyncRuleService {

    /**
     * 分页查询同步规则列表（关联用户昵称）
     *
     * @param queryDTO 查询条件
     * @return 同步规则分页列表
     */
    PageResult<AdminSyncRuleVO> getSyncRuleList(AdminSyncRuleQueryDTO queryDTO);

    /**
     * 根据ID查询同步规则详情（关联用户昵称）
     *
     * @param id 规则ID
     * @return 同步规则详情
     */
    AdminSyncRuleVO getSyncRuleDetail(Long id);

    /**
     * 根据规则ID查询同步统计数据
     *
     * @param id 规则ID
     * @return 同步统计（待同步、成功、失败数量）
     */
    AdminSyncRuleStatsVO getSyncRuleStats(Long id);

    /** All automatic-transfer rule tasks, with the same counters as rule detail. */
    AdminSyncRuleStatsVO getGlobalStats();
}
