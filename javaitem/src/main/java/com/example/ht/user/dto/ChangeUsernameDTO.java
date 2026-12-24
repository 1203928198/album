package com.example.ht.user.dto;

import lombok.Data;
import javax.validation.constraints.NotBlank;

@Data
public class ChangeUsernameDTO {

    @NotBlank(message = "新用户名不能为空")
    private String newUsername;

    @NotBlank(message = "验证码不能为空")
    private String code;
}
