package com.example.ht.payment.controller;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.payment.PaymentSuccessDispatcher;
import com.example.ht.entity.OrderInfo;
import com.example.ht.enums.OrderStatus;
import com.example.ht.enums.PayStatus;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.payment.mapper.PaymentOrderMapper;
import com.example.ht.payment.service.PayService;
import com.example.ht.payment.security.WechatCallbackValidator;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import com.github.binarywang.wxpay.bean.notify.WxPayNotifyResponse;
import com.github.binarywang.wxpay.bean.notify.WxPayOrderNotifyResult;
import com.github.binarywang.wxpay.service.WxPayService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.io.BufferedReader;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Map;

/**
 * 支付回调控制器
 *
 * @author ht
 * @since 2024-01-01
 * @update BlackJack 2026-01-13 重构为策略模式，业务逻辑分发到各Handler处理
 */
@Slf4j
@RestController
@RequestMapping("/payment/notify")
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "feature.payment.callback.controller.v2-enabled", havingValue = "true", matchIfMissing = false)
@RequiredArgsConstructor
public class PaymentCallbackController {

    private final PayService payService;
    private final WxPayService wxService;
    private final PaymentOrderMapper paymentOrderMapper;
    private final OrderInfoMapper orderInfoMapper;
    private final PaymentSuccessDispatcher paymentSuccessDispatcher;

    /**
     * 微信支付回调
     *
     * @param xmlData 微信回调XML数据
     * @return 响应结果
     * @author ht
     * @date 2024-01-01
     * @update BlackJack 2026-01-13 重构为策略模式，业务逻辑分发到各Handler处理
     */
    @PostMapping("/wechat")
    @Transactional
    public String wechatCallback(@RequestBody String xmlData) {
        try {
            log.info("收到微信支付回调：{}", xmlData);
            final WxPayOrderNotifyResult notifyResult = wxService.parseOrderNotifyResult(xmlData);
            WechatCallbackValidator.validateIdentity(notifyResult, wxService.getConfig());
            String resultCode = notifyResult.getResultCode();
            PaymentOrder paymentOrder = paymentOrderMapper.selectOne(
                new LambdaQueryWrapper<PaymentOrder>()
                    .eq(PaymentOrder::getPayOrderNo, notifyResult.getOutTradeNo()));
            if (paymentOrder == null) {
                log.warn("【{}】支付订单不存在！", notifyResult.getOutTradeNo());
                return WxPayNotifyResponse.fail(notifyResult.getOutTradeNo() + "支付订单不存在！");
            }
            OrderInfo orderInfo = orderInfoMapper.selectByOrderNo(paymentOrder.getBizOrderNo());
            WechatCallbackValidator.validateOrder(notifyResult, paymentOrder);
            if (Integer.valueOf(3).equals(paymentOrder.getPayStatus())) {
                return WxPayNotifyResponse.success("已处理");
            }
            if (orderInfo == null) {
                log.warn("【{}】业务订单不存在！", notifyResult.getOutTradeNo());
                return WxPayNotifyResponse.fail(notifyResult.getOutTradeNo() + "业务订单不存在！");
            }
            
            // 更新支付订单状态
            paymentOrder.setPayStatus(StrUtil.equals("SUCCESS", resultCode)
                ? PayStatus.PAY_SUCCESS.getCode() : PayStatus.PAY_FAIL.getCode());
            paymentOrder.setThirdPayNo(notifyResult.getTransactionId());
            paymentOrder.setChannelTradeNo(notifyResult.getTransactionId());
            paymentOrder.setUpdateTime(LocalDateTime.now());
            
            // 更新业务订单状态
            orderInfo.setOrderStatus(StrUtil.equals("SUCCESS", resultCode)
                ? OrderStatus.PAYED.getCode() : OrderStatus.PAY_FAIL.getCode());
            orderInfo.setTransactionId(notifyResult.getTransactionId());  // 保存微信支付交易单号
            orderInfo.setCancelTime(LocalDateTime.now());
            orderInfo.setUpdateTime(LocalDateTime.now());
            if (notifyResult.getErrCode() != null) {
                orderInfo.setCancelReason(notifyResult.getErrCode() + "|" + notifyResult.getErrCodeDes());
            }
            
            // 用条件更新抢占处理权，重复通知不能重复发货或开通权益。
            if (paymentOrderMapper.updatePaySuccess(notifyResult.getOutTradeNo(), notifyResult.getTransactionId()) < 1) {
                PaymentOrder latest = paymentOrderMapper.selectByPayOrderNo(notifyResult.getOutTradeNo());
                WechatCallbackValidator.validateOrder(notifyResult, latest);
                if (Integer.valueOf(3).equals(latest.getPayStatus())) {
                    return WxPayNotifyResponse.success("已处理");
                }
                throw new IllegalStateException("支付订单状态更新失败");
            }
            if (paymentOrderMapper.updateById(paymentOrder) < 1 || orderInfoMapper.updateById(orderInfo) < 1) {
                throw new RuntimeException("更新交易及订单数据失败！");
            }
            
            // 支付成功时，通过策略分发器处理业务逻辑
            if (StrUtil.equals("SUCCESS", resultCode)) {
                paymentSuccessDispatcher.dispatch(orderInfo, paymentOrder);
            }
            return WxPayNotifyResponse.success("SUCCESS");
        } catch (Exception e) {
            log.error("处理微信支付回调异常", e);
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            return WxPayNotifyResponse.fail(e.getMessage());
        }
    }

