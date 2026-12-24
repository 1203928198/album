package com.example.ht.dto;

import lombok.Data;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * 提现请求数据传输对象
 */
@Data
public class WithdrawRequestDTO {
    
    /**
     * 用户ID
     */
    private Long userId;
    
    /**
     * 账户类型：1-自营账户，2-佣金账户
     */
    @NotNull(message = "账户类型不能为空")
    private Integer accountType;
    
    /**
     * 提现金额
     */
    @NotNull(message = "提现金额不能为空")
    @DecimalMin(value = "0.01", message = "提现金额必须大于0")
    private BigDecimal amount;
    
    /**
     * 银行卡ID
     */
//    @NotNull(message = "银行卡ID不能为空")
    private Long bankCardId;
    
    /**
     * 提现密码
     */
    private String withdrawPassword;
}
