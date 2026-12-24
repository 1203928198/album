package com.example.ht.dto;

import lombok.Data;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 微信零钱提现请求DTO
 *
 * @author ht
 * @since 2025-12-02
 */
@Data
public class WechatWithdrawRequestDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 账户类型：1-自营账户，2-佣金账户
     */
    @NotNull(message = "账户类型不能为空")
    private Integer accountType;

    /**
     * 提现金额（元）
     */
    @NotNull(message = "提现金额不能为空")
    @DecimalMin(value = "1.0", message = "提现金额不能小于1元")
    private BigDecimal amount;

    /**
     * 提现备注（可选）
     */
    private String remark;

    /**
     * 真实姓名（用于微信企业付款）
     */
    private String realName;
}
