package com.example.ht.sms.config.impl;

import cn.hutool.json.JSONUtil;
import com.example.ht.newdata.entity.SystemConfig;
import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.sms.config.SmsAdminConfigDTO;
import com.example.ht.sms.config.SmsAdminConfigService;
import com.example.ht.sms.config.SmsConfigCryptoService;
import com.example.ht.sms.config.SmsProperties;
import com.example.ht.sms.config.SmsTemplateConfigItemDTO;
import com.example.ht.wxsms.config.WeChatSmsProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

@Slf4j
@Service
@RequiredArgsConstructor
public class SmsAdminConfigServiceImpl implements SmsAdminConfigService {

    private static final int SMS_CONFIG_GROUP = 14;
    private static final String KEY_ENABLED = "sms_enabled";
    private static final String KEY_TEST_MODE = "sms_test_mode";
    private static final String KEY_TEST_CODE = "sms_test_code";
    private static final String KEY_SECRET_ID = "sms_secret_id";
    private static final String KEY_SECRET_KEY = "sms_secret_key";
    private static final String KEY_SDK_APP_ID = "sms_sdk_app_id";
    private static final String KEY_SIGN_NAME = "sms_sign_name";
    private static final String KEY_TEMPLATE_LOGIN = "sms_template_code_login";
    private static final String KEY_TEMPLATE_PHONE = "sms_template_code_phone";
    private static final String KEY_TEMPLATE_BIND_PHONE = "sms_template_code_bind_phone";
    private static final String KEY_TEMPLATE_ACCOUNT = "sms_template_code_account";
    private static final String KEY_TEMPLATE_PWD = "sms_template_code_pwd";
    private static final String KEY_TEMPLATE_CUSTOM_JSON = "sms_template_custom_configs";
    private static final String KEY_ENDPOINT = "sms_endpoint";
    private static final String KEY_REGION = "sms_region";
    private static final String KEY_CODE_EXPIRE_MINUTES = "sms_code_expire_minutes";
    private static final String KEY_CODE_LENGTH = "sms_code_length";
    private static final String KEY_RATE_LIMIT_PER_MINUTE = "sms_rate_limit_per_minute";
    private static final String KEY_RATE_LIMIT_PER_HOUR = "sms_rate_limit_per_hour";
    private static final String KEY_RATE_LIMIT_PER_DAY = "sms_rate_limit_per_day";

    private final SystemConfigService systemConfigService;
    private final SmsProperties smsProperties;
    private final WeChatSmsProperties weChatSmsProperties;
    private final SmsConfigCryptoService cryptoService;

    @Override
    public SmsAdminConfigDTO getConfig() {
        SmsAdminConfigDTO dto = new SmsAdminConfigDTO();
        dto.setEnabled(smsProperties.getEnabled());
        dto.setTestMode(weChatSmsProperties.isTestMode());
        dto.setTestCode(weChatSmsProperties.getTestCode());
        dto.setSecretId(SmsAdminConfigDTO.maskSecret(resolveSecretId()));
        dto.setSecretKey(SmsAdminConfigDTO.maskSecret(resolveSecretKey()));
        dto.setSdkAppId(smsProperties.getSdkAppId());
        dto.setSignName(smsProperties.getSignName());
        dto.setTemplateCodeLogin(smsProperties.getTemplateCodeLogin());
        dto.setTemplateCodePhone(smsProperties.getTemplateCodePhone());
        dto.setTemplateCodeBindPhone(smsProperties.getTemplateCodeBindPhone());
        dto.setTemplateCodeAccount(smsProperties.getTemplateCodeAccount());
        dto.setTemplateCodePwd(smsProperties.getTemplateCodePwd());
        dto.setCustomTemplates(loadCustomTemplates());
        dto.setEndpoint(weChatSmsProperties.getEndpoint());
        dto.setRegion(smsProperties.getRegion());
        dto.setCodeExpireMinutes(Math.max(1, smsProperties.getCodeExpireSeconds() / 60));
        dto.setCodeLength(smsProperties.getCodeLength());
        dto.setRateLimitPerMinute(smsProperties.getMaxSendPerMinute());
        dto.setRateLimitPerHour(smsProperties.getMaxSendPerHour());
        dto.setRateLimitPerDay(smsProperties.getMaxSendPerDay());
        return dto;
    }

