package com.example.ht.sms.config;

import cn.hutool.json.JSONUtil;
import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.wxsms.config.WeChatSmsProperties;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 短信服务配置属性 - 生产级配置
 *
 * 支持多个短信服务商：
 * - aliyun (阿里云)：使用dysmsapi20170525 SDK
 * - tencent (腾讯云)：使用tencentcloud-sdk-java-sms SDK
 * - custom：自定义实现
 *
 * 配置示例：
 * <pre>
 * # 开发环境示例 (application-dev.yml)
 * sms:
 *   enabled: false
 *   provider: aliyun
 *   access-key-id: dev-key-id
 *   access-key-secret: dev-key-secret
 *   sign-name: 测试签名
 *
 * # 生产环境示例 (application-prod.yml)
 * sms:
 *   enabled: true
 *   provider: aliyun  # 或 tencent
 *   access-key-id: ${SMS_ACCESS_KEY_ID}  # 环境变量
 *   access-key-secret: ${SMS_ACCESS_KEY_SECRET}  # 环境变量
 *   sign-name: HT商城
 *   region: ap-guangzhou  # 仅腾讯云需要
 *   sdk-app-id: ${TENCENT_SMS_SDK_APP_ID}  # 仅腾讯云需要
 * </pre>
 *
 * @author ysg
 * @since 2025-12-14
 */
@Slf4j
@Data
@Component
@ConfigurationProperties(prefix = "sms")
public class SmsProperties {

    private static final String CONFIG_KEY_ENABLED = "sms_enabled";
    private static final String CONFIG_KEY_SIGN_NAME = "sms_sign_name";
    private static final String CONFIG_KEY_SECRET_ID = "sms_secret_id";
    private static final String CONFIG_KEY_SECRET_KEY = "sms_secret_key";
    private static final String CONFIG_KEY_TEMPLATE_LOGIN = "sms_template_code_login";
    private static final String CONFIG_KEY_TEMPLATE_PHONE = "sms_template_code_phone";
    private static final String CONFIG_KEY_TEMPLATE_BIND_PHONE = "sms_template_code_bind_phone";
    private static final String CONFIG_KEY_TEMPLATE_ACCOUNT = "sms_template_code_account";
    private static final String CONFIG_KEY_TEMPLATE_PWD = "sms_template_code_pwd";
    private static final String CONFIG_KEY_TEMPLATE_CUSTOM_JSON = "sms_template_custom_configs";
    private static final String CONFIG_KEY_ENDPOINT = "sms_endpoint";
    private static final String CONFIG_KEY_REGION = "sms_region";
    private static final String CONFIG_KEY_SDK_APP_ID = "sms_sdk_app_id";
    private static final String CONFIG_KEY_CODE_EXPIRE_MINUTES = "sms_code_expire_minutes";
    private static final String CONFIG_KEY_CODE_LENGTH = "sms_code_length";
    private static final String CONFIG_KEY_RATE_LIMIT_PER_MINUTE = "sms_rate_limit_per_minute";
    private static final String CONFIG_KEY_RATE_LIMIT_PER_HOUR = "sms_rate_limit_per_hour";
    private static final String CONFIG_KEY_RATE_LIMIT_PER_DAY = "sms_rate_limit_per_day";

    @Autowired(required = false)
    private WeChatSmsProperties weChatSmsProperties;

    @Autowired(required = false)
    private SystemConfigService systemConfigService;

    @Autowired(required = false)
    private SmsConfigCryptoService smsConfigCryptoService;

    /**
     * 短信服务商类型
     * <p>
     * 可选值：
     * - aliyun：阿里云短信服务
     * - tencent：腾讯云短信服务
     * - custom：自定义短信服务实现
     * <p>
     * 默认值：aliyun
     */
    private String provider = "tencent";

    /**
     * 云服务商 AccessKey ID
     * <p>
     * 阿里云：https://ram.console.aliyun.com/manage/ak
     * 腾讯云：https://console.cloud.tencent.com/cam/capi
     * <p>
     * 生产环境建议使用环境变量配置，避免密钥泄露
     */
    private String accessKeyId;

    /**
     * 云服务商 AccessKey Secret
     * <p>
     * ⚠️ 敏感信息，生产环境必须使用环境变量或密钥管理服务
     */
    private String accessKeySecret;

