package com.example.ht.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 微信手机号登录请求参数
 */
@Data
@Schema(description = "微信手机号登录请求参数")
public class WxPhoneLoginRequest {

    @NotBlank(message = "微信code不能为空")
    @Schema(description = "微信登录code", required = true, example = "08123456789ABCDEF")
    private String code;

    @NotBlank(message = "加密数据不能为空")
    @Schema(description = "包括敏感数据在内的完整用户信息的加密数据", required = true, example = "CiyLU1Aw2KjvrjMdj8YKliAjtP4gsMZMQmRzooG2xrDcvSnxIMXFufNstNGTyaGS9uT5geRa0W4oTOb1WT7fJlAC+oNPdbB+3hVbJSRgv+4lGOETKUQz6OYStslQ142dNCuabNPGBzlooOmB231qMM85d2/fV6ChevvXvQP8Hkue1poOFtnEtpyxVLW1zAo6/1Xx1COxFvrc2d7UL/lmHinNZXu...")
    private String encryptedData;

    @NotBlank(message = "初始向量不能为空")
    @Schema(description = "加密算法的初始向量", required = true, example = "r7BXXKkLb8qrSNn05n0qiA==")
    private String iv;
}