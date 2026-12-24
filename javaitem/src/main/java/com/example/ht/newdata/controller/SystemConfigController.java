package com.example.ht.newdata.controller;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.config.MerConfiguration;
import com.example.ht.config.WxPayConfiguration;
import com.example.ht.newdata.dto.MiniProgramLaunchConfigDTO;
import com.example.ht.newdata.dto.MiniProgramLaunchConfigVO;
import com.example.ht.newdata.entity.SystemConfig;
import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.shopstat.service.ShopStatService;
import com.example.ht.payment.config.PlatformPaymentConfigCache;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.CacheManager;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.constraints.NotNull;
import javax.validation.constraints.NotBlank;
import java.util.*;

/**
 * 系统配置表Controller类
 */
@Slf4j
@RestController
@RequestMapping("/admin/system-config")
@RequiredArgsConstructor
@Tag(name = "SystemConfig", description = "系统配置管理接口")
@Validated
public class SystemConfigController {

    private final SystemConfigService systemConfigService;
    private final PlatformPaymentConfigCache paymentConfigCache;
    private final WxPayConfiguration wxPayConfiguration;
    private final MerConfiguration merConfiguration;
    private final CacheManager cacheManager;
    private final ShopStatService shopStatService;

    // 支付配置相关的 key（group=5）
    private static final Set<String> PAYMENT_CONFIG_KEYS = new HashSet<>(Arrays.asList(
            "wechat_pay_config_code", "wechat_pay_config_appid", "wechat_pay_config_api_key",
            "wechat_pay_config_interface_mode",
            "wechat_pay_config_private_key", "wechat_pay_config_cert_serial_no",
            "wechat_pay_config_apiv3_key"
    ));
    // 汇付SDK相关的 key（group=11）
    private static final Set<String> HUIFU_CONFIG_KEYS = new HashSet<>(Arrays.asList(
            "huifu_sys_id", "huifu_product_id", "huifu_rsa_private_key",
            "huifu_rsa_public_key", "huifu_debug", "huifu_pro_mode"
    ));
    // 全局人气基数配置 key
    private static final String GLOBAL_DEFAULT_VISIT_COUNT_KEY = "global_default_visit_count";

