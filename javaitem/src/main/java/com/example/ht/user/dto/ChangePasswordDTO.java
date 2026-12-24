package com.example.ht.user.dto;

import lombok.Data;
import javax.validation.constraints.NotBlank;

@Data
public class ChangePasswordDTO {


    @NotBlank(message = "新密码不能为空")
    private String newPassword;

    @NotBlank(message = "验证码不能为空")
    private String code;

    @NotBlank(message = "验证码类型不能为空")
    private String codeType = "CHANGE_PASSWORD";
}