    /**
     * 短信签名名称
     * <p>
     * 阿里云：需要在阿里云短信控制台申请签名
     * 腾讯云：需要在腾讯云短信控制台申请签名
     * <p>
     * 示例：HT商城、XXX平台
     */
    private String signName;

    /**
     * 登录验证码模板ID
     * <p>
     * 阿里云：模板CODE（如 SMS_123456789）
     * 腾讯云：模板ID（纯数字字符串）
     */
    private String templateCodeLogin;

    /**
     * 修改手机号验证码模板ID
     * <p>
     * 阿里云：模板CODE（如 SMS_123456789）
     * 腾讯云：模板ID（纯数字字符串）
     */
    private String templateCodePhone;

    /**
     * 首次绑定手机号验证码模板ID
     */
    private String templateCodeBindPhone;

    /**
     * 修改账号验证码模板ID
     * <p>
     * 阿里云：模板CODE（如 SMS_123456789）
     * 腾讯云：模板ID（纯数字字符串）
     */
    private String templateCodeAccount;

    /**
     * 修改密码验证码模板ID
     * <p>
     * 阿里云：模板CODE（如 SMS_123456789）
     * 腾讯云：模板ID（纯数字字符串）
     */
    private String templateCodePwd;

    /**
     * 订单通知模板ID
     */
    private String templateCodeOrder;

    /**
     * 会员到期提醒模板ID
     */
    private String templateCodeVipExpire;

    /**
     * 云服务区域（仅腾讯云需要）
     * <p>
     * 腾讯云可选区域：
     * - ap-guangzhou：华南地区(广州)
     * - ap-shanghai：华东地区(上海)
     * - ap-beijing：华北地区(北京)
     * <p>
     * 默认值：ap-guangzhou
     */
    private String region;

    /**
     * 腾讯云短信 SDK AppId（仅腾讯云需要）
     * <p>
     * 获取路径：https://console.cloud.tencent.com/smsv2/app-manage
     * <p>
     * 示例：1400123456
     */
    private String sdkAppId;

    /**
     * 是否启用短信服务
     * <p>
     * 开发环境建议设置为 false，使用模拟发送
     * 生产环境必须设置为 true
     * <p>
     * 默认值：false（安全起见）
     */
    private Boolean enabled;

    /**
     * 验证码有效期（秒）
     * <p>
     * 默认值：300秒（5分钟）
     * <p>
     * 建议范围：60-600秒
     */
    private Integer codeExpireSeconds;

    /**
     * 验证码长度
     * <p>
     * 默认值：6位
     * <p>
     * 建议范围：4-8位
     */
    private Integer codeLength;

    /**
     * 频率限制：同一手机号每分钟最多发送次数
     * <p>
     * 默认值：1次/分钟
     * <p>
     * 防止短信轰炸攻击
     */
    private Integer maxSendPerMinute;

    /**
     * 频率限制：同一手机号每小时最多发送次数
     * <p>
     * 默认值：5次/小时
     */
    private Integer maxSendPerHour;

    /**
     * 频率限制：同一手机号每天最多发送次数
     * <p>
     * 默认值：10次/天
     */
    private Integer maxSendPerDay;

    public String getProvider() {
        return StringUtils.hasText(provider) ? provider : "tencent";
    }

    public String getAccessKeyId() {
        String systemValue = getSystemConfigValue(CONFIG_KEY_SECRET_ID, true);
        if (StringUtils.hasText(systemValue)) {
            return systemValue;
        }
        if (StringUtils.hasText(accessKeyId)) {
            return accessKeyId;
        }
        return weChatSmsProperties != null ? weChatSmsProperties.getSecretId() : null;
    }

    public String getAccessKeySecret() {
        String systemValue = getSystemConfigValue(CONFIG_KEY_SECRET_KEY, true);
        if (StringUtils.hasText(systemValue)) {
            return systemValue;
        }
        if (StringUtils.hasText(accessKeySecret)) {
            return accessKeySecret;
        }
        return weChatSmsProperties != null ? weChatSmsProperties.getSecretKey() : null;
    }

    public String getSignName() {
        String systemValue = getSystemConfigValue(CONFIG_KEY_SIGN_NAME);
        if (StringUtils.hasText(systemValue)) {
            return systemValue;
        }
        if (StringUtils.hasText(signName)) {
            return signName;
        }
        return weChatSmsProperties != null ? weChatSmsProperties.getSignName() : null;
    }

