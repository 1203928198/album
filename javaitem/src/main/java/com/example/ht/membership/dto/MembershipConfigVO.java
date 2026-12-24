package com.example.ht.membership.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 小程序端会员系统配置VO
 * 仅返回前端需要的配置项
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MembershipConfigVO {
    
    /**
     * 代理商功能开关
     */
    private Boolean agentEnabled;
    
    /**
     * 推荐返佣功能开关
     */
    private Boolean commissionEnabled;
}
