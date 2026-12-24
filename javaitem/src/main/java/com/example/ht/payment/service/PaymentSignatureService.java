package com.example.ht.payment.service;

import java.util.Map;

/**
 * 支付签名验证服务接口
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface PaymentSignatureService {

    /**
     * 验证微信支付回调签名
     * 
     * @param callbackData 回调数据
     * @param signature 签名
     * @param timestamp 时间戳
     * @param nonce 随机字符串
     * @param body 原始请求体
     * @return 验证结果
     */
    boolean verifyWechatSignature(Map<String, Object> callbackData, String signature, 
                                 String timestamp, String nonce, String body);

    /**
     * 验证支付宝回调签名
     * 
     * @param callbackData 回调数据
     * @param signature 签名
     * @return 验证结果
     */
    boolean verifyAlipaySignature(Map<String, Object> callbackData, String signature);

    /**
     * 通用签名验证
     * 
     * @param channel 支付渠道
     * @param callbackData 回调数据
     * @param signature 签名
     * @return 验证结果
     */
    boolean verifySignature(String channel, Map<String, Object> callbackData, String signature);

    /**
     * 生成签名（用于发起支付时）
     * 
     * @param channel 支付渠道
     * @param params 参数
     * @return 签名
     */
    String generateSignature(String channel, Map<String, Object> params);

    /**
     * 验证签名时间戳是否有效（防重放攻击）
     * 
     * @param timestamp 时间戳
     * @param toleranceSeconds 容忍时间差（秒）
     * @return 是否有效
     */
    boolean isTimestampValid(String timestamp, int toleranceSeconds);
}