    public String getTemplateCodeLogin() {
        String systemValue = getSystemConfigValue(CONFIG_KEY_TEMPLATE_LOGIN);
        if (StringUtils.hasText(systemValue)) {
            return systemValue;
        }
        if (StringUtils.hasText(templateCodeLogin)) {
            return templateCodeLogin;
        }
        return getWeChatTemplate("login");
    }

    public String getTemplateCodePhone() {
        String systemValue = getSystemConfigValue(CONFIG_KEY_TEMPLATE_PHONE);
        if (StringUtils.hasText(systemValue)) {
            return systemValue;
        }
        if (StringUtils.hasText(templateCodePhone)) {
            return templateCodePhone;
        }
        return getWeChatTemplate("phone");
    }

    public String getTemplateCodeAccount() {
        String systemValue = getSystemConfigValue(CONFIG_KEY_TEMPLATE_ACCOUNT);
        if (StringUtils.hasText(systemValue)) {
            return systemValue;
        }
        if (StringUtils.hasText(templateCodeAccount)) {
            return templateCodeAccount;
        }
        return getWeChatTemplate("account");
    }

    public String getTemplateCodePwd() {
        String systemValue = getSystemConfigValue(CONFIG_KEY_TEMPLATE_PWD);
        if (StringUtils.hasText(systemValue)) {
            return systemValue;
        }
        if (StringUtils.hasText(templateCodePwd)) {
            return templateCodePwd;
        }
        return getWeChatTemplate("pwd");
    }

    public String getTemplateCodeBindPhone() {
        String systemValue = getSystemConfigValue(CONFIG_KEY_TEMPLATE_BIND_PHONE);
        if (StringUtils.hasText(systemValue)) {
            return systemValue;
        }
        if (StringUtils.hasText(templateCodeBindPhone)) {
            return templateCodeBindPhone;
        }
        return getWeChatTemplate("bind_phone");
    }

    public String getTemplateCodeByType(String codeType) {
        String normalizedType = StringUtils.hasText(codeType) ? codeType.trim().toUpperCase() : "";
        switch (normalizedType) {
            case "LOGIN":
                return getTemplateCodeLogin();
            case "CHANGE_PHONE":
                return getTemplateCodePhone();
            case "BIND_PHONE":
                return getTemplateCodeBindPhone();
            case "CHANGE_USERNAME":
                return getTemplateCodeAccount();
            case "CHANGE_PASSWORD":
            case "RESET_PWD":
                return getTemplateCodePwd();
            default:
                return getCustomTemplateCode(normalizedType);
        }
    }

    public String getRegion() {
        String systemValue = getSystemConfigValue(CONFIG_KEY_REGION);
        if (StringUtils.hasText(systemValue)) {
            return systemValue;
        }
        if (StringUtils.hasText(region)) {
            return region;
        }
        return weChatSmsProperties != null && StringUtils.hasText(weChatSmsProperties.getRegion())
                ? weChatSmsProperties.getRegion() : "ap-guangzhou";
    }

    public String getSdkAppId() {
        String systemValue = getSystemConfigValue(CONFIG_KEY_SDK_APP_ID);
        if (StringUtils.hasText(systemValue)) {
            return systemValue;
        }
        if (StringUtils.hasText(sdkAppId)) {
            return sdkAppId;
        }
        return weChatSmsProperties != null ? weChatSmsProperties.getSdkAppId() : null;
    }

    public Boolean getEnabled() {
        Boolean systemValue = getSystemConfigBoolean(CONFIG_KEY_ENABLED);
        if (systemValue != null) {
            return systemValue;
        }
        if (enabled != null) {
            return enabled;
        }
        return weChatSmsProperties != null ? weChatSmsProperties.isEnabled() : Boolean.TRUE;
    }

    public Integer getCodeExpireSeconds() {
        Integer systemMinutes = getSystemConfigInteger(CONFIG_KEY_CODE_EXPIRE_MINUTES);
        if (systemMinutes != null) {
            return Math.max(1, systemMinutes) * 60;
        }
        if (codeExpireSeconds != null) {
            return codeExpireSeconds;
        }
        return weChatSmsProperties != null && weChatSmsProperties.getCodeExpireMinutes() != null
                ? weChatSmsProperties.getCodeExpireMinutes() * 60 : 300;
    }

