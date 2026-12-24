package com.example.ht.dto;

import lombok.Data;

/**
 * 管理后台 - 同步规则列表项VO
 *
 * @author ht
 */
@Data
public class AdminSyncRuleVO {

    private Long id;
    private Long userId;
    private String userNickname;
    private String userAvatarUrl;
    private String sourceShopAvatarUrl;
    private Long sourceShopId;
    private String sourceShopName;
    private Integer enableNewProductSync;
    private Integer enableDeleteSync;
    private Integer enableAutoUpdate;
    private Integer syncStatus;
    private Long pendingSyncCount;
    private Long successSyncCount;
    private Long failedSyncCount;
    private String lastSyncTime;
    private String createTime;
}
