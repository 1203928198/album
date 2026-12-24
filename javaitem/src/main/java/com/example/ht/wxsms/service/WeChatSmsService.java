package com.example.ht.wxsms.service;

import java.util.Map;

/**
 * 微信公众平台短信服务接口
 * 完全独立于原有SmsService
 */
public interface WeChatSmsService {

    /**
     * 发送验证码短信
     * @param phone 手机号
     * @param codeType 验证码类型：LOGIN, REGISTER, RESET_PWD等
     * @return 发送是否成功
     */
    boolean sendVerifyCode(String phone, String codeType);

    /**
     * 验证验证码
     * @param phone 手机号
     * @param code 验证码
     * @param codeType 验证码类型
     * @return 验证是否成功
     */
    boolean verifyCode(String phone, String code, String codeType);

    /**
     * 发送通知短信（订单、系统通知等）
     * @param phone 手机号
     * @param templateParams 模板参数
     * @param templateType 模板类型
     * @return 发送是否成功
     */
    boolean sendNotification(String phone, Map<String, String> templateParams, String templateType);

    /**
     * 检查发送频率
     * @param phone 手机号
     * @return 是否可以发送
     */
    boolean checkRateLimit(String phone);
}