package com.example.ht.membership.dto;

import lombok.Data;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * 提现申请DTO
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
public class WithdrawalApplyDTO {

    /**
     * 提现金额（元）
     */
    @NotNull(message = "提现金额不能为空")
    @DecimalMin(value = "0.01", message = "提现金额必须大于0")
    private BigDecimal amount;

    /**
     * 账户类型：1-自营账户，2-佣金账户
     */
    @NotNull(message = "账户类型不能为空")
    private Integer accountType;

    /**
     * 提现类型：1-银行卡，2-微信
     */
    private Integer withdrawType;

    /**
     * 银行卡ID（提现到银行卡时必填）
     */
    private Long bankCardId;
}
