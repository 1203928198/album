package com.example.ht.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;

/**
 * 管理后台用户更新DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class AdminUserUpdateDTO {

    /**
     * 用户ID
     */
    @NotNull(message = "用户ID不能为空")
    private Long userId;

    /**
     * 用户状态：0-禁用，1-启用
     */
    private Integer status;

    /**
     * 更新原因
     */
    private String reason;
}