package com.example.ht.commission.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import javax.validation.constraints.Positive;
import java.math.BigDecimal;

/**
 * 佣金提现申请DTO
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Data
@Schema(description = "佣金提现申请")
public class CommissionWithdrawDTO {

    @Schema(description = "提现金额", required = true)
    @NotNull(message = "提现金额不能为空")
    @Positive(message = "提现金额必须大于0")
    private BigDecimal withdrawAmount;

    @Schema(description = "提现方式：BANK_CARD-银行卡，WECHAT-微信")
    private String withdrawType = "WECHAT";

    @Schema(description = "银行卡ID")
    private Long bankCardId;

    @Schema(description = "备注")
    private String remark;
}

