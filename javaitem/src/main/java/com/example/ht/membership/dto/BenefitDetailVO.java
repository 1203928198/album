package com.example.ht.membership.dto;

import lombok.Data;

import java.util.List;

/**
 * 权益详情VO
 * 用于返回权益的详细信息，包含可购买的套餐列表
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
public class BenefitDetailVO {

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
     * 前端页面路径列表
     */
    private List<String> pagePaths;

    /**
     * 后端API路径列表
     */
    private List<String> apiPaths;

    /**
     * 包含该权益的套餐列表
     */
    private List<MembershipPackageVO> availablePackages;
}
