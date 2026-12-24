package com.example.ht.payment.service.impl;

import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.ErrorCode;
import com.example.ht.config.WeChatMiniAppConfig;
import com.example.ht.entity.OrderInfo;
import com.example.ht.exception.BusinessException;
import com.example.ht.payment.dto.VirtualPayQueryOrderResponseDTO;
import com.example.ht.payment.dto.VirtualPayResponseDto;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.payment.enums.PaymentStatus;
import com.example.ht.payment.enums.VirtualPayOrderStatus;
import com.example.ht.payment.mapper.PaymentOrderMapper;
import com.example.ht.payment.service.VirtualPaymentService;
import com.example.ht.user.service.WeChatService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class VirtualPaymentServiceImpl implements VirtualPaymentService {

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final PaymentOrderMapper paymentOrderMapper;
    private final WeChatMiniAppConfig weChatMiniAppConfig;
    private final WeChatService weChatService;

    /**
     * 支付签名
     *
     * @param uri      wx.requestVirtualPayment固定填 requestVirtualPayment
     * @param signData 前端wx API的signData字段或后端http POST的数据包体
     * @param appKey   虚拟支付 -> 基本配置 -> 基础配置中的沙箱AppKey和现网AppKey。注意：记得根据env值选择不同AppKey，env = 0对应现网AppKey，env = 1对应沙箱AppKey
     * @return
     */
    public String calcPaySign(String uri, String signData, String appKey) throws Exception {
        String needSignMsg = uri + "&" + signData;
        String paySign = hmacSha256Hex(needSignMsg, appKey);
        return paySign;
    }

    /**
     * 用户态签名
     *
     * @param signData 前端wx API的signData字段或后端http POST的数据包体
     * @param session  当前用户有效的session_key，参考auth.code2Session接口
     * @return
     */
    public String calcSignature(String signData, String session) throws Exception {
        String sign = hmacSha256Hex(signData, session);
        return sign;
    }

    /**
     * 查询订单
     *
     * @param orderNo
     * @param openId
     * @param env     环境，0对应现网，1对应沙箱
     * @param appKey  虚拟支付 -> 基本配置 -> 基础配置中的沙箱AppKey和现网AppKey。注意：记得根据env值选择不同AppKey，env = 0对应现网AppKey，env = 1对应沙箱AppKey
     * @return
     */
    public VirtualPayQueryOrderResponseDTO queryOrder(String orderNo, String openId, Integer env, String appKey) throws Exception {
        String accessToken = weChatService.getAccessToken();
        Map<String, String> params = new HashMap<>();
        params.put("openid", openId);
        params.put("env", env.toString());
        params.put("order_id", orderNo);
        String signStr = JSONUtil.toJsonStr(params);
        String paySign = calcPaySign("/xpay/query_order", signStr, appKey);
        String url = String.format("https://api.weixin.qq.com/xpay/query_order?access_token=%s&pay_sig=%s", accessToken, paySign);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, String>> request = new HttpEntity<>(params, headers);

        ResponseEntity<String> response = restTemplate.postForEntity(url, request, String.class);

        if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
            JsonNode node = objectMapper.readTree(response.getBody());
            if (node.get("errcode").asInt() == 0) {
                JsonNode order = node.get("order");
                ObjectMapper mapper = new ObjectMapper();
                mapper.setPropertyNamingStrategy(PropertyNamingStrategy.SNAKE_CASE);
                VirtualPayQueryOrderResponseDTO dto = mapper.treeToValue(order, VirtualPayQueryOrderResponseDTO.class);
                return dto;
            } else {
                throw new Exception(response.getBody());
            }
        }
        throw new Exception(response.getBody());
    }

    static String hmacSha256Hex(String data, String key) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] bytes = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b & 0xff));
        }
        return sb.toString();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaymentOrder syncOrderPayStatus(String orderNo, String openId, Long userId) throws Exception {
        String env = weChatMiniAppConfig.getVirtualPayEnv();
        String appKey = "";
        if ("0".equals(env)) {
            appKey = weChatMiniAppConfig.getVirtualPayProdAppKey();
        } else {
            appKey = weChatMiniAppConfig.getVirtualPaySandboxAppKey();
        }
        VirtualPayQueryOrderResponseDTO res = queryOrder(orderNo, openId, Integer.parseInt(env), appKey);

        LambdaQueryWrapper<PaymentOrder> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(PaymentOrder::getBizOrderNo, orderNo);
        PaymentOrder paymentOrder = paymentOrderMapper.selectOne(queryWrapper);
        if (paymentOrder == null) {
            paymentOrder = new PaymentOrder();
            paymentOrder.setBizOrderNo(orderNo);
            paymentOrder.setUserId(userId);
            paymentOrder.setPayMethod("WECHAT_VIRTUAL_PAY");
            paymentOrder.setPayType("WECHAT");
            paymentOrder.setPayScene("MINI_PROGRAM");
            // 格式化时间戳为LocalDateTime（0/缺失 → 留给列默认值，避免写进 1970）
            paymentOrder.setCreateTime(toDateTime(res.getCreateTime()));
            paymentOrder.setUpdateTime(toDateTime(res.getUpdateTime()));
            VirtualPayOrderStatus virtualStatus = VirtualPayOrderStatus.fromCode(res.getStatus());
            if (virtualStatus == null) {
                log.warn("微信查单返回未知订单状态，按待支付落库: orderNo={}, status={}", orderNo, res.getStatus());
                paymentOrder.setPayStatus(PaymentStatus.PENDING.getCode());
            } else {
                paymentOrder.setPayStatus(convertStatus(virtualStatus).getCode());
            }
            paymentOrder.setPayOrderNo(res.getWxOrderId());

            paymentOrder.setPaymentAmount(convertAmount(res.getOrderFee()));

            paymentOrder.setActualAmount(convertAmount(res.getPaidFee()));
            paymentOrder.setCurrency("CNY");
            paymentOrder.setChannelTradeNo(res.getChannelOrderId());
            paymentOrder.setPartyOrderId(res.getWxpayOrderId());
            paymentOrderMapper.insert(paymentOrder);
            return paymentOrder;
        }
        // 格式化时间戳为LocalDateTime（微信可能返回 0 或缺失：绝不能写进 1970 或 NPE）
        LocalDateTime wxUpdateTime = toDateTime(res.getUpdateTime());
        if (wxUpdateTime != null) {
            paymentOrder.setUpdateTime(wxUpdateTime);
        }
        paymentOrder.setPayOrderNo(res.getWxOrderId());
        LocalDateTime wxPaidTime = toDateTime(res.getPaidTime());
        if (wxPaidTime != null) {
            paymentOrder.setPayTime(wxPaidTime);
        }
        paymentOrder.setActualAmount(convertAmount(res.getPaidFee()));
        paymentOrder.setCurrency("CNY");
        paymentOrder.setChannelTradeNo(res.getChannelOrderId());
        paymentOrder.setPartyOrderId(res.getWxpayOrderId());

        VirtualPayOrderStatus virtualStatus = VirtualPayOrderStatus.fromCode(res.getStatus());
        PaymentStatus status = virtualStatus == null ? null : convertStatus(virtualStatus);
        if (status == null) {
            // 未知状态：保留本地支付状态，不误判成 FAILED
            log.warn("微信查单返回未知订单状态，保留本地支付状态: orderNo={}, status={}", orderNo, res.getStatus());
        } else if (paymentOrder.getPayStatus() == null || status.getCode() != paymentOrder.getPayStatus()) {
            paymentOrder.setPayStatus(status.getCode());
            if (wxUpdateTime != null) {
                paymentOrder.setUpdateTime(wxUpdateTime);
            }
        }
        Integer settState = res.getSettState();
        if (settState != null && settState == 2 && res.getPlatformFeeFen() != null && res.getCpsFeeFen() != null) {
            paymentOrder.setFeeAmount(convertAmount(res.getPlatformFeeFen() + res.getCpsFeeFen()));
        }
        paymentOrder.setLastCallbackTime(LocalDateTime.now(ZoneId.systemDefault()));
        paymentOrderMapper.updateById(paymentOrder);
        return paymentOrder;
    }

    /**
     * 毫秒时间戳 → LocalDateTime。null 或 &lt;=0 一律返回 null
     * （微信查单在部分状态下不回填 paidTime/updateTime，直接 ofEpochMilli 会 NPE 或写进 1970）。
     */
    private LocalDateTime toDateTime(Long epochMillis) {
        if (epochMillis == null || epochMillis <= 0) {
            return null;
        }
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneId.systemDefault());
    }

    /**
     * 转换分为元
     *
     * @param amount
     * @return
     */
    private BigDecimal convertAmount(Long amount) {
        if (amount == null) {
            return BigDecimal.ZERO;
        }
        return new BigDecimal(amount).divide(BigDecimal.valueOf(100));
    }

    /**
     * 虬换虚拟支付订单状态为支付订单状态
     *
     * @param orderStatus
     * @return
     */
    private PaymentStatus convertStatus(VirtualPayOrderStatus orderStatus) {
        switch (orderStatus) {
            case INIT:
                return PaymentStatus.PENDING;
            case CREATED:
                return PaymentStatus.PROCESSING;
            case PAID:
                return PaymentStatus.SUCCESS;
            case DELIVERING:
                return PaymentStatus.SUCCESS;
            case DELIVERED:
                return PaymentStatus.SUCCESS;
            case REFUNDED:
                return PaymentStatus.REFUNDED;
            case CLOSED:
                return PaymentStatus.CLOSED;
            case REFUND_FAILED:
                return PaymentStatus.REFUND_FAILED;
            case USER_REFUNDED:
                return PaymentStatus.REFUNDED;
            case RECYCLED_AD:
                return PaymentStatus.REFUNDED;
            case RECYCLED_AD_FAILED:
                return PaymentStatus.REFUNDED;
            default:
                return PaymentStatus.FAILED;
        }
    }


    @Override
    public void notifyProvideGoods(String orderNo) throws Exception {
        String accessToken = weChatService.getAccessToken();
        String env = weChatMiniAppConfig.getVirtualPayEnv();
        String appKey;
        if ("0".equals(env)) {
            appKey = weChatMiniAppConfig.getVirtualPayProdAppKey();
        } else {
            appKey = weChatMiniAppConfig.getVirtualPaySandboxAppKey();
        }

        JSONObject jsonObject = new JSONObject();
        jsonObject.put("order_id", orderNo);
        jsonObject.put("env", Integer.parseInt(env));
        String signStr = jsonObject.toString();

        String paySign = calcPaySign("/xpay/notify_provide_goods", signStr, appKey);

        String url = String.format("https://api.weixin.qq.com/xpay/notify_provide_goods?access_token=%s&pay_sig=%s", accessToken, paySign);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<JSONObject> request = new HttpEntity<>(jsonObject, headers);

        ResponseEntity<String> response = restTemplate.postForEntity(url, request, String.class);

        if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
            JsonNode node = objectMapper.readTree(response.getBody());
            if (node.get("errcode").asInt() != 0) {
                throw new Exception(response.getBody());
            }
            return;
        }
        throw new Exception(response.getBody());
    }

    @Override
    public VirtualPayResponseDto createPayResponse(String orderNo,
                                                   BigDecimal originalPrice,
                                                   BigDecimal discountPrice,
                                                   Integer quantity,
                                                   String mpProductId,
                                                   String wxCode,
                                                   String orderType) throws Exception {
        // 转换售价为分
        Integer goodsOriginalPrice = (int)(originalPrice.floatValue() * 100);
        Integer goodsDiscountPrice = (int)(discountPrice.floatValue() * 100);
        String env = weChatMiniAppConfig.getVirtualPayEnv();
        String offerId = weChatMiniAppConfig.getVirtualPayOfferId();
        JSONObject signData = new JSONObject();
        signData.set("offerId", offerId);
        signData.set("buyQuantity", quantity);
        signData.set("env", Integer.valueOf(env));
        signData.set("currencyType", "CNY");
        signData.set("productId", mpProductId);
        signData.set("goodsPrice", goodsOriginalPrice);
        signData.set("activitySellingPrice", goodsDiscountPrice);
        signData.set("outTradeNo", orderNo);
        signData.set("attach", orderType);

        // 获取sessionKey
        String sessionKey = null;
        String openid = null;
        if (StringUtils.hasText(wxCode)) {
            try {
                java.util.Map<String, Object> wxResult = weChatService.getOpenIdByCode(wxCode);
                if (wxResult != null && wxResult.containsKey("session_key")) {
                    sessionKey = (String) wxResult.get("session_key");
                    openid = (String) wxResult.get("openid");
                }
            } catch (Exception e) {
                log.warn("通过wx code获取实时session_key失败, {}", e.getMessage());
            }
        }

        if (!StringUtils.hasText(sessionKey)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "session_key不能为空");
        }

        String appKey = "";
        if ("0".equals(env)) {
            appKey = weChatMiniAppConfig.getVirtualPayProdAppKey();
        } else {
            appKey = weChatMiniAppConfig.getVirtualPaySandboxAppKey();
        }
        String signStr = signData.toString();
        String paySign = calcPaySign("requestVirtualPayment", signStr, appKey);
        String signature = calcSignature(signStr, sessionKey);


        VirtualPayResponseDto dto = new VirtualPayResponseDto();
        dto.setOrderNo(orderNo);
        // 权益道具直购1个
        dto.setBuyQuantity(quantity);
        dto.setPayStatus("1"); // 未支付
        dto.setOfferId(offerId);
        dto.setEnv(env);
        dto.setGoodsPrice(goodsOriginalPrice);
        dto.setActivitySellingPrice(goodsDiscountPrice);
        dto.setAttach(orderType);
        dto.setProductId(mpProductId);
        dto.setOpenId(openid);
        dto.setSignData(signStr);

        dto.setPaySign(paySign);
        dto.setSignature(signature);

        return dto;
    }
}