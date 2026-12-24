package com.example.ht.membership.dto;

import lombok.Data;

import javax.validation.constraints.DecimalMax;
import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * 套餐返佣配置DTO（用于批量更新）
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
public class PackageCommissionDTO {

    /**
     * 套餐ID
     */
    @NotNull(message = "套餐ID不能为空")
    private Long packageId;

    /**
     * 返佣比例（百分比，如10.00表示10%）
     */
    @NotNull(message = "返佣比例不能为空")
    @DecimalMin(value = "0", message = "返佣比例不能小于0")
    @DecimalMax(value = "100", message = "返佣比例不能大于100")
    private BigDecimal commissionRate;

    /**
     * 状态：0-禁用，1-启用
     */
    private Integer status;
}
