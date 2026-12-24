package com.example.ht.user.dto;

import lombok.Data;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

@Data
public class PasswordResetRequest {
    @NotBlank
    @Pattern(regexp = "^1[3-9][0-9]{9}$", message = "请输入正确的手机号")
    private String phone;
    @NotBlank
    @Pattern(regexp = "^[0-9]{6}$", message = "请输入6位验证码")
    private String code;
    @NotBlank
    @Size(min = 6, max = 20, message = "密码长度必须在6-20位之间")
    private String newPassword;
}
