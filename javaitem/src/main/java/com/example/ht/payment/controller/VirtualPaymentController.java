package com.example.ht.payment.controller;

import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.ht.common.Result;
import com.example.ht.common.payment.MpVirtualPayCreateOrderDispatcher;
import com.example.ht.common.payment.PaymentSuccessDispatcher;
import com.example.ht.entity.OrderInfo;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.payment.dto.VirtualPayCreateOrderDto;
import com.example.ht.payment.dto.VirtualPayResponseDto;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.payment.enums.PaymentStatus;
import com.example.ht.payment.enums.VirtualPayOrderStatus;
import com.example.ht.payment.mapper.PaymentOrderMapper;
import com.example.ht.payment.service.VirtualPaymentService;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;

/**
 * 微信虚拟支付
 */
@Slf4j
@RestController
@RequestMapping("/virtualPayment")
@RequiredArgsConstructor
public class VirtualPaymentController {

    /**
     * 主动查单的时间窗口：只有下单时间在最近 N 小时内的未支付订单才去微信查单，
     * 避免对历史废单反复调用微信接口。
     *
     * <p>该窗口只在调用方显式传 {@code activeQuery=true} 时才生效（小程序支付页在支付后
     * 的确认阶段才会传），所以取 24 小时——既覆盖“用户当晚回来再看一次”的场景，
     * 又给异常调用方一个上界。</p>
     */
    private static final int ACTIVE_QUERY_WINDOW_HOURS = 24;

    private final VirtualPaymentService virtualPaymentService;
    private final OrderInfoMapper orderInfoMapper;
    private final PaymentOrderMapper paymentOrderMapper;
    private final MpVirtualPayCreateOrderDispatcher mpVirtualPayCreateOrderDispatcher;
    private final PaymentSuccessDispatcher paymentSuccessDispatcher;
    private final UserMapper userMapper;

    /**
     * 微信虚拟支付购买会员
     * 创建支付订单，返回调起微信虚拟支付所需参数
     *
     * @param httpRequest HTTP请求
     * @return 支付响应（包含调起微信支付所需参数）
     * @author BlackJack
     * @date 2026-01-12
     */
    @Operation(summary = "微信虚拟支付购买会员", description = "创建支付订单，返回调起微信虚拟支付所需参数")
    @PostMapping("/purchase")
    public Result<VirtualPayResponseDto> purchaseMembershipByWechatVirtualPay(
            @RequestBody VirtualPayCreateOrderDto requestDto,
            Authentication authentication,
            HttpServletRequest httpRequest) {

        Long userId = Long.valueOf(authentication.getName());
        log.info("用户 {} 微信支付购买会员套餐 {}", userId, requestDto.getPackageId());
        String userIp = getClientIp(httpRequest);
        try {
            VirtualPayResponseDto responseDto = mpVirtualPayCreateOrderDispatcher.dispatch(userId, requestDto, userIp);
            if (responseDto == null) {
                return Result.error("创建支付订单失败");
            }
            return Result.success(responseDto);
        } catch (Exception e) {
            log.error("创建会员购买支付订单失败", e);
            return Result.error(500, "创建支付订单失败: " + e.getMessage());
        }
    }

    /**
     * 查询订单的支付状态
     *
     * <p><b>兜底设计（不能只依赖微信回调）</b>：优先读本地 {@code payment_order}；
     * 若本地仍是「待支付/支付中」且下单时间较近，当 {@code activeQuery=true} 时调用微信
     * 「查单」接口主动确认（{@link VirtualPaymentService#syncOrderPayStatus}）。
     * 若微信答复「已支付」但业务订单还没标记，则就地补偿开通（幂等），
     * 这样即使微信发货推送丢失/延迟，小程序也不会永远停在“支付中”。</p>
     *
     * @param orderNo     order_info 表中的 order_no
     * @param openId      可选：微信 openid；不传则回退为当前登录用户的 openid（主动查单必需）
     * @param activeQuery 可选：true 时允许主动查单。默认 false，避免其它调用方高频轮询打爆微信接口
     * @return 支付状态码：1待支付 2支付中 3支付成功 4支付失败 5已关闭 6已退款
     */
    @GetMapping("/paymentOrder/queryStatus")
    public Result<Integer> queryOrderStatus(@RequestParam(name = "orderNo") String orderNo,
                                            @RequestParam(name = "openId", required = false) String openId,
                                            @RequestParam(name = "activeQuery", required = false, defaultValue = "false") boolean activeQuery,
                                            Authentication authentication,
                                            HttpServletRequest httpRequest) {


        try {
            Long userId = Long.valueOf(authentication.getName());
            LambdaQueryWrapper<OrderInfo> orderInfoQueryWrapper = new LambdaQueryWrapper<>();
            orderInfoQueryWrapper.eq(OrderInfo::getUserId, userId);
            orderInfoQueryWrapper.eq(OrderInfo::getOrderNo, orderNo);
            OrderInfo orderInfo = orderInfoMapper.selectOne(orderInfoQueryWrapper);
            if (ObjectUtil.isNull(orderInfo)) {
                return Result.error("订单不存在");
            }
            LambdaQueryWrapper<PaymentOrder> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(PaymentOrder::getBizOrderNo, orderNo);
            PaymentOrder paymentOrder = paymentOrderMapper.selectOne(queryWrapper);

            // 主动查单兜底：仅当本地未定论且订单较新时才去微信确认
            if (activeQuery && shouldActiveQuery(orderInfo, paymentOrder)) {
                paymentOrder = activeSyncOrder(orderInfo, paymentOrder, openId);
            }

            if (paymentOrder == null) {
                return Result.error("支付订单不存在");
            }
            return Result.success(paymentOrder.getPayStatus());
        } catch (Exception e) {
            log.error("查询订单支付状态失败", e);
            return Result.error("查询订单支付状态失败");
        }

    }

