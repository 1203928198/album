package com.example.ht.user.dto;

import lombok.Data;
import javax.validation.constraints.NotBlank;

/**
 * 验证码验证请求
 */
@Data
public class VerifyCodeRequest {

    @NotBlank(message = "验证码不能为空")
    private String code;
}
