package com.example.ht.payment.service.impl;

import cn.hutool.core.util.IdUtil;
import com.example.ht.common.ErrorCode;
import com.example.ht.exception.BusinessException;
import com.example.ht.payment.config.PlatformPayConfig;
import com.example.ht.payment.config.PlatformPaymentConfigCache;
import com.example.ht.payment.dto.PaymentResponseDTO;
import com.example.ht.payment.dto.PlatformPaymentRequest;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.payment.mapper.PaymentOrderMapper;
import com.example.ht.payment.service.PlatformPaymentService;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.user.service.WeChatService;
import com.github.binarywang.wxpay.bean.order.WxPayMpOrderResult;
import com.github.binarywang.wxpay.bean.request.WxPayUnifiedOrderRequest;
import com.github.binarywang.wxpay.config.WxPayConfig;
import com.github.binarywang.wxpay.constant.WxPayConstants;
import com.github.binarywang.wxpay.exception.WxPayException;
import com.github.binarywang.wxpay.service.WxPayService;
import com.github.binarywang.wxpay.service.impl.WxPayServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 平台收款支付服务实现类
 * 用于会员购买、代理商资格购买、代理商批发购买等平台收款场景
 * 与商家收款服务（PayServiceImpl）相互独立，使用系统配置中的平台支付配置
 *
 * @author BlackJack
 * @date 2026-01-14
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PlatformPaymentServiceImpl implements PlatformPaymentService {

    private final PlatformPaymentConfigCache configCache;
    private final PaymentOrderMapper paymentOrderMapper;
    private final UserMapper userMapper;
    private final WeChatService weChatService;

    /**
     * 支付订单号前缀
     */
    private static final String PAY_ORDER_NO_PREFIX = "PP";
    
    /**
     * 平台微信支付方式标识
     */
    private static final String PAY_METHOD_PLATFORM_WECHAT = "PLATFORM_WECHAT";
    
    /**
     * 订单过期时间（分钟）
     */
    private static final int ORDER_EXPIRE_MINUTES = 30;

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 创建平台支付订单
     * 从缓存读取平台支付配置，调用微信支付统一下单，创建payment_order记录
     *
     * @param request 平台支付请求参数
     * @return 支付响应（包含调起微信支付所需参数）
     * @author BlackJack
     * @date 2026-01-14
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaymentResponseDTO createPlatformPayment(PlatformPaymentRequest request) {
        log.info("创建平台支付订单，用户ID: {}, 业务订单号: {}, 订单类型: {}", 
                request.getUserId(), request.getBizOrderNo(), request.getOrderType());
        
        try {
            // 1. 验证配置
            if (!configCache.isConfigValid()) {
                log.error("平台支付配置未完成或无效");
                throw new BusinessException(ErrorCode.BAD_REQUEST, "平台支付配置未完成");
            }
            
            // 2. 获取用户信息和openId
            User user = userMapper.selectById(request.getUserId());
            if (user == null) {
                log.error("用户不存在: userId={}", request.getUserId());
                throw new BusinessException(ErrorCode.USER_NOT_FOUND, "用户不存在");
            }

            // 优先使用前端传入的wx.login code换取当前微信用户的实时openid（解决登录账号与支付账号不一致问题）
            String openid = null;
            if (StringUtils.hasText(request.getPayerWxCode())) {
                try {
                    java.util.Map<String, Object> wxResult = weChatService.getOpenIdByCode(request.getPayerWxCode());
                    if (wxResult != null && wxResult.containsKey("openid")) {
                        openid = (String) wxResult.get("openid");
                        log.info("使用实时openid发起支付，userId={}, payerOpenid={}", request.getUserId(), openid);
                    }
                } catch (Exception e) {
                    log.warn("通过wx code获取实时openid失败，回退到账号绑定的openid: {}", e.getMessage());
                }
            }
            // 回退到账号绑定的openid
            if (!StringUtils.hasText(openid)) {
                openid = user.getOpenid();
            }
            if (!StringUtils.hasText(openid)) {
                log.error("用户openid为空，无法发起微信支付: userId={}", request.getUserId());
                throw new BusinessException(ErrorCode.BAD_REQUEST, "用户未绑定微信，无法发起支付");
            }
            
            // 3. 检查是否已存在支付订单（幂等性）
            PaymentOrder existingOrder = paymentOrderMapper.selectByBizOrderNo(request.getBizOrderNo());
            if (existingOrder != null) {
                if (existingOrder.getPayStatus() == 3) {
                    log.warn("订单已支付完成: bizOrderNo={}", request.getBizOrderNo());
                    throw new BusinessException(ErrorCode.BAD_REQUEST, "订单已支付完成");
                }
                if (existingOrder.getPayStatus() == 1) {
                    // 返回已存在的待支付订单
                    log.info("返回已存在的待支付订单: payOrderNo={}", existingOrder.getPayOrderNo());
                    return buildPaymentResponseFromExisting(existingOrder);
                }
            }
            
            // 4. 创建支付订单记录
            PaymentOrder paymentOrder = createPaymentOrder(request);
            
            // 5. 动态创建WxPayService并调用统一下单
            WxPayService wxPayService = createWxPayService();
            WxPayMpOrderResult wxResult = callWxUnifiedOrder(wxPayService, paymentOrder, openid);
            
            // 6. 更新支付订单的prepayId和支付参数
            updatePaymentOrderWithWxResult(paymentOrder, wxResult);
            
            // 7. 插入支付订单记录
            paymentOrderMapper.insert(paymentOrder);
            log.info("平台支付订单创建成功: payOrderNo={}", paymentOrder.getPayOrderNo());
            
            // 8. 构建并返回支付响应
            return buildPaymentResponse(paymentOrder, wxResult);
            
        } catch (BusinessException e) {
            throw e;
        } catch (WxPayException e) {
            log.error("微信支付统一下单失败: {}", e.getMessage(), e);
            throw new BusinessException(ErrorCode.PAYMENT_CREATE_FAILED, "微信支付创建失败: " + e.getErrCodeDes());
        } catch (Exception e) {
            log.error("创建平台支付订单失败", e);
            throw new BusinessException(ErrorCode.PAYMENT_CREATE_FAILED, "创建支付订单失败: " + e.getMessage());
        }
    }
    
    /**
     * 动态创建WxPayService
     * 使用平台支付配置，而非application.yml中的配置
     *
     * @return WxPayService实例
     * @author BlackJack
     * @date 2026-01-14
     */
    private WxPayService createWxPayService() {
        PlatformPayConfig config = configCache.getConfig();
        
        WxPayConfig payConfig = new WxPayConfig();
        payConfig.setAppId(config.getAppId());
        payConfig.setMchId(config.getMchId());
        payConfig.setMchKey(config.getApiKey());
        payConfig.setNotifyUrl(config.getNotifyUrl());
        payConfig.setUseSandboxEnv(config.getInterfaceMode() != null && config.getInterfaceMode() == 1);
        
        WxPayService wxPayService = new WxPayServiceImpl();
        wxPayService.setConfig(payConfig);
        
        log.debug("创建WxPayService: appId={}, mchId={}, notifyUrl={}", 
                config.getAppId(), config.getMchId(), config.getNotifyUrl());
        
        return wxPayService;
    }

    
    /**
     * 创建支付订单记录
     *
     * @param request 支付请求
     * @return 支付订单实体
     * @author BlackJack
     * @date 2026-01-14
     */
    private PaymentOrder createPaymentOrder(PlatformPaymentRequest request) {
        String payOrderNo = generatePayOrderNo();
        
        PaymentOrder paymentOrder = new PaymentOrder();
        paymentOrder.setPayOrderNo(payOrderNo);
        paymentOrder.setBizOrderNo(request.getBizOrderNo());
        paymentOrder.setUserId(request.getUserId());
        paymentOrder.setMerchantId(null); // 平台收款，无商户ID
        paymentOrder.setMerchantNo(configCache.getConfig().getMchId()); // 使用平台商户号
        paymentOrder.setPaymentAmount(request.getAmount());
        paymentOrder.setActualAmount(request.getAmount());
        paymentOrder.setCurrency("CNY");
        paymentOrder.setPayMethod(PAY_METHOD_PLATFORM_WECHAT);
        paymentOrder.setPayScene("MINI_PROGRAM");
        paymentOrder.setPayStatus(1); // 待支付
        paymentOrder.setSubject(request.getSubject());
        paymentOrder.setBody(request.getSubject());
        paymentOrder.setAttach(request.getOrderType()); // 在attach字段标记订单类型
        paymentOrder.setClientIp(request.getClientIp());
        paymentOrder.setExpireTime(LocalDateTime.now().plusMinutes(ORDER_EXPIRE_MINUTES));
        paymentOrder.setCallbackCount(0);
        paymentOrder.setCreateTime(LocalDateTime.now());
        paymentOrder.setUpdateTime(LocalDateTime.now());
        
        return paymentOrder;
    }
    
    /**
     * 调用微信统一下单接口
     *
     * @param wxPayService 微信支付服务
     * @param paymentOrder 支付订单
     * @param openid 用户openid
     * @return 微信支付结果
     * @throws WxPayException 微信支付异常
     * @author BlackJack
     * @date 2026-01-14
     */
    private WxPayMpOrderResult callWxUnifiedOrder(WxPayService wxPayService, 
                                                   PaymentOrder paymentOrder, 
                                                   String openid) throws WxPayException {
        WxPayUnifiedOrderRequest wxRequest = new WxPayUnifiedOrderRequest();
        wxRequest.setOutTradeNo(paymentOrder.getPayOrderNo());
        wxRequest.setBody(paymentOrder.getSubject());
        
        // 金额转换为分（微信支付金额单位为分）
        int totalFee = paymentOrder.getPaymentAmount()
                .multiply(new BigDecimal("100"))
                .intValue();
        wxRequest.setTotalFee(totalFee);
        wxRequest.setSpbillCreateIp(paymentOrder.getClientIp() != null ? paymentOrder.getClientIp() : "127.0.0.1");
        wxRequest.setNotifyUrl(configCache.getConfig().getNotifyUrl());
        wxRequest.setTradeType(WxPayConstants.TradeType.JSAPI);
        wxRequest.setOpenid(openid);
        wxRequest.setAttach(paymentOrder.getAttach()); // 附加数据，回调时原样返回
        
        log.info("微信支付统一下单请求: outTradeNo={}, totalFee={}, openid={}, attach={}", 
                paymentOrder.getPayOrderNo(), totalFee, openid, paymentOrder.getAttach());
        
        WxPayMpOrderResult result = wxPayService.createOrder(wxRequest);
        
        log.info("微信支付统一下单成功: prepayId={}", result.getPackageValue());
        
        return result;
    }
    
    /**
     * 更新支付订单的微信支付结果
     *
     * @param paymentOrder 支付订单
     * @param wxResult 微信支付结果
     * @author BlackJack
     * @date 2026-01-14
     */
    private void updatePaymentOrderWithWxResult(PaymentOrder paymentOrder, WxPayMpOrderResult wxResult) {
        // 提取prepayId
        String packageValue = wxResult.getPackageValue();
        String prepayId = packageValue;
        if (packageValue != null && packageValue.startsWith("prepay_id=")) {
            prepayId = packageValue.substring("prepay_id=".length());
        }
        paymentOrder.setPrepayId(prepayId);
        
        // 构建支付参数JSON
        String payParams = String.format(
                "{\"appId\":\"%s\",\"timeStamp\":\"%s\",\"nonceStr\":\"%s\",\"package\":\"%s\",\"signType\":\"%s\",\"paySign\":\"%s\"}",
                wxResult.getAppId(),
                wxResult.getTimeStamp(),
                wxResult.getNonceStr(),
                wxResult.getPackageValue(),
                wxResult.getSignType(),
                wxResult.getPaySign()
        );
        paymentOrder.setPayParams(payParams);
    }
    /**
     * 构建支付响应
     *
     * @param paymentOrder 支付订单
     * @param wxResult 微信支付结果
     * @return 支付响应DTO
     * @author BlackJack
     * @date 2026-01-14
     */
    private PaymentResponseDTO buildPaymentResponse(PaymentOrder paymentOrder, WxPayMpOrderResult wxResult) {
        PaymentResponseDTO response = new PaymentResponseDTO();
        response.setPayOrderNo(paymentOrder.getPayOrderNo());
        response.setOrderNo(paymentOrder.getBizOrderNo());
        response.setPayAmount(paymentOrder.getPaymentAmount().toPlainString());
        response.setPayMethod(paymentOrder.getPayMethod());
        response.setPayStatus(String.valueOf(paymentOrder.getPayStatus()));
        response.setPayStatusDesc("待支付");
        response.setPrepayId(paymentOrder.getPrepayId());
        response.setPayParams(paymentOrder.getPayParams());
        response.setExpireTime(paymentOrder.getExpireTime().format(FORMATTER));
        response.setCreateTime(paymentOrder.getCreateTime().format(FORMATTER));
        
        // 小程序支付参数
        response.setAppId(wxResult.getAppId());
        response.setTimeStamp(wxResult.getTimeStamp());
        response.setNonceStr(wxResult.getNonceStr());
        response.setPackageStr(wxResult.getPackageValue());
        response.setSignType(wxResult.getSignType());
        response.setPaySign(wxResult.getPaySign());
        response.setMerchantNo(configCache.getConfig().getMchId());
        
        return response;
    }
    
    /**
     * 从已存在的支付订单构建响应
     *
     * @param existingOrder 已存在的支付订单
     * @return 支付响应DTO
     * @author BlackJack
     * @date 2026-01-14
     */
    private PaymentResponseDTO buildPaymentResponseFromExisting(PaymentOrder existingOrder) {
        PaymentResponseDTO response = new PaymentResponseDTO();
        response.setPayOrderNo(existingOrder.getPayOrderNo());
        response.setOrderNo(existingOrder.getBizOrderNo());
        response.setPayAmount(existingOrder.getPaymentAmount().toPlainString());
        response.setPayMethod(existingOrder.getPayMethod());
        response.setPayStatus(String.valueOf(existingOrder.getPayStatus()));
        response.setPayStatusDesc(getPayStatusDesc(existingOrder.getPayStatus()));
        response.setPrepayId(existingOrder.getPrepayId());
        response.setPayParams(existingOrder.getPayParams());
        
        if (existingOrder.getExpireTime() != null) {
            response.setExpireTime(existingOrder.getExpireTime().format(FORMATTER));
        }
        if (existingOrder.getCreateTime() != null) {
            response.setCreateTime(existingOrder.getCreateTime().format(FORMATTER));
        }
        
        response.setMerchantNo(existingOrder.getMerchantNo());
        
        return response;
    }
    
    /**
     * 生成支付订单号
     * 格式：PP + 时间戳 + 随机数
     *
     * @return 支付订单号
     * @author BlackJack
     * @date 2026-01-14
     */
    private String generatePayOrderNo() {
        return PAY_ORDER_NO_PREFIX + System.currentTimeMillis() + IdUtil.randomUUID().substring(0, 6);
    }
    
    /**
     * 获取支付状态描述
     *
     * @param payStatus 支付状态码
     * @return 状态描述
     * @author BlackJack
     * @date 2026-01-14
     */
    private String getPayStatusDesc(Integer payStatus) {
        if (payStatus == null) {
            return "未知";
        }
        switch (payStatus) {
            case 1:
                return "待支付";
            case 2:
                return "支付中";
            case 3:
                return "支付成功";
            case 4:
                return "支付失败";
            case 5:
                return "已关闭";
            case 6:
                return "已退款";
            default:
                return "未知";
        }
    }
}
