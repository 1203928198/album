package com.example.ht.payment.service;

import cn.hutool.core.util.IdUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.entity.OrderInfo;
import com.example.ht.enums.OrderStatus;
import com.example.ht.exception.BusinessException;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.onboard.entity.MerchantOnboard;
import com.example.ht.onboard.mapper.MerchantOnboardMapper;
import com.example.ht.payment.dto.PaymentRequestDTO;
import com.example.ht.payment.dto.PaymentResponseDTO;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.net.URLEncoder;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.io.UnsupportedEncodingException;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentBridgeService {

    private static final String BRIDGE_KEY_PREFIX = "payment:bridge:";
    private static final long BRIDGE_TTL_MINUTES = 10L;
    private static final DateTimeFormatter DATETIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final StringRedisTemplate stringRedisTemplate;
    private final OrderInfoMapper orderInfoMapper;
    private final PayService payService;
    private final MerchantOnboardMapper merchantOnboardMapper;

    public Map<String, Object> createBridge(Long userId, String orderNo, String returnPath) {
        OrderInfo orderInfo = orderInfoMapper.selectByOrderNo(orderNo);
        if (orderInfo == null) {
            throw new BusinessException(404, "订单不存在");
        }
        if (!Objects.equals(orderInfo.getUserId(), userId)) {
            throw new BusinessException(403, "无权操作该订单");
        }
        if (!Objects.equals(orderInfo.getOrderStatus(), OrderStatus.PENDING_PAYMENT.getCode())) {
            throw new BusinessException(400, "当前订单状态不允许支付");
        }

        String bridgeNo = "PB" + System.currentTimeMillis() + IdUtil.fastSimpleUUID().substring(0, 8);
        LocalDateTime expireAt = LocalDateTime.now().plusMinutes(BRIDGE_TTL_MINUTES);

        BridgeSession session = new BridgeSession();
        session.setBridgeNo(bridgeNo);
        session.setOrderNo(orderNo);
        session.setUserId(userId);
        session.setReturnPath(returnPath);
        session.setExpireAt(expireAt.format(DATETIME_FORMATTER));

        stringRedisTemplate.opsForValue().set(
                buildBridgeKey(bridgeNo),
                JSONUtil.toJsonStr(session),
                BRIDGE_TTL_MINUTES,
                TimeUnit.MINUTES
        );

        Map<String, Object> result = new HashMap<>();
        String payAmount = orderInfo.getTotalAmount() == null
                ? "0.00"
                : orderInfo.getTotalAmount().setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
        
        // 获取商户名称
        String merchantName = null;
        if (orderInfo.getSellerId() != null && orderInfo.getSellerId() > 0) {
            MerchantOnboard merchant = merchantOnboardMapper.selectOne(
                    new LambdaQueryWrapper<MerchantOnboard>()
                            .eq(MerchantOnboard::getUserId, orderInfo.getSellerId())
                            .orderByDesc(MerchantOnboard::getId)
                            .last("limit 1")
            );
            if (merchant != null) {
                // 优先使用shortName，如果没有则使用merchantName
                merchantName = merchant.getShortName();
                if (merchantName == null || merchantName.isEmpty()) {
                    merchantName = merchant.getMerchantName();
                }
            }
        }

        result.put("bridgeNo", bridgeNo);
        result.put("orderNo", orderNo);
        result.put("payAmount", payAmount);
        result.put("productName", orderInfo.getProductName());
        result.put("merchantName", merchantName);
        result.put("expireAt", session.getExpireAt());
        String path;
        try {
            path = "subpages/payment/bridge?bridgeNo=" +
                    URLEncoder.encode(bridgeNo, "UTF-8") +
                    "&payAmount=" + URLEncoder.encode(payAmount, "UTF-8") +
                    "&merchantName=" + URLEncoder.encode(merchantName != null ? merchantName : "", "UTF-8") +
                    "&orderNo=" + URLEncoder.encode(orderNo, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            throw new BusinessException(500, "支付跳转链接编码异常");
        }
        result.put("path", path);
        return result;
    }

    public PaymentResponseDTO createMiniProgramPayment(String bridgeNo, String code, String clientIp) {
        if (code == null || code.trim().isEmpty()) {
            throw new BusinessException(400, "微信登录凭证不能为空");
        }

        BridgeSession session = requireBridgeSession(bridgeNo);
        OrderInfo orderInfo = orderInfoMapper.selectByOrderNo(session.getOrderNo());
        if (orderInfo == null) {
            throw new BusinessException(404, "订单不存在");
        }
        if (!Objects.equals(orderInfo.getUserId(), session.getUserId())) {
            throw new BusinessException(403, "订单归属异常，请返回App重新发起");
        }
        if (!Objects.equals(orderInfo.getOrderStatus(), OrderStatus.PENDING_PAYMENT.getCode())) {
            throw new BusinessException(400, "当前订单状态不允许支付");
        }

        PaymentRequestDTO paymentRequestDTO = new PaymentRequestDTO();
        paymentRequestDTO.setOrderNo(session.getOrderNo());
        paymentRequestDTO.setPayMethod("DOUGONG");
        paymentRequestDTO.setScene("MINI_PROGRAM");
        paymentRequestDTO.setCode(code);
        paymentRequestDTO.setClientIp(clientIp);
        paymentRequestDTO.setReturnUrl(session.getReturnPath());

        return payService.createPayment(session.getUserId(), paymentRequestDTO);
    }

    public Map<String, Object> queryStatus(Long userId, String bridgeNo) {
        BridgeSession session = requireBridgeSession(bridgeNo);
        if (!Objects.equals(session.getUserId(), userId)) {
            throw new BusinessException(403, "无权查看该支付会话");
        }

        OrderInfo orderInfo = orderInfoMapper.selectByOrderNo(session.getOrderNo());
        if (orderInfo == null) {
            throw new BusinessException(404, "订单不存在");
        }

        Integer orderStatus = orderInfo.getOrderStatus();
        boolean paid = orderStatus != null
                && !Objects.equals(orderStatus, OrderStatus.PENDING_PAYMENT.getCode())
                && !Objects.equals(orderStatus, OrderStatus.CANCELLED.getCode())
                && !Objects.equals(orderStatus, OrderStatus.TIMEOUT_CANCELLED.getCode())
                && !Objects.equals(orderStatus, OrderStatus.CLOSED.getCode());

        Map<String, Object> result = new HashMap<>();
        result.put("bridgeNo", bridgeNo);
        result.put("orderNo", orderInfo.getOrderNo());
        result.put("paid", paid);
        result.put("orderStatus", orderStatus);
        result.put("orderStatusText", OrderStatus.getMessageByCode(orderStatus));
        result.put("expireAt", session.getExpireAt());
        return result;
    }

    private BridgeSession requireBridgeSession(String bridgeNo) {
        if (bridgeNo == null || bridgeNo.trim().isEmpty()) {
            throw new BusinessException(400, "支付会话不存在");
        }

        String raw = stringRedisTemplate.opsForValue().get(buildBridgeKey(bridgeNo));
        if (raw == null || raw.trim().isEmpty()) {
            throw new BusinessException(410, "支付会话已过期，请返回App重新发起");
        }
        return JSONUtil.toBean(raw, BridgeSession.class);
    }

    private String buildBridgeKey(String bridgeNo) {
        return BRIDGE_KEY_PREFIX + bridgeNo;
    }

    @Data
    private static class BridgeSession {
        private String bridgeNo;
        private String orderNo;
        private Long userId;
        private String returnPath;
        private String expireAt;
    }
}
