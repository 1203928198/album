package com.example.ht.user.service;

import com.example.ht.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** 手机号精确搜索的账号隐私设置，复用 user_settings，实时读取以保证关闭立即生效。 */
@Service
@RequiredArgsConstructor
public class PhoneSearchPrivacyService {
    private final UserSettingsService settingsService;

    public boolean isAllowed(Long userId) {
        String value = settingsService.getSettingValue(userId, "privacy", "allowPhoneSearch");
        // 尚未设置的账号保持原有可搜索行为；异常值按不允许处理。
        return value == null || "true".equalsIgnoreCase(value.trim());
    }

    public void setAllowed(Long userId, boolean enabled) {
        if (!settingsService.saveSetting(userId, "privacy", "allowPhoneSearch", Boolean.toString(enabled))) {
            throw new BusinessException(500, "保存手机号搜索设置失败，请重试");
        }
    }
}
