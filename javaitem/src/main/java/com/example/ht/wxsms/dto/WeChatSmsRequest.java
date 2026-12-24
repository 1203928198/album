package com.example.ht.wxsms.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import java.util.Map;

@Data
@Schema(description = "微信短信请求")
public class WeChatSmsRequest {

    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    @Schema(description = "手机号", required = true, example = "13800138000")
    private String phone;

    @Schema(description = "验证码类型：LOGIN, REGISTER, RESET_PWD", example = "LOGIN")
    private String codeType;

    @Schema(description = "模板类型：ORDER, VIP_EXPIRE, SYSTEM")
    private String templateType;

    @Schema(description = "模板参数")
    private Map<String, String> templateParams;
}