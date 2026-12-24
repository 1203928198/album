package com.example.ht.user.controller;

import com.example.ht.common.Result;
import com.example.ht.exception.BusinessException;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.push.config.WechatNotifyGate;
import com.example.ht.user.dto.*;
import com.example.ht.user.service.UserService;
import com.example.ht.user.service.UserSettingsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Validated
@RestController
@RequestMapping("/user/settings")
@RequiredArgsConstructor
@Tag(name = "用户设置管理")
public class UserSettingsController {

    private final UserSettingsService userSettingsService;
    private final UserService userService;
    private final WechatNotifyGate wechatNotifyGate;

    // ============ 设置获取接口 ============

    @GetMapping("/chat-push")
    @Operation(summary = "读取聊天 APP 实时通知开关")
    public Result<Map<String, Object>> getChatPushSetting() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        String stored = userSettingsService.getSettingValue(userId, "push", "chatRealtime");
        boolean enabled = stored == null || !"false".equalsIgnoreCase(stored.trim());
        Map<String, Object> data = new HashMap<>();
        data.put("enabled", enabled);
        return Result.success(data);
    }

    @PostMapping("/chat-push")
    @Operation(summary = "保存聊天 APP 实时通知开关")
    public Result<Map<String, Object>> saveChatPushSetting(@RequestBody Map<String, Object> body) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        boolean enabled = true;
        if (body != null && body.get("enabled") != null) {
            enabled = Boolean.parseBoolean(String.valueOf(body.get("enabled")));
        }
        boolean saved = userSettingsService.saveSetting(userId, "push", "chatRealtime", enabled ? "true" : "false");
        if (!saved) {
            return Result.error(500, "保存失败");
        }
        Map<String, Object> data = new HashMap<>();
        data.put("enabled", enabled);
        return Result.success(data);
    }

    @GetMapping("/notify-switches")
    @Operation(summary = "读取消息通知开关（用户 + 平台总控）")
    public Result<Map<String, Object>> getNotifySwitches() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        Map<String, Object> data = new HashMap<>();
        data.put("shipping", wechatNotifyGate.userOn(userId, WechatNotifyGate.USER_SHIPPING));
        data.put("orderPaid", wechatNotifyGate.userOn(userId, WechatNotifyGate.USER_ORDER_PAID));
        data.put("orderTrade", wechatNotifyGate.userOn(userId, WechatNotifyGate.USER_ORDER_TRADE));
        data.put("logistics", wechatNotifyGate.userOn(userId, WechatNotifyGate.USER_LOGISTICS));
        data.put("withdraw", wechatNotifyGate.userOn(userId, WechatNotifyGate.USER_WITHDRAW));
        data.put("appTrade", wechatNotifyGate.userOn(userId, WechatNotifyGate.USER_APP_TRADE));
        Map<String, Object> platform = new HashMap<>();
        platform.put("shipping", wechatNotifyGate.flagOn(WechatNotifyGate.PLATFORM_SHIPPING));
        platform.put("orderPaid", wechatNotifyGate.flagOn(WechatNotifyGate.PLATFORM_ORDER_PAID));
        platform.put("orderTrade", wechatNotifyGate.flagOn(WechatNotifyGate.PLATFORM_ORDER_TRADE));
        platform.put("logistics", wechatNotifyGate.flagOn(WechatNotifyGate.PLATFORM_LOGISTICS));
        platform.put("withdraw", wechatNotifyGate.flagOn(WechatNotifyGate.PLATFORM_WITHDRAW));
        platform.put("appTrade", wechatNotifyGate.flagOn(WechatNotifyGate.PLATFORM_APP_TRADE));
        data.put("platform", platform);
        return Result.success(data);
    }

    @PostMapping("/notify-switches")
    @Operation(summary = "保存消息通知开关")
    public Result<Map<String, Object>> saveNotifySwitches(@RequestBody Map<String, Object> body) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        if (body == null) {
            return Result.error(400, "参数不能为空");
        }
        saveNotifyFlag(userId, WechatNotifyGate.USER_SHIPPING, body.get("shipping"), WechatNotifyGate.PLATFORM_SHIPPING);
        saveNotifyFlag(userId, WechatNotifyGate.USER_ORDER_PAID, body.get("orderPaid"), WechatNotifyGate.PLATFORM_ORDER_PAID);
        saveNotifyFlag(userId, WechatNotifyGate.USER_ORDER_TRADE, body.get("orderTrade"), WechatNotifyGate.PLATFORM_ORDER_TRADE);
        saveNotifyFlag(userId, WechatNotifyGate.USER_LOGISTICS, body.get("logistics"), WechatNotifyGate.PLATFORM_LOGISTICS);
        saveNotifyFlag(userId, WechatNotifyGate.USER_WITHDRAW, body.get("withdraw"), WechatNotifyGate.PLATFORM_WITHDRAW);
        saveNotifyFlag(userId, WechatNotifyGate.USER_APP_TRADE, body.get("appTrade"), WechatNotifyGate.PLATFORM_APP_TRADE);
        return getNotifySwitches();
    }

    private void saveNotifyFlag(Long userId, String settingKey, Object raw, String platformKey) {
        if (raw == null) {
            return;
        }
        boolean enabled = Boolean.parseBoolean(String.valueOf(raw));
        if (enabled && !wechatNotifyGate.flagOn(platformKey)) {
            enabled = false;
        }
        userSettingsService.saveSetting(userId, "push", settingKey, enabled ? "true" : "false");
    }

    @GetMapping("/inventory-display")
    @Operation(summary = "读取指定卖家的库存展示设置")
    public Result<InventoryDisplaySettingsDTO> getInventoryDisplaySettings(@RequestParam Long userId) {
        if (userId == null || userId <= 0) {
            return Result.error(400, "店主ID无效");
        }
        String mode = userSettingsService.getSettingValue(userId, "display", "inventoryDisplayMode");
        if (mode != null && !"hidden".equals(mode) && !"exact".equals(mode) && !"range".equals(mode)) {
            log.error("库存展示配置无效，userId={}", userId);
            return Result.error(500, "库存展示配置无效");
        }
        InventoryDisplaySettingsDTO settings = new InventoryDisplaySettingsDTO();
        settings.setMode(mode == null ? "range" : mode);
        return Result.success(settings);
    }

    @PostMapping("/inventory-display")
    @Operation(summary = "保存当前卖家的库存展示设置")
    public Result<InventoryDisplaySettingsDTO> saveInventoryDisplaySettings(
            @Valid @RequestBody InventoryDisplaySettingsDTO settings) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        boolean saved = userSettingsService.saveInventoryDisplaySettings(userId, settings);
        return saved ? Result.success(settings) : Result.error(500, "库存展示配置保存失败");
    }

    @GetMapping("/ai")
    @Operation(summary = "获取AI设置")
    public Result<AiSettingsDTO> getAiSettings() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        AiSettingsDTO settings = userSettingsService.getAiSettings(userId);
        return Result.success(settings);
    }

    @GetMapping("/product")
    @Operation(summary = "获取商品发布设置")
    public Result<ProductSettingsDTO> getProductSettings() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        ProductSettingsDTO settings = userSettingsService.getProductSettings(userId);
        return Result.success(settings);
    }

    @GetMapping("/order-tip")
    @Operation(summary = "获取卖家下单提示（已废弃，请改用发货设置中的快递/自提提示语）")
    @Deprecated
    public Result<OrderTipSettingsDTO> getOrderTipSettings() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        // 旧版统一下单提示已废弃，始终返回空，避免继续生效
        OrderTipSettingsDTO settings = new OrderTipSettingsDTO();
        settings.setContent("");
        return Result.success(settings);
    }

    @GetMapping("/transfer")
    @Operation(summary = "获取商品转存设置（综合）", description = "聚合原AI设置与独立的商品转存过滤设置")
    public Result<TransferSettingsDTO> getTransferSettings() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        TransferSettingsDTO dto = new TransferSettingsDTO();
        AiSettingsDTO ai = userSettingsService.getAiSettings(userId);
        dto.setBarcodeEnabled(ai != null && Boolean.TRUE.equals(ai.getBarcodeEnabled()));
        dto.setProductCodeEnabled(ai != null && Boolean.TRUE.equals(ai.getProductCodeEnabled()));
        dto.setHideDescPrice(transferFlag(userId, "hideDescPrice"));
        dto.setAutoFillPrice(transferFlag(userId, "autoFillPrice"));
        dto.setHideContact(transferFlag(userId, "hideContact"));
        dto.setHideContactImage(transferFlag(userId, "hideContactImage"));
        return Result.success(dto);
    }

    @PostMapping("/transfer")
    @Operation(summary = "保存商品转存设置（综合）", description = "一次性保存所有与转存相关的设置")
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public Result<Void> saveTransferSettings(@RequestBody TransferSettingsDTO dto) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        saveSettingFlag(userId, "ai", "barcodeEnabled", dto.getBarcodeEnabled());
        saveSettingFlag(userId, "ai", "productCodeEnabled", dto.getProductCodeEnabled());
        saveTransferFlag(userId, "hideDescPrice", dto.getHideDescPrice());
        saveTransferFlag(userId, "autoFillPrice", dto.getAutoFillPrice());
        saveTransferFlag(userId, "hideContact", dto.getHideContact());
        saveTransferFlag(userId, "hideContactImage", dto.getHideContactImage());
        return Result.success();
    }

    private Boolean transferFlag(Long userId, String key) {
        return "true".equals(userSettingsService.getSettingValue(userId, "transfer", key));
    }

    private void saveTransferFlag(Long userId, String key, Boolean value) {
        saveSettingFlag(userId, "transfer", key, value);
    }

    private void saveSettingFlag(Long userId, String type, String key, Boolean value) {
        if (value != null && !userSettingsService.saveSetting(userId, type, key, value.toString())) {
            throw new IllegalStateException("保存转存设置失败: " + key);
        }
    }
    @GetMapping("/priceSettings")
    @Operation(summary = "获取素材搬家设置")
    public Result<ProductSettingsDTO> getPriceSettings() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        ProductSettingsDTO settings = userSettingsService.getPriceSettings(userId);
        return Result.success(settings);
    }

    // ============ 设置保存接口 ============

    @PostMapping("/ai")
    @Operation(summary = "保存AI设置")
    public Result<Void> saveAiSettings(@RequestBody AiSettingsDTO settings) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        boolean success = userSettingsService.saveAiSettings(userId, settings);
        return success ? Result.success() : Result.error("保存失败");
    }

    @PostMapping("/product")
    @Operation(summary = "保存商品发布设置")
    public Result<Void> saveProductSettings(@RequestBody ProductSettingsDTO settings) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        boolean success = userSettingsService.saveProductSettings(userId, settings);
        return success ? Result.success() : Result.error("保存失败");
    }

    @PostMapping("/order-tip")
    @Operation(summary = "保存卖家下单提示（已废弃，请改用发货设置中的快递/自提提示语）")
    @Deprecated
    public Result<Void> saveOrderTipSettings(@Valid @RequestBody OrderTipSettingsDTO settings) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        // 不再写入旧配置，提示语已迁移到发货设置
        return Result.success();
    }
    @PostMapping("/priceSettings")
    @Operation(summary = "保存素材搬家设置")
    public Result<Void> savePriceSettings(@RequestBody ProductSettingsDTO settings) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        boolean success = userSettingsService.savePriceSettings(userId, settings);
        return success ? Result.success() : Result.error("保存失败");
    }
    // ============ 验证码发送接口 ============

    @PostMapping("/phone/code")
    @Operation(summary = "发送修改手机号验证码（发送到老手机号）")
    public Result<Void> sendChangePhoneCode() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        try {
            // 发送到老手机号的验证码
            userService.sendChangePhoneCodeByOldPhone(userId);
            return Result.success();
        } catch (BusinessException e) {
            log.warn("[发送修改手机号验证码] 业务异常：{}", e.getMessage());
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            log.error("[发送修改手机号验证码] 系统异常", e);
            return Result.error("验证码发送失败，请稍后重试");
        }
    }

    @PostMapping("/phone/verify")
    @Operation(summary = "验证修改手机号验证码（验证老手机号）")
    public Result<Void> verifyChangePhoneCode(@Valid @RequestBody VerifyCodeRequest request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        try {
            // 获取用户信息
            com.example.ht.user.entity.User user = userService.getById(userId);
            if (user == null) {
                return Result.error(404, "用户不存在");
            }

            // 验证老手机号的验证码
            if (user.getPhone() == null || user.getPhone().isEmpty()) {
                return Result.error(400, "请先绑定手机号");
            }

            boolean isValid = userService.verifyPhoneCode(user.getPhone(), request.getCode());
            return isValid ? Result.success() : Result.error(400, "验证码错误或已过期");
        } catch (BusinessException e) {
            log.warn("[验证修改手机号验证码] 业务异常：{}", e.getMessage());
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            log.error("[验证修改手机号验证码] 系统异常", e);
            return Result.error("验证码验证失败");
        }
    }


    @PostMapping("/password/code")
    @Operation(summary = "发送修改密码验证码")
    public Result<Void> sendChangePasswordCode() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        try {
            userService.sendChangePasswordCode(userId);
            return Result.success();
        } catch (BusinessException e) {
            log.warn("[发送修改密码验证码] 业务异常: {}", e.getMessage());
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            log.error("[发送修改密码验证码] 系统异常", e);
            return Result.error("验证码发送失败，请稍后重试");
        }
    }

    @PostMapping("/username/code")
    @Operation(summary = "发送修改用户名验证码")
    public Result<Void> sendChangeUsernameCode() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        try {
            userService.sendChangeUsernameCode(userId);
            return Result.success();
        } catch (BusinessException e) {
            log.warn("[发送修改用户名验证码] 业务异常: {}", e.getMessage());
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            log.error("[发送修改用户名验证码] 系统异常", e);
            return Result.error("验证码发送失败，请稍后重试");
        }
    }

    // ============ 绑定手机号接口 ============

    @PostMapping("/phone/bind/code")
    @Operation(summary = "发送绑定手机号验证码（首次绑定）")
    public Result<Void> sendBindPhoneCode(@Valid @RequestBody SendCodeRequest request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        try {
            userService.sendBindPhoneCode(request.getPhone());
            return Result.success();
        } catch (BusinessException e) {
            log.warn("[发送绑定手机号验证码] 业务异常: {}", e.getMessage());
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            log.error("[发送绑定手机号验证码] 系统异常", e);
            return Result.error("验证码发送失败，请稍后重试");
        }
    }

    @PostMapping("/phone/bind")
    @Operation(summary = "首次绑定手机号", description = "用户首次绑定手机号，无需旧手机验证")
    public Result<Void> bindPhone(@Valid @RequestBody ChangePhoneDTO dto) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        try {
            boolean success = userService.bindPhone(userId, dto.getPhone(), dto.getCode());
            return success ? Result.success() : Result.error("手机号绑定失败");
        } catch (BusinessException e) {
            log.warn("[绑定手机号] 业务异常: {}", e.getMessage());
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            log.error("[绑定手机号] 系统异常", e);
            return Result.error("系统错误，请稍后重试");
        }
    }

    // ============ 修改操作接口 ============

    @PostMapping("/phone")
    @Operation(summary = "修改手机号")
    public Result<Void> changePhone(@Valid @RequestBody ChangePhoneDTO dto) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        try {
            boolean success = userService.updatePhone(userId, dto.getPhone(), dto.getCode());
            return success ? Result.success() : Result.error("手机号修改失败");
        } catch (BusinessException e) {
            log.warn("[修改手机号] 业务异常: {}", e.getMessage());
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            log.error("[修改手机号] 系统异常", e);
            return Result.error("系统错误，请稍后重试");
        }
    }

    @PostMapping("/password")
    @Operation(summary = "修改密码")
    public Result<Void> changePassword(@Valid @RequestBody ChangePasswordDTO dto) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        try {
            boolean success = userService.updatePassword(
                    userId,
                    dto.getNewPassword(),
                    dto.getCode()
            );
            return success ? Result.success() : Result.error("密码修改失败");
        } catch (BusinessException e) {
            log.warn("[修改密码] 业务异常: {}", e.getMessage());
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            log.error("[修改密码] 系统异常", e);
            return Result.error("系统错误，请稍后重试");
        }
    }

    @PostMapping("/username")
    @Operation(summary = "修改登录账号")
    public Result<Void> changeUsername(@Valid @RequestBody ChangeUsernameDTO dto) {
        log.info("[修改登录账号] 请求到达，新账号：{}", dto.getNewUsername());
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        try {
            boolean success = userService.updateUsername(
                    userId,
                    dto.getNewUsername(),
                    dto.getCode()
            );
            return success ? Result.success() : Result.error("用户名修改失败");
        } catch (BusinessException e) {
            log.warn("[修改用户名] 业务异常: {}", e.getMessage());
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            log.error("[修改用户名] 系统异常", e);
            return Result.error("系统错误，请稍后重试");
        }
    }

    // ============ 查询检查接口 ============

    @GetMapping("/check-username")
    @Operation(summary = "检查用户名是否可用")
    public Result<Boolean> checkUsernameAvailable(
            @Parameter(description = "用户名", required = true, example = "testuser")
            @RequestParam @NotBlank String username) {
        try {
            boolean available = userService.isUsernameAvailable(username);
            return Result.success(available);
        } catch (Exception e) {
            log.error("[检查用户名] 系统异常", e);
            return Result.error("系统错误，请稍后重试");
        }
    }


    @GetMapping("/price-markup-rule")
    @Operation(summary = "获取当前用户的加价规则")
    public Result<PriceMarkupRuleDTO> getPriceMarkupRule() {
        try {
            Long userId = SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(401, "未登录");
            }

            log.debug("[获取加价规则] 用户ID: {}", userId);
            PriceMarkupRuleDTO rule = userService.getPriceMarkupRule(userId);

            return Result.success(rule);
        } catch (Exception e) {
            log.error("[获取加价规则] 异常", e);
            return Result.error(500, "获取加价规则失败: " + e.getMessage());
        }
    }

    @PostMapping("/price-markup-rule")
    @Operation(summary = "更新当前用户的加价规则")
    public Result<Boolean> updatePriceMarkupRule(@Valid @RequestBody PriceMarkupRuleDTO ruleDTO) {
        try {
            Long userId = SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(401, "未登录");
            }

            log.info("[更新加价规则] 用户ID: {}, 规则: {}", userId, ruleDTO);

            // 验证规则逻辑
            if ("fixed".equals(ruleDTO.getPriceMarkupType())) {
                if (ruleDTO.getPriceMarkupFixed() == null) {
                    return Result.error(400, "固定加价金额不能为空");
                }
            } else if ("ratio".equals(ruleDTO.getPriceMarkupType())) {
                if (ruleDTO.getPriceMarkupRatio() == null) {
                    return Result.error(400, "加价比例不能为空");
                }
                // 验证比例合理性（可选）
                if (ruleDTO.getPriceMarkupRatio().compareTo(new BigDecimal("1000")) > 0) {
                    return Result.error(400, "加价比例不能超过1000%");
                }
            } else {
                return Result.error(400, "加价类型必须是 fixed 或 ratio");
            }

            boolean success = userService.updatePriceMarkupRule(userId, ruleDTO);

            if (success) {
                log.info("[更新加价规则] 成功，用户ID: {}", userId);
                return Result.success(true);
            } else {
                log.error("[更新加价规则] 失败，用户ID: {}", userId);
                return Result.error(500, "更新加价规则失败");
            }
        } catch (Exception e) {
            log.error("[更新加价规则] 异常", e);
            return Result.error(500, "更新加价规则失败: " + e.getMessage());
        }
    }

    @GetMapping("/price-items")
    @Operation(summary = "获取价格管理（店铺级）配置")
    public Result<PriceItemSettingsDTO> getPriceItemSettings() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            return Result.success(userSettingsService.getPriceItemSettings(userId));
        } catch (Exception e) {
            log.error("[获取价格项配置] 异常", e);
            return Result.error(500, "获取价格项配置失败: " + e.getMessage());
        }
    }

    @PostMapping("/price-items")
    @Operation(summary = "保存价格管理（店铺级）配置")
    public Result<PriceItemSettingsDTO> savePriceItemSettings(@RequestBody PriceItemSettingsDTO settings) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            boolean saved = userSettingsService.savePriceItemSettings(userId, settings);
            if (!saved) {
                return Result.error(500, "价格项配置保存失败");
            }
            return Result.success(userSettingsService.getPriceItemSettings(userId));
        } catch (Exception e) {
            log.error("[保存价格项配置] 异常", e);
            return Result.error(500, "价格项配置保存失败: " + e.getMessage());
        }
    }
}