    public Integer getCodeLength() {
        Integer systemValue = getSystemConfigInteger(CONFIG_KEY_CODE_LENGTH);
        if (systemValue != null) {
            return systemValue;
        }
        if (codeLength != null) {
            return codeLength;
        }
        return weChatSmsProperties != null && weChatSmsProperties.getCodeLength() != null
                ? weChatSmsProperties.getCodeLength() : 6;
    }

    public Integer getMaxSendPerMinute() {
        Integer systemValue = getSystemConfigInteger(CONFIG_KEY_RATE_LIMIT_PER_MINUTE);
        if (systemValue != null) {
            return systemValue;
        }
        if (maxSendPerMinute != null) {
            return maxSendPerMinute;
        }
        return weChatSmsProperties != null && weChatSmsProperties.getRateLimitPerMinute() != null
                ? weChatSmsProperties.getRateLimitPerMinute() : 1;
    }

    public Integer getMaxSendPerHour() {
        Integer systemValue = getSystemConfigInteger(CONFIG_KEY_RATE_LIMIT_PER_HOUR);
        if (systemValue != null) {
            return systemValue;
        }
        if (maxSendPerHour != null) {
            return maxSendPerHour;
        }
        return weChatSmsProperties != null && weChatSmsProperties.getRateLimitPerHour() != null
                ? weChatSmsProperties.getRateLimitPerHour() : 5;
    }

    public Integer getMaxSendPerDay() {
        Integer systemValue = getSystemConfigInteger(CONFIG_KEY_RATE_LIMIT_PER_DAY);
        if (systemValue != null) {
            return systemValue;
        }
        if (maxSendPerDay != null) {
            return maxSendPerDay;
        }
        return weChatSmsProperties != null && weChatSmsProperties.getRateLimitPerDay() != null
                ? weChatSmsProperties.getRateLimitPerDay() : 10;
    }

    private String getWeChatTemplate(String type) {
        if (weChatSmsProperties == null) {
            return null;
        }
        String templateId = weChatSmsProperties.getTemplateId();
        if (StringUtils.hasText(templateId)) {
            return templateId;
        }
        switch (type) {
            case "login":
                return weChatSmsProperties.getTemplateCodeLogin();
            case "phone":
                return weChatSmsProperties.getTemplateCodePhone();
            case "account":
                return weChatSmsProperties.getTemplateCodeAccount();
            case "pwd":
                return weChatSmsProperties.getTemplateCodePwd();
            case "bind_phone":
                return weChatSmsProperties.getTemplateCodeBindPhone();
            default:
                return null;
        }
    }

    private String getCustomTemplateCode(String codeType) {
        String json = getSystemConfigValue(CONFIG_KEY_TEMPLATE_CUSTOM_JSON);
        if (!StringUtils.hasText(json) || !StringUtils.hasText(codeType)) {
            return null;
        }
        try {
            List<SmsTemplateConfigItemDTO> templates = JSONUtil.toList(JSONUtil.parseArray(json), SmsTemplateConfigItemDTO.class);
            for (SmsTemplateConfigItemDTO item : templates) {
                if (item != null && StringUtils.hasText(item.getCode())
                        && codeType.equalsIgnoreCase(item.getCode())
                        && StringUtils.hasText(item.getTemplateId())) {
                    return item.getTemplateId().trim();
                }
            }
        } catch (Exception e) {
            log.warn("读取自定义短信模板失败: codeType={}, error={}", codeType, e.getMessage());
        }
        return null;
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
            log.debug("读取短信系统配置失败: key={}", configKey, e);
            return null;
        }
    }

    public String getEndpoint() {
        String systemValue = getSystemConfigValue(CONFIG_KEY_ENDPOINT);
        if (StringUtils.hasText(systemValue)) {
            return systemValue;
        }
        return weChatSmsProperties != null && StringUtils.hasText(weChatSmsProperties.getEndpoint())
                ? weChatSmsProperties.getEndpoint() : "sms.tencentcloudapi.com";
    }

    private Integer getSystemConfigInteger(String configKey) {
        String value = getSystemConfigValue(configKey);
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            log.warn("短信系统配置不是有效数字: key={}, value={}", configKey, value);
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
        log.warn("短信系统配置不是有效布尔值: key={}, value={}", configKey, value);
        return null;
    }
}

