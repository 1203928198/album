package com.example.ht.sms.config;

public interface SmsAdminConfigService {

    SmsAdminConfigDTO getConfig();

    void saveConfig(SmsAdminConfigDTO dto);
}
