package com.example.ht.commission.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 代理商卡密收益汇总DTO
 * 
 * @author Sky
 * @since 2025-10-23
 */
@Data
@Schema(description = "代理商卡密收益汇总")
public class AgentCardEarningsSummaryDTO {
    
    @Schema(description = "累计收益（所有卡密相关收益总和）")
    private BigDecimal totalEarnings;
    
    @Schema(description = "可提现余额（status=0的收益总和）")
    private BigDecimal availableBalance;
    
    @Schema(description = "已提现金额（status=2的收益总和）")
    private BigDecimal withdrawnAmount;
    
    @Schema(description = "本月收益")
    private BigDecimal monthEarnings;
    
    @Schema(description = "今日收益")
    private BigDecimal todayEarnings;
    
    @Schema(description = "卡密销售收益")
    private BigDecimal cardSaleEarnings;
    
    @Schema(description = "下级分成收益")
    private BigDecimal subordinateEarnings;
    
    @Schema(description = "团队奖励收益")
    private BigDecimal teamRewardEarnings;
}
