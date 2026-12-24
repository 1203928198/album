package com.example.ht.membership.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 代理商信息VO
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
public class AgentInfoVO {

    /**
     * 代理商记录ID
     */
    private Long id;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 代理商套餐ID
     */
    private Long agentPackageId;

    /**
     * 代理商套餐名称
     */
    private String agentPackageName;

    /**
     * 批发折扣率
     */
    private BigDecimal discountRate;

    /**
     * 状态：0-禁用，1-启用
     */
    private Integer status;

    /**
     * 成为代理商时间
     */
    private LocalDateTime becomeTime;

    /**
     * 代理商等级：1=一级代理商，2=二级代理商
     */
    private Integer agentLevel;

    /**
     * 代理商资格过期时间（NULL表示永久）
     */
    private LocalDateTime expireTime;

    /**
     * 总卡密数量
     */
    private Integer totalCardCount;

    /**
     * 已激活卡密数量
     */
    private Integer activatedCardCount;

    /**
     * 可用卡密数量
     */
    private Integer availableCardCount;
}
