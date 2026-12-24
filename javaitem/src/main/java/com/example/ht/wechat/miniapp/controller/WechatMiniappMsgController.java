package com.example.ht.wechat.miniapp.controller;

import cn.hutool.crypto.SecureUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.payment.PaymentSuccessDispatcher;
import com.example.ht.config.WeChatMiniAppConfig;
import com.example.ht.entity.OrderInfo;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.payment.service.VirtualPaymentService;
import com.example.ht.wechat.miniapp.util.aes.WXBizMsgCrypt;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Base64;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/wechat/miniapp/msg")
public class WechatMiniappMsgController {
    private final WeChatMiniAppConfig weChatMiniAppConfig;
    private final ObjectMapper objectMapper;
    private final VirtualPaymentService virtualPaymentService;
    private final PaymentSuccessDispatcher paymentSuccessDispatcher;
    private final OrderInfoMapper orderInfoMapper;

    @GetMapping("/push")
    public String check(
            @RequestParam String signature,
            @RequestParam String timestamp,
            @RequestParam String nonce,
            @RequestParam String echostr
    ) {
        String msgToken = weChatMiniAppConfig.getMsgToken();
        // 1. 排序拼接
        String[] arr = {msgToken, timestamp, nonce};
        Arrays.sort(arr);
        String str = String.join("", arr);

        // 2. sha1 加密
        String sign = SecureUtil.sha1(str);

        // 3. 验证通过，返回 echostr
        if (sign.equals(signature)) {
            return echostr;
        }
        return "error";
    }

    /**
     * 【POST】接收微信消息（最简：只返回 success，不处理）
     */
    @PostMapping(path = "/push", consumes = "application/json")
    public String msg(@RequestBody String jsonBody,
                      @RequestParam String msg_signature,
                      @RequestParam String signature,
                      @RequestParam(name = "encrypt_type") String encryptType,
                      @RequestParam String openid,
                      @RequestParam String timestamp,
                      @RequestParam String nonce) {
        try {
            // 1. 解析 JSON，拿到 Encrypt
            JsonNode jsonNode = objectMapper.readTree(jsonBody);




            String encrypt = jsonNode.get("Encrypt").asText();

            // 2. 校验签名（安全模式：sha1(token,timestamp,nonce,Encrypt) 与 msg_signature 比对）
            String msgToken = weChatMiniAppConfig.getMsgToken();
            // 1. 排序拼接
            String[] arr = {msgToken, timestamp, nonce, encrypt};
            Arrays.sort(arr);
            String str = String.join("", arr);

            // 2. sha1 加密
            String sign = SecureUtil.sha1(str);
            if (!sign.equals(msg_signature)) {
                log.warn("虚拟支付消息推送签名校验失败");
                return "error";
            }

            String encodingAesKey = weChatMiniAppConfig.getMsgAesKey();
            String appid = weChatMiniAppConfig.getAppId();
            // 3. 解密（安全模式必须）
            WXBizMsgCrypt pc = new WXBizMsgCrypt(msgToken,  encodingAesKey, appid);
            String decryptedJson = pc.decryptJsonMsg(msg_signature, timestamp, nonce, encrypt);
            JsonNode decryptedJsonNode = objectMapper.readTree(decryptedJson);

            // 4. 处理事件
            JsonNode eventNode = decryptedJsonNode.get("Event");
            String event = eventNode == null ? "" : eventNode.asText();
            if ("xpay_goods_deliver_notify".equals(event)) {
                // 虚拟支付道具发货推送
                String orderNo = decryptedJsonNode.path("OutTradeNo").asText("");
                String openId = decryptedJsonNode.path("OpenId").asText("");

                if (orderNo.isEmpty() || openId.isEmpty()) {
                    log.warn("虚拟支付发货推送缺少订单号或 OpenId");
                    return "success";
                }

                LambdaQueryWrapper<OrderInfo> queryWrapper = new LambdaQueryWrapper<>();
                queryWrapper.eq(OrderInfo::getOrderNo, orderNo);
                OrderInfo orderInfo = orderInfoMapper.selectOne(queryWrapper);
                if (orderInfo == null) {
                    log.warn("虚拟支付发货推送订单不存在: orderNo={}", orderNo);
                    // 返回 error 交由微信稍后重推，避免订单落库延迟导致事件丢失
                    return "error";
                }

                // 幂等：业务订单已标记支付则不再重复分发开通动作
                if (Integer.valueOf(1).equals(orderInfo.getPayStatus())) {
                    log.info("虚拟支付发货推送重复事件，订单已支付跳过分发: orderNo={}", orderNo);
                    return "success";
                }

                // 同步订单支付状态
                PaymentOrder paymentOrder = virtualPaymentService.syncOrderPayStatus(orderNo, openId, orderInfo.getUserId());

                // 更新业务订单支付状态
                orderInfo.setPayStatus(1);
                orderInfoMapper.updateById(orderInfo);

                // 分发支付回调（开通权益/发货等）
                paymentSuccessDispatcher.dispatch(orderInfo, paymentOrder);

                // 通知发货
                virtualPaymentService.notifyProvideGoods(orderNo);
            }

            // 5. 微信要求：解密成功必须返回 success
            return "success";

        } catch (Exception e) {
            log.warn("虚拟支付发货推送处理异常", e);
            return "error";
        }
    }



}
