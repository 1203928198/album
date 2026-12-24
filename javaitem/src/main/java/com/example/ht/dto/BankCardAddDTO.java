package com.example.ht.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;

/**
 * 银行卡添加DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class BankCardAddDTO {

    /**
     * 用户ID（由Controller从token获取设置，前端不传）
     */
    private Long userId;

    /**
     * 银行名称
     */
    @NotBlank(message = "银行名称不能为空")
    private String bankName;

    /**
     * 银行卡号
     */
    @NotBlank(message = "银行卡号不能为空")
    @Pattern(regexp = "^\\d{15,19}$", message = "银行卡号格式不正确")
    private String cardNumber;

    /**
     * 持卡人姓名
     */
    @NotBlank(message = "持卡人姓名不能为空")
    @Pattern(regexp = "^[\\u4e00-\\u9fa5]{2,10}$", message = "持卡人姓名格式不正确")
    private String holderName;

    /**
     * 持卡人身份证号
     */
    @NotBlank(message = "身份证号不能为空")
    @Pattern(regexp = "^[1-9]\\d{5}(18|19|20)\\d{2}((0[1-9])|(1[0-2]))(([0-2][1-9])|10|20|30|31)\\d{3}[0-9Xx]$", 
             message = "身份证号格式不正确")
    private String idCardNumber;

    /**
     * 银行预留手机号
     */
    @NotBlank(message = "银行预留手机号不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phoneNumber;

    /**
     * 是否设为默认卡
     */
    private Boolean setAsDefault = false;

    /**
     * 短信验证码（如果需要）
     */
    private String smsCode;
}