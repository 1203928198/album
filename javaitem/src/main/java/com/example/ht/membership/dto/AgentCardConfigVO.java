package com.example.ht.membership.dto;

import lombok.Data;

/**
 * 代理商套餐卡密配置VO
 * 用于展示代理商套餐包含的会员卡密配置
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
public class AgentCardConfigVO {

    /**
     * 配置ID
     */
    private Long id;

    /**
     * 会员套餐ID
     */
    private Long membershipPackageId;

    /**
     * 会员套餐名称
     */
    private String membershipPackageName;

    /**
     * 卡密数量
     */
    private Integer cardCount;

    /**
     * 卡密类型：1=会员卡密，2=代理商卡密
     */
    private Integer cardType;

    /**
     * 目标代理商套餐ID（cardType=2时）
     */
    private Long targetAgentPackageId;

    /**
     * 目标代理商套餐名称（cardType=2时）
     */
    private String targetAgentPackageName;
}