    @GetMapping("/list")
    @Operation(summary = "分页查询系统配置列表")
    public Result<PageResult<SystemConfig>> getSystemConfigList(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) Integer group) {
        log.info("查询系统配置列表，页码：{}，每页数量：{}，分组：{}", page, pageSize, group);
        PageResult<SystemConfig> result = systemConfigService.getSystemConfigList(page, pageSize, group);
        return Result.success(result);
    }

    @GetMapping("/detail/{id}")
    @Operation(summary = "根据ID查询系统配置详情")
    public Result<SystemConfig> getSystemConfigDetail(@PathVariable @NotNull Long id) {
        log.info("查询系统配置详情，ID：{}", id);
        SystemConfig systemConfig = systemConfigService.getById(id);
        if (systemConfig == null) {
            return Result.error(404, "系统配置不存在");
        }
        return Result.success(systemConfig);
    }

    @GetMapping("/by-key")
    @Operation(summary = "根据配置键获取配置值")
    public Result<String> getConfigValueByKey(@RequestParam @NotBlank String configKey) {
        log.info("根据配置键获取配置值，配置键：{}", configKey);
        String configValue = systemConfigService.getConfigValueByKey(configKey);
        if (configValue == null) {
            return Result.error(404, "配置不存在");
        }
        return Result.success(configValue);
    }

    @GetMapping("/by-group/{group}")
    @Operation(summary = "根据分组获取配置列表")
    public Result<List<SystemConfig>> getConfigsByGroup(@PathVariable @NotNull Integer group) {
        log.info("根据分组获取配置列表，分组：{}", group);
        List<SystemConfig> list = systemConfigService.getConfigsByGroup(group);
        return Result.success(list);
    }

    @GetMapping("/all-map")
    @Operation(summary = "获取所有配置的键值对")
    public Result<Map<String, String>> getAllConfigMap() {
        log.info("获取所有配置的键值对");
        Map<String, String> configMap = systemConfigService.getAllConfigMap();
        return Result.success(configMap);
    }

    @GetMapping("/mini-program-launch")
    @Operation(summary = "获取微信小程序拉起配置")
    public Result<MiniProgramLaunchConfigVO> getMiniProgramLaunchConfig() {
        return Result.success(systemConfigService.getMiniProgramLaunchConfig());
    }

    @PutMapping("/mini-program-launch")
    @Operation(summary = "更新微信小程序拉起配置")
    public Result<Boolean> updateMiniProgramLaunchConfig(@Validated @RequestBody MiniProgramLaunchConfigDTO configDTO) {
        boolean success = systemConfigService.updateMiniProgramLaunchConfig(configDTO);
        return success ? Result.success(true) : Result.error(500, "更新微信小程序拉起配置失败");
    }

    @PostMapping
    @Operation(summary = "添加系统配置")
    public Result<Boolean> addSystemConfig(@RequestBody SystemConfig systemConfig) {
        log.info("添加系统配置，配置键：{}", systemConfig.getConfigKey());
        boolean success = systemConfigService.addSystemConfig(systemConfig);
        if (success) {
            refreshCachesIfNeeded(Collections.singletonList(systemConfig));
        }
        return success ? Result.success(true) : Result.error(500, "添加失败，配置键可能已存在");
    }

    @PostMapping("/batch")
    @Operation(summary = "批量添加系统配置")
    public Result<Boolean> addSystemConfigBatch(@RequestBody List<SystemConfig> systemConfigs) {
        log.info("批量添加系统配置，配置数量：{}", systemConfigs.size());
        boolean success = systemConfigService.addSystemConfigBatch(systemConfigs);
        if (success) {
            refreshCachesIfNeeded(systemConfigs);
        }
        return success ? Result.success(true) : Result.error(500, "批量添加失败，可能存在重复的配置键");
    }

    @PostMapping("/batch-update")
    @Operation(summary = "批量更新系统配置")
    public Result<Boolean> updateSystemConfigBatch(@RequestBody List<SystemConfig> systemConfigs) {
        log.info("批量更新系统配置，配置数量：{}", systemConfigs.size());
        boolean success = systemConfigService.updateSystemConfigBatch(systemConfigs);
        if (success) {
            refreshCachesIfNeeded(systemConfigs);
        }
        return success ? Result.success(true) : Result.error(500, "批量更新失败");
    }

    /**
     * 根据保存的配置项判断是否需要刷新缓存
     */
    private void refreshCachesIfNeeded(List<SystemConfig> systemConfigs) {
        boolean needRefreshPayment = false;
        boolean needRefreshHuifu = false;
        boolean needClearVisitCache = false;

        for (SystemConfig config : systemConfigs) {
            String key = config.getConfigKey();
            if (key == null) continue;
            if (PAYMENT_CONFIG_KEYS.contains(key)) {
                needRefreshPayment = true;
            }
            if (HUIFU_CONFIG_KEYS.contains(key)) {
                needRefreshHuifu = true;
            }
            if (GLOBAL_DEFAULT_VISIT_COUNT_KEY.equals(key)) {
                needClearVisitCache = true;
            }
        }

        if (needRefreshPayment) {
            try {
                paymentConfigCache.refreshConfig();
                wxPayConfiguration.refreshWxPayConfig();
                log.info("支付配置缓存已刷新");
            } catch (Exception e) {
                log.error("支付配置缓存刷新失败", e);
            }
        }

        if (needRefreshHuifu) {
            try {
                merConfiguration.refreshConfig();
                log.info("汇付SDK配置已刷新");
            } catch (Exception e) {
                log.error("汇付SDK配置刷新失败", e);
            }
        }

        if (needClearVisitCache) {
            try {
                cacheManager.getCache("userVisitLog").clear();
                shopStatService.refreshPopularityBases();
                log.info("人气缓存已清空");
            } catch (Exception e) {
                log.error("人气缓存清空失败", e);
            }
        }
    }


    @PutMapping
    @Operation(summary = "更新系统配置")
    public Result<Boolean> updateSystemConfig(@RequestBody SystemConfig systemConfig) {
        log.info("更新系统配置，配置ID：{}", systemConfig.getId());
        boolean success = systemConfigService.updateSystemConfig(systemConfig);
        if (success) {
            refreshCachesIfNeeded(Collections.singletonList(systemConfig));
        }
        return success ? Result.success(true) : Result.error(500, "更新失败");
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除系统配置")
    public Result<Boolean> deleteSystemConfig(@PathVariable @NotNull Long id) {
        log.info("删除系统配置，配置ID：{}", id);
        SystemConfig existing = systemConfigService.getById(id);
        boolean success = systemConfigService.deleteSystemConfig(id);
        if (success && existing != null) {
            refreshCachesIfNeeded(Collections.singletonList(existing));
        }
        return success ? Result.success(true) : Result.error(500, "删除失败");
    }
}
