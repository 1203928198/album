package com.example.ht.user.controller;

import com.example.ht.common.Result;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.user.service.PhoneSearchPrivacyService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.NotNull;

@RestController
@RequiredArgsConstructor
@RequestMapping("/user/settings/phone-search")
public class PhoneSearchPrivacyController {
    private final PhoneSearchPrivacyService privacyService;

    @Data
    public static class Setting {
        @NotNull
        private Boolean enabled;
    }

    @GetMapping
    public Result<Setting> get() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) return Result.error(401, "未登录");
        return Result.success(setting(privacyService.isAllowed(userId)));
    }

    @PostMapping
    public Result<Setting> save(@Valid @RequestBody Setting body) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) return Result.error(401, "未登录");
        if (body == null || body.getEnabled() == null) return Result.error(400, "请选择是否允许手机号搜索");
        privacyService.setAllowed(userId, body.getEnabled());
        return Result.success(setting(body.getEnabled()));
    }

    private Setting setting(boolean enabled) {
        Setting result = new Setting();
        result.setEnabled(enabled);
        return result;
    }
}
