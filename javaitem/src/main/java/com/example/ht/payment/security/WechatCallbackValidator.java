package com.example.ht.payment.security;

import com.example.ht.payment.entity.PaymentOrder;
import com.github.binarywang.wxpay.bean.notify.WxPayOrderNotifyResult;
import com.github.binarywang.wxpay.config.WxPayConfig;
import java.math.BigDecimal;
import java.util.Objects;

/** SDK 验签成功后的微信通知业务校验；所有校验须在更新订单之前执行。 */
public final class WechatCallbackValidator {
    private WechatCallbackValidator() { }

    public static void validateIdentity(WxPayOrderNotifyResult result, WxPayConfig config) {
        if (result == null || config == null
                || !"SUCCESS".equals(result.getReturnCode())
                || !"SUCCESS".equals(result.getResultCode())
                || blank(config.getAppId()) || blank(config.getMchId())
                || !Objects.equals(config.getAppId(), result.getAppid())
                || !Objects.equals(config.getMchId(), result.getMchId())
                || blank(result.getTransactionId()) || blank(result.getOutTradeNo())) {
            throw new IllegalArgumentException("微信回调身份或支付结果不匹配");
        }
    }

    public static void validateOrder(WxPayOrderNotifyResult result, PaymentOrder order) {
        if (order == null || !Objects.equals(order.getPayOrderNo(), result.getOutTradeNo())) {
            throw new IllegalArgumentException("微信回调订单号不匹配");
        }
        if (!"PLATFORM_WECHAT".equals(order.getPayMethod()) && !"WECHAT_MP".equals(order.getPayMethod())) {
            throw new IllegalArgumentException("微信回调与订单支付渠道不匹配");
        }
        // total_fee 是订单总金额（分），不能用现金实付金额替代，以兼容微信优惠券。
        BigDecimal amount = order.getPaymentAmount();
        if (amount == null || amount.signum() <= 0 || result.getTotalFee() == null
                || amount.movePointRight(2).compareTo(BigDecimal.valueOf(result.getTotalFee())) != 0
                || (result.getFeeType() != null && !"CNY".equals(result.getFeeType()))
                || (order.getCurrency() != null && !"CNY".equals(order.getCurrency()))) {
            throw new IllegalArgumentException("微信回调金额或币种不匹配");
        }
        if (!Integer.valueOf(1).equals(order.getPayStatus())
                && !Integer.valueOf(2).equals(order.getPayStatus())
                && !Integer.valueOf(3).equals(order.getPayStatus())) {
            throw new IllegalArgumentException("订单状态不允许确认支付");
        }
        if (Integer.valueOf(3).equals(order.getPayStatus())
                && !Objects.equals(order.getThirdPayNo(), result.getTransactionId())
                && !Objects.equals(order.getChannelTradeNo(), result.getTransactionId())) {
            throw new IllegalArgumentException("已支付订单交易号不匹配");
        }
    }

    private static boolean blank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