    @Override
    public void saveConfig(SmsAdminConfigDTO dto) {
        if (dto == null) {
            throw new IllegalArgumentException("短信配置不能为空");
        }
        validateTemplateConfig(dto);
        Map<String, SystemConfig> existingMap = getExistingConfigMap();

        savePlain(existingMap, KEY_ENABLED, "短信开关", "是否启用短信发送", booleanValue(dto.getEnabled()));
        savePlain(existingMap, KEY_TEST_MODE, "短信测试模式", "是否启用短信测试模式", booleanValue(dto.getTestMode()));
        savePlain(existingMap, KEY_TEST_CODE, "测试验证码", "测试模式固定验证码", dto.getTestCode());
        saveSensitive(existingMap, KEY_SECRET_ID, "短信 SecretId", "腾讯云短信 SecretId", dto.getSecretId(), dto.isSecretIdMasked());
        saveSensitive(existingMap, KEY_SECRET_KEY, "短信 SecretKey", "腾讯云短信 SecretKey", dto.getSecretKey(), dto.isSecretKeyMasked());
        savePlain(existingMap, KEY_SDK_APP_ID, "短信 SDK AppId", "腾讯云短信 SDK AppId", dto.getSdkAppId());
        savePlain(existingMap, KEY_SIGN_NAME, "短信签名", "腾讯云短信签名", dto.getSignName());
        savePlain(existingMap, KEY_TEMPLATE_LOGIN, "登录验证码模板", "登录验证码模板 ID", dto.getTemplateCodeLogin());
        savePlain(existingMap, KEY_TEMPLATE_PHONE, "修改手机号模板", "修改手机号验证码模板 ID", dto.getTemplateCodePhone());
        savePlain(existingMap, KEY_TEMPLATE_BIND_PHONE, "绑定手机号模板", "首次绑定手机号验证码模板 ID", dto.getTemplateCodeBindPhone());
        savePlain(existingMap, KEY_TEMPLATE_ACCOUNT, "修改账号模板", "修改账号验证码模板 ID", dto.getTemplateCodeAccount());
        savePlain(existingMap, KEY_TEMPLATE_PWD, "修改密码模板", "修改密码验证码模板 ID", dto.getTemplateCodePwd());
        savePlain(existingMap, KEY_TEMPLATE_CUSTOM_JSON, "自定义短信模板", "自定义短信模板 JSON 配置", toTemplateJson(dto.getCustomTemplates()));
        savePlain(existingMap, KEY_ENDPOINT, "短信 Endpoint", "腾讯云短信接口域名", dto.getEndpoint());
        savePlain(existingMap, KEY_REGION, "短信区域", "腾讯云短信区域", dto.getRegion());
        savePlain(existingMap, KEY_CODE_EXPIRE_MINUTES, "验证码有效期", "验证码有效期（分钟）", intValue(dto.getCodeExpireMinutes(), 5));
        savePlain(existingMap, KEY_CODE_LENGTH, "验证码长度", "验证码长度", intValue(dto.getCodeLength(), 6));
        savePlain(existingMap, KEY_RATE_LIMIT_PER_MINUTE, "每分钟发送限制", "同一手机号每分钟发送限制", intValue(dto.getRateLimitPerMinute(), 1));
        savePlain(existingMap, KEY_RATE_LIMIT_PER_HOUR, "每小时发送限制", "同一手机号每小时发送限制", intValue(dto.getRateLimitPerHour(), 5));
        savePlain(existingMap, KEY_RATE_LIMIT_PER_DAY, "每天发送限制", "同一手机号每天发送限制", intValue(dto.getRateLimitPerDay(), 10));
    }

    private Map<String, SystemConfig> getExistingConfigMap() {
        Map<String, SystemConfig> map = new LinkedHashMap<>();
        for (SystemConfig item : systemConfigService.getConfigsByGroup(SMS_CONFIG_GROUP)) {
            map.put(item.getConfigKey(), item);
        }
        return map;
    }

    private void saveSensitive(Map<String, SystemConfig> existingMap, String key, String name, String desc,
                               String value, boolean keepExisting) {
        if (keepExisting && existingMap.containsKey(key)) {
            return;
        }
        String toSave = StringUtils.hasText(value) ? cryptoService.encrypt(value.trim()) : "";
        saveConfig(existingMap, key, name, desc, toSave);
    }

    private void savePlain(Map<String, SystemConfig> existingMap, String key, String name, String desc, String value) {
        saveConfig(existingMap, key, name, desc, value != null ? value.trim() : "");
    }

