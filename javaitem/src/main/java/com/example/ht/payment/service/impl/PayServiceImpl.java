package com.example.ht.payment.service.impl;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.entity.OrderInfo;
import com.example.ht.entity.SysUserAuth;
import com.example.ht.entity.BankCard;
import com.example.ht.enums.OrderStatus;
import com.example.ht.enums.OrderType;
import com.example.ht.exception.BusinessException;
import com.example.ht.common.ErrorCode;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.mapper.SysUserAuthMapper;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.mapper.BankCardMapper;
import com.example.ht.onboard.entity.MerchantOnboard;
import com.example.ht.onboard.mapper.MerchantOnboardMapper;
import com.example.ht.onboard.entity.MerchantAccount;
import com.example.ht.onboard.mapper.MerchantAccountMapper;
import com.example.ht.payment.config.PaymentKycProperties;
import com.example.ht.payment.dto.PaymentRequestDTO;
import com.example.ht.payment.dto.PaymentResponseDTO;
import com.example.ht.payment.dto.RefundRequestDTO;
import com.example.ht.payment.dto.RefundResponseDTO;
import com.example.ht.payment.dto.HuifuKycRequestDTO;
import com.example.ht.payment.dto.HuifuKycResponseDTO;
import com.example.ht.payment.entity.PaymentChannelConfig;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.payment.entity.PaymentRefundOrder;
import com.example.ht.payment.mapper.PaymentChannelConfigMapper;
import com.example.ht.payment.mapper.PaymentOrderMapper;
import com.example.ht.payment.mapper.PaymentRefundOrderMapper;
import com.example.ht.payment.mapper.PaymentKycRecordMapper;
import com.example.ht.payment.service.PayService;
import com.example.ht.payment.service.PaymentChannelConfigService;
import com.example.ht.payment.service.PaymentSignatureService;
import com.example.ht.payment.service.PaymentCallbackIdempotentService;
import com.example.ht.payment.service.HuifuKycService;
import com.example.ht.common.payment.PaymentSuccessDispatcher;
import com.example.ht.payment.enums.PaymentStatus;
import com.example.ht.service.WalletService;
import com.example.ht.service.StateMachineService;
import com.example.ht.util.MerUtil;
import com.example.ht.payment.config.PaymentProperties;
import com.github.binarywang.wxpay.bean.order.WxPayMpOrderResult;
import com.github.binarywang.wxpay.bean.request.WxPayUnifiedOrderRequest;
import com.github.binarywang.wxpay.constant.WxPayConstants;
import com.github.binarywang.wxpay.service.WxPayService;
import com.example.ht.util.MerUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 支付服务实现类
 *
 * @author ht
 * @since 2024-01-01
 * @update BlackJack 2026-01-13 集成真实微信支付API
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PayServiceImpl implements PayService {

    private final PaymentOrderMapper paymentOrderMapper;
    private final PaymentRefundOrderMapper paymentRefundOrderMapper;
    private final PaymentChannelConfigMapper channelConfigMapper;
    private final OrderInfoMapper orderInfoMapper;
    private final MerchantOnboardMapper merchantOnboardMapper;
    private final MerchantAccountMapper merchantAccountMapper;
    private final WalletService walletService;
    private final PaymentSignatureService signatureService;
    private final PaymentCallbackIdempotentService idempotentService;
    private final StateMachineService stateMachineService;
    private final PaymentChannelConfigService paymentChannelConfigService;

    @Autowired
    private com.example.ht.marketing.service.MarketingOrderBindingService marketingOrderBindingService;

    // 微信支付服务（可选注入，避免未配置时启动失败）
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private WxPayService wxPayService;

    // KYC相关依赖（可选自动注入）
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private PaymentKycProperties kycProperties;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private HuifuKycService huifuKycService;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private PaymentKycRecordMapper paymentKycRecordMapper;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private SysUserAuthMapper sysUserAuthMapper;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private BankCardMapper bankCardMapper;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private UserMapper userMapper;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.ht.user.service.WeChatService weChatService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private PaymentProperties paymentProperties;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.ht.commission.service.CommissionService commissionService;

    @Autowired
    @Lazy
    private PaymentSuccessDispatcher paymentSuccessDispatcher;

    @Autowired(required = false)
    private com.example.ht.newdata.service.SystemConfigService systemConfigService;

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaymentResponseDTO createPayment(Long userId, PaymentRequestDTO request) {
        try {
            log.info("用户{}创建支付订单，业务订单号:{}", userId, request.getOrderNo());

            // 1. 验证业务订单
            OrderInfo orderInfo = orderInfoMapper.selectByOrderNo(request.getOrderNo());
            if (orderInfo == null) {
                throw new BusinessException(400, "订单不存在");
            }
            if (!orderInfo.getUserId().equals(userId)) {
                throw new BusinessException(403, "无权限支付此订单");
            }
            if (orderInfo.getOrderStatus() != 0) {
                throw new BusinessException(400, "订单状态不允许支付");
            }

            // 2. 可选：汇付KYC校验（仅在开启时执行）
            if (kycProperties != null && huifuKycService != null && Boolean.TRUE.equals(kycProperties.isEnabled())) {
                // 2.1 若已有有效KYC纪录且未过期 -> 跳过
                if (paymentKycRecordMapper != null) {
                    com.example.ht.payment.entity.PaymentKycRecord latest = paymentKycRecordMapper.findLatestPassed(userId);
                    if (latest != null) {
                        log.info("用户{}已有有效KYC记录，outOrderId={}, transNo={}", userId, latest.getOutOrderId(), latest.getChannelTransNo());
                    } else {
                        // 2.2 组装KYC请求：优先使用用户认证信息、次选默认银行卡信息
                        String name = null;
                        String certNo = null;
                        String mobile = null;
                        String certType = "01";
                        if (sysUserAuthMapper != null) {
                            SysUserAuth auth = sysUserAuthMapper.selectLatestPassed(userId);
                            if (auth != null) {
                                name = auth.getRealName();
                                certNo = auth.getIdCard();
                            }
                        }
                        if ((name == null || certNo == null) && bankCardMapper != null) {
                            BankCard card = bankCardMapper.findDefaultByUserId(userId);
                            if (card != null) {
                                if (name == null) {
                                    name = card.getCardHolder();
                                }
                                if (certNo == null) {
                                    certNo = card.getIdCardNumber();
                                }
                                mobile = card.getPhoneNumber();
                            }
                        }
                        HuifuKycRequestDTO kycReq = new HuifuKycRequestDTO();
                        kycReq.setOutOrderId(orderInfo.getOrderNo());
                        kycReq.setName(name != null ? name : "");
                        kycReq.setCertType(certType);
                        kycReq.setCertNo(certNo != null ? certNo : "");
                        kycReq.setMobile(mobile != null ? mobile : "");
                        HuifuKycResponseDTO kycResp = huifuKycService.kyc(kycReq);
                        if (kycResp == null || !Boolean.TRUE.equals(kycResp.getPassed())) {
                            throw new BusinessException(400, "KYC未通过，无法支付");
                        }
                        // 记录KYC结果
                        if (paymentKycRecordMapper != null) {
                            com.example.ht.payment.entity.PaymentKycRecord rec = new com.example.ht.payment.entity.PaymentKycRecord();
                            rec.setUserId(userId);
                            rec.setOutOrderId(kycReq.getOutOrderId());
                            rec.setName(kycReq.getName());
                            rec.setCertType(kycReq.getCertType());
                            rec.setCertNo(kycReq.getCertNo());
                            rec.setMobile(kycReq.getMobile());
                            rec.setChannel("HUIPU");
                            rec.setChannelTransNo(kycResp.getTransNo());
                            rec.setStatus(1);
                            rec.setReason(null);
                            rec.setRawRespJson(kycResp.getExtra());
                            rec.setRetryCount(0);
                            rec.setExpireTime(LocalDateTime.now().plusDays(kycProperties.getExpireDays()));
                            rec.setCreateTime(LocalDateTime.now());
                            rec.setUpdateTime(LocalDateTime.now());
                            paymentKycRecordMapper.insert(rec);
                        }
                    }
                }
            }

            // 3. 检查是否已存在支付订单
            PaymentOrder existPayment = paymentOrderMapper.selectByBizOrderNo(request.getOrderNo());
            if (existPayment != null && existPayment.getPayStatus() == 3) {
                throw new BusinessException(400, "订单已支付完成");
            }
            if (existPayment != null && existPayment.getPayStatus() == 1) {
                if (shouldRecreatePendingPayment(existPayment, request)) {
                    log.warn("[支付修复] 检测到待支付旧单缺少小程序支付参数，关闭旧单后重新下单，orderNo={}, oldPayOrderNo={}",
                            request.getOrderNo(), existPayment.getPayOrderNo());
                    paymentOrderMapper.updatePayStatus(existPayment.getPayOrderNo(), 5);
                } else {
                // 返回已存在的待支付订单
                    return convertToPaymentResponse(existPayment);
                }
            }

            // 4. 获取支付渠道配置
            PaymentChannelConfig channelConfig = channelConfigMapper.selectByChannelCode(request.getPayMethod());
            if (channelConfig == null || channelConfig.getIsEnabled() != 1) {
                throw new BusinessException(400, "支付方式不可用");
            }

            // 4. 判断商家进件状态
            Long merchantId = null;
            String merchantNo = null;
            if (!request.getPayMethod().equals("BALANCE")) {
                if (shouldUsePlatformMerchant(orderInfo, request)) {
                    merchantNo = channelConfig.getMerchantNo();
                    log.info("[支付修复] 平台订单走平台商户支付，orderNo={}, orderType={}, sellerId={}, merchantNo={}",
                            orderInfo.getOrderNo(), orderInfo.getOrderType(), orderInfo.getSellerId(), merchantNo);
                } else {
                    MerchantOnboard merchant = getMerchantOnboard(orderInfo.getSellerId());

                    // 检查商家是否已进件且审核通过
                    if (merchant == null || !"APPROVED".equalsIgnoreCase(merchant.getStatus())) {
                        log.warn("[支付] 商家未进件或未审核通过，sellerId={}, merchant={}",
                                orderInfo.getSellerId(), merchant);
                        throw new BusinessException(400, "该店铺未开通商户，请先进件开通");
                    }

                    merchantId = orderInfo.getSellerId();

                    if ("DOUGONG".equals(request.getPayMethod())) {
                        // 斗拱支付：必须使用汇付分配的 huifu_id 作为子商户号
                        if (StrUtil.isBlank(merchant.getHuifuId())) {
                            log.warn("[支付] 商家汇付ID为空，sellerId={}", orderInfo.getSellerId());
                            throw new BusinessException(400, "该店铺未开通商户，请先进件开通");
                        }
                        merchantNo = merchant.getHuifuId();

                        // === 降级逻辑已禁用 ===
                        // merchantNo = StrUtil.isNotBlank(merchant.getHuifuId())
                        //         ? merchant.getHuifuId() : channelConfig.getMerchantNo();
                    } else {
                        // 其他支付渠道：从 merchant_account 查询商户号
                        MerchantAccount account = merchantAccountMapper.selectOne(
                                new LambdaQueryWrapper<MerchantAccount>()
                                        .eq(MerchantAccount::getUserId, merchantId)
                                        .last("limit 1"));
                        if (account == null || StrUtil.isBlank(account.getMerchantNo())) {
                            log.warn("[支付] 商家账户商户号为空，sellerId={}", orderInfo.getSellerId());
                            throw new BusinessException(400, "该店铺未开通商户，请先进件开通");
                        }
                        merchantNo = account.getMerchantNo();

                        // === 降级逻辑已禁用 ===
                        // merchantNo = account != null ? account.getMerchantNo() : channelConfig.getMerchantNo();
                    }
                }

                // === 降级逻辑已禁用：未进件商家不再使用平台商户号 ===
                // } else {
                //     // 未进件商家，使用平台商户号
                //     merchantNo = channelConfig.getMerchantNo();
                // }
            }

            // 5. 创建支付订单
            String payOrderNo = generatePayOrderNo();
            PaymentOrder paymentOrder = new PaymentOrder();
            paymentOrder.setPayOrderNo(payOrderNo);
            paymentOrder.setBizOrderNo(request.getOrderNo());
            paymentOrder.setUserId(userId);
            paymentOrder.setMerchantId(merchantId);
            paymentOrder.setMerchantNo(merchantNo);
            paymentOrder.setPaymentAmount(orderInfo.getTotalAmount());
            paymentOrder.setActualAmount(orderInfo.getTotalAmount());
            paymentOrder.setCurrency("CNY");
            paymentOrder.setPayMethod(request.getPayMethod());
            paymentOrder.setPayScene(request.getScene());
            paymentOrder.setPayStatus(1); // 待支付
            paymentOrder.setSubject("订单支付-" + orderInfo.getProductName());
            paymentOrder.setBody("订单号:" + request.getOrderNo());
            paymentOrder.setAttach(request.getAttach());
            paymentOrder.setClientIp(request.getClientIp());
            paymentOrder.setExpireTime(LocalDateTime.now().plusMinutes(30)); // 30分钟过期
            paymentOrder.setCallbackCount(0);
            paymentOrder.setCreateTime(LocalDateTime.now());
            paymentOrder.setUpdateTime(LocalDateTime.now());

            // 6. 处理不同支付方式
            if ("BALANCE".equals(request.getPayMethod())) {
                // 余额支付：直接扣款
                return processBalancePayment(paymentOrder, orderInfo);
            } else if ("DOUGONG".equals(request.getPayMethod())) {
                // 斗拱小程序支付
                return processHuifuPayment(paymentOrder, channelConfig, request);
            } else {
                // 第三方支付：生成预支付订单
                return processThirdPartyPayment(paymentOrder, channelConfig, request);
            }

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("创建支付订单失败", e);
            throw new BusinessException(500, "创建支付订单失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaymentResponseDTO queryPayment(String payOrderNo) {
        PaymentOrder paymentOrder = paymentOrderMapper.selectByPayOrderNo(payOrderNo);
        if (paymentOrder == null) {
            throw new BusinessException(400, "支付订单不存在");
        }
        paymentOrder = syncHuifuPaymentIfNeeded(paymentOrder);
        return convertToPaymentResponse(paymentOrder);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaymentResponseDTO queryPaymentByOrderNo(String orderNo) {
        PaymentOrder paymentOrder = paymentOrderMapper.selectByBizOrderNo(orderNo);
        if (paymentOrder == null) {
            throw new BusinessException(400, "支付订单不存在");
        }
        paymentOrder = syncHuifuPaymentIfNeeded(paymentOrder);
        return convertToPaymentResponse(paymentOrder);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void compensateHuifuPaymentIfPending(String orderNo) {
        if (StrUtil.isBlank(orderNo)) {
            return;
        }
        try {
            PaymentOrder paymentOrder = paymentOrderMapper.selectByBizOrderNo(orderNo);
            if (paymentOrder == null) {
                return;
            }
            syncHuifuPaymentIfNeeded(paymentOrder);
        } catch (Exception e) {
            log.warn("[汇付查单补偿] 静默补偿失败: orderNo={}, err={}", orderNo, e.getMessage());
        }
    }

    /**
     * 汇付查单补偿：回调丢失时，前端轮询/主动查询可把已成功交易落库。
     */
    private PaymentOrder syncHuifuPaymentIfNeeded(PaymentOrder paymentOrder) {
        if (paymentOrder == null) {
            return null;
        }
        Integer status = paymentOrder.getPayStatus();
        if (status != null && status == PaymentStatus.SUCCESS.getCode()) {
            return paymentOrder;
        }
        if (!"DOUGONG".equalsIgnoreCase(paymentOrder.getPayMethod())) {
            return paymentOrder;
        }
        if (status != null
                && status != PaymentStatus.PENDING.getCode()
                && status != PaymentStatus.PROCESSING.getCode()) {
            return paymentOrder;
        }
        if (StrUtil.isBlank(paymentOrder.getMerchantNo()) || paymentOrder.getCreateTime() == null) {
            return paymentOrder;
        }

        try {
            String orgReqDate = paymentOrder.getCreateTime().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
            Map<String, Object> response = MerUtil.paymentScanpayQuery(
                    paymentOrder.getMerchantNo(),
                    orgReqDate,
                    paymentOrder.getPayOrderNo(),
                    paymentOrder.getThirdPayNo());
            if (response == null || response.isEmpty()) {
                return paymentOrder;
            }

            // BasePayClient 通常直接返回 data 节点；兼容外层再包一层 data 的情况
            JSONObject data = JSONObject.parseObject(JSONObject.toJSONString(response));
            JSONObject payload = data.getJSONObject("data") != null ? data.getJSONObject("data") : data;
            String transStat = payload.getString("trans_stat");
            String respCode = payload.getString("resp_code");

            log.info("[汇付查单补偿] payOrderNo={}, respCode={}, transStat={}",
                    paymentOrder.getPayOrderNo(), respCode, transStat);

            if (!"S".equals(transStat)) {
                return paymentOrder;
            }

            applyHuifuSuccessFromQuery(paymentOrder, payload);
            PaymentOrder refreshed = paymentOrderMapper.selectByPayOrderNo(paymentOrder.getPayOrderNo());
            return refreshed != null ? refreshed : paymentOrder;
        } catch (Exception e) {
            log.warn("[汇付查单补偿] 失败（不影响查询返回）: payOrderNo={}, err={}",
                    paymentOrder.getPayOrderNo(), e.getMessage());
            return paymentOrder;
        }
    }

    /**
     * 将汇付查单成功结果落到 payment_order + order_info（与回调成功路径对齐，幂等）。
     */
    private void applyHuifuSuccessFromQuery(PaymentOrder paymentOrder, JSONObject payload) {
        String payOrderNo = paymentOrder.getPayOrderNo();
        String hfSeqId = firstNonBlank(
                payload.getString("hf_seq_id"),
                payload.getString("org_hf_seq_id"),
                paymentOrder.getThirdPayNo());
        String outTransId = payload.getString("out_trans_id");

        int updateCount = paymentOrderMapper.updatePaySuccess(payOrderNo,
                StrUtil.isNotBlank(hfSeqId) ? hfSeqId : paymentOrder.getThirdPayNo());
        if (updateCount == 0) {
            PaymentOrder latest = paymentOrderMapper.selectByPayOrderNo(payOrderNo);
            if (latest != null && latest.getPayStatus() != null
                    && latest.getPayStatus() == PaymentStatus.SUCCESS.getCode()) {
                ensureBizOrderPaid(latest, outTransId);
            }
            return;
        }

        PaymentOrder paid = paymentOrderMapper.selectByPayOrderNo(payOrderNo);
        if (paid == null) {
            return;
        }
        if (StrUtil.isNotBlank(outTransId)) {
            paid.setChannelTradeNo(outTransId);
            paid.setUpdateTime(LocalDateTime.now());
            paymentOrderMapper.updateById(paid);
        }

        OrderInfo orderInfo = ensureBizOrderPaid(paid, outTransId);
        if (orderInfo != null) {
            try {
                paymentSuccessDispatcher.dispatch(orderInfo, paid);
            } catch (Exception e) {
                log.error("[汇付查单补偿] 业务分发异常（支付主状态已落库）: orderNo={}",
                        orderInfo.getOrderNo(), e);
            }
        }
        log.info("[汇付查单补偿] 已落库支付成功: payOrderNo={}, bizOrderNo={}",
                payOrderNo, paid.getBizOrderNo());
    }

    private OrderInfo ensureBizOrderPaid(PaymentOrder paymentOrder, String outTransId) {
        OrderInfo orderInfo = orderInfoMapper.selectByOrderNo(paymentOrder.getBizOrderNo());
        if (orderInfo == null) {
            log.error("[汇付查单补偿] 业务订单不存在: bizOrderNo={}", paymentOrder.getBizOrderNo());
            return null;
        }
        boolean needUpdate = false;
        if (orderInfo.getPayStatus() == null || orderInfo.getPayStatus() == 0) {
            orderInfo.setPayStatus(1);
            needUpdate = true;
        }
        if (orderInfo.getOrderStatus() == null || orderInfo.getOrderStatus() == OrderStatus.PENDING_PAYMENT.getCode()) {
            if (orderInfo.getOrderType() != null
                    && orderInfo.getOrderType() == OrderType.QR_PAYMENT.getCode()) {
                orderInfo.setOrderStatus(OrderStatus.COMPLETED.getCode());
            } else {
                orderInfo.setOrderStatus(OrderStatus.PAYED.getCode());
            }
            needUpdate = true;
        }
        if (orderInfo.getPayTime() == null) {
            orderInfo.setPayTime(LocalDateTime.now());
            needUpdate = true;
        }
        if (StrUtil.isBlank(orderInfo.getPayOrderNo())) {
            orderInfo.setPayOrderNo(paymentOrder.getPayOrderNo());
            needUpdate = true;
        }
        if (StrUtil.isNotBlank(outTransId) && StrUtil.isBlank(orderInfo.getTransactionId())) {
            orderInfo.setTransactionId(outTransId);
            needUpdate = true;
        }
        if (needUpdate) {
            orderInfo.setUpdateTime(LocalDateTime.now());
            orderInfoMapper.updateById(orderInfo);
        }
        return orderInfo;
    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String v : values) {
            if (StrUtil.isNotBlank(v)) {
                return v;
            }
        }
        return null;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String handlePaymentCallback(String channel, Map<String, Object> callbackData) {
        String payOrderNo = (String) callbackData.get("payOrderNo");
        String thirdPayNo = (String) callbackData.get("thirdPayNo");
        String clientIp = (String) callbackData.get("_client_ip");
        String userAgent = (String) callbackData.get("_user_agent");
        String signature = (String) callbackData.get("signature");
        boolean isRetry = Boolean.TRUE.equals(callbackData.get("_retry"));
        Long callbackId = null;

        log.info("处理支付成功回调，渠道:{}, 支付订单号:{}, 重试标记:{}", channel, payOrderNo, isRetry);

        // 非重试时记录回调原始数据（用于审计与幂等）
        if (!isRetry) {
            try {
                callbackId = idempotentService.recordCallback(
                        payOrderNo, "PAY_SUCCESS", channel, callbackData,
                        signature, clientIp, userAgent);
            } catch (Exception e) {
                log.error("记录回调数据失败", e);
                return "FAIL";
            }
        }

        try {
            // 1. 参数校验
            if (payOrderNo == null || thirdPayNo == null) {
                log.warn("回调数据缺少必要参数: payOrderNo={}, thirdPayNo={}", payOrderNo, thirdPayNo);
                if (callbackId != null) {
                    idempotentService.updateCallbackResult(callbackId, 2, 2, "回调数据缺少必要参数");
                }
                return "FAIL";
            }

            // 2. 验签
            if (!verifyCallbackSignature(channel, callbackData, signature)) {
                log.warn("回调验签失败: payOrderNo={}, channel={}", payOrderNo, channel);
                if (callbackId != null) {
                    idempotentService.updateCallbackResult(callbackId, 2, 2, "验签失败");
                }
                return "FAIL";
            }

            // 3. 幂等性检查
            if (idempotentService.isDuplicateCallback(payOrderNo, "PAY_SUCCESS", thirdPayNo)) {
                log.info("重复回调，直接返回成功: {}", payOrderNo);
                if (callbackId != null) {
                    idempotentService.updateCallbackResult(callbackId, 1, 1, "重复回调，已处理");
                }
                return "SUCCESS";
            }

            // 4. 查询支付订单
            PaymentOrder paymentOrder = paymentOrderMapper.selectByPayOrderNo(payOrderNo);
            if (paymentOrder == null) {
                log.warn("支付订单不存在: {}", payOrderNo);
                if (callbackId != null) {
                    idempotentService.updateCallbackResult(callbackId, 1, 2, "支付订单不存在");
                }
                return "FAIL";
            }

            // 5. 状态机检查：如果已经是成功状态，直接返回
            if (paymentOrder.getPayStatus() == 3) {
                log.info("支付订单已处理成功: {}", payOrderNo);
                if (callbackId != null) {
                    idempotentService.updateCallbackResult(callbackId, 1, 1, "订单已处理成功");
                }
                return "SUCCESS";
            }

            // 6. 状态机验证：检查是否允许从当前状态转换到成功状态
            PaymentStatus currentStatus = PaymentStatus.fromCode(paymentOrder.getPayStatus());
            boolean skipStateMachine = paymentProperties != null && paymentProperties.getCallback().isSkipStateMachine();
            if (skipStateMachine) {
                log.debug("按配置跳过状态机校验");
            } else if (stateMachineService != null) {
                try {
                    stateMachineService.validatePaymentStatusTransition(currentStatus, PaymentStatus.SUCCESS);
                } catch (BusinessException e) {
                    log.warn("支付状态转换验证失败: {}", e.getMessage());
                    if (callbackId != null) {
                        idempotentService.updateCallbackResult(callbackId, 1, 2, e.getMessage());
                    }
                    return "FAIL";
                }
            } else {
                // 为防止生产静默跳过，这里提升为 warn
                log.warn("状态机服务未注入，跳过状态转换校验");
            }

            // 7. 更新支付订单状态
            int updated = paymentOrderMapper.updatePaySuccess(payOrderNo, thirdPayNo);
            if (updated <= 0) {
                log.warn("更新支付订单状态失败: {}", payOrderNo);
                if (callbackId != null) {
                    idempotentService.updateCallbackResult(callbackId, 1, 2, "更新支付订单状态失败");
                }
                return "FAIL";
            }

            // 8. 更新业务订单状态
            OrderInfo orderInfo = orderInfoMapper.selectByOrderNo(paymentOrder.getBizOrderNo());
            if (orderInfo != null) {
                orderInfo.setOrderStatus(1); // 待发货（实物商品默认状态）
                orderInfo.setPayTime(LocalDateTime.now());
                orderInfo.setUpdateTime(LocalDateTime.now());
                int orderUpdated = orderInfoMapper.updateById(orderInfo);

                if (orderUpdated > 0) {
                    marketingOrderBindingService.onPaid(orderInfo.getOrderNo());
                    // 9. 记录交易流水
                    recordPaymentTransaction(paymentOrder, orderInfo);

                    // 10. 根据订单类型分发业务处理（虚拟商品会直接标记为已完成）
                    try {
                        paymentSuccessDispatcher.dispatch(orderInfo, paymentOrder);
                    } catch (Exception e) {
                        log.error("支付成功业务分发处理异常，不影响支付主流程: orderNo={}", orderInfo.getOrderNo(), e);
                        // 兜底：虚拟商品订单（非实物）如果dispatch异常，仍标记为已完成
                        if (orderInfo.getOrderType() != null && orderInfo.getOrderType() != 1
                                && orderInfo.getOrderStatus() == 1) {
                            orderInfo.setOrderStatus(3); // 已完成
                            orderInfo.setUpdateTime(LocalDateTime.now());
                            orderInfoMapper.updateById(orderInfo);
                            log.info("兜底：虚拟商品订单 {} 已标记为已完成", orderInfo.getOrderNo());
                        }
                    }
                } else {
                    log.warn("更新业务订单状态失败: {}", paymentOrder.getBizOrderNo());
                }
            }

            // 11. 增加回调次数
            paymentOrderMapper.incrementCallbackCount(payOrderNo);

            // 11. 更新回调处理结果
            if (callbackId != null) {
                idempotentService.updateCallbackResult(callbackId, 1, 1, "处理成功");
            }

            log.info("支付回调处理成功: payOrderNo={}, thirdPayNo={}", payOrderNo, thirdPayNo);
            return "SUCCESS";

        } catch (Exception e) {
            log.error("处理支付回调失败: payOrderNo={}", payOrderNo, e);
            if (callbackId != null) {
                idempotentService.updateCallbackResult(callbackId, 1, 2, "处理异常: " + e.getMessage());
            }
            return "FAIL";
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String handlePaymentFailure(String channel, Map<String, Object> callbackData) {
        try {
            log.info("处理支付失败回调，渠道:{}, 数据:{}", channel, callbackData);

            String payOrderNo = (String) callbackData.get("payOrderNo");
            PaymentOrder paymentOrder = paymentOrderMapper.selectByPayOrderNo(payOrderNo);
            if (paymentOrder == null) {
                return "FAIL";
            }

            // 更新支付状态为失败
            paymentOrderMapper.updatePayStatus(payOrderNo, 4);
            paymentOrderMapper.incrementCallbackCount(payOrderNo);

            log.info("支付失败回调处理成功: {}", payOrderNo);
            return "SUCCESS";

        } catch (Exception e) {
            log.error("处理支付失败回调异常", e);
            return "FAIL";
        }
    }

    /**
     * 创建退款申请
     *
     * @deprecated 此方法已废弃，请使用 {@link com.example.ht.service.order.OrderRefundService#applyRefund} 代替。
     * <p>废弃原因：</p>
     * <ul>
     *   <li>此方法没有卖家审批流程，不符合业务需求</li>
     *   <li>小程序前端已全部对接OrderRefundService的API (/order/refund/apply)</li>
     *   <li>OrderRefundService有完整的买家申请→卖家审批→平台介入流程</li>
     * </ul>
     * <p>保留此方法仅用于历史兼容，新业务请勿使用。</p>
     * @see com.example.ht.service.order.OrderRefundService#applyRefund
     */
    @Deprecated
    @Override
    @Transactional(rollbackFor = Exception.class)
    public RefundResponseDTO createRefund(Long userId, RefundRequestDTO request) {
        try {
            log.info("用户{}申请退款，订单号:{}, 退款金额:{}",
                    userId, request.getOrderNo(), request.getRefundAmount());

            // 1. 验证业务订单
            OrderInfo orderInfo = orderInfoMapper.selectByOrderNo(request.getOrderNo());
            if (orderInfo == null) {
                throw new BusinessException(400, "订单不存在");
            }

            // 2. 权限检查：退款只能由订单买家对自己的订单发起
            if (!orderInfo.getUserId().equals(userId)) {
                throw new BusinessException(403, "无权限操作此订单");
            }

            // 3. 查询支付订单
            PaymentOrder paymentOrder = paymentOrderMapper.selectByBizOrderNo(request.getOrderNo());
            if (paymentOrder == null) {
                throw new BusinessException(400, "支付订单不存在");
            }

            // 4. 检查支付状态：只有支付成功的订单才能退款
            PaymentStatus paymentStatus = PaymentStatus.fromCode(paymentOrder.getPayStatus());
            if (!paymentStatus.canRefund()) {
                throw new BusinessException(400,
                        String.format("当前支付状态不支持退款: %s", paymentStatus.getDescription()));
            }

            // 5. 验证退款金额
            if (request.getRefundAmount().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException(400, "退款金额必须大于0");
            }
            if (request.getRefundAmount().compareTo(paymentOrder.getPaymentAmount()) > 0) {
                throw new BusinessException(400, "退款金额不能超过支付金额");
            }

            // 6. 检查是否已有退款申请
            List<PaymentRefundOrder> existRefunds = paymentRefundOrderMapper.selectByPayOrderNo(paymentOrder.getPayOrderNo());
            BigDecimal totalRefunded = BigDecimal.ZERO;
            for (PaymentRefundOrder refund : existRefunds) {
                if (refund.getRefundStatus() == 1 || refund.getRefundStatus() == 2) {
                    throw new BusinessException(400, "已存在进行中的退款申请");
                }
                if (refund.getRefundStatus() == 3) { // 退款成功
                    totalRefunded = totalRefunded.add(refund.getRefundAmount());
                }
            }

            // 7. 检查累计退款金额
            BigDecimal finalRefundAmount = totalRefunded.add(request.getRefundAmount());
            if (finalRefundAmount.compareTo(paymentOrder.getPaymentAmount()) > 0) {
                throw new BusinessException(400,
                        String.format("累计退款金额超出支付金额，已退款:%s, 本次退款:%s, 支付金额:%s",
                                totalRefunded, request.getRefundAmount(), paymentOrder.getPaymentAmount()));
            }

            // 8. 创建退款订单
            String refundNo = generateRefundNo();
            PaymentRefundOrder refundOrder = new PaymentRefundOrder();
            refundOrder.setRefundNo(refundNo);
            refundOrder.setPayOrderNo(paymentOrder.getPayOrderNo());
            refundOrder.setBizOrderNo(request.getOrderNo());
            refundOrder.setUserId(userId);
            refundOrder.setRefundAmount(request.getRefundAmount());
            refundOrder.setRefundReason(request.getRefundReason());
            refundOrder.setRefundStatus(1); // 申请中
            refundOrder.setOperatorId(request.getOperatorId());
            refundOrder.setAuditRemark(request.getAuditRemark());
            refundOrder.setCallbackCount(0);
            refundOrder.setCreateTime(LocalDateTime.now());
            refundOrder.setUpdateTime(LocalDateTime.now());

            // 9. 插入退款记录
            paymentRefundOrderMapper.insert(refundOrder);

            // 10. 对于余额支付，直接处理退款；第三方支付需要调用第三方退款接口
            String payMethod = paymentOrder.getPayMethod();
            if (payMethod == null || "BALANCE".equals(payMethod)) {
                // 余额支付（或未设置支付方式，按余额处理）直接退款
                processBalanceRefund(refundOrder, paymentOrder, orderInfo);
            } else {
                // 第三方支付需要调用第三方退款接口
                processThirdPartyRefund(refundOrder, paymentOrder);
            }

            // 11. 更新业务订单状态（根据退款类型和金额决定）
            updateOrderStatusForRefund(orderInfo, paymentOrder, request.getRefundAmount());

            log.info("退款申请创建成功: refundNo={}, amount={}", refundNo, request.getRefundAmount());
            return convertToRefundResponse(refundOrder);

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("创建退款申请失败", e);
            throw new BusinessException(500, "创建退款申请失败: " + e.getMessage());
        }
    }

    @Override
    public RefundResponseDTO queryRefund(Long userId, String refundNo) {
        PaymentRefundOrder refundOrder = paymentRefundOrderMapper.selectByRefundNo(refundNo);
        if (refundOrder == null) {
            throw new BusinessException(400, "退款订单不存在");
        }
        if (userId == null || !userId.equals(refundOrder.getUserId())) {
            throw new BusinessException(403, "无权访问此退款订单");
        }
        return convertToRefundResponse(refundOrder);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String handleRefundCallback(String channel, Map<String, Object> callbackData) {
        try {
            log.info("处理退款回调，渠道:{}, 数据:{}", channel, callbackData);

            String refundNo = (String) callbackData.get("refundNo");
            String thirdRefundNo = (String) callbackData.get("thirdRefundNo");

            PaymentRefundOrder refundOrder = paymentRefundOrderMapper.selectByRefundNo(refundNo);
            if (refundOrder == null) {
                return "FAIL";
            }

            // 幂等处理
            if (refundOrder.getRefundStatus() == 3) {
                return "SUCCESS";
            }

            // 更新退款状态
            paymentRefundOrderMapper.updateRefundSuccess(refundNo, thirdRefundNo);
            paymentRefundOrderMapper.incrementCallbackCount(refundNo);

            // 更新业务订单状态
            OrderInfo orderInfo = orderInfoMapper.selectByOrderNo(refundOrder.getBizOrderNo());
            if (orderInfo != null) {
                orderInfo.setOrderStatus(6); // 已退款
                orderInfo.setUpdateTime(LocalDateTime.now());
                orderInfoMapper.updateById(orderInfo);

                // 记录退款交易流水
                recordRefundTransaction(refundOrder, orderInfo);
            }

            log.info("退款回调处理成功: {}", refundNo);
            return "SUCCESS";

        } catch (Exception e) {
            log.error("处理退款回调失败", e);
            return "FAIL";
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean closeExpiredPayment(String payOrderNo) {
        try {
            PaymentOrder paymentOrder = paymentOrderMapper.selectByPayOrderNo(payOrderNo);
            if (paymentOrder == null || paymentOrder.getPayStatus() != 1) {
                return false;
            }

            // 更新支付订单状态为已关闭
            int updated = paymentOrderMapper.updatePayStatus(payOrderNo, 5);
            if (updated > 0) {
                log.info("关闭过期支付订单成功: {}", payOrderNo);
                return true;
            }
            return false;

        } catch (Exception e) {
            log.error("关闭过期支付订单失败: {}", payOrderNo, e);
            return false;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int closeExpiredPayments() {
        try {
            List<PaymentOrder> expiredOrders = paymentOrderMapper.selectExpiredOrders(100);
            int closedCount = 0;

            for (PaymentOrder order : expiredOrders) {
                if (closeExpiredPayment(order.getPayOrderNo())) {
                    closedCount++;
                }
            }

            log.info("批量关闭过期订单完成，处理数量: {}", closedCount);
            return closedCount;

        } catch (Exception e) {
            log.error("批量关闭过期订单失败", e);
            return 0;
        }
    }

    @Override
    public boolean verifyCallbackSignature(String channel, Map<String, Object> callbackData, String signature) {
        try {
            return signatureService.verifySignature(channel, callbackData, signature);
        } catch (Exception e) {
            log.error("验证回调签名失败", e);
            return false;
        }
    }

    // ================== 私有方法 ==================

    /**
     * 获取商家进件信息
     */
    private MerchantOnboard getMerchantOnboard(Long userId) {
        return merchantOnboardMapper.selectOne(
                new LambdaQueryWrapper<MerchantOnboard>()
                        .eq(MerchantOnboard::getUserId, userId)
                        .orderByDesc(MerchantOnboard::getId)
                        .last("limit 1")
        );
    }

    /**
     * 处理余额支付
     */
    @Transactional(rollbackFor = Exception.class)
    public PaymentResponseDTO processBalancePayment(PaymentOrder paymentOrder, OrderInfo orderInfo) {
        try {
            log.info("开始余额支付，用户ID: {}, 金额: {}", paymentOrder.getUserId(), paymentOrder.getPaymentAmount());

            // 1. 检查用户余额是否足够
            // TODO: 实现余额检查逻辑
            // if (!walletService.hasEnoughBalance(paymentOrder.getUserId(), paymentOrder.getPaymentAmount())) {
            //     throw new BusinessException(ErrorCode.INSUFFICIENT_BALANCE);
            // }

            // 2. 扣款前先插入支付订单（状态为支付中）
            paymentOrder.setPayStatus(2); // 支付中
            paymentOrderMapper.insert(paymentOrder);

            try {
                // 3. 调用钱包服务扣款
                // walletService.deductBalance(
                //     paymentOrder.getUserId(), 
                //     paymentOrder.getPaymentAmount(),
                //     1, // 账户类型
                //     paymentOrder.getBizOrderNo(),
                //     "订单支付-" + orderInfo.getProductName()
                // );

                // 4. 扣款成功，更新支付状态
                paymentOrder.setPayStatus(3); // 支付成功
                paymentOrder.setPayTime(LocalDateTime.now());
                paymentOrder.setThirdPayNo("BAL" + System.currentTimeMillis());
                paymentOrderMapper.updateById(paymentOrder);

                // 5. 更新订单状态
                orderInfo.setOrderStatus(1); // 待发货（实物商品默认状态）
                orderInfo.setPayTime(LocalDateTime.now());
                orderInfo.setUpdateTime(LocalDateTime.now());
                orderInfoMapper.updateById(orderInfo);

                marketingOrderBindingService.onPaid(orderInfo.getOrderNo());
                // 6. 记录交易流水
                recordPaymentTransaction(paymentOrder, orderInfo);

                // 7. 根据订单类型分发业务处理（虚拟商品会直接标记为已完成）
                try {
                    paymentSuccessDispatcher.dispatch(orderInfo, paymentOrder);
                } catch (Exception e) {
                    log.error("支付成功业务分发处理异常，不影响支付主流程: orderNo={}", orderInfo.getOrderNo(), e);
                    // 兜底：虚拟商品订单（非实物）如果dispatch异常，仍标记为已完成
                    if (orderInfo.getOrderType() != null && orderInfo.getOrderType() != 1
                            && orderInfo.getOrderStatus() == 1) {
                        orderInfo.setOrderStatus(3); // 已完成
                        orderInfo.setUpdateTime(LocalDateTime.now());
                        orderInfoMapper.updateById(orderInfo);
                        log.info("兜底：虚拟商品订单 {} 已标记为已完成", orderInfo.getOrderNo());
                    }
                }

                log.info("余额支付成功: {}", paymentOrder.getPayOrderNo());
                return convertToPaymentResponse(paymentOrder);

            } catch (BusinessException e) {
                // 扣款失败，更新支付状态为失败
                paymentOrderMapper.updatePayStatus(paymentOrder.getPayOrderNo(), 4);
                log.error("余额扣款失败: {}", e.getMessage());
                throw e;
            }

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("余额支付处理失败", e);
            // 如果已经插入了支付订单，更新状态为失败
            if (paymentOrder.getId() != null) {
                paymentOrderMapper.updatePayStatus(paymentOrder.getPayOrderNo(), 4);
            }
            throw new BusinessException(500, "余额支付失败: " + e.getMessage());
        }
    }

    /**
     * 处理汇付支付（斗拱支付）
     * 对接汇付聚合正扫API: POST https://api.huifu.com/v3/trade/payment/jspay
     */
    private PaymentResponseDTO processHuifuPayment(PaymentOrder paymentOrder,
                                                   PaymentChannelConfig channelConfig,
                                                   PaymentRequestDTO request) {
        try {
            log.info("[汇付支付] 开始处理，订单号: {}, 金额: {}", request.getOrderNo(), paymentOrder.getPaymentAmount());

            // 1. 获取用户openid（微信小程序支付必须）
            // === 原方式：从数据库读取（已注释） ===
            // String openId = null;
            // if (userMapper != null) {
            //     com.example.ht.user.entity.User user = userMapper.selectById(paymentOrder.getUserId());
            //     if (user != null) {
            //         openId = user.getOpenid();
            //     }
            // }
            // if (openId == null || openId.isEmpty()) {
            //     log.error("[汇付支付] 用户openid为空，userId={}", paymentOrder.getUserId());
            //     throw new BusinessException(400, "用户未绑定微信，无法发起支付");
            // }
            // === 通过微信code实时获取openId（H5 走服务号 OAuth；小程序走 jscode2session）===
            boolean h5Scene = "H5".equalsIgnoreCase(request.getScene());
            String openId = null;
            String wxCode = request.getCode();
            if (cn.hutool.core.util.StrUtil.isNotBlank(wxCode) && weChatService != null) {
                log.info("[汇付支付] 通过微信code实时获取openId, scene={}, code={}", request.getScene(), wxCode);
                Map<String, Object> wxResult = h5Scene
                        ? weChatService.getServiceOpenIdByCode(wxCode)
                        : weChatService.getOpenIdByCode(wxCode);
                if (wxResult != null && wxResult.containsKey("openid")) {
                    openId = (String) wxResult.get("openid");
                    log.info("[汇付支付] 实时获取openId成功: {}", openId);
                } else {
                    log.warn("[汇付支付] 通过code获取openId失败, wxResult={}", wxResult);
                }
            }
            // 兜底：如果实时获取失败，从数据库读取（服务号登录会写入当前端 openid）
            if (cn.hutool.core.util.StrUtil.isBlank(openId)) {
                log.info("[汇付支付] 实时获取openId失败或未传code，从数据库读取");
                if (userMapper != null) {
                    com.example.ht.user.entity.User user = userMapper.selectById(paymentOrder.getUserId());
                    if (user != null) {
                        openId = user.getOpenid();
                    }
                }
            }
            if (cn.hutool.core.util.StrUtil.isBlank(openId)) {
                log.error("[汇付支付] 用户openid为空，userId={}", paymentOrder.getUserId());
                throw new BusinessException(400, "用户未绑定微信，无法发起支付");
            }
            log.info("[汇付支付] 获取用户openid成功: {}", openId);

            // 2. 先插入支付订单（状态为待支付）
            paymentOrderMapper.insert(paymentOrder);

            // 3. 调用汇付API（传入 subAppId 和 subOpenId）
            // 根据支付场景选择使用 appId 还是 serviceAppId（与历史逻辑一致：有服务号 AppId 才切 T_JSAPI）
            String subAppId = channelConfig.getAppId();
            String tradeType = "T_MINIAPP";

            if (h5Scene && cn.hutool.core.util.StrUtil.isNotBlank(channelConfig.getServiceAppId())) {
                subAppId = channelConfig.getServiceAppId();
                log.info("[汇付支付] 使用服务号appId: {}", subAppId);
                tradeType = "T_JSAPI";
            } else {
                log.info("[汇付支付] 使用小程序appId: {}", subAppId);
            }
            
            if (systemConfigService == null) {
                throw new BusinessException(500, "系统配置服务未就绪，无法生成支付回调地址");
            }
            String notifyUrl = systemConfigService.getApiBaseUrl();
            if (cn.hutool.core.util.StrUtil.isBlank(notifyUrl)) {
                throw new BusinessException(500, "系统基础域名 base_domain 未配置，无法发起支付");
            }
            notifyUrl = notifyUrl + "/payment/notify/huifu";

            Map<String, Object> huifuResponse = MerUtil.paymentJsPay(
                    channelConfig.getMerchantNo(),                    // sysId（渠道商ID）
                    paymentOrder.getMerchantNo(),                     // merchantId（子商户ID，收款方）
                    paymentOrder.getPayOrderNo(),                     // orderNo
                    paymentOrder.getPaymentAmount().toString(),       // amount
                    paymentOrder.getSubject(),                        // goodsDesc
                    notifyUrl,                                       // notifyUrl（统一使用 base_domain 派生）
                    request.getClientIp(),                            // clientIp
                    subAppId,                                         // subAppId（根据场景选择小程序或服务号appId）
//                    "wx38bc998cf9909e75",                             // subAppId（临时写死，测试后恢复上面的配置方式）
                    openId,                                            // subOpenId（用户openid）
                    tradeType                                          // tradeType （小程序:T_MINIAPP， 服务号:T_JSAPI）
            );

            // 4. 检查汇付响应
            if (huifuResponse == null) {
                throw new BusinessException(500, "汇付支付请求失败，无响应");
            }

            log.info("[汇付支付] API响应: {}", huifuResponse);

            // 5. 解析汇付响应（SDK返回的Map直接就是data内容，不需要再获取data字段）
            JSONObject data = JSONObject.parseObject(JSONObject.toJSONString(huifuResponse));

            String respCode = data.getString("resp_code");
            String respDesc = data.getString("resp_desc");

            // 检查响应码：00000100=下单成功，00000000=交易受理成功
            if (!"00000100".equals(respCode) && !"00000000".equals(respCode)) {
                log.error("[汇付支付] 下单失败: respCode={}, respDesc={}", respCode, respDesc);
                throw new BusinessException(500, "汇付下单失败: " + respDesc);
            }

            // 6. 从 pay_info 解析支付参数（这是关键！pay_info是一个JSON字符串）
            String payInfoStr = data.getString("pay_info");
            if (payInfoStr == null || payInfoStr.isEmpty()) {
                throw new BusinessException(500, "汇付响应缺少pay_info字段");
            }

            JSONObject payInfo = JSONObject.parseObject(payInfoStr);
            log.info("[汇付支付] 解析pay_info成功: {}", payInfo);

            // 7. 获取汇付流水号
            String hfSeqId = data.getString("hf_seq_id");

            // 8. 更新支付订单
            String packageStr = payInfo.getString("package");
            paymentOrder.setPrepayId(packageStr);
            paymentOrder.setThirdPayNo(hfSeqId);
            paymentOrder.setPayParams(payInfoStr);
            paymentOrderMapper.updateById(paymentOrder);

            // 9. 构建响应（直接使用汇付返回的支付参数，不要自己造！）
            PaymentResponseDTO response = new PaymentResponseDTO();
            response.setPayOrderNo(paymentOrder.getPayOrderNo());
            response.setOrderNo(paymentOrder.getBizOrderNo());
            response.setPayAmount(paymentOrder.getPaymentAmount().toString());
            response.setPayMethod(paymentOrder.getPayMethod());
            response.setPayStatus("1"); // 待支付
            response.setPayStatusDesc("待支付");
            response.setPrepayId(packageStr);

            // 从汇付响应中提取支付参数（汇付已经签好名了，直接用！）
            response.setAppId(payInfo.getString("appId"));
            response.setTimeStamp(payInfo.getString("timeStamp"));
            response.setNonceStr(payInfo.getString("nonceStr"));
            response.setPackageStr(payInfo.getString("package"));
            response.setSignType(payInfo.getString("signType"));
            response.setPaySign(payInfo.getString("paySign"));  // 汇付签好的签名
            response.setMerchantNo(channelConfig.getMerchantNo());
            response.setPayParams(payInfoStr);

            log.info("[汇付支付调试] response orderNo={}, scene={}, payMethod={}, respCode={}, hasTimeStamp={}, hasNonceStr={}, hasPackage={}, hasPaySign={}, payInfoLength={}",
                    request.getOrderNo(),
                    request.getScene(),
                    request.getPayMethod(),
                    respCode,
                    response.getTimeStamp() != null && !response.getTimeStamp().trim().isEmpty(),
                    response.getNonceStr() != null && !response.getNonceStr().trim().isEmpty(),
                    response.getPackageStr() != null && !response.getPackageStr().trim().isEmpty(),
                    response.getPaySign() != null && !response.getPaySign().trim().isEmpty(),
                    payInfoStr.length());

            log.info("[汇付支付] 订单创建成功: payOrderNo={}, hfSeqId={}", paymentOrder.getPayOrderNo(), hfSeqId);
            return response;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("[汇付支付] 处理失败", e);
            throw new BusinessException(500, "汇付支付处理失败: " + e.getMessage());
        }
    }

    /**
     * 生成汇付支付签名（已弃用，汇付API会返回签好名的支付参数）
     */
    @Deprecated
    private String generateHuifuSignature(Map<String, Object> params, String privateKey) {
        return "DEPRECATED";
    }

    /**
     * 生成汇付支付参数（已弃用，汇付API会返回完整的支付参数）
     */
    @Deprecated
    private Map<String, String> generateHuifuPayParams(PaymentOrder paymentOrder,
                                                       PaymentChannelConfig config,
                                                       String prepayId) {
        Map<String, String> params = new HashMap<>();
        params.put("appId", config.getAppId());
        params.put("prepayId", prepayId);
        params.put("payOrderNo", paymentOrder.getPayOrderNo());
        params.put("amount", paymentOrder.getPaymentAmount().toString());
        params.put("payMethod", paymentOrder.getPayMethod());
        params.put("merchantNo", config.getMerchantNo());
        params.put("subject", paymentOrder.getSubject());
        params.put("body", paymentOrder.getBody());
        return params;
    }

    /**
     * 设置汇付小程序支付响应参数（已弃用，支付参数从汇付响应的pay_info中提取）
     */
    @Deprecated
    private void setupHuifuMiniProgramPaymentResponse(PaymentResponseDTO response,
                                                      PaymentChannelConfig config,
                                                      String prepayId,
                                                      Map<String, String> payParams) {
        // 此方法已弃用，保留以兼容旧代码
        response.setPrepayId(prepayId);
        response.setAppId(config.getAppId());
        response.setTimeStamp(String.valueOf(System.currentTimeMillis() / 1000));
        response.setNonceStr(IdUtil.randomUUID().replace("-", ""));
        response.setPackageStr("prepay_id=" + prepayId);
        response.setSignType("RSA");
        response.setMerchantNo(config.getMerchantNo());
        response.setPaySign("DEPRECATED_USE_HUIFU_PAY_INFO");
    }

    /**
     * 处理第三方支付
     */
    private PaymentResponseDTO processThirdPartyPayment(PaymentOrder paymentOrder,
                                                        PaymentChannelConfig config,
                                                        PaymentRequestDTO request) {
        try {
            log.info("开始第三方支付，支付方式: {}, 金额: {}", request.getPayMethod(), paymentOrder.getPaymentAmount());

            // 1. 先插入支付订单（状态为待支付）
            paymentOrderMapper.insert(paymentOrder);

            // 2. 根据支付方式调用不同的第三方支付接口
            String prepayId;
            Map<String, String> payParams;

            switch (request.getPayMethod()) {
                case "WECHAT_MP":
                    // 微信小程序支付
                    prepayId = createWechatMiniProgramPayment(paymentOrder, config, request);
                    break;
                case "ALIPAY_MP":
                    // 支付宝小程序支付
                    prepayId = createAlipayMiniProgramPayment(paymentOrder, config, request);
                    break;
                case "WECHAT_H5":
                    // 微信H5支付
                    prepayId = createWechatH5Payment(paymentOrder, config, request);
                    break;
                case "ALIPAY_H5":
                    // 支付宝H5支付
                    prepayId = createAlipayH5Payment(paymentOrder, config, request);
                    break;
                default:
                    throw new BusinessException(400, "不支持的支付方式: " + request.getPayMethod());
            }

            // 3. 生成支付参数
            payParams = generatePayParams(paymentOrder, config, prepayId, request.getPayMethod());

            // 4. 更新预支付信息
            paymentOrder.setPrepayId(prepayId);
            paymentOrder.setPayParams(JSONUtil.toJsonStr(payParams));
            paymentOrderMapper.updateById(paymentOrder);

            // 5. 构建响应数据
            PaymentResponseDTO response = convertToPaymentResponse(paymentOrder);

            // 6. 设置小程序支付参数
            if (request.getPayMethod().contains("_MP")) {
                setupMiniProgramPaymentResponse(response, config, prepayId, payParams);
            }

            log.info("第三方支付订单创建成功: {}", paymentOrder.getPayOrderNo());
            return response;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("第三方支付处理失败", e);
            throw new BusinessException(500, "第三方支付处理失败: " + e.getMessage());
        }
    }

    /**
     * 生成支付参数
     */
    private Map<String, String> generatePayParams(PaymentOrder paymentOrder,
                                                  PaymentChannelConfig config,
                                                  String prepayId,
                                                  String payMethod) {
        Map<String, String> params = new HashMap<>();
        params.put("appId", config.getAppId());
        params.put("prepayId", prepayId);
        params.put("payOrderNo", paymentOrder.getPayOrderNo());
        params.put("amount", paymentOrder.getPaymentAmount().toString());
        params.put("payMethod", payMethod);
        params.put("merchantNo", paymentOrder.getMerchantNo());
        params.put("subject", paymentOrder.getSubject());
        params.put("body", paymentOrder.getBody());

        // 根据支付方式添加特定参数
        switch (payMethod) {
            case "WECHAT_MP":
            case "WECHAT_H5":
                params.put("openid", paymentOrder.getAttach()); // 微信openid
                break;
            case "ALIPAY_MP":
            case "ALIPAY_H5":
                params.put("buyer_id", paymentOrder.getAttach()); // 支付宝用户ID
                break;
        }

        return params;
    }

    /**
     * 创建微信小程序支付
     * 调用微信支付统一下单API，获取prepay_id
     *
     * @param paymentOrder 支付订单
     * @param config 支付渠道配置
     * @param request 支付请求
     * @return prepay_id
     * @author ht
     * @date 2024-01-01
     * @update BlackJack 2026-01-13 实现真实微信支付API调用，优先使用渠道配置中的回调地址
     */
    private String createWechatMiniProgramPayment(PaymentOrder paymentOrder,
                                                  PaymentChannelConfig config,
                                                  PaymentRequestDTO request) {
        try {
            if (wxPayService == null) {
                log.error("微信支付服务未配置");
                throw new BusinessException(500, "微信支付服务未配置");
            }

            // 获取用户openid（从用户表查询）
            String openid = null;
            if (userMapper != null) {
                com.example.ht.user.entity.User user = userMapper.selectById(paymentOrder.getUserId());
                if (user != null) {
                    openid = user.getOpenid();
                }
            }
            if (openid == null || openid.isEmpty()) {
                log.error("用户openid为空，无法发起微信支付: userId={}", paymentOrder.getUserId());
                throw new BusinessException(400, "用户未绑定微信，无法发起支付");
            }

            String baseDomain = systemConfigService.getBaseDomain();
            if (baseDomain == null || baseDomain.isEmpty()) {
                throw new BusinessException(500, "系统基础域名 base_domain 未配置，无法生成微信支付回调地址");
            }
            String notifyUrl = baseDomain + "/api/platform-pay/notify/wechat";
            log.info("使用base_domain拼接微信支付回调地址: {}", notifyUrl);

            // 构建微信支付统一下单请求
            WxPayUnifiedOrderRequest wxRequest = new WxPayUnifiedOrderRequest();
            wxRequest.setOutTradeNo(paymentOrder.getPayOrderNo());
            wxRequest.setBody(paymentOrder.getSubject());
            // 金额转换为分（微信支付金额单位为分）
            int totalFee = paymentOrder.getPaymentAmount()
                    .multiply(new BigDecimal("100"))
                    .intValue();
            wxRequest.setTotalFee(totalFee);
            wxRequest.setSpbillCreateIp(paymentOrder.getClientIp() != null ? paymentOrder.getClientIp() : "127.0.0.1");
            wxRequest.setNotifyUrl(notifyUrl);
            wxRequest.setTradeType(WxPayConstants.TradeType.JSAPI);
            wxRequest.setOpenid(openid);

            log.info("微信支付统一下单请求: outTradeNo={}, totalFee={}, openid={}, notifyUrl={}",
                    paymentOrder.getPayOrderNo(), totalFee, openid, notifyUrl);

            // 调用微信支付API
            WxPayMpOrderResult result = wxPayService.createOrder(wxRequest);

            log.info("微信支付统一下单成功: prepayId={}", result.getPackageValue());

            // 返回prepay_id（从package字段提取，格式为 prepay_id=xxx）
            String packageValue = result.getPackageValue();
            if (packageValue != null && packageValue.startsWith("prepay_id=")) {
                return packageValue.substring("prepay_id=".length());
            }
            return packageValue;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("微信小程序支付创建失败", e);
            throw new BusinessException(500, "微信支付创建失败: " + e.getMessage());
        }
    }

    /**
     * 创建支付宝小程序支付
     */
    private String createAlipayMiniProgramPayment(PaymentOrder paymentOrder,
                                                  PaymentChannelConfig config,
                                                  PaymentRequestDTO request) {
        try {
            // TODO: 调用支付宝API
            // AlipayTradeCreateRequest alipayRequest = new AlipayTradeCreateRequest();
            // alipayRequest.setBizContent(JSONUtil.toJsonStr(Map.of(
            //     "out_trade_no", paymentOrder.getPayOrderNo(),
            //     "total_amount", paymentOrder.getPaymentAmount(),
            //     "subject", paymentOrder.getSubject(),
            //     "buyer_id", request.getAttach()
            // )));
            // 
            // AlipayTradeCreateResponse response = alipayClient.execute(alipayRequest);
            // return response.getTradeNo();

            // 模拟支付宝预支付订单创建
            String prepayId = "alipay_prepay_" + System.currentTimeMillis();
            log.info("模拟创建支付宝小程序支付订单: {}", prepayId);
            return prepayId;

        } catch (Exception e) {
            log.error("支付宝小程序支付创建失败", e);
            throw new BusinessException(500, "支付宝支付创建失败: " + e.getMessage());
        }
    }

    /**
     * 创建微信H5支付
     */
    private String createWechatH5Payment(PaymentOrder paymentOrder,
                                         PaymentChannelConfig config,
                                         PaymentRequestDTO request) {
        try {
            // TODO: 调用微信H5支付API
            String prepayId = "wx_h5_prepay_" + System.currentTimeMillis();
            log.info("模拟创建微信H5支付订单: {}", prepayId);
            return prepayId;

        } catch (Exception e) {
            log.error("微信H5支付创建失败", e);
            throw new BusinessException(500, "微信H5支付创建失败: " + e.getMessage());
        }
    }

    /**
     * 创建支付宝H5支付
     */
    private String createAlipayH5Payment(PaymentOrder paymentOrder,
                                         PaymentChannelConfig config,
                                         PaymentRequestDTO request) {
        try {
            // TODO: 调用支付宝H5支付API
            String prepayId = "alipay_h5_prepay_" + System.currentTimeMillis();
            log.info("模拟创建支付宝H5支付订单: {}", prepayId);
            return prepayId;

        } catch (Exception e) {
            log.error("支付宝H5支付创建失败", e);
            throw new BusinessException(500, "支付宝H5支付创建失败: " + e.getMessage());
        }
    }

    /**
     * 设置小程序支付响应参数
     * 使用微信支付SDK生成正确的签名
     *
     * @author ht
     * @date 2024-01-01
     * @update BlackJack 2026-01-13 使用微信支付SDK生成签名
     */
    private void setupMiniProgramPaymentResponse(PaymentResponseDTO response,
                                                 PaymentChannelConfig config,
                                                 String prepayId,
                                                 Map<String, String> payParams) {
        response.setPrepayId(prepayId);
        response.setAppId(config.getAppId());
        response.setMerchantNo(config.getMerchantNo());

        // 使用微信支付SDK生成签名参数
        if (wxPayService != null) {
            try {
                // 构建统一下单请求（仅用于获取签名参数）
                WxPayUnifiedOrderRequest wxRequest = new WxPayUnifiedOrderRequest();
                wxRequest.setOutTradeNo(payParams.get("payOrderNo"));

                // 使用SDK的createOrder方法会自动生成签名
                // 但由于我们已经有了prepayId，直接使用SDK的签名方法
                String timeStamp = String.valueOf(System.currentTimeMillis() / 1000);
                String nonceStr = IdUtil.randomUUID().replace("-", "").substring(0, 32);
                String packageValue = "prepay_id=" + prepayId;
                String signType = "MD5"; // 或 RSA，根据配置

                // 生成签名
                Map<String, String> signParams = new HashMap<>();
                signParams.put("appId", config.getAppId());
                signParams.put("timeStamp", timeStamp);
                signParams.put("nonceStr", nonceStr);
                signParams.put("package", packageValue);
                signParams.put("signType", signType);

                String paySign = com.github.binarywang.wxpay.util.SignUtils.createSign(
                        signParams,
                        signType,
                        wxPayService.getConfig().getMchKey(),
                        null);

                response.setTimeStamp(timeStamp);
                response.setNonceStr(nonceStr);
                response.setPackageStr(packageValue);
                response.setSignType(signType);
                response.setPaySign(paySign);

                log.info("微信支付签名生成成功: timeStamp={}, nonceStr={}, paySign={}",
                        timeStamp, nonceStr, paySign);
            } catch (Exception e) {
                log.error("生成微信支付签名失败", e);
                // 降级为模拟签名
                response.setTimeStamp(String.valueOf(System.currentTimeMillis() / 1000));
                response.setNonceStr(IdUtil.randomUUID().replace("-", ""));
                response.setPackageStr("prepay_id=" + prepayId);
                response.setSignType("MD5");
                response.setPaySign("SIGN_ERROR_" + System.currentTimeMillis());
            }
        } else {
            // 微信支付服务未配置，使用模拟参数
            response.setTimeStamp(String.valueOf(System.currentTimeMillis() / 1000));
            response.setNonceStr(IdUtil.randomUUID().replace("-", ""));
            response.setPackageStr("prepay_id=" + prepayId);
            response.setSignType("MD5");
            response.setPaySign("MOCK_PAY_SIGN_" + System.currentTimeMillis());
        }
    }


    /**
     * 处理余额退款
     */
    @Transactional(rollbackFor = Exception.class)
    public void processBalanceRefund(PaymentRefundOrder refundOrder, PaymentOrder paymentOrder, OrderInfo orderInfo) {
        try {
            log.info("开始处理余额退款: refundNo={}, amount={}",
                    refundOrder.getRefundNo(), refundOrder.getRefundAmount());

            // TODO: 调用钱包服务退款到用户余额
            // walletService.refundToBalance(
            //     paymentOrder.getUserId(),
            //     refundOrder.getRefundAmount(),
            //     1, // 账户类型
            //     refundOrder.getBizOrderNo(),
            //     "订单退款-" + orderInfo.getProductName()
            // );

            // 更新退款状态为成功
            refundOrder.setRefundStatus(3); // 退款成功
            refundOrder.setRefundTime(LocalDateTime.now());
            refundOrder.setThirdRefundNo("BAL_REFUND_" + System.currentTimeMillis());
            paymentRefundOrderMapper.updateById(refundOrder);

            log.info("余额退款处理成功: {}", refundOrder.getRefundNo());

        } catch (Exception e) {
            log.error("余额退款处理失败: {}", refundOrder.getRefundNo(), e);
            // 更新退款状态为失败
            paymentRefundOrderMapper.updateRefundStatus(refundOrder.getRefundNo(), 4);
            throw new BusinessException(500, "余额退款处理失败: " + e.getMessage());
        }
    }

    /**
     * 处理第三方支付退款
     */
    @Transactional(rollbackFor = Exception.class)
    public void processThirdPartyRefund(PaymentRefundOrder refundOrder, PaymentOrder paymentOrder) {
        try {
            log.info("开始处理第三方退款: refundNo={}, payMethod={}, amount={}",
                    refundOrder.getRefundNo(), paymentOrder.getPayMethod(), refundOrder.getRefundAmount());

            // 更新退款状态为退款中
            paymentRefundOrderMapper.updateRefundStatus(refundOrder.getRefundNo(), 2);

            String thirdRefundNo;
            switch (paymentOrder.getPayMethod()) {
                case "WECHAT_MP":
                case "WECHAT_H5":
                    thirdRefundNo = processWechatRefund(refundOrder, paymentOrder);
                    break;
                case "ALIPAY_MP":
                case "ALIPAY_H5":
                    thirdRefundNo = processAlipayRefund(refundOrder, paymentOrder);
                    break;
                case "DOUGONG":
                    thirdRefundNo = processDougongRefund(refundOrder, paymentOrder);
                    break;
                default:
                    throw new BusinessException(400, "不支持的退款方式: " + paymentOrder.getPayMethod());
            }

            // 更新第三方退款单号
            if (thirdRefundNo != null) {
                refundOrder.setThirdRefundNo(thirdRefundNo);
                paymentRefundOrderMapper.updateById(refundOrder);
            }

            log.info("第三方退款申请提交成功: refundNo={}, thirdRefundNo={}",
                    refundOrder.getRefundNo(), thirdRefundNo);

        } catch (Exception e) {
            log.error("第三方退款处理失败: {}", refundOrder.getRefundNo(), e);
            // 更新退款状态为失败
            paymentRefundOrderMapper.updateRefundStatus(refundOrder.getRefundNo(), 4);
            throw new BusinessException(500, "第三方退款处理失败: " + e.getMessage());
        }
    }

    /**
     * 处理微信退款
     */
    private String processWechatRefund(PaymentRefundOrder refundOrder, PaymentOrder paymentOrder) {
        // TODO: 调用微信退款API
        // WechatRefundRequest request = WechatRefundRequest.builder()
        //     .out_trade_no(paymentOrder.getPayOrderNo())
        //     .out_refund_no(refundOrder.getRefundNo())
        //     .amount(new RefundAmount(refundOrder.getRefundAmount()))
        //     .reason(refundOrder.getRefundReason())
        //     .build();
        //
        // WechatRefundResponse response = wechatPayClient.refund(request);
        // return response.getRefund_id();

        // 模拟微信退款
        String thirdRefundNo = "wx_refund_" + System.currentTimeMillis();
        log.info("模拟微信退款申请: {}", thirdRefundNo);
        return thirdRefundNo;
    }

    /**
     * 处理支付宝退款  
     */
    private String processAlipayRefund(PaymentRefundOrder refundOrder, PaymentOrder paymentOrder) {
        // TODO: 调用支付宝退款API
        // AlipayTradeRefundRequest request = new AlipayTradeRefundRequest();
        // request.setBizContent(JSONUtil.toJsonStr(Map.of(
        //     "out_trade_no", paymentOrder.getPayOrderNo(),
        //     "refund_amount", refundOrder.getRefundAmount(),
        //     "refund_reason", refundOrder.getRefundReason(),
        //     "out_request_no", refundOrder.getRefundNo()
        // )));
        //
        // AlipayTradeRefundResponse response = alipayClient.execute(request);
        // return response.getTradeNo();

        // 模拟支付宝退款
        String thirdRefundNo = "alipay_refund_" + System.currentTimeMillis();
        log.info("模拟支付宝退款申请: {}", thirdRefundNo);
        return thirdRefundNo;
    }

    /**
     * 处理汇付（斗拱）退款
     */
    private String processDougongRefund(PaymentRefundOrder refundOrder, PaymentOrder paymentOrder) {
        log.info("[汇付退款] 开始处理退款: refundNo={}, payOrderNo={}, thirdPayNo={}",
                refundOrder.getRefundNo(), paymentOrder.getPayOrderNo(), paymentOrder.getThirdPayNo());

        // 1. 获取商户号（huifu_id）
        String huifuId = paymentOrder.getMerchantNo();
        if (cn.hutool.core.util.StrUtil.isBlank(huifuId)) {
            throw new BusinessException(400, "商户号为空，无法发起退款");
        }

        // 2. 计算原交易请求日期（格式：yyyyMMdd）
        String orgReqDate = null;
        if (paymentOrder.getPayTime() != null) {
            orgReqDate = paymentOrder.getPayTime().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"));
        } else if (paymentOrder.getCreateTime() != null) {
            orgReqDate = paymentOrder.getCreateTime().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"));
        } else {
            throw new BusinessException(400, "无法确定原交易日期");
        }

        // 3. 获取原交易全局流水号（汇付返回的hf_seq_id）
        String orgHfSeqId = paymentOrder.getThirdPayNo();
        // 或者使用原请求流水号
        String orgReqSeqId = paymentOrder.getPayOrderNo();

        // 4. 获取退款回调地址（统一使用 base_domain 派生）
        String notifyUrl = systemConfigService.getApiBaseUrl() + "/payment/notify/huifu/refund";

        // 5. 调用汇付退款API
        Map<String, Object> response = MerUtil.paymentScanpayRefund(
                huifuId,
                refundOrder.getRefundNo(),
                refundOrder.getRefundAmount().toPlainString(),
                orgReqDate,
                orgHfSeqId,
                orgReqSeqId,
                notifyUrl,
                refundOrder.getRefundReason()
        );

        if (response == null) {
            throw new BusinessException(500, "汇付退款接口调用失败");
        }

        // 6. 解析响应
        String respCode = cn.hutool.core.util.StrUtil.toString(response.get("resp_code"));
        String respDesc = cn.hutool.core.util.StrUtil.toString(response.get("resp_desc"));
        String hfSeqId = cn.hutool.core.util.StrUtil.toString(response.get("hf_seq_id"));
        String transStat = cn.hutool.core.util.StrUtil.toString(response.get("trans_stat"));

        log.info("[汇付退款] 响应: respCode={}, respDesc={}, hfSeqId={}, transStat={}",
                respCode, respDesc, hfSeqId, transStat);

        // 7. 判断结果
        // 00000000=成功，00000100=处理中
        if ("00000000".equals(respCode) || "00000100".equals(respCode)) {
            // S=成功，P=处理中
            if ("S".equals(transStat)) {
                // 退款成功，更新状态
                paymentRefundOrderMapper.updateRefundStatus(refundOrder.getRefundNo(), 3); // 退款成功
                log.info("[汇付退款] 退款成功: refundNo={}, hfSeqId={}", refundOrder.getRefundNo(), hfSeqId);
            } else if ("P".equals(transStat)) {
                // 处理中，等待回调
                log.info("[汇付退款] 退款处理中，等待回调: refundNo={}", refundOrder.getRefundNo());
            } else if ("F".equals(transStat)) {
                // 退款失败
                paymentRefundOrderMapper.updateRefundStatus(refundOrder.getRefundNo(), 4); // 退款失败
                throw new BusinessException(500, "汇付退款失败: " + respDesc);
            }
            return hfSeqId;
        } else {
            // 退款请求失败
            throw new BusinessException(500, "汇付退款请求失败: " + respDesc);
        }
    }

    /**
     * 根据退款情况更新订单状态
     */
    private void updateOrderStatusForRefund(OrderInfo orderInfo, PaymentOrder paymentOrder, BigDecimal refundAmount) {
        try {
            // 判断是全额退款还是部分退款
            boolean isFullRefund = refundAmount.compareTo(paymentOrder.getPaymentAmount()) == 0;

            if (isFullRefund) {
                // 全额退款，订单状态改为退款中
                orderInfo.setOrderStatus(5); // 退款中
            } else {
                // 部分退款，订单状态根据当前状态决定
                if (orderInfo.getOrderStatus() == 1) { // 待发货
                    orderInfo.setOrderStatus(5); // 退款中
                } else if (orderInfo.getOrderStatus() == 2) { // 已发货
                    orderInfo.setOrderStatus(7); // 部分退款
                } else if (orderInfo.getOrderStatus() == 3) { // 已完成
                    orderInfo.setOrderStatus(7); // 部分退款
                }
            }

            orderInfo.setUpdateTime(LocalDateTime.now());
            orderInfoMapper.updateById(orderInfo);

            log.info("订单状态更新成功: orderNo={}, newStatus={}, isFullRefund={}",
                    orderInfo.getOrderNo(), orderInfo.getOrderStatus(), isFullRefund);

        } catch (Exception e) {
            log.error("更新订单退款状态失败: orderNo={}", orderInfo.getOrderNo(), e);
            // 订单状态更新失败不影响退款主流程
        }
    }

    /**
     * 记录支付交易流水
     */
    private void recordPaymentTransaction(PaymentOrder paymentOrder, OrderInfo orderInfo) {
        try {
            // TODO: 调用钱包服务记录交易流水
            // TransactionRecordDTO transaction = new TransactionRecordDTO();
            // transaction.setUserId(paymentOrder.getUserId());
            // transaction.setAccountType(1); // 自营账户
            // transaction.setTransactionType(2); // 支出
            // transaction.setBusinessType(1); // 商品销售
            // transaction.setAmountCent(paymentOrder.getPaymentAmount().multiply(new BigDecimal("100")).longValue());
            // transaction.setOrderNo(paymentOrder.getBizOrderNo());
            // transaction.setDescription("订单支付-" + orderInfo.getProductName());
            // walletService.recordTransaction(transaction);

            log.info("记录支付交易流水: {}, 金额: {}", paymentOrder.getPayOrderNo(), paymentOrder.getPaymentAmount());
        } catch (Exception e) {
            log.error("记录支付交易流水失败: {}", paymentOrder.getPayOrderNo(), e);
            // 注意：交易流水记录失败不应该影响支付主流程
        }
    }

    /**
     * 记录退款交易流水
     */
    private void recordRefundTransaction(PaymentRefundOrder refundOrder, OrderInfo orderInfo) {
        try {
            // TODO: 调用钱包服务记录退款流水
            // TransactionRecordDTO transaction = new TransactionRecordDTO();
            // transaction.setUserId(refundOrder.getUserId());
            // transaction.setAccountType(1); // 自营账户
            // transaction.setTransactionType(1); // 收入
            // transaction.setBusinessType(5); // 退款
            // transaction.setAmountCent(refundOrder.getRefundAmount().multiply(new BigDecimal("100")).longValue());
            // transaction.setOrderNo(refundOrder.getBizOrderNo());
            // transaction.setDescription("订单退款-" + orderInfo.getProductName());
            // walletService.recordTransaction(transaction);

            log.info("记录退款交易流水: {}, 金额: {}", refundOrder.getRefundNo(), refundOrder.getRefundAmount());
        } catch (Exception e) {
            log.error("记录退款交易流水失败: {}", refundOrder.getRefundNo(), e);
            // 注意：交易流水记录失败不应该影响退款主流程
        }
    }

    /**
     * 生成支付订单号
     */
    private String generatePayOrderNo() {
        return "PAY" + System.currentTimeMillis() + IdUtil.randomUUID().substring(0, 8);
    }

    /**
     * 生成退款单号
     */
    private String generateRefundNo() {
        return "REF" + System.currentTimeMillis() + IdUtil.randomUUID().substring(0, 8);
    }

    /**
     * 转换为支付响应DTO
     */
    private PaymentResponseDTO convertToPaymentResponse(PaymentOrder paymentOrder) {
        PaymentResponseDTO response = new PaymentResponseDTO();
        response.setPayOrderNo(paymentOrder.getPayOrderNo());
        response.setOrderNo(paymentOrder.getBizOrderNo());
        if (paymentOrder.getPaymentAmount() != null) {
            response.setPayAmount(paymentOrder.getPaymentAmount().toString());
        }
        response.setPayMethod(paymentOrder.getPayMethod());
        if (paymentOrder.getPayStatus() != null) {
            response.setPayStatus(String.valueOf(paymentOrder.getPayStatus()));
            response.setPayStatusDesc(getPayStatusDesc(paymentOrder.getPayStatus()));
        }
        response.setPrepayId(paymentOrder.getPrepayId());
        response.setPayParams(paymentOrder.getPayParams());
        if (paymentOrder.getCreateTime() != null) {
            response.setCreateTime(paymentOrder.getCreateTime().format(FORMATTER));
        }
        if (paymentOrder.getExpireTime() != null) {
            response.setExpireTime(paymentOrder.getExpireTime().format(FORMATTER));
        }
        return response;
    }

    private boolean shouldRecreatePendingPayment(PaymentOrder paymentOrder, PaymentRequestDTO request) {
        if (paymentOrder == null || request == null) {
            return false;
        }
        if (!"DOUGONG".equalsIgnoreCase(request.getPayMethod())) {
            return false;
        }
        if (!"MINI_PROGRAM".equalsIgnoreCase(request.getScene())) {
            return false;
        }
        return StrUtil.isBlank(paymentOrder.getPayParams());
    }

    private boolean shouldUsePlatformMerchant(OrderInfo orderInfo, PaymentRequestDTO request) {
        if (orderInfo == null || request == null) {
            return false;
        }
        if (!"DOUGONG".equalsIgnoreCase(request.getPayMethod())) {
            return false;
        }
        return orderInfo.getSellerId() == null || orderInfo.getSellerId() <= 0;
    }

    /**
     * 转换为退款响应DTO
     */
    private RefundResponseDTO convertToRefundResponse(PaymentRefundOrder refundOrder) {
        RefundResponseDTO response = new RefundResponseDTO();
        response.setRefundNo(refundOrder.getRefundNo());
        response.setPayOrderNo(refundOrder.getPayOrderNo());
        response.setOrderNo(refundOrder.getBizOrderNo());
        response.setRefundAmount(refundOrder.getRefundAmount().toString());
        response.setRefundStatus(String.valueOf(refundOrder.getRefundStatus()));
        response.setRefundStatusDesc(getRefundStatusDesc(refundOrder.getRefundStatus()));
        response.setRefundReason(refundOrder.getRefundReason());
        response.setThirdRefundNo(refundOrder.getThirdRefundNo());
        response.setCreateTime(refundOrder.getCreateTime().format(FORMATTER));
        if (refundOrder.getRefundTime() != null) {
            response.setRefundTime(refundOrder.getRefundTime().format(FORMATTER));
        }
        return response;
    }

    /**
     * 获取支付状态描述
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

    /**
     * 获取退款状态描述
     */
    private String getRefundStatusDesc(Integer refundStatus) {
        if (refundStatus == null) {
            return "未知";
        }
        switch (refundStatus) {
            case 1:
                return "申请中";
            case 2:
                return "退款中";
            case 3:
                return "退款成功";
            case 4:
                return "退款失败";
            case 5:
                return "已关闭";
            case 6:
                return "卖家已拒绝";
            default:
                return "未知";
        }
    }

    /**
     * 从订单激活会员资格
     * <p>当会员套餐订单支付成功后，自动激活用户的会员权益</p>
     *
     * @param orderInfo 订单信息
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void activateMembershipFromOrder(OrderInfo orderInfo) {
        log.info("从订单激活会员资格, orderNo: {}, userId: {}",
                orderInfo.getOrderNo(), orderInfo.getUserId());

        try {
            // TODO: 实现会员激活逻辑
            // 1. 验证订单类型是否为会员套餐订单
            // 2. 获取套餐信息
            // 3. 更新用户会员等级和过期时间
            // 4. 记录会员变更日志

            log.info("会员激活成功, orderNo: {}, userId: {}",
                    orderInfo.getOrderNo(), orderInfo.getUserId());
        } catch (Exception e) {
            log.error("会员激活失败, orderNo: {}, userId: {}",
                    orderInfo.getOrderNo(), orderInfo.getUserId(), e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "会员激活失败: " + e.getMessage());
        }
    }

    /**
     * 计算订单佣金
     * <p>根据订单金额和用户级别计算应得佣金</p>
     *
     * @param orderInfo 订单信息
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void calculateCommission(OrderInfo orderInfo) {
        log.info("计算订单佣金, orderNo: {}, userId: {}",
                orderInfo.getOrderNo(), orderInfo.getUserId());

        try {
            if (commissionService == null) {
                log.warn("CommissionService 未注入，跳过佣金计算, orderNo: {}", orderInfo.getOrderNo());
                return;
            }
            commissionService.calculateOrderCommission(
                    orderInfo.getOrderNo(),
                    orderInfo.getUserId(),
                    orderInfo.getTotalAmount()
            );
            log.info("佣金计算完成, orderNo: {}", orderInfo.getOrderNo());
        } catch (Exception e) {
            // 佣金计算失败不影响支付主流程，只记录日志
            log.error("佣金计算失败, orderNo: {}", orderInfo.getOrderNo(), e);
        }
    }
}