    /**
     * 支付宝支付回调
     *
     * @param request HTTP请求
     * @return 响应结果
     * @author ht
     * @date 2024-01-01
     */
    @PostMapping("/alipay")
    public ResponseEntity<String> alipayCallback(HttpServletRequest request) {
        try {
            log.info("收到支付宝支付回调");

            Map<String, Object> callbackData = extractCallbackData(request);
            String signature = request.getParameter("sign");

            if (!payService.verifyCallbackSignature("ALIPAY", callbackData, signature)) {
                log.warn("支付宝支付回调验签失败");
                return ResponseEntity.ok("failure");
            }

            String result = payService.handlePaymentCallback("ALIPAY", callbackData);
            return ResponseEntity.ok("SUCCESS".equals(result) ? "success" : "failure");

        } catch (Exception e) {
            log.error("处理支付宝支付回调异常", e);
            return ResponseEntity.ok("failure");
        }
    }

    /**
     * 通用支付回调接口（支持多渠道）
     *
     * @param channel 支付渠道
     * @param request HTTP请求
     * @return 响应结果
     * @author ht
     * @date 2024-01-01
     */
    @PostMapping("/{channel}")
    public ResponseEntity<String> commonCallback(@PathVariable String channel,
                                                 HttpServletRequest request) {
        try {
            // 微信通知必须走专用 XML 验签和订单核对入口，禁止通过通用渠道别名绕过。
            if (channel != null && (channel.toUpperCase(java.util.Locale.ROOT).startsWith("WECHAT")
                    || "PLATFORM_WECHAT".equalsIgnoreCase(channel) || "BALANCE".equalsIgnoreCase(channel))) {
                return ResponseEntity.ok(WxPayNotifyResponse.fail("请使用微信专用支付回调接口"));
            }
            log.info("收到{}支付回调", channel);

            Map<String, Object> callbackData = extractCallbackData(request);
            String signature = extractSignature(request, channel);

            log.info("支付回调数据: channel={}, data={}", channel, callbackData);

            if (!payService.verifyCallbackSignature(channel, callbackData, signature)) {
                log.warn("{}支付回调验签失败", channel);
                return getFailureResponse(channel);
            }

            String callbackType = determineCallbackType(callbackData);
            String result;

            if ("PAY_SUCCESS".equals(callbackType)) {
                result = payService.handlePaymentCallback(channel, callbackData);
            } else if ("PAY_FAIL".equals(callbackType)) {
                result = payService.handlePaymentFailure(channel, callbackData);
            } else if ("REFUND_SUCCESS".equals(callbackType)) {
                result = payService.handleRefundCallback(channel, callbackData);
            } else {
                log.warn("未知的回调类型: {}", callbackType);
                return getFailureResponse(channel);
            }

            return "SUCCESS".equals(result) ? getSuccessResponse(channel) : getFailureResponse(channel);

        } catch (Exception e) {
            log.error("处理{}支付回调异常", channel, e);
            return getFailureResponse(channel);
        }
    }

    /**
     * 微信退款回调
     *
     * @param request HTTP请求
     * @return 响应结果
     * @author ht
     * @date 2024-01-01
     */
    @PostMapping("/wechat/refund")
    public ResponseEntity<String> wechatRefundCallback(HttpServletRequest request) {
        try {
            log.info("收到微信退款回调");

            Map<String, Object> callbackData = extractCallbackData(request);
            String signature = request.getHeader("Wechatpay-Signature");

            if (!payService.verifyCallbackSignature("WECHAT", callbackData, signature)) {
                log.warn("微信退款回调验签失败");
                return ResponseEntity.ok("FAIL");
            }

            String result = payService.handleRefundCallback("WECHAT", callbackData);
            return ResponseEntity.ok("SUCCESS".equals(result) ? "SUCCESS" : "FAIL");

        } catch (Exception e) {
            log.error("处理微信退款回调异常", e);
            return ResponseEntity.ok("FAIL");
        }
    }

