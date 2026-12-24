package com.example.ht.membership.dto;

import lombok.Data;

/**
 * 套餐权益VO（小程序端使用）
 * 展示套餐包含的权益信息
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
public class PackageBenefitVO {

    /**
     * 权益ID
     */
    private Long benefitId;

    /**
     * 权益名称
     */
    private String benefitName;

    /**
     * 权益图标URL
     */
    private String benefitIcon;

    /**
     * 权益描述
     */
    private String benefitDesc;

    /**
     * 是否启用
     */
    private Boolean isEnabled;

    /**
     * 权益值（如空间大小：300G/1T/无限）
     */
    private String benefitValue;
}