    private void saveConfig(Map<String, SystemConfig> existingMap, String key, String name, String desc, String value) {
        SystemConfig existing = existingMap.get(key);
        if (existing == null) {
            SystemConfig entity = new SystemConfig();
            entity.setGroupData(SMS_CONFIG_GROUP);
            entity.setName(name);
            entity.setConfigKey(key);
            entity.setConfigValue(value);
            entity.setConfigDesc(desc);
            systemConfigService.addSystemConfig(entity);
            existingMap.put(key, entity);
            return;
        }
        existing.setName(name);
        existing.setConfigDesc(desc);
        existing.setConfigValue(value);
        systemConfigService.updateSystemConfig(existing);
    }

    private String resolveSecretId() {
        return resolveSensitive(KEY_SECRET_ID, v -> cryptoService.decrypt(v), weChatSmsProperties.getSecretId());
    }

    private String resolveSecretKey() {
        return resolveSensitive(KEY_SECRET_KEY, v -> cryptoService.decrypt(v), weChatSmsProperties.getSecretKey());
    }

    private String resolveSensitive(String key, Function<String, String> decoder, String fallback) {
        try {
            String configValue = systemConfigService.getConfigValueByKey(key);
            if (StringUtils.hasText(configValue)) {
                return decoder.apply(configValue);
            }
        } catch (Exception e) {
            log.warn("读取敏感短信配置失败: key={}, error={}", key, e.getMessage());
        }
        return fallback;
    }

    private String booleanValue(Boolean value) {
        return String.valueOf(Boolean.TRUE.equals(value));
    }

    private String intValue(Integer value, int defaultValue) {
        return String.valueOf(value != null ? value : defaultValue);
    }

    private java.util.List<SmsTemplateConfigItemDTO> loadCustomTemplates() {
        try {
            String json = systemConfigService.getConfigValueByKey(KEY_TEMPLATE_CUSTOM_JSON);
            if (!StringUtils.hasText(json)) {
                return new java.util.ArrayList<>();
            }
            return JSONUtil.toList(JSONUtil.parseArray(json), SmsTemplateConfigItemDTO.class);
        } catch (Exception e) {
            log.warn("读取自定义短信模板失败: {}", e.getMessage());
            return new java.util.ArrayList<>();
        }
    }

    private String toTemplateJson(java.util.List<SmsTemplateConfigItemDTO> templates) {
        java.util.List<SmsTemplateConfigItemDTO> normalized = new java.util.ArrayList<>();
        if (templates != null) {
            for (SmsTemplateConfigItemDTO item : templates) {
                if (item == null || !StringUtils.hasText(item.getCode()) || !StringUtils.hasText(item.getTemplateId())) {
                    continue;
                }
                SmsTemplateConfigItemDTO copy = new SmsTemplateConfigItemDTO();
                copy.setCode(item.getCode().trim().toUpperCase());
                copy.setName(StringUtils.hasText(item.getName()) ? item.getName().trim() : item.getCode().trim().toUpperCase());
                copy.setTemplateId(item.getTemplateId().trim());
                copy.setDescription(StringUtils.hasText(item.getDescription()) ? item.getDescription().trim() : "");
                normalized.add(copy);
            }
        }
        return JSONUtil.toJsonStr(normalized);
    }

    private void validateTemplateConfig(SmsAdminConfigDTO dto) {
        if (StringUtils.hasText(dto.getTemplateCodePhone())
                && dto.getTemplateCodePhone().trim().equals(dto.getTemplateCodeBindPhone() != null
                ? dto.getTemplateCodeBindPhone().trim() : null)) {
            throw new IllegalArgumentException("首次绑定手机号模板不能与修改手机号模板相同");
        }

        Set<String> reservedCodes = new HashSet<>();
        reservedCodes.add("LOGIN");
        reservedCodes.add("CHANGE_PHONE");
        reservedCodes.add("BIND_PHONE");
        reservedCodes.add("CHANGE_USERNAME");
        reservedCodes.add("CHANGE_PASSWORD");

        Set<String> seenCodes = new HashSet<>();
        if (dto.getCustomTemplates() == null) {
            return;
        }

        for (SmsTemplateConfigItemDTO item : dto.getCustomTemplates()) {
            if (item == null || !StringUtils.hasText(item.getCode()) || !StringUtils.hasText(item.getTemplateId())) {
                continue;
            }
            String code = item.getCode().trim().toUpperCase();
            if (reservedCodes.contains(code)) {
                throw new IllegalArgumentException("自定义模板业务编码不能与内置业务重复: " + code);
            }
            if (!seenCodes.add(code)) {
                throw new IllegalArgumentException("自定义模板业务编码重复: " + code);
            }
        }
    }
}
