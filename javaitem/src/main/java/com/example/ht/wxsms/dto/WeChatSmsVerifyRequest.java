package com.example.ht.wxsms.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;

@Data
@Schema(description = "微信短信验证请求")
public class WeChatSmsVerifyRequest {

    @NotBlank(message = "手机号不能为空")
    @Schema(description = "手机号", required = true, example = "13800138000")
    private String phone;

    @NotBlank(message = "验证码不能为空")
    @Schema(description = "验证码", required = true, example = "123456")
    private String code;

    @Schema(description = "验证码类型：LOGIN, REGISTER, RESET_PWD", example = "LOGIN")
    private String codeType = "LOGIN";
}