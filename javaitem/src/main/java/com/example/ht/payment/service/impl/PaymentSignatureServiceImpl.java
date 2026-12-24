package com.example.ht.payment.service.impl;

import com.example.ht.payment.entity.PaymentChannelConfig;
import com.example.ht.payment.mapper.PaymentChannelConfigMapper;
import com.example.ht.payment.service.PaymentSignatureService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 支付签名验证服务实现类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentSignatureServiceImpl implements PaymentSignatureService {

    private final PaymentChannelConfigMapper channelConfigMapper;
    private final Environment environment;

    @Override
    public boolean verifyWechatSignature(Map<String, Object> callbackData, String signature, 
                                       String timestamp, String nonce, String body) {
        try {
            PaymentChannelConfig config = channelConfigMapper.selectByChannelCode("WECHAT_MP");
            if (config == null) {
                log.warn("微信支付渠道配置不存在");
                return false;
            }

            // 验证时间戳
            if (!isTimestampValid(timestamp, 300)) { // 5分钟容忍度
                log.warn("微信支付回调时间戳无效: {}", timestamp);
                return false;
            }

            // 构建待签名字符串
            String message = timestamp + "\n" + nonce + "\n" + body + "\n";

            // 微信V3使用平台证书公钥进行 SHA256withRSA 验签
            log.info("微信支付签名验证 - message: {}, signature: {}", message, signature);
            String publicKeyPem = resolvePublicKey("WECHAT_MP", config);
            return verifyRSASignature(message, signature, publicKeyPem);
            
        } catch (Exception e) {
            log.error("微信支付签名验证失败", e);
            return false;
        }
    }

    @Override
    public boolean verifyAlipaySignature(Map<String, Object> callbackData, String signature) {
        try {
            PaymentChannelConfig config = channelConfigMapper.selectByChannelCode("ALIPAY_MP");
            if (config == null) {
                log.warn("支付宝支付渠道配置不存在");
                return false;
            }

            // 构建待签名字符串（支付宝格式）
            String signString = buildAlipaySignString(callbackData);

            // 支付宝 RSA2 验签（SHA256withRSA）
            log.info("支付宝签名验证 - signString: {}, signature: {}", signString, signature);
            String publicKeyPem = resolvePublicKey("ALIPAY_MP", config);
            return verifyRSASignature(signString, signature, publicKeyPem);
            
        } catch (Exception e) {
            log.error("支付宝签名验证失败", e);
            return false;
        }
    }

    @Override
    public boolean verifySignature(String channel, Map<String, Object> callbackData, String signature) {
        if (!StringUtils.hasText(signature)) {
            log.warn("签名为空，验证失败");
            return false;
        }

        try {
            switch (channel.toUpperCase()) {
                case "WECHAT":
                case "WECHAT_MP":
                    String timestamp = (String) callbackData.get("timestamp");
                    String nonce = (String) callbackData.get("nonce");
                    String body = (String) callbackData.get("_raw_body");
                    return verifyWechatSignature(callbackData, signature, timestamp, nonce, body);
                    
                case "ALIPAY":
                case "ALIPAY_MP":
                    return verifyAlipaySignature(callbackData, signature);
                    
                case "BALANCE":
                    // 余额支付不需要验签
                    // 上述规则只适用于服务端内部扣款，外部回调必须拒绝余额渠道。
                    return false;
                    
                default:
                    log.warn("未知的支付渠道: {}", channel);
                    return false;
            }
        } catch (Exception e) {
            log.error("签名验证异常，渠道: {}", channel, e);
            return false;
        }
    }

    @Override
    public String generateSignature(String channel, Map<String, Object> params) {
        try {
            PaymentChannelConfig config = channelConfigMapper.selectByChannelCode(channel);
            if (config == null) {
                throw new RuntimeException("支付渠道配置不存在: " + channel);
            }

            switch (channel.toUpperCase()) {
                case "WECHAT":
                case "WECHAT_MP":
                    return generateWechatSignature(params, config);

                case "ALIPAY":
                case "ALIPAY_MP":
                    return generateAlipaySignature(params, config);

                default:
                    throw new RuntimeException("不支持的支付渠道: " + channel);
            }
        } catch (Exception e) {
            log.error("生成签名失败，渠道: {}", channel, e);
            throw new RuntimeException("生成签名失败: " + e.getMessage());
        }
    }

    @Override
    public boolean isTimestampValid(String timestamp, int toleranceSeconds) {
        try {
            long callbackTime = Long.parseLong(timestamp);
            long currentTime = Instant.now().getEpochSecond();
            long timeDiff = Math.abs(currentTime - callbackTime);
            
            return timeDiff <= toleranceSeconds;
        } catch (NumberFormatException e) {
            log.warn("时间戳格式错误: {}", timestamp);
            return false;
        }
    }

    // ================== 私有方法 ==================

    /**
     * 构建支付宝签名字符串
     */
    private String buildAlipaySignString(Map<String, Object> params) {
        // 排除sign和sign_type参数
        return params.entrySet().stream()
                .filter(entry -> !"sign".equals(entry.getKey()) && !"sign_type".equals(entry.getKey()))
                .filter(entry -> entry.getValue() != null && !entry.getValue().toString().isEmpty())
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .collect(Collectors.joining("&"));
    }

    /**
     * 生成微信签名
     */
    private String generateWechatSignature(Map<String, Object> params, PaymentChannelConfig config)
            throws NoSuchAlgorithmException, InvalidKeyException {
        // 微信支付V3使用RSA签名
        String message = buildWechatSignString(params);
        String privateKeyPem = resolvePrivateKey("WECHAT_MP", config);
        return signWithRSA(message, privateKeyPem);
    }

    /**
     * 生成支付宝签名
     */
    private String generateAlipaySignature(Map<String, Object> params, PaymentChannelConfig config)
            throws NoSuchAlgorithmException, InvalidKeyException {
        String signString = buildAlipaySignString(params);
        String privateKeyPem = resolvePrivateKey("ALIPAY_MP", config);
        return signWithRSA(signString, privateKeyPem);
    }

    /**
     * 构建微信签名字符串
     */
    private String buildWechatSignString(Map<String, Object> params) {
        // 微信支付V3的签名规则
        String timestamp = String.valueOf(params.get("timestamp"));
        String nonce = String.valueOf(params.get("nonce"));
        String body = String.valueOf(params.get("body"));
        
        return "POST\n/v3/pay/transactions/jsapi\n" + timestamp + "\n" + nonce + "\n" + body + "\n";
    }

    /**
     * RSA签名
     */
    private String signWithRSA(String message, String privateKeyPem) {
        try {
            if (!StringUtils.hasText(privateKeyPem)) {
                throw new RuntimeException("私钥未配置");
            }
            PrivateKey privateKey = loadPrivateKey(privateKeyPem);
            Signature signature = Signature.getInstance("SHA256withRSA");
            signature.initSign(privateKey);
            signature.update(message.getBytes(StandardCharsets.UTF_8));
            byte[] sig = signature.sign();
            return Base64.getEncoder().encodeToString(sig);
        } catch (Exception e) {
            log.error("RSA签名失败", e);
            throw new RuntimeException("RSA签名失败: " + e.getMessage());
        }
    }

    /**
     * RSA验签
     */
    private boolean verifyRSASignature(String message, String signatureBase64, String publicKeyPem) {
        try {
            if (!StringUtils.hasText(publicKeyPem)) {
                log.warn("公钥未配置");
                return false;
            }
            PublicKey publicKey = loadPublicKey(publicKeyPem);
            Signature sig = Signature.getInstance("SHA256withRSA");
            sig.initVerify(publicKey);
            sig.update(message.getBytes(StandardCharsets.UTF_8));
            byte[] signBytes = Base64.getDecoder().decode(signatureBase64);
            return sig.verify(signBytes);
        } catch (Exception e) {
            log.error("RSA验签失败", e);
            return false;
        }
    }

    /**
     * HMAC-SHA256签名（临时实现）
     */

    private PrivateKey loadPrivateKey(String pem) throws Exception {
        String normalized = pem.replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\r", "")
                .replaceAll("\n", "")
                .trim();
        byte[] keyBytes = Base64.getDecoder().decode(normalized);
        PKCS8EncodedKeySpec spec = new PKCS8EncodedKeySpec(keyBytes);
        KeyFactory kf = KeyFactory.getInstance("RSA");
        return kf.generatePrivate(spec);
    }

    private PublicKey loadPublicKey(String pem) throws Exception {
        String normalized = pem.replace("-----BEGIN PUBLIC KEY-----", "")
                .replace("-----END PUBLIC KEY-----", "")
                .replaceAll("\r", "")
                .replaceAll("\n", "")
                .trim();
        byte[] keyBytes = Base64.getDecoder().decode(normalized);
        X509EncodedKeySpec spec = new X509EncodedKeySpec(keyBytes);
        KeyFactory kf = KeyFactory.getInstance("RSA");
        return kf.generatePublic(spec);
    }

    private String resolvePublicKey(String channel, PaymentChannelConfig config) {
        if (StringUtils.hasText(config.getPublicKey())) return config.getPublicKey();
        String key = "payment.keys." + channel.toLowerCase() + ".public";
        String pem = environment.getProperty(key);
        if (!StringUtils.hasText(pem)) pem = System.getenv("PAYMENT_PUBLIC_KEY_" + channel.toUpperCase());
        return pem;
    }

    private String resolvePrivateKey(String channel, PaymentChannelConfig config) {
        if (StringUtils.hasText(config.getPrivateKey())) return config.getPrivateKey();
        String key = "payment.keys." + channel.toLowerCase() + ".private";
        String pem = environment.getProperty(key);
        if (!StringUtils.hasText(pem)) pem = System.getenv("PAYMENT_PRIVATE_KEY_" + channel.toUpperCase());
        return pem;
    }
}
