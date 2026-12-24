package com.example.ht.controller;

import com.example.ht.service.PaymentService;
import com.example.ht.payment.controller.PlatformPayCallbackController;
import javax.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "feature.payment.callback.controller.v2-enabled", havingValue = "false", matchIfMissing = true)
@RequestMapping("/payment")
@RequiredArgsConstructor
public class PaymentNotifyController {

    private final PaymentService paymentService;
    private final PlatformPayCallbackController platformPayCallbackController;

    @PostMapping("/notify/{channel}")
    public String notify(@PathVariable String channel,
                         HttpServletRequest request,
                         @RequestHeader(value = "X-Pay-Sign", required = false) String sign) {
        try {
            // 外部通知只接受微信原始报文，统一通过 SDK 验签及订单核对。
            // 不再接受旧的 X-Pay-Sign 模拟签名，余额等内部支付不能由公网回调触发。
            if ("WECHAT".equalsIgnoreCase(channel) || "WECHAT_MP".equalsIgnoreCase(channel)) {
                return platformPayCallbackController.wechatPayNotify(request);
            }
            return "fail";
        } catch (Exception e) {
            log.error("支付回调处理失败: {}", e.getMessage(), e);
            return "fail";
        }
    }
}

