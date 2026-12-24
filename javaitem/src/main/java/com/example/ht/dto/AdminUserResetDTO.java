package com.example.ht.dto;

import lombok.Data;

/**
 * 管理后台用户信息DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class AdminUserResetDTO {

    /**
     * 用户ID
     */
    private Long id;

    /**
     * 用户名
     */
    private String username;
    private String newPass;
    private String oldPass;
    private String confirmPassword;

}