    /**
     * 是否需要去微信主动查单：本地状态仍是「待支付/支付中」、业务订单未标记已支付、且下单时间较近。
     */
    private boolean shouldActiveQuery(OrderInfo orderInfo, PaymentOrder paymentOrder) {
        if (paymentOrder == null) {
            return true;
        }
        if (Integer.valueOf(1).equals(orderInfo.getPayStatus())) {
            return false;
        }
        Integer payStatus = paymentOrder.getPayStatus();
        if (payStatus == null) {
            return true;
        }
        int status = payStatus;
        if (status != PaymentStatus.PENDING.getCode() && status != PaymentStatus.PROCESSING.getCode()) {
            // 3/4/5/6 已是终态，无需再查
            return false;
        }
        LocalDateTime createTime = paymentOrder.getCreateTime();
        if (createTime == null) {
            return true;
        }
        return createTime.isAfter(LocalDateTime.now().minusHours(ACTIVE_QUERY_WINDOW_HOURS));
    }

    /**
     * 主动查单：调用微信查单接口刷新 payment_order；若确认已支付但业务订单尚未标记，
     * 则补偿执行与发货推送等价的「开通权益」动作（幂等）。
     *
     * <p>任何异常都只记日志并回退为本地状态 —— 兜底失败绝不能把「查询」本身变成 500。</p>
     */
    private PaymentOrder activeSyncOrder(OrderInfo orderInfo, PaymentOrder localOrder, String openId) {
        String orderNo = orderInfo.getOrderNo();
        try {
            String targetOpenId = StringUtils.hasText(openId) ? openId : resolveOpenId(orderInfo.getUserId());
            if (!StringUtils.hasText(targetOpenId)) {
                log.warn("主动查单跳过：无法确定 openId, orderNo={}", orderNo);
                return localOrder;
            }
            PaymentOrder synced = virtualPaymentService.syncOrderPayStatus(orderNo, targetOpenId, orderInfo.getUserId());
            if (synced == null) {
                return localOrder;
            }
            boolean paid = Integer.valueOf(PaymentStatus.SUCCESS.getCode()).equals(synced.getPayStatus());
            if (!paid || Integer.valueOf(1).equals(orderInfo.getPayStatus())) {
                return synced;
            }
            // 条件更新做幂等闸门：只有本次调用把 pay_status 从非 1 改成 1 才分发开通，
            // 避免与微信发货推送并发时重复开通（重复开通会把到期时间叠加两次）。
            LambdaUpdateWrapper<OrderInfo> claim = new LambdaUpdateWrapper<>();
            claim.eq(OrderInfo::getId, orderInfo.getId());
            claim.ne(OrderInfo::getPayStatus, 1);
            OrderInfo patch = new OrderInfo();
            patch.setPayStatus(1);
            int affected = orderInfoMapper.update(patch, claim);
            if (affected > 0) {
                orderInfo.setPayStatus(1);
                log.warn("主动查单确认已支付但业务订单未开通，补偿分发开通: orderNo={}", orderNo);
                paymentSuccessDispatcher.dispatch(orderInfo, synced);
                try {
                    virtualPaymentService.notifyProvideGoods(orderNo);
                } catch (Exception e) {
                    // 通知发货失败不应影响开通结果（与回调路径保持一致的容错口径）
                    log.warn("主动查单后通知发货失败(不影响开通): orderNo={}, err={}", orderNo, e.getMessage());
                }
            }
            return synced;
        } catch (Exception e) {
            log.warn("主动查单失败，返回本地状态: orderNo={}, err={}", orderNo, e.getMessage());
            return localOrder;
        }
    }

    /**
     * 兜底取 openid：主动查单接口必须带 openid，请求没带时用订单所属用户的 openid。
     */
    private String resolveOpenId(Long userId) {
        if (userId == null) {
            return null;
        }
        User user = userMapper.selectById(userId);
        return user == null ? null : user.getOpenid();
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
