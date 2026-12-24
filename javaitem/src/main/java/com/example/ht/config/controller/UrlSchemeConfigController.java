package com.example.ht.config.controller;

import com.example.ht.common.Result;
import com.example.ht.config.UrlSchemeConfigDTO;
import com.example.ht.config.UrlSchemeConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 管理端 URL Scheme 配置控制器
 * <p>
 * 控制 H5 跳转微信小程序 URL Scheme 的 appId / appSecret / envVersion。
 * 配置持久化存储在 Redis（key: {@code wx:urlscheme:config}），首次未命中时从数据库加载。
 * </p>
 *
 * @author ht
 * @since 2026-07-14
 */
@Slf4j
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
@Tag(name = "UrlSchemeConfig", description = "管理端 URL Scheme 配置")
@Validated
public class UrlSchemeConfigController {

    private final UrlSchemeConfigService urlSchemeConfigService;

    @GetMapping("/urlscheme-config")
    @Operation(summary = "获取 URL Scheme 配置",
               description = "返回 appId / appSecret（脱敏） / envVersion")
    public Result<UrlSchemeConfigDTO> getUrlSchemeConfig() {
        UrlSchemeConfigDTO config = urlSchemeConfigService.getConfig();
        return Result.success(config);
    }

    @PutMapping("/urlscheme-config")
    @Operation(summary = "更新 URL Scheme 配置",
               description = "更新 appId / appSecret / envVersion。"
                           + " appSecret 传 **** 或不传表示保持原值；"
                           + " appId / envVersion 不传或为空也表示保持原值。")
    public Result<Void> updateUrlSchemeConfig(@RequestBody UrlSchemeConfigDTO dto) {
        log.info("更新 URL Scheme 配置: appId={}, envVersion={}", dto.getAppId(), dto.getEnvVersion());
        urlSchemeConfigService.saveConfig(dto);
        return Result.success();
    }

    @DeleteMapping("/urlscheme-config")
    @Operation(summary = "重置 URL Scheme 配置",
               description = "envVersion 重置为 develop，appId/appSecret 保持不变")
    public Result<Void> resetUrlSchemeConfig() {
        urlSchemeConfigService.resetConfig();
        return Result.success();
    }
}
