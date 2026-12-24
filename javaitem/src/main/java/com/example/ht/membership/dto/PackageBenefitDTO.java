package com.example.ht.membership.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;

/**
 * 套餐权益关联DTO
 * 用于套餐保存时的权益配置
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
public class PackageBenefitDTO {

    /**
     * 权益ID
     */
    @NotNull(message = "权益ID不能为空")
    private Long benefitId;

    /**
     * 权益名称（查询时返回）
     */
    private String benefitName;

    /**
     * 权益图标（查询时返回）
     */
    private String benefitIcon;

    /**
     * 是否启用：0-否，1-是
     */
    private Integer isEnabled;

    /**
     * 权益值（如空间大小具体值：300G/1T/无限）
     */
    private String benefitValue;
}
