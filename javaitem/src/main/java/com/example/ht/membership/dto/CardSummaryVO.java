package com.example.ht.membership.dto;

import lombok.Data;

/**
 * 卡密统计VO（按套餐分类）
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
public class CardSummaryVO {

    /**
     * 会员套餐ID
     */
    private Long packageId;

    /**
     * 会员套餐名称
     */
    private String packageName;

    /**
     * 总数量
     */
    private Integer totalCount;

    /**
     * 已激活数量
     */
    private Integer activatedCount;

    /**
     * 可用数量（未激活）
     */
    private Integer availableCount;
}
