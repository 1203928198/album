package com.example.ht.user.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;

/**
 * 换绑手机号请求DTO
 *
 * @author ht
 * @since 2024-12-03
 */
@Data
public class UpdatePhoneRequest {

    /**
     * 当前手机号
     */
    @NotBlank(message = "当前手机号不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String currentPhone;

    /**
     * 当前手机验证码
     */
    @NotBlank(message = "当前手机验证码不能为空")
    private String currentSmsCode;

    /**
     * 新手机号
     */
    @NotBlank(message = "新手机号不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String newPhone;

    /**
     * 新手机验证码
     */
    @NotBlank(message = "新手机验证码不能为空")
    private String newSmsCode;
}
