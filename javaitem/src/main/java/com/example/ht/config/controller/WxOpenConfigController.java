package com.example.ht.config.controller;

import com.example.ht.common.Result;
import com.example.ht.config.WxOpenConfigDTO;
import com.example.ht.config.WxOpenConfigVO;
import com.example.ht.config.service.WxOpenConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 管理端微信开放平台配置控制器
 * <p>
 * 提供微信扫码登录及多域名支持的配置查询与更新接口。
 * 配置持久化存储在 Redis 中，YAML 仅作兜底。
 * </p>
 *
 * @author ht
 * @since 2026-06-03
 */
@Slf4j
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
@Tag(name = "WxOpenConfig", description = "管理端微信开放平台配置")
@Validated
public class WxOpenConfigController {

    private final WxOpenConfigService wxOpenConfigService;

    /**
     * 获取微信开放平台配置
     * <p>
     * 包含微信扫码登录和多域名支持相关的完整字段数据：
     * appId、appSecret、callbackUrl、signKey、allowedRedirectHosts、
     * enableScanLogin、tokenExpireSeconds。
     * </p>
     *
     * @return 微信开放平台配置
     */
    @GetMapping("/wx-open-config")
    @Operation(summary = "获取微信开放平台配置", description = "获取微信扫码登录及多域名支持配置，包含 appId、appSecret、回调地址、签名密钥、允许域名列表等完整字段")
    public Result<WxOpenConfigVO> getWxOpenConfig() {
        log.info("获取微信开放平台配置");
        WxOpenConfigVO config = wxOpenConfigService.getConfig();
        return Result.success(config);
    }

    /**
     * 更新微信开放平台配置
     * <p>
     * 全量覆盖 Redis 中的配置，立即生效。
     * </p>
     *
     * @param dto 微信开放平台配置
     * @return 操作结果
     */
    @PutMapping("/wx-open-config")
    @Operation(summary = "更新微信开放平台配置", description = "更新微信扫码登录及多域名支持配置，全量覆盖并持久化到 Redis，立即生效")
    public Result<Void> updateWxOpenConfig(@RequestBody WxOpenConfigDTO dto) {
        log.info("更新微信开放平台配置: appId={}, enableScanLogin={}, allowedRedirectHosts={}",
                dto.getAppId(), dto.getEnableScanLogin(), dto.getAllowedRedirectHosts());
        wxOpenConfigService.saveConfig(dto);
        log.info("微信开放平台配置更新成功");
        return Result.success();
    }

    /**
     * 重置微信开放平台配置
     * <p>
     * 从 YAML 兜底配置重新加载并写入 Redis。仅管理员显式点击"重置配置"时调用。
     * </p>
     *
     * @return 操作结果
     */
    @DeleteMapping("/wx-open-config")
    @Operation(summary = "重置微信开放平台配置", description = "从 YAML 兜底配置重新加载并写入 Redis，仅管理员显式重置时使用")
    public Result<Void> resetWxOpenConfig() {
        log.info("重置微信开放平台配置（从 YAML 重新加载）");
        wxOpenConfigService.resetConfig();
        log.info("微信开放平台配置已重置");
        return Result.success();
    }
}
