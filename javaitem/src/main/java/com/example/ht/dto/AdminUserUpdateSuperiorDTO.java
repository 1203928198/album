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
public class AdminUserUpdateSuperiorDTO {
    /**
     * 用户ID
     */
    @NotNull(message = "用户ID不能为空")
    private Long userId;

    /**
     * 上级id
     */
    private Long id;
}
