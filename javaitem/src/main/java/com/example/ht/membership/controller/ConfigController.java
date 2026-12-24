package com.example.ht.membership.controller;

import com.example.ht.common.Result;
import com.example.ht.membership.dto.MembershipConfigVO;
import com.example.ht.membership.dto.MembershipSystemConfigVO;
import com.example.ht.newdata.dto.ShopListPageSizeConfigVO;
import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.push.config.WechatNotifyGate;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 小程序端配置查询控制器
 * 提供会员系统配置的查询API（仅返回前端需要的配置项）
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Slf4j
@RestController
@RequestMapping("/config")
@RequiredArgsConstructor
@Tag(name = "Config", description = "小程序端配置查询")
@Validated
public class ConfigController {

    private final SystemConfigService systemConfigService;
    private final WechatNotifyGate wechatNotifyGate;

    /**
     * 获取会员系统配置（小程序端）
     * 仅返回前端需要的配置项：代理商功能开关、返佣功能开关
     *
     * @return 会员系统配置（简化版）
     * @author BlackJack
     * @date 2026-01-12
     */
    @GetMapping("/membership")
    @Operation(summary = "获取会员系统配置", description = "获取会员系统配置，仅返回前端需要的配置项")
    public Result<MembershipConfigVO> getMembershipConfig() {
        log.info("小程序端获取会员系统配置");
        
        try {
            // 获取完整配置
            MembershipSystemConfigVO fullConfig = systemConfigService.getMembershipSystemConfig();
            
            // 转换为小程序端需要的简化配置
            MembershipConfigVO config = MembershipConfigVO.builder()
                    .agentEnabled(fullConfig.getAgentEnabled())
                    .commissionEnabled(fullConfig.getCommissionEnabled())
                    .build();
            
            return Result.success(config);
        } catch (Exception e) {
            log.error("获取会员系统配置失败", e);
            return Result.error(500, "获取配置失败");
        }
    }

    /**
     * 获取订阅消息模板ID（小程序端，无需登录）
     */
    @GetMapping("/subscribe-templates")
    @Operation(summary = "获取订阅消息模板ID", description = "小程序端获取模板ID，用于wx.requestSubscribeMessage")
    public Result<Map<String, String>> getSubscribeTemplates() {
        Map<String, String> templates = new HashMap<>();
        // 管理端可在 system_config 配置下列 key；未配置则不下发，前端跳过对应授权
        putTemplate(templates, "shipping", "wechat_msg_template_shipping",
                WechatNotifyGate.TPL_SHIPPING_ENABLED, WechatNotifyGate.PLATFORM_SHIPPING);
        putTemplate(templates, "orderPaid", "wechat_msg_template_order_paid",
                WechatNotifyGate.TPL_ORDER_PAID_ENABLED, WechatNotifyGate.PLATFORM_ORDER_PAID);
        putTemplate(templates, "orderTrade", "wechat_msg_template_order_trade",
                WechatNotifyGate.TPL_ORDER_TRADE_ENABLED, WechatNotifyGate.PLATFORM_ORDER_TRADE);
        putTemplate(templates, "logistics", "wechat_msg_template_logistics",
                WechatNotifyGate.TPL_LOGISTICS_ENABLED, WechatNotifyGate.PLATFORM_LOGISTICS);
        putTemplate(templates, "withdrawSelf", "wechat_msg_template_withdraw_self",
                WechatNotifyGate.TPL_WITHDRAW_SELF_ENABLED, WechatNotifyGate.PLATFORM_WITHDRAW);
        putTemplate(templates, "withdrawCommission", "wechat_msg_template_withdraw_commission",
                WechatNotifyGate.TPL_WITHDRAW_COMMISSION_ENABLED, WechatNotifyGate.PLATFORM_WITHDRAW);
        return Result.success(templates);
    }

    private void putTemplate(Map<String, String> templates, String alias, String idKey,
                             String enabledKey, String platformKey) {
        if (!wechatNotifyGate.canExposeTemplate(idKey, enabledKey, platformKey)) {
            return;
        }
        String value = systemConfigService.getConfigValueByKey(idKey);
        templates.put(alias, value.trim());
    }

    @GetMapping("/app-push-switches")
    @Operation(summary = "APP实时推送开关（交易通知）", description = "控制佣金收入/自营收入/收款码收款等 APP 推送；极光账号由运维配置，不落库明文")
    public Result<Map<String, Object>> getAppPushSwitches() {
        Map<String, Object> switches = new HashMap<>();
        switches.put("enabled", "true".equalsIgnoreCase(String.valueOf(
                systemConfigService.getConfigValueByKey("app_push_trade_enabled"))));
        switches.put("commissionIncome", "true".equalsIgnoreCase(String.valueOf(
                systemConfigService.getConfigValueByKey("app_push_commission_income"))));
        switches.put("selfOperatedIncome", "true".equalsIgnoreCase(String.valueOf(
                systemConfigService.getConfigValueByKey("app_push_self_operated_income"))));
        switches.put("paymentCodeIncome", "true".equalsIgnoreCase(String.valueOf(
                systemConfigService.getConfigValueByKey("app_push_payment_code_income"))));
        switches.put("allowUser", wechatNotifyGate.flagOn(WechatNotifyGate.PLATFORM_APP_TRADE));
        return Result.success(switches);
    }

    /**
     * 获取店铺商品列表（风格4 列表式）每页显示条数配置（C 端，无需登录）
     *
     * <p>管理端配置、C 端读取，值落在 system_config 表。匿名访客（H5 分享进店）也需要读到，
     * 因此该路径在 SimpleSecurityConfig 中放行；配置缺失时后端回退默认值，C 端无需兜底。
     */
    @GetMapping("/shop-list-page-size")
    @Operation(summary = "获取店铺列表每页条数配置",
            description = "风格4列表式展示下，置顶列表与普通列表每页显示的商品数量；无需登录")
    public Result<ShopListPageSizeConfigVO> getShopListPageSizeConfig() {
        try {
            return Result.success(systemConfigService.getShopListPageSizeConfig());
        } catch (Exception e) {
            log.error("获取店铺列表每页条数配置失败", e);
            return Result.error(500, "获取配置失败");
        }
    }
}
