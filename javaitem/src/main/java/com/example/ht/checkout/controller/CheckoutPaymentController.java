package com.example.ht.checkout.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import com.example.ht.checkout.dto.PaymentRequest;
import com.example.ht.checkout.service.CheckoutPaymentService;
import com.example.ht.common.Result;
import com.example.ht.payment.dto.PaymentResponseDTO;
import com.example.ht.security.SecurityUserUtil;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;

/**
 * 收银台控制器
 * 
 * @author ht
 * @since 2024-01-01
 */
@RestController
@RequestMapping("/checkout")
@Tag(name = "收银台", description = "收银台相关接口")
@Slf4j
public class CheckoutPaymentController {

    @Autowired
    private CheckoutPaymentService paymentService;

    /**
     * 创建收银台付款订单
     * 输入金额后确认付款，生成支付订单并返回调起微信支付所需参数
     *
     * @param request 付款请求参数
     * @param httpRequest HTTP请求
     * @return 支付响应（包含调起微信支付所需参数）
     */
    @PostMapping("/payment")
    @Operation(summary = "创建收银台付款订单", description = "输入金额后确认付款，生成支付订单并返回调起微信支付所需参数")
    public Result<PaymentResponseDTO> createPayment(
            @Valid @RequestBody PaymentRequest request,
            HttpServletRequest httpRequest) {
        
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        
        // 设置客户端IP
        if (request.getClientIp() == null || request.getClientIp().isEmpty()) {
            request.setClientIp(getClientIp(httpRequest));
        }
        
        log.info("用户 {} 创建收银台付款订单，商家用户ID: {}, 金额: {}", 
                userId, request.getMerchantUserId(), request.getAmount());
        
        try {
            PaymentResponseDTO paymentResponse = paymentService.createPayment(userId, request);
            return Result.success(paymentResponse);
        } catch (com.example.ht.exception.BusinessException e) {
            // 业务失败直接透出明确文案（如未进件、openid缺失），避免前端只看到「服务器错误」
            log.warn("创建收银台付款订单业务失败: code={}, msg={}", e.getCode(), e.getMessage());
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("创建收银台付款订单失败", e);
            String detail = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            return Result.error(500, "创建支付订单失败: " + detail);
        }
    }

    /**
     * 获取客户端IP地址
     */
    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        // 对于通过多个代理的情况，第一个IP为客户端真实IP
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }
}
