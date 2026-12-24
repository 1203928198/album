package com.example.ht.user.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;

/**
 * 验证相册访问密码请求DTO
 *
 * @author ht
 * @since 2024-12-03
 */
@Data
public class AlbumPasswordVerifyRequest {

    /**
     * 目标用户ID（要访问的相册所有者）
     */
    @NotNull(message = "用户ID不能为空")
    private Long targetUserId;

    /**
     * 访问密码
     */
    @NotBlank(message = "密码不能为空")
    @Pattern(regexp = "^\\d{4,6}$", message = "密码必须为4-6位数字")
    private String password;
}
