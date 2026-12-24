package com.example.ht.dto;

import lombok.Data;

/**
 * 管理后台 - 同步规则查询DTO
 *
 * @author ht
 */
@Data
public class AdminSyncRuleQueryDTO {

    /** 关键词搜索（用户昵称、店铺名称） */
    private String keyword;

    /** 同步状态：0-停用，1-启用 */
    private Integer syncStatus;

    /** 页码，默认1 */
    private Integer page = 1;

    /** 每页大小，默认20 */
    private Integer size = 20;
}
