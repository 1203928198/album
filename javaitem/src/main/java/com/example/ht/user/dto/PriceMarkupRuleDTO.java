package com.example.ht.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;

@Data
@Schema(description = "加价规则DTO")
public class PriceMarkupRuleDTO {

    @Schema(description = "加价类型：fixed-固定值，ratio-按比例",
            required = true, allowableValues = {"fixed", "ratio"})
    @NotNull(message = "加价类型不能为空")
    private String priceMarkupType;

    @Schema(description = "固定加价金额（当type=fixed时有效）")
    @DecimalMin(value = "0", message = "加价金额不能小于0")
    private BigDecimal priceMarkupFixed;

    @Schema(description = "按比例加价百分比（当type=ratio时有效）")
    @DecimalMin(value = "0", message = "加价比例不能小于0")
    private BigDecimal priceMarkupRatio;
}