package com.example.ht.membership.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 提现审核配置DTO
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
public class WithdrawalConfigDTO {

    /**
     * 提现审核功能是否启用
     */
    private Boolean reviewEnabled;

    /**
     * 提现审核阈值（元）
     * 提现金额超过此阈值需要审核
     */
    private BigDecimal reviewThreshold;
}
