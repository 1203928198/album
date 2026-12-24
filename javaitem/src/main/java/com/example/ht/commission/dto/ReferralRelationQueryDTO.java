package com.example.ht.commission.dto;

import lombok.Data;

/**
 * 管理端-推荐关系分页列表查询 DTO（关系列表独立页）
 *
 * @author BlackJack
 * @date 2026-10-23
 */
@Data
public class ReferralRelationQueryDTO {

    /** 关键词：匹配下级或推荐人的 用户ID/昵称/手机号 */
    private String keyword;

    /** 页码 */
    private Integer page = 1;

    /** 每页数量 */
    private Integer pageSize = 10;
}
