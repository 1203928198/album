package com.example.ht.membership.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 会员系统配置更新DTO
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MembershipSystemConfigDTO {
    
    /**
     * 代理商功能开关
     */
    private Boolean agentEnabled;
    
    /**
     * 推荐返佣功能开关
     */
    private Boolean commissionEnabled;
    
    /**
     * 提现审核开关
     */
    private Boolean withdrawalReviewEnabled;
    
    /**
     * 提现审核金额阈值（元）
     */
    private BigDecimal withdrawalReviewThreshold;
}
