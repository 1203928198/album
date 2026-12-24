package com.example.ht.membership.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;

/**
 * 批量获取卡密请求DTO
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
@Schema(description = "批量获取卡密请求")
public class BatchCopyRequest {

    /**
     * 会员套餐ID
     */
    @NotNull(message = "套餐ID不能为空")
    @Schema(description = "会员套餐ID", required = true)
    private Long packageId;

    /**
     * 获取数量
     */
    @NotNull(message = "数量不能为空")
    @Min(value = 1, message = "数量至少为1")
    @Schema(description = "获取数量", required = true)
    private Integer count;
}
