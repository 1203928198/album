package com.example.ht.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 管理后台 - 同步规则统计VO
 *
 * @author ht
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AdminSyncRuleStatsVO {

    /** 待同步数量 */
    private Long pendingSyncCount;

    /** 同步成功数量 */
    private Long successSyncCount;

    /** 同步失败数量 */
    private Long failedSyncCount;
}
