package com.example.ht.payment.controller;

import com.example.ht.common.Result;
import com.example.ht.payment.dto.PaymentRequestDTO;
import com.example.ht.payment.dto.PaymentResponseDTO;
import com.example.ht.payment.dto.RefundResponseDTO;
import com.example.ht.payment.service.PayService;
import com.example.ht.security.SecurityUserUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;

/**
 * 支付控制器
 * 
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@RestController
@RequestMapping("/payment")
@RequiredArgsConstructor
@Tag(name = "Payment", description = "支付接口")
public class PayController {

    private final PayService payService;

    /**
     * 创建支付订单（预下单）
     */
    @com.example.ht.common.idempotency.Idempotent(windowSeconds = 5)
    @com.example.ht.common.ratelimit.RateLimit(permitsPerSecond = 5, burst = 10)
    @PostMapping("/create")
    @Operation(summary = "创建支付订单")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "操作成功"),
            @ApiResponse(responseCode = "400", description = "参数错误/业务校验失败"),
            @ApiResponse(responseCode = "401", description = "未登录"),
            @ApiResponse(responseCode = "403", description = "无权限"),
            @ApiResponse(responseCode = "409", description = "状态冲突/重复操作"),
            @ApiResponse(responseCode = "500", description = "服务器错误")
    })
    public Result<PaymentResponseDTO> createPayment(@Valid @RequestBody PaymentRequestDTO request,
                                                  HttpServletRequest httpRequest) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        
        // 设置客户端IP
        request.setClientIp(getClientIp(httpRequest));
        
        PaymentResponseDTO response = payService.createPayment(userId, request);
        log.info("[支付调试] /payment/create response orderNo={}, scene={}, payMethod={}, hasTimeStamp={}, hasNonceStr={}, hasPackageStr={}, hasPaySign={}, payParamsLength={}",
                request.getOrderNo(),
                request.getScene(),
                request.getPayMethod(),
                response != null && response.getTimeStamp() != null && !response.getTimeStamp().trim().isEmpty(),
                response != null && response.getNonceStr() != null && !response.getNonceStr().trim().isEmpty(),
                response != null && response.getPackageStr() != null && !response.getPackageStr().trim().isEmpty(),
                response != null && response.getPaySign() != null && !response.getPaySign().trim().isEmpty(),
                response == null || response.getPayParams() == null ? 0 : response.getPayParams().length());
        return Result.success(response);
    }

    /**
     * 根据支付订单号查询支付状态
     */
    @GetMapping("/query/{payOrderNo}")
    @Operation(summary = "查询支付订单状态")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "操作成功"),
            @ApiResponse(responseCode = "400", description = "参数错误"),
            @ApiResponse(responseCode = "404", description = "支付订单不存在"),
            @ApiResponse(responseCode = "500", description = "服务器错误")
    })
    public Result<PaymentResponseDTO> queryPayment(@PathVariable String payOrderNo) {
        PaymentResponseDTO response = payService.queryPayment(payOrderNo);
        return Result.success(response);
    }

    /**
     * 根据业务订单号查询支付状态
     */
    @GetMapping("/query/order/{orderNo}")
    @Operation(summary = "根据订单号查询支付状态")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "操作成功"),
            @ApiResponse(responseCode = "400", description = "参数错误"),
            @ApiResponse(responseCode = "404", description = "支付订单不存在"),
            @ApiResponse(responseCode = "500", description = "服务器错误")
    })
    public Result<PaymentResponseDTO> queryPaymentByOrderNo(@PathVariable String orderNo) {
        PaymentResponseDTO response = payService.queryPaymentByOrderNo(orderNo);
        return Result.success(response);
    }

    /**
     * 查询退款状态
     */
    @GetMapping("/refund/{refundNo}")
    @Operation(summary = "查询退款状态")
    public Result<RefundResponseDTO> queryRefund(@PathVariable String refundNo) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        RefundResponseDTO response = payService.queryRefund(userId, refundNo);
        return Result.success(response);
    }

    /**
     * 关闭支付订单
     */
    @PostMapping("/close/{payOrderNo}")
    @Operation(summary = "关闭支付订单")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "操作成功"),
            @ApiResponse(responseCode = "401", description = "未登录"),
            @ApiResponse(responseCode = "403", description = "无权限"),
            @ApiResponse(responseCode = "409", description = "状态冲突"),
            @ApiResponse(responseCode = "500", description = "服务器错误")
    })
    public Result<Boolean> closePayment(@PathVariable String payOrderNo) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        
        // TODO: 添加权限验证，只有订单创建者才能关闭
        boolean success = payService.closeExpiredPayment(payOrderNo);
        return Result.success(success);
    }

    /**
     * 获取客户端IP地址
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
            ip = request.getHeader("HTTP_CLIENT_IP");
        }
        if (ip == null || ip.length() == 0 || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_X_FORWARDED_FOR");
        }
        if (ip == null || ip.length() == 0 || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        
        // 处理多级代理的情况
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        
        return ip;
    }
}
