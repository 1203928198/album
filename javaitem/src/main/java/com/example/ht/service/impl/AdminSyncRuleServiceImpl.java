package com.example.ht.service.impl;

import com.example.ht.common.PageResult;
import com.example.ht.dto.AdminSyncRuleQueryDTO;
import com.example.ht.dto.AdminSyncRuleStatsVO;
import com.example.ht.dto.AdminSyncRuleVO;
import com.example.ht.service.AdminSyncRuleService;
import com.example.ht.syncstats.AutoSyncReadService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** 管理后台自动转存查询统一读取 ES。 */
@Service
@RequiredArgsConstructor
public class AdminSyncRuleServiceImpl implements AdminSyncRuleService {
    private final AutoSyncReadService esReads;

    @Override
    public PageResult<AdminSyncRuleVO> getSyncRuleList(AdminSyncRuleQueryDTO queryDTO) {
        return esReads.rules(queryDTO);
    }

    @Override
    public AdminSyncRuleVO getSyncRuleDetail(Long id) {
        return esReads.rule(id);
    }

    @Override
    public AdminSyncRuleStatsVO getSyncRuleStats(Long id) {
        return esReads.ruleStats(id);
    }

    @Override
    public AdminSyncRuleStatsVO getGlobalStats() {
        return esReads.stats(null);
    }
}
