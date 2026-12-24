package com.example.ht.payment.controller;

import com.example.ht.common.Result;
import com.example.ht.payment.dto.PaymentResponseDTO;
import com.example.ht.payment.service.PaymentBridgeService;
import com.example.ht.security.SecurityUserUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/payment/bridge")
@RequiredArgsConstructor
public class PaymentBridgeController {

    private final PaymentBridgeService paymentBridgeService;

    @PostMapping("/launch")
    public Result<Map<String, Object>> launch(@RequestBody Map<String, String> requestBody) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "请先登录");
        }

        String orderNo = requestBody == null ? null : requestBody.get("orderNo");
        String returnPath = requestBody == null ? null : requestBody.get("returnPath");
        return Result.success(paymentBridgeService.createBridge(userId, orderNo, returnPath));
    }

    @PostMapping("/jsapi")
    public Result<PaymentResponseDTO> jsapi(@RequestBody Map<String, String> requestBody,
                                            HttpServletRequest httpServletRequest) {
        String bridgeNo = requestBody == null ? null : requestBody.get("bridgeNo");
        String code = requestBody == null ? null : requestBody.get("code");
        String clientIp = getClientIp(httpServletRequest);
        PaymentResponseDTO response = paymentBridgeService.createMiniProgramPayment(bridgeNo, code, clientIp);
        log.info("[支付桥接调试] /payment/bridge/jsapi response bridgeNo={}, orderNo={}, hasTimeStamp={}, hasNonceStr={}, hasPackageStr={}, hasPaySign={}, payParamsLength={}",
                bridgeNo,
                response == null ? null : response.getOrderNo(),
                response != null && response.getTimeStamp() != null && !response.getTimeStamp().trim().isEmpty(),
                response != null && response.getNonceStr() != null && !response.getNonceStr().trim().isEmpty(),
                response != null && response.getPackageStr() != null && !response.getPackageStr().trim().isEmpty(),
                response != null && response.getPaySign() != null && !response.getPaySign().trim().isEmpty(),
                response == null || response.getPayParams() == null ? 0 : response.getPayParams().length());
        return Result.success(response);
    }

    @GetMapping("/status/{bridgeNo}")
    public Result<Map<String, Object>> status(@PathVariable String bridgeNo) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "请先登录");
        }
        return Result.success(paymentBridgeService.queryStatus(userId, bridgeNo));
    }

    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }
}
