package com.example.ht.commission.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 佣金状态枚举
 * 
 * @author Sky
 * @since 2025-10-23
 */
@Getter
@AllArgsConstructor
public enum CommissionStatus {
    
    PENDING(0, "待结算"),
    SETTLED(1, "已结算"),
    WITHDRAWN(2, "已提取"),
    SPENT(3, "已消费");
    
    private final Integer code;
    private final String description;
    
    /**
     * 根据代码获取枚举
     */
    public static CommissionStatus getByCode(Integer code) {
        if (code == null) return null;
        for (CommissionStatus status : values()) {
            if (status.getCode().equals(code)) {
                return status;
            }
        }
        return null;
    }
}
