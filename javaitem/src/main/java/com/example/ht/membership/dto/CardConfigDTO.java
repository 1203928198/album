package com.example.ht.membership.dto;

import lombok.Data;

import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;

/**
 * 卡密配置DTO
 * 用于配置代理商套餐包含的会员卡密数量
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
public class CardConfigDTO {

    /**
     * 会员套餐ID（cardType=1时必填）
     */
    private Long membershipPackageId;

    /**
     * 卡密数量
     */
    @NotNull(message = "卡密数量不能为空")
    @Min(value = 1, message = "卡密数量必须大于0")
    private Integer cardCount;

    /**
     * 卡密类型：1=会员卡密（默认），2=代理商卡密
     */
    private Integer cardType;

    /**
     * 目标代理商套餐ID（cardType=2时必填）
     */
    private Long targetAgentPackageId;
}
