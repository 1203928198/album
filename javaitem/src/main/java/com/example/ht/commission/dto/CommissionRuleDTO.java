package com.example.ht.commission.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 返佣规则DTO
 * 
 * @author Sky
 * @since 2025-01-20
 */
@Data
@Schema(description = "返佣规则信息")
public class CommissionRuleDTO {

    @Schema(description = "套餐ID")
    private Integer id;

    @Schema(description = "套餐名称")
    private String packageName;

    @Schema(description = "套餐价格")
    private BigDecimal price;

    @Schema(description = "有效期（天）")
    private Integer validDays;

    @Schema(description = "返佣比例（%）")
    private BigDecimal rebateRatio;

    @Schema(description = "预计返佣金额")
    private BigDecimal estimatedRebate;

    @Schema(description = "套餐描述")
    private String description;

    @Schema(description = "状态")
    private Integer status;
}
