package com.example.ht.sms.controller;

import com.example.ht.common.Result;
import com.example.ht.sms.config.SmsAdminConfigDTO;
import com.example.ht.sms.config.SmsAdminConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
@Validated
@Tag(name = "SmsAdminConfig", description = "管理端短信配置")
public class SmsAdminConfigController {

    private final SmsAdminConfigService smsAdminConfigService;

    @GetMapping("/sms-config")
    @Operation(summary = "获取短信配置", description = "返回短信配置，敏感密钥脱敏展示")
    public Result<SmsAdminConfigDTO> getConfig() {
        return Result.success(smsAdminConfigService.getConfig());
    }

    @PutMapping("/sms-config")
    @Operation(summary = "更新短信配置", description = "更新短信配置，SecretId/SecretKey 由后端加密存储")
    public Result<Void> updateConfig(@RequestBody SmsAdminConfigDTO dto) {
        log.info("更新短信配置: enabled={}, testMode={}, sdkAppId={}",
                dto.getEnabled(), dto.getTestMode(), dto.getSdkAppId());
        smsAdminConfigService.saveConfig(dto);
        return Result.success();
    }
}
