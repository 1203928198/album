package com.example.ht.commission.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 佣金汇总DTO
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Data
@Schema(description = "佣金汇总信息")
public class CommissionSummaryDTO {

    @Schema(description = "累计佣金")
    private BigDecimal totalCommission;

    @Schema(description = "可提现余额")
    private BigDecimal availableBalance;

    @Schema(description = "冻结余额")
    private BigDecimal frozenBalance;

    @Schema(description = "待结算佣金")
    private BigDecimal pendingCommission;

    @Schema(description = "已提现金额")
    private BigDecimal withdrawnAmount;

    @Schema(description = "本月佣金")
    private BigDecimal monthCommission;

    @Schema(description = "今日佣金")
    private BigDecimal todayCommission;

    @Schema(description = "直推人数")
    private Integer directReferralCount;

    @Schema(description = "间推人数")
    private Integer indirectReferralCount;

    @Schema(description = "总推荐人数")
    private Integer totalReferralCount;

    @Schema(description = "活跃推荐人数")
    private Integer activeReferralCount;
}

