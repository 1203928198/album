package com.example.ht.push.service.impl;

import cn.hutool.core.util.StrUtil;
import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.push.config.WechatNotifyGate;
import com.example.ht.push.service.AppTradePushService;
import com.example.ht.push.service.JpushPushService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class AppTradePushServiceImpl implements AppTradePushService {

    private final SystemConfigService systemConfigService;
    private final JpushPushService jpushPushService;
    private final WechatNotifyGate wechatNotifyGate;

    @Override
    @Async
    public void notifyProductIncome(Long sellerId, BigDecimal amount, String orderNo) {
        if (!switchOn("app_push_trade_enabled") || !switchOn("app_push_self_operated_income")) {
            return;
        }
        String amt = formatAmount(amount);
        push(sellerId, "相册商品收款", "相册商品收款（" + amt + "元）", "product_income", orderNo, amt);
    }

    @Override
    @Async
    public void notifyPaymentCodeIncome(Long sellerId, BigDecimal amount, String orderNo) {
        if (!switchOn("app_push_trade_enabled") || !switchOn("app_push_payment_code_income")) {
            return;
        }
        String amt = formatAmount(amount);
        push(sellerId, "相册收款码收款", "相册收款码 收款（" + amt + "元）", "payment_code_income", orderNo, amt);
    }

    @Override
    @Async
    public void notifyCommissionIncome(Long userId, BigDecimal amount, String orderNo) {
        if (!switchOn("app_push_trade_enabled") || !switchOn("app_push_commission_income")) {
            return;
        }
        String amt = formatAmount(amount);
        push(userId, "相册佣金收款", "相册佣金收款（" + amt + "元）", "commission_income", orderNo, amt);
    }

    @Override
    @Async
    public void notifyWithdraw(Long userId, BigDecimal amount, String withdrawNo, String scene) {
        if (!switchOn("app_push_trade_enabled")) {
            return;
        }
        String amt = formatAmount(amount);
        boolean commission = "commission".equalsIgnoreCase(scene);
        String title = commission ? "佣金提现" : "余额提现";
        push(userId, title, title + "（" + amt + "元）",
                commission ? "withdraw_commission" : "withdraw_self", withdrawNo, amt);
    }

    private void push(Long userId, String title, String content, String subType, String orderNo, String amount) {
        if (userId == null || userId <= 0 || !jpushPushService.isEnabled()) {
            return;
        }
        if (!wechatNotifyGate.flagOn(WechatNotifyGate.PLATFORM_APP_TRADE)
                || !wechatNotifyGate.userOn(userId, WechatNotifyGate.USER_APP_TRADE)) {
            return;
        }
        try {
            Map<String, String> extras = new HashMap<>();
            extras.put("type", "TRADE_PUSH");
            extras.put("subType", subType);
            if (StrUtil.isNotBlank(orderNo)) {
                extras.put("orderNo", orderNo);
            }
            extras.put("amount", amount);
            boolean ok = jpushPushService.pushToUser(userId, title, content, extras);
            log.info("[APP交易推送] userId={} subType={} ok={}", userId, subType, ok);
        } catch (Exception e) {
            log.warn("[APP交易推送] 失败 userId={} subType={}: {}", userId, subType, e.getMessage());
        }
    }

    private boolean switchOn(String key) {
        try {
            String v = systemConfigService.getConfigValueByKey(key);
            return "true".equalsIgnoreCase(String.valueOf(v));
        } catch (Exception e) {
            return false;
        }
    }

    private String formatAmount(BigDecimal amount) {
        if (amount == null) {
            return "0";
        }
        return amount.stripTrailingZeros().toPlainString();
    }
}
