package com.example.ht.membership.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;

/**
 * 批发购买卡密请求DTO
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
@Schema(description = "批发购买卡密请求")
public class WholesalePurchaseRequest {

    /**
     * 会员套餐ID
     */
    @NotNull(message = "会员套餐ID不能为空")
    @Schema(description = "会员套餐ID", required = true)
    private Long membershipPackageId;

    /**
     * 购买数量
     */
    @NotNull(message = "购买数量不能为空")
    @Min(value = 1, message = "购买数量至少为1")
    @Schema(description = "购买数量", required = true)
    private Integer quantity;
}
