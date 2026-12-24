package com.example.ht.service.impl;

import cn.hutool.crypto.SecureUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.payment.PaymentSuccessDispatcher;
import com.example.ht.config.PayConfig;
import com.example.ht.dto.PayRequestDTO;
import com.example.ht.dto.PayResponseDTO;
import com.example.ht.entity.OrderInfo;
import com.example.ht.enums.OrderStatus;
import com.example.ht.exception.BusinessException;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.payment.dto.PaymentRequestDTO;
import com.example.ht.payment.dto.PaymentResponseDTO;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.payment.mapper.PaymentOrderMapper;
import com.example.ht.payment.service.PayService;
import com.example.ht.service.PaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 支付服务实现类
 *
 * @author ht
 * @since 2024-01-01
 * @update BlackJack 2026-01-13 集成策略分发器，统一支付成功回调处理
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {
    // 永久关闭旧模拟回调，保留其原始注释和历史代码以便审阅；真实微信通知走 SDK。
    private static final boolean LEGACY_CALLBACK_DISABLED = true;

    private final OrderInfoMapper orderInfoMapper;
    private final PaymentOrderMapper paymentOrderMapper;
    private final PayConfig payConfig;
    private final PayService payService;
    private final PaymentSuccessDispatcher paymentSuccessDispatcher;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PayResponseDTO pay(Long userId, PayRequestDTO request) {
        // 基础校验：订单归属检查
        OrderInfo order = orderInfoMapper.selectOne(new LambdaQueryWrapper<OrderInfo>()
                .eq(OrderInfo::getOrderNo, request.getOrderNo()).last("limit 1"));
        if (order == null || !userId.equals(order.getUserId())) {
            throw new BusinessException(403, "订单不存在或无权支付");
        }
        // 适配到统一的 PayService
        PaymentRequestDTO paymentRequest = new PaymentRequestDTO();
        paymentRequest.setOrderNo(request.getOrderNo());
        paymentRequest.setPayMethod(request.getPayMethod());
        paymentRequest.setScene(request.getScene());
        PaymentResponseDTO pr = payService.createPayment(userId, paymentRequest);

        // 映射为老的 PayResponseDTO（兼容现有调用方）
        PayResponseDTO resp = new PayResponseDTO();
        resp.setAppId(pr.getAppId());
        resp.setTimeStamp(pr.getTimeStamp());
        resp.setNonceStr(pr.getNonceStr());
        resp.setPackageValue(pr.getPackageStr());
        resp.setSignType(pr.getSignType());
        resp.setPaySign(pr.getPaySign());
        resp.setMerchantNo(pr.getMerchantNo());
        return resp;
    }

    /**
     * 支付回调通知处理
     * 统一处理所有支付渠道的回调，通过策略分发器分发到各业务Handler
     *
     * @param channel 支付渠道
     * @param payload 回调数据
     * @param sign 签名
     * @return 处理结果
     * @author ht
     * @date 2024-01-01
     * @update BlackJack 2026-01-13 集成策略分发器，统一支付成功回调处理
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String notify(String channel, String payload, String sign) {
        if (LEGACY_CALLBACK_DISABLED) {
            throw new BusinessException(400, "旧模拟支付回调已禁用，请使用验签后的微信通知流程");
        }
        // 简化验签逻辑：md5(payload + apiKey)
        String expected = SecureUtil.md5(payload + payConfig.getApiKey());
        if (!expected.equalsIgnoreCase(sign)) {
            log.warn("支付回调验签失败, channel={}, sign={}, expected={}", channel, sign, expected);
            throw new BusinessException(400, "验签失败");
        }
        
        // 解析payload（示例：orderNo=...,status=SUCCESS,paidAt=...）
        String orderNo = parseField(payload, "orderNo");
        String status = parseField(payload, "status");
        if (!"SUCCESS".equalsIgnoreCase(status)) {
            return "success"; // 非成功忽略
        }
        
        OrderInfo order = orderInfoMapper.selectOne(
            new LambdaQueryWrapper<OrderInfo>()
                .eq(OrderInfo::getOrderNo, orderNo)
                .last("limit 1"));
        if (order == null) {
            log.warn("支付回调：订单不存在, orderNo={}", orderNo);
            return "success";
        }
        
        // 幂等检查：已支付的订单不再处理
        if (order.getOrderStatus() != null && order.getOrderStatus() >= OrderStatus.PAYED.getCode()) {
            log.info("支付回调：订单已处理, orderNo={}, status={}", orderNo, order.getOrderStatus());
            return "success";
        }
        
        // 更新订单状态
        order.setOrderStatus(OrderStatus.PAYED.getCode());
        order.setPayTime(LocalDateTime.now());
        order.setUpdateTime(LocalDateTime.now());
        orderInfoMapper.updateById(order);
        
        // 查询支付订单（如果存在）
        PaymentOrder paymentOrder = paymentOrderMapper.selectOne(
            new LambdaQueryWrapper<PaymentOrder>()
                .eq(PaymentOrder::getBizOrderNo, orderNo)
                .last("limit 1"));
        
        // 通过策略分发器处理业务逻辑（会员开通、卡密生成等）
        log.info("支付回调：分发到策略处理器, orderNo={}, orderType={}, channel={}", 
            orderNo, order.getOrderType(), channel);
        paymentSuccessDispatcher.dispatch(order, paymentOrder);
        
        return "success";
    }

    private String parseField(String payload, String key) {
        // 简单解析：key=value;key2=value2
        if (payload == null) return null;
        String[] parts = payload.split("[&;]");
        for (String p : parts) {
            int idx = p.indexOf('=');
            if (idx > 0) {
                String k = p.substring(0, idx).trim();
                String v = p.substring(idx + 1).trim();
                if (key.equals(k)) return v;
            }
        }
        return null;
    }
}

