package com.example.ht.payment.controller;

import com.example.ht.common.Result;
import com.example.ht.payment.dto.PaymentPrepareRequestDTO;
import com.example.ht.payment.dto.PaymentPrepareResponseDTO;
import com.example.ht.payment.service.PaymentPrepareService;
import com.example.ht.security.SecurityUserUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;

/**
 * 支付准备控制器
 * 专用于购物车结算场景，整合订单创建和支付准备
 *
 * @author ysg - 资深架构师
 * @since 2025-11-27
 */
@Slf4j
@RestController
@RequestMapping("/payment")
@RequiredArgsConstructor
@Tag(name = "支付准备接口", description = "购物车结算专用，整合订单创建和支付准备")
public class PaymentPrepareController {

    private final PaymentPrepareService paymentPrepareService;

    /**
     * 支付准备（购物车结算专用）
     *
     * 流程：
     * 1. 验证用户权限（购物车项是否属于当前用户）
     * 2. 验证商品库存和价格
     * 3. 重新计算订单金额（防止前端篡改）
     * 4. 验证收货地址
     * 5. 创建订单
     * 6. 生成支付签名（在后端完成）
     * 7. 返回订单信息和已签名的支付参数
     *
     * @param request 支付准备请求
     * @param httpRequest HTTP请求对象
     * @return 支付准备响应（包含订单信息和已签名的支付参数）
     */
    @PostMapping("/prepare")
    @Operation(
            summary = "支付准备",
            description = "购物车结算专用，一次性完成订单创建和支付签名生成。" +
                          "前端传入的金额仅供参考，后端会重新计算并验证库存。" +
                          "所有支付密钥由后端保管，签名在后端生成，确保安全。"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "操作成功，返回订单信息和支付参数"),
            @ApiResponse(responseCode = "400", description = "参数错误/库存不足/地址无效/价格变更"),
            @ApiResponse(responseCode = "401", description = "未登录"),
            @ApiResponse(responseCode = "403", description = "购物车项不属于当前用户"),
            @ApiResponse(responseCode = "500", description = "服务器错误")
    })
    @com.example.ht.common.idempotency.Idempotent(windowSeconds = 5)
    @com.example.ht.common.ratelimit.RateLimit(permitsPerSecond = 10, burst = 20)
    public Result<PaymentPrepareResponseDTO> preparePayment(
            @Valid @RequestBody PaymentPrepareRequestDTO request,
            HttpServletRequest httpRequest) {

        // 1. 验证用户登录
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            log.warn("[支付准备] 用户未登录");
            return Result.error(401, "请先登录");
        }

        // 2. 获取客户端IP
        String clientIp = getClientIp(httpRequest);
        log.info("[支付准备] 用户{}发起支付准备，购物车项数：{}，前端金额：{}，客户端IP：{}",
                userId, request.getCartItemIds().size(), request.getClientTotalAmount(), clientIp);

        try {
            // 3. 调用Service层处理业务逻辑
            PaymentPrepareResponseDTO response = paymentPrepareService.preparePayment(userId, request, clientIp);

            log.info("[支付准备] 用户{}支付准备成功，订单号：{}，后端金额：{}，支付订单号：{}",
                    userId, response.getOrderNo(), response.getTotalAmount(), response.getPayOrderNo());

            return Result.success(response);

        } catch (IllegalArgumentException e) {
            // 业务参数错误
            log.warn("[支付准备] 用户{}支付准备失败，参数错误：{}", userId, e.getMessage());
            return Result.error(400, e.getMessage());

        } catch (IllegalStateException e) {
            // 业务状态错误（库存不足、地址无效等）
            log.warn("[支付准备] 用户{}支付准备失败，状态错误：{}", userId, e.getMessage());
            return Result.error(400, e.getMessage());

        } catch (SecurityException e) {
            // 权限错误
            log.warn("[支付准备] 用户{}支付准备失败，权限错误：{}", userId, e.getMessage());
            return Result.error(403, e.getMessage());

        } catch (Exception e) {
            // 系统错误
            log.error("[支付准备] 用户{}支付准备失败，系统错误", userId, e);
            return Result.error(500, "系统繁忙，请稍后重试");
        }
    }

    /**
     * 获取客户端真实IP地址
     * 处理多级代理的情况
     *
     * @param request HTTP请求对象
     * @return 客户端IP地址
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

        // 处理多级代理的情况，取第一个IP
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }

        return ip;
    }
}
