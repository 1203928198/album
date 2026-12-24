package com.example.ht.commission.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 佣金来源类型枚举
 * 
 * @author Sky
 * @since 2025-10-23
 */
@Getter
@AllArgsConstructor
public enum CommissionSourceType {
    
    EMAIL_REGISTER(1, "邮件注册"),
    EMAIL_PURCHASE(2, "邮件购买"),
    MEMBERSHIP_UPGRADE(3, "会员升级返现"),
    PRODUCT_TRADE(4, "商品交易佣金"),
    CARD_SALE(5, "卡密销售佣金"),
    CARD_SUBORDINATE(6, "下级卡密分成"),
    CARD_TEAM_REWARD(7, "团队卡密奖励"),
    CARD_TRANSFER_PAYMENT(8, "代理商购买佣金");
    
    private final Integer code;
    private final String description;
    
    /**
     * 根据代码获取枚举
     */
    public static CommissionSourceType getByCode(Integer code) {
        if (code == null) return null;
        for (CommissionSourceType type : values()) {
            if (type.getCode().equals(code)) {
                return type;
            }
        }
        return null;
    }
    
    /**
     * 获取代理商卡密相关的来源类型
     */
    public static Integer[] getAgentCardSourceTypes() {
        return new Integer[]{
            CARD_SALE.getCode(),
            CARD_SUBORDINATE.getCode(),
            CARD_TEAM_REWARD.getCode()
        };
    }
}
