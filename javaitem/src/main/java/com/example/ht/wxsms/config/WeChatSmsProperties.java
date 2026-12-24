package com.example.ht.wxsms.config;

import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.sms.config.SmsConfigCryptoService;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Slf4j
@Data
@Component
@ConfigurationProperties(prefix = "wechat.sms")
public class WeChatSmsProperties {

    private static final String CONFIG_KEY_ENABLED = "sms_enabled";
    private static final String CONFIG_KEY_SIGN_NAME = "sms_sign_name";
    private static final String CONFIG_KEY_SECRET_ID = "sms_secret_id";
    private static final String CONFIG_KEY_SECRET_KEY = "sms_secret_key";
    private static final String CONFIG_KEY_TEMPLATE_LOGIN = "sms_template_code_login";
    private static final String CONFIG_KEY_TEMPLATE_PHONE = "sms_template_code_phone";
    private static final String CONFIG_KEY_TEMPLATE_BIND_PHONE = "sms_template_code_bind_phone";
    private static final String CONFIG_KEY_TEMPLATE_ACCOUNT = "sms_template_code_account";
    private static final String CONFIG_KEY_TEMPLATE_PWD = "sms_template_code_pwd";
    private static final String CONFIG_KEY_ENDPOINT = "sms_endpoint";
    private static final String CONFIG_KEY_REGION = "sms_region";
    private static final String CONFIG_KEY_SDK_APP_ID = "sms_sdk_app_id";
    private static final String CONFIG_KEY_TEST_MODE = "sms_test_mode";
    private static final String CONFIG_KEY_TEST_CODE = "sms_test_code";
    private static final String CONFIG_KEY_CODE_EXPIRE_MINUTES = "sms_code_expire_minutes";
    private static final String CONFIG_KEY_CODE_LENGTH = "sms_code_length";
    private static final String CONFIG_KEY_RATE_LIMIT_PER_MINUTE = "sms_rate_limit_per_minute";
    private static final String CONFIG_KEY_RATE_LIMIT_PER_HOUR = "sms_rate_limit_per_hour";
    private static final String CONFIG_KEY_RATE_LIMIT_PER_DAY = "sms_rate_limit_per_day";

    @Autowired(required = false)
    private SystemConfigService systemConfigService;

    @Autowired(required = false)
    private SmsConfigCryptoService smsConfigCryptoService;

    /**
     * 是否启用微信短信服务
     */
    private boolean enabled = false;

    /**
     * 是否启用测试模式（测试模式下不真实发送短信）
     */
    private boolean testMode = false;

    /**
     * 测试模式下的固定验证码（仅在testMode=true时生效）
     */
    private String testCode = "123456";

    /**
     * 短信平台 SecretId（在短信平台获取）
     */
    private String secretId;

    /**
     * 短信平台 SecretKey（在短信平台获取）
     */
    private String secretKey;

    /**
     * 短信应用ID（SDK AppID）
     */
    private String sdkAppId;

    /**
     * 短信模板ID
     */
    private String templateId;

    /**
     * 登录验证码模板ID
     */
    private String templateCodeLogin;

    /**
     * 修改手机号验证码模板ID
     */
    private String templateCodePhone;

    /**
     * 首次绑定手机号验证码模板ID
     */
    private String templateCodeBindPhone;

    /**
     * 修改账号验证码模板ID
     */
    private String templateCodeAccount;

    /**
     * 修改密码验证码模板ID
     */
    private String templateCodePwd;

    /**
     * 短信签名（需要在短信平台审核通过）
     */
    private String signName;

    /**
     * 腾讯云短信API域名
     */
    private String endpoint = "sms.tencentcloudapi.com";

    /**
     * 区域（如：ap-guangzhou）
     */
    private String region = "ap-guangzhou";

    /**
     * 验证码有效期（分钟）
     */
    private Integer codeExpireMinutes = 5;

    /**
     * 验证码长度
     */
    private Integer codeLength = 6;

    /**
     * 频率限制：每分钟
     */
    private Integer rateLimitPerMinute = 1;

    /**
     * 频率限制：每小时
     */
    private Integer rateLimitPerHour = 5;

    /**
     * 频率限制：每天
     */
    private Integer rateLimitPerDay = 10;

    public boolean isEnabled() {
        Boolean systemValue = getSystemConfigBoolean(CONFIG_KEY_ENABLED);
        return systemValue != null ? systemValue : enabled;
    }

    public boolean isTestMode() {
        Boolean systemValue = getSystemConfigBoolean(CONFIG_KEY_TEST_MODE);
        return systemValue != null ? systemValue : testMode;
    }

    public String getTestCode() {
        String systemValue = getSystemConfigValue(CONFIG_KEY_TEST_CODE);
        return StringUtils.hasText(systemValue) ? systemValue : testCode;
    }

    public String getSecretId() {
        String systemValue = getSystemConfigValue(CONFIG_KEY_SECRET_ID, true);
        return StringUtils.hasText(systemValue) ? systemValue : secretId;
    }

