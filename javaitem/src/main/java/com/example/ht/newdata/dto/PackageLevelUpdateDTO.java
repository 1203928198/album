package com.example.ht.newdata.dto;

import lombok.Data;

import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;

/**
 * 套餐等级更新请求DTO
 *
 * @author BlackJack
 * @date 2026-01-15
 */
@Data
public class PackageLevelUpdateDTO {

    /**
     * 套餐等级，必须为正整数
     */
    @NotNull(message = "等级值不能为空")
    @Min(value = 1, message = "等级值必须为正整数")
    private Integer level;
}
