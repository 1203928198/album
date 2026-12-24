package com.example.ht.dto.Admin;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;

@Data
@Schema(description = "账号密码登录请求参数")
public class AccountLoginRequest {

    @NotBlank(message = "账号不能为空")
    @Schema(description = "用户名/手机号/邮箱", example = "user123")
    private String account;

    @NotBlank(message = "密码不能为空")
    @Schema(description = "密码", example = "password123")
    private String password;
}