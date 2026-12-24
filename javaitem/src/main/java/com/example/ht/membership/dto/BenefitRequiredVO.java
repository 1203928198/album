package com.example.ht.membership.dto;

import lombok.Data;

import java.util.List;

/**
 * 权益不足响应VO
 * 用于权益拦截器返回403时的响应数据
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
public class BenefitRequiredVO {

    /**
     * 所需权益ID
     */
    private Long requiredBenefitId;

    /**
     * 所需权益名称
     */
    private String requiredBenefitName;

    /**
     * 所需权益描述
     */
    private String requiredBenefitDesc;

    /**
     * 所需权益图标
     */
    private String requiredBenefitIcon;

    /**
     * 包含该权益的可购买套餐列表
     */
    private List<MembershipPackageVO> availablePackages;
}
