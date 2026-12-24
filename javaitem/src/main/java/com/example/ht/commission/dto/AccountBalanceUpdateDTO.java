package com.example.ht.commission.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 账户余额批量更新DTO
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Data
public class AccountBalanceUpdateDTO {

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 更新金额
     */
    private BigDecimal amount;

    /**
     * 当前版本号
     */
    private Integer version;

    public AccountBalanceUpdateDTO() {}

    public AccountBalanceUpdateDTO(Long userId, BigDecimal amount, Integer version) {
        this.userId = userId;
        this.amount = amount;
        this.version = version;
    }
}
