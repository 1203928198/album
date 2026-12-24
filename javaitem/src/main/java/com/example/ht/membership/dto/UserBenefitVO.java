package com.example.ht.membership.dto;

import lombok.Data;

import java.util.List;

/**
 * 用户权益VO
 * 用于返回用户拥有的权益信息
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
public class UserBenefitVO {

    /**
     * 权益ID
     */
    private Long benefitId;

    /**
     * 权益名称
     */
    private String benefitName;

    /**
     * 权益描述
     */
    private String benefitDesc;

    /**
     * 权益图标URL
     */
    private String benefitIcon;

    /**
     * 权益值（如空间大小：300G/1T/无限）
     */
    private String benefitValue;

    /**
     * 前端页面路径列表
     */
    private List<String> pagePaths;

    /**
     * 后端API路径列表
     */
    private List<String> apiPaths;
}
