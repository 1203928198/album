package com.example.ht.push.config;

import cn.hutool.core.util.StrUtil;
import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.user.service.UserSettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class WechatNotifyGate {

    public static final String PLATFORM_SHIPPING = "wechat_notify_platform_shipping";
    public static final String PLATFORM_ORDER_PAID = "wechat_notify_platform_order_paid";
    public static final String PLATFORM_ORDER_TRADE = "wechat_notify_platform_order_trade";
    public static final String PLATFORM_LOGISTICS = "wechat_notify_platform_logistics";
    public static final String PLATFORM_WITHDRAW = "wechat_notify_platform_withdraw";
    public static final String PLATFORM_APP_TRADE = "app_push_allow_user";

    public static final String TPL_SHIPPING_ENABLED = "wechat_msg_template_shipping_enabled";
    public static final String TPL_ORDER_PAID_ENABLED = "wechat_msg_template_order_paid_enabled";
    public static final String TPL_ORDER_TRADE_ENABLED = "wechat_msg_template_order_trade_enabled";
    public static final String TPL_LOGISTICS_ENABLED = "wechat_msg_template_logistics_enabled";
    public static final String TPL_WITHDRAW_SELF_ENABLED = "wechat_msg_template_withdraw_self_enabled";
    public static final String TPL_WITHDRAW_COMMISSION_ENABLED = "wechat_msg_template_withdraw_commission_enabled";

    public static final String USER_SHIPPING = "shippingNotify";
    public static final String USER_ORDER_PAID = "orderPaidNotify";
    public static final String USER_ORDER_TRADE = "orderTradeNotify";
    public static final String USER_LOGISTICS = "logisticsNotify";
    public static final String USER_WITHDRAW = "withdrawNotify";
    public static final String USER_APP_TRADE = "appTrade";

    private final SystemConfigService systemConfigService;
    private final UserSettingsService userSettingsService;

    /** 未配置视为开启，兼容旧库。 */
    public boolean flagOn(String configKey) {
        String v = systemConfigService.getConfigValueByKey(configKey);
        if (v == null || v.trim().isEmpty()) {
            return true;
        }
        String s = v.trim();
        return !"false".equalsIgnoreCase(s) && !"0".equals(s) && !"off".equalsIgnoreCase(s);
    }

    public boolean userOn(Long userId, String settingKey) {
        if (userId == null) {
            return false;
        }
        String stored = userSettingsService.getSettingValue(userId, "push", settingKey);
        return stored == null || !"false".equalsIgnoreCase(stored.trim());
    }

    public boolean canExposeTemplate(String idKey, String enabledKey, String platformKey) {
        if (!flagOn(platformKey) || !flagOn(enabledKey)) {
            return false;
        }
        String id = systemConfigService.getConfigValueByKey(idKey);
        return StrUtil.isNotBlank(id);
    }

    public String templateId(String idKey, String enabledKey, String platformKey) {
        if (!flagOn(platformKey) || !flagOn(enabledKey)) {
            return null;
        }
        String id = systemConfigService.getConfigValueByKey(idKey);
        return StrUtil.isBlank(id) ? null : id.trim();
    }

    public String fieldOr(String key, String fallback) {
        String v = systemConfigService.getConfigValueByKey(key);
        return StrUtil.isBlank(v) ? fallback : v.trim();
    }
}
