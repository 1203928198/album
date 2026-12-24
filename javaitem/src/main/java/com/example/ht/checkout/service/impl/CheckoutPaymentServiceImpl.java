package com.example.ht.checkout.service.impl;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.example.ht.checkout.dto.PaymentRequest;
import com.example.ht.checkout.service.CheckoutPaymentService;
import com.example.ht.common.ErrorCode;
import com.example.ht.entity.OrderInfo;
import com.example.ht.enums.OrderType;
import com.example.ht.exception.BusinessException;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.payment.dto.PaymentRequestDTO;
import com.example.ht.payment.dto.PaymentResponseDTO;
import com.example.ht.payment.service.PayService;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;

import cn.hutool.core.util.IdUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 收银台服务实现类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CheckoutPaymentServiceImpl implements CheckoutPaymentService {
    
    private final UserMapper userMapper;
    private final OrderInfoMapper orderInfoMapper;
    private final PayService payService;
    
    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaymentResponseDTO createPayment(Long userId, PaymentRequest request) {
        log.info("创建收银台付款订单，用户ID: {}, 商家用户ID: {}, 金额: {}", 
                userId, request.getMerchantUserId(), request.getAmount());
        
        try {
            // 1. 验证商家用户是否存在
            User merchantUser = userMapper.selectById(request.getMerchantUserId());
            if (merchantUser == null) {
                log.error("商家用户不存在: merchantUserId={}", request.getMerchantUserId());
                throw new BusinessException(ErrorCode.USER_NOT_FOUND, "商家用户不存在");
            }
            
            // 2. 生成业务订单号
            String orderNo = generateOrderNo();
            
            // 3. 创建业务订单记录（order_info表）
            String subject = StringUtils.hasText(request.getSubject()) ? request.getSubject() : "收款码订单";
            OrderInfo orderInfo = new OrderInfo();
            orderInfo.setOrderNo(orderNo);
            orderInfo.setOrderType(OrderType.QR_PAYMENT.getCode());  // 9=收款码订单
            orderInfo.setUserId(userId);
            orderInfo.setSellerId(request.getMerchantUserId());  // 商家用户ID作为卖家
            orderInfo.setProductId(0L);
            orderInfo.setProductName(subject);
            orderInfo.setQuantity(1);
            orderInfo.setUnitPrice(request.getAmount());
            orderInfo.setShippingFee(BigDecimal.ZERO);
            orderInfo.setTotalAmount(request.getAmount());
            orderInfo.setOrderStatus(0);  // 待付款
            orderInfo.setPayStatus(0);    // 未支付
            orderInfo.setPayMethod("DOUGONG");
            orderInfo.setIdentityRequired(0);
            orderInfo.setCreateTime(LocalDateTime.now());
            orderInfo.setUpdateTime(LocalDateTime.now());
            orderInfo.setDeleted(0);

            if (StringUtils.hasText(request.getRemark())) {
                orderInfo.setRemark(request.getRemark());
            }
            
            orderInfoMapper.insert(orderInfo);
            log.info("创建业务订单记录成功: orderNo={}", orderNo);
            
            // 4. 构建支付请求DTO
            PaymentRequestDTO paymentRequestDTO = new PaymentRequestDTO();
            paymentRequestDTO.setOrderNo(orderNo);
            paymentRequestDTO.setPayMethod("DOUGONG");  // 默认使用斗拱支付（微信支付）
            paymentRequestDTO.setScene("H5");  // H5 服务号 JSAPI
            paymentRequestDTO.setClientIp(request.getClientIp());
            if (StringUtils.hasText(request.getWxCode())) {
                paymentRequestDTO.setCode(request.getWxCode());
            }
            
            // 5. 调用支付服务创建支付订单
            PaymentResponseDTO paymentResponse = payService.createPayment(userId, paymentRequestDTO);
            
            log.info("收银台付款订单创建成功: payOrderNo={}", paymentResponse.getPayOrderNo());
            return paymentResponse;
            
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("创建收银台付款订单失败", e);
            throw new BusinessException(ErrorCode.PAYMENT_CREATE_FAILED, "创建支付订单失败: " + e.getMessage());
        }
    }
    
    /**
     * 生成业务订单号
     * 格式：CHECKOUT + 时间戳 + 随机数
     *
     * @return 业务订单号
     */
    private String generateOrderNo() {
        return "CHECKOUT" + System.currentTimeMillis() + IdUtil.randomUUID().substring(0, 6);
    }
}
