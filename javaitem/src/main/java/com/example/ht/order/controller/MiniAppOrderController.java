package com.example.ht.order.controller;

import cn.hutool.json.JSONObject;
import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.dto.OrderCreateDTO;
import com.example.ht.dto.OrderCreateResponseDTO;
import com.example.ht.dto.OrderDetailDTO;
import com.example.ht.dto.OrderListQueryDTO;
import com.example.ht.order.service.MiniAppOrderService;
import com.example.ht.payment.dto.PaymentRequestDTO;
import com.example.ht.payment.dto.PaymentResponseDTO;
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
 * 小程序订单控制器
 * 提供小程序用户端（买家）的订单相关接口
 *
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@RestController
@RequestMapping("/order")
@RequiredArgsConstructor
@Tag(name = "Order", description = "小程序订单接口")
public class MiniAppOrderController {

    private final MiniAppOrderService orderService;
    private final PayService payService;

    /**
     * 校验订单
     */
    @PostMapping("/verify")
    @Operation(summary = "验证订单")
    public Result<JSONObject> verifyOrder(@Valid @RequestBody OrderCreateDTO dto) {
        return orderService.verifyOrder(dto);
    }

    /**
     * 创建订单
     */
    @PostMapping("/create")
    @Operation(summary = "创建订单")
    public Result<OrderCreateResponseDTO> createOrder(@Valid @RequestBody OrderCreateDTO dto) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        OrderCreateResponseDTO response = orderService.createOrder(userId, dto);
        return Result.success(response);
    }

    /**
     * 发起支付（预付单）
     */
    @PostMapping("/pay")
    @Operation(summary = "发起支付")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "操作成功"),
            @ApiResponse(responseCode = "400", description = "参数错误/业务校验失败"),
            @ApiResponse(responseCode = "401", description = "未登录"),
            @ApiResponse(responseCode = "403", description = "无权限"),
            @ApiResponse(responseCode = "409", description = "状态冲突/重复操作"),
            @ApiResponse(responseCode = "500", description = "服务器错误")
    })
    public Result<PaymentResponseDTO> pay(@Valid @RequestBody PaymentRequestDTO request, 
                                         HttpServletRequest httpRequest) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        // 设置客户端IP
        request.setClientIp(getClientIp(httpRequest));

        PaymentResponseDTO response = payService.createPayment(userId, request);
        return Result.success(response);
    }

    /**
     * 根据订单号查询订单详情
     */
    @GetMapping("/detail")
    @Operation(summary = "查询订单详情")
    public Result<OrderDetailDTO> getOrderByNo(@RequestParam String orderNo) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        // 本地/回调丢失时：打开详情即触发汇付查单补偿，避免微信已付仍显示待付款
        payService.compensateHuifuPaymentIfPending(orderNo);

        OrderDetailDTO order = orderService.getOrderByNo(userId, orderNo);
        return Result.success(order);
    }

    /**
     * 获取交易快照
     */
    @GetMapping("/snapshot")
    @Operation(summary = "获取交易快照")
    public Result<OrderDetailDTO> getOrderSnapshot(@RequestParam String orderNo) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        // 复用订单详情接口，快照数据已包含在items中
        OrderDetailDTO order = orderService.getOrderByNo(userId, orderNo);
        return Result.success(order);
    }

    /**
     * 分页查询订单列表
     */
    @GetMapping("/list")
    @Operation(summary = "查询订单列表")
    public Result<PageResult<OrderDetailDTO>> getOrderList(@Valid OrderListQueryDTO queryDTO) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        PageResult<OrderDetailDTO> result = orderService.getOrderList(userId, queryDTO);
        return Result.success(result);
    }

    /**
     * 取消订单
     */
    @PostMapping("/cancel")
    @Operation(summary = "取消订单")
    public Result<Boolean> cancelOrder(@RequestParam String orderNo, 
                                     @RequestParam(required = false) String reason) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        boolean success = orderService.cancelOrder(userId, orderNo, reason);
        return success ? Result.success(true) : Result.error("取消订单失败");
    }

    /**
     * 删除订单（买家）
     */
    @PostMapping("/delete")
    @Operation(summary = "删除订单")
    public Result<Boolean> deleteOrder(@RequestParam String orderNo) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        boolean success = orderService.deleteOrder(userId, orderNo);
        return success ? Result.success(true) : Result.error("删除订单失败");
    }

    /**
     * 确认收货
     */
    @PostMapping("/receive")
    @Operation(summary = "确认收货")
    public Result<Boolean> confirmReceive(@RequestParam String orderNo) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        boolean success = orderService.confirmReceive(userId, orderNo);
        return success ? Result.success(true) : Result.error("确认收货失败");
    }

    /**
     * 卖家核销自提订单
     */
    @PostMapping("/pickup/verify")
    @Operation(summary = "卖家核销自提订单")
    public Result<Boolean> verifyPickup(@RequestParam String orderNo,
                                        @RequestParam String verifyCode) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        try {
            boolean success = orderService.verifyPickup(userId, orderNo, verifyCode);
            return success ? Result.success(true) : Result.error("核销失败");
        } catch (com.example.ht.exception.BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        }
    }

    // 退款相关接口已移至 OrderRefundController
    // POST /order/refund/apply - 申请退款
    // POST /order/refund/cancel - 撤销退款

    /**
     * 买家填写退货物流信息
     */
    @PostMapping("/return/ship")
    @Operation(summary = "买家填写退货物流")
    public Result<Boolean> buyerShipReturn(
            @RequestParam String orderNo,
            @RequestParam String logisticsCompany,
            @RequestParam String trackingNo,
            @RequestParam(required = false) String returnAddress) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        boolean success = orderService.buyerShipReturn(userId, orderNo, logisticsCompany, trackingNo, returnAddress);
        return success ? Result.success(true) : Result.error("填写退货物流失败");
    }

    /**
     * 统计订单数量
     */
    @GetMapping("/count")
    @Operation(summary = "统计订单数量")
    public Result<Long> countOrders(@RequestParam(required = false) Integer orderStatus) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        Long count = orderService.countUserOrders(userId, orderStatus);
        return Result.success(count);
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
