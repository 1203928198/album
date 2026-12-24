package com.example.ht.user.dto;

import lombok.Data;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;

@Data
public class ChangePhoneDTO {
    @NotBlank(message = "新手机号不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    @NotBlank(message = "验证码不能为空")
    // 支持 6 位数字验证码或 GRACE 免验证标识
    private String code;

    @NotBlank(message = "验证码类型不能为空")
    private String codeType = "CHANGE_PHONE";
}
