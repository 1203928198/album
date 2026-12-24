package com.example.ht.membership.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * 卡密激活请求DTO
 * 根据需求，激活时只需要卡号，不需要密码
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
public class CardActivateDTO {
    
    /**
     * 卡号（必填）
     */
    @NotBlank(message = "卡号不能为空")
    private String cardAccount;
    
    /**
     * 套餐ID（必填，用于验证卡密套餐是否匹配）
     */
    @NotNull(message = "套餐ID不能为空")
    private Long packageId;
    
    // 保留旧字段以兼容旧接口
    @Deprecated
    private String cardNo;
    
    @Deprecated
    private String cardPassword;
}