    /**
     * 支付宝退款回调
     *
     * @param request HTTP请求
     * @return 响应结果
     * @author ht
     * @date 2024-01-01
     */
    @PostMapping("/alipay/refund")
    public ResponseEntity<String> alipayRefundCallback(HttpServletRequest request) {
        try {
            log.info("收到支付宝退款回调");

            Map<String, Object> callbackData = extractCallbackData(request);
            String signature = request.getParameter("sign");

            if (!payService.verifyCallbackSignature("ALIPAY", callbackData, signature)) {
                log.warn("支付宝退款回调验签失败");
                return ResponseEntity.ok("failure");
            }

            String result = payService.handleRefundCallback("ALIPAY", callbackData);
            return ResponseEntity.ok("SUCCESS".equals(result) ? "success" : "failure");

        } catch (Exception e) {
            log.error("处理支付宝退款回调异常", e);
            return ResponseEntity.ok("failure");
        }
    }

    // ================== 私有方法 ==================

    /**
     * 提取回调数据
     */
    private Map<String, Object> extractCallbackData(HttpServletRequest request) throws IOException {
        Map<String, Object> data = new HashMap<>();

        Enumeration<String> paramNames = request.getParameterNames();
        while (paramNames.hasMoreElements()) {
            String paramName = paramNames.nextElement();
            String paramValue = request.getParameter(paramName);
            data.put(paramName, paramValue);
        }

        String contentType = request.getContentType();
        if (contentType != null && contentType.contains("application/json")) {
            StringBuilder body = new StringBuilder();
            try (BufferedReader reader = request.getReader()) {
                String line;
                while ((line = reader.readLine()) != null) {
                    body.append(line);
                }
            }
            data.put("_raw_body", body.toString());
        }

        data.put("_client_ip", getClientIp(request));
        data.put("_user_agent", request.getHeader("User-Agent"));
        data.put("_content_type", contentType);

        return data;
    }

    /**
     * 提取签名信息
     */
    private String extractSignature(HttpServletRequest request, String channel) {
        switch (channel.toUpperCase()) {
            case "WECHAT":
            case "WECHAT_MP":
                return request.getHeader("Wechatpay-Signature");
            case "ALIPAY":
            case "ALIPAY_MP":
                return request.getParameter("sign");
            default:
                String signature = request.getParameter("signature");
                if (signature == null) {
                    signature = request.getParameter("sign");
                }
                if (signature == null) {
                    signature = request.getHeader("Signature");
                }
                return signature;
        }
    }

    /**
     * 判断回调类型
     */
    private String determineCallbackType(Map<String, Object> callbackData) {
        String eventType = (String) callbackData.get("event_type");
        String tradeStatus = (String) callbackData.get("trade_status");
        String notifyType = (String) callbackData.get("notify_type");

        if (eventType != null) {
            if ("TRANSACTION.SUCCESS".equals(eventType)) {
                return "PAY_SUCCESS";
            } else if ("TRANSACTION.FAIL".equals(eventType)) {
                return "PAY_FAIL";
            } else if ("REFUND.SUCCESS".equals(eventType)) {
                return "REFUND_SUCCESS";
            }
        }

        if (tradeStatus != null) {
            if ("TRADE_SUCCESS".equals(tradeStatus) || "TRADE_FINISHED".equals(tradeStatus)) {
                return "PAY_SUCCESS";
            } else if ("TRADE_CLOSED".equals(tradeStatus)) {
                return "PAY_FAIL";
            }
        }

        if ("trade_status_sync".equals(notifyType) && "REFUND_SUCCESS".equals(tradeStatus)) {
            return "REFUND_SUCCESS";
        }

        return "PAY_SUCCESS";
    }

    /**
     * 获取成功响应
     */
    private ResponseEntity<String> getSuccessResponse(String channel) {
        switch (channel.toUpperCase()) {
            case "WECHAT":
            case "WECHAT_MP":
                return ResponseEntity.ok("SUCCESS");
            case "ALIPAY":
            case "ALIPAY_MP":
                return ResponseEntity.ok("success");
            default:
                return ResponseEntity.ok("SUCCESS");
        }
    }

    /**
     * 获取失败响应
     */
    private ResponseEntity<String> getFailureResponse(String channel) {
        switch (channel.toUpperCase()) {
            case "WECHAT":
            case "WECHAT_MP":
                return ResponseEntity.ok("FAIL");
            case "ALIPAY":
            case "ALIPAY_MP":
                return ResponseEntity.ok("failure");
            default:
                return ResponseEntity.ok("FAIL");
        }
    }

    /**
     * 获取客户端IP
     */
    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.length() == 0 || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.length() == 0 || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.length() == 0 || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }
}