    public String getSecretKey() {
        String systemValue = getSystemConfigValue(CONFIG_KEY_SECRET_KEY, true);
        return StringUtils.hasText(systemValue) ? systemValue : secretKey;
    }

    public String getSdkAppId() {
        String systemValue = getSystemConfigValue(CONFIG_KEY_SDK_APP_ID);
        return StringUtils.hasText(systemValue) ? systemValue : sdkAppId;
    }

    public String getTemplateCodeLogin() {
        String systemValue = getSystemConfigValue(CONFIG_KEY_TEMPLATE_LOGIN);
        return StringUtils.hasText(systemValue) ? systemValue : templateCodeLogin;
    }

    public String getTemplateCodePhone() {
        String systemValue = getSystemConfigValue(CONFIG_KEY_TEMPLATE_PHONE);
        return StringUtils.hasText(systemValue) ? systemValue : templateCodePhone;
    }

    public String getTemplateCodeBindPhone() {
        String systemValue = getSystemConfigValue(CONFIG_KEY_TEMPLATE_BIND_PHONE);
        return StringUtils.hasText(systemValue) ? systemValue : templateCodeBindPhone;
    }

    public String getTemplateCodeAccount() {
        String systemValue = getSystemConfigValue(CONFIG_KEY_TEMPLATE_ACCOUNT);
        return StringUtils.hasText(systemValue) ? systemValue : templateCodeAccount;
    }

    public String getTemplateCodePwd() {
        String systemValue = getSystemConfigValue(CONFIG_KEY_TEMPLATE_PWD);
        return StringUtils.hasText(systemValue) ? systemValue : templateCodePwd;
    }

    public String getSignName() {
        String systemValue = getSystemConfigValue(CONFIG_KEY_SIGN_NAME);
        return StringUtils.hasText(systemValue) ? systemValue : signName;
    }

    public String getEndpoint() {
        String systemValue = getSystemConfigValue(CONFIG_KEY_ENDPOINT);
        return StringUtils.hasText(systemValue) ? systemValue : endpoint;
    }

    public String getRegion() {
        String systemValue = getSystemConfigValue(CONFIG_KEY_REGION);
        return StringUtils.hasText(systemValue) ? systemValue : region;
    }

    public Integer getCodeExpireMinutes() {
        Integer systemValue = getSystemConfigInteger(CONFIG_KEY_CODE_EXPIRE_MINUTES);
        return systemValue != null ? systemValue : codeExpireMinutes;
    }

    public Integer getCodeLength() {
        Integer systemValue = getSystemConfigInteger(CONFIG_KEY_CODE_LENGTH);
        return systemValue != null ? systemValue : codeLength;
    }

    public Integer getRateLimitPerMinute() {
        Integer systemValue = getSystemConfigInteger(CONFIG_KEY_RATE_LIMIT_PER_MINUTE);
        return systemValue != null ? systemValue : rateLimitPerMinute;
    }

    public Integer getRateLimitPerHour() {
        Integer systemValue = getSystemConfigInteger(CONFIG_KEY_RATE_LIMIT_PER_HOUR);
        return systemValue != null ? systemValue : rateLimitPerHour;
    }

    public Integer getRateLimitPerDay() {
        Integer systemValue = getSystemConfigInteger(CONFIG_KEY_RATE_LIMIT_PER_DAY);
        return systemValue != null ? systemValue : rateLimitPerDay;
    }

    private String getSystemConfigValue(String configKey) {
        return getSystemConfigValue(configKey, false);
    }

    private String getSystemConfigValue(String configKey, boolean decrypt) {
        if (systemConfigService == null || !StringUtils.hasText(configKey)) {
            return null;
        }
        try {
            String value = systemConfigService.getConfigValueByKey(configKey);
            if (!StringUtils.hasText(value)) {
                return null;
            }
            String normalized = value.trim();
            if (decrypt && smsConfigCryptoService != null) {
                normalized = smsConfigCryptoService.decrypt(normalized);
            }
            return normalized;
        } catch (Exception e) {
            log.debug("读取微信短信系统配置失败: key={}", configKey, e);
            return null;
        }
    }

    private Integer getSystemConfigInteger(String configKey) {
        String value = getSystemConfigValue(configKey);
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            log.warn("微信短信系统配置不是有效数字: key={}, value={}", configKey, value);
            return null;
        }
    }

    private Boolean getSystemConfigBoolean(String configKey) {
        String value = getSystemConfigValue(configKey);
        if (!StringUtils.hasText(value)) {
            return null;
        }
        if ("1".equals(value) || "true".equalsIgnoreCase(value) || "yes".equalsIgnoreCase(value)) {
            return Boolean.TRUE;
        }
        if ("0".equals(value) || "false".equalsIgnoreCase(value) || "no".equalsIgnoreCase(value)) {
            return Boolean.FALSE;
        }
        log.warn("微信短信系统配置不是有效布尔值: key={}, value={}", configKey, value);
        return null;
    }
}
