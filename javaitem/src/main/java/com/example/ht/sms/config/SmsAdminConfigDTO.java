package com.example.ht.sms.config;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@Schema(description = "管理端短信配置")
public class SmsAdminConfigDTO {

    private static final String MASK = "****";

    @Schema(description = "是否启用短信")
    private Boolean enabled;

    @Schema(description = "是否启用测试模式")
    private Boolean testMode;

    @Schema(description = "测试模式固定验证码")
    private String testCode;

    @Schema(description = "腾讯云 SecretId（GET 时脱敏）")
    private String secretId;

    @Schema(description = "腾讯云 SecretKey（GET 时脱敏）")
    private String secretKey;

    @Schema(description = "短信 SDK AppId")
    private String sdkAppId;

    @Schema(description = "短信签名")
    private String signName;

    @Schema(description = "登录验证码模板 ID")
    private String templateCodeLogin;

    @Schema(description = "修改手机号模板 ID")
    private String templateCodePhone;

    @Schema(description = "首次绑定手机号模板 ID")
    private String templateCodeBindPhone;

    @Schema(description = "修改账号模板 ID")
    private String templateCodeAccount;

    @Schema(description = "修改密码模板 ID")
    private String templateCodePwd;

    @Schema(description = "腾讯云短信 endpoint")
    private String endpoint;

    @Schema(description = "腾讯云短信 region")
    private String region;

    @Schema(description = "验证码有效期（分钟）")
    private Integer codeExpireMinutes;

    @Schema(description = "验证码长度")
    private Integer codeLength;

    @Schema(description = "每分钟发送限制")
    private Integer rateLimitPerMinute;

    @Schema(description = "每小时发送限制")
    private Integer rateLimitPerHour;

    @Schema(description = "每天发送限制")
    private Integer rateLimitPerDay;

    @Schema(description = "自定义短信模板列表")
    private List<SmsTemplateConfigItemDTO> customTemplates = new ArrayList<>();

    @JsonIgnore
    public boolean isSecretIdMasked() {
        return secretId == null || secretId.isEmpty() || secretId.contains(MASK);
    }

    @JsonIgnore
    public boolean isSecretKeyMasked() {
        return secretKey == null || secretKey.isEmpty() || secretKey.contains(MASK);
    }

    public static String maskSecret(String secret) {
        if (secret == null || secret.isEmpty()) {
            return MASK;
        }
        if (secret.length() <= 8) {
            return MASK;
        }
        return secret.substring(0, 4) + MASK + secret.substring(secret.length() - 4);
    }
}
