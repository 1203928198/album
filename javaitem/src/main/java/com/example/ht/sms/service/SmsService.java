package com.example.ht.sms.service;

import java.util.Map;

/**
 * 短信服务接口
 * 
 * @author Sky
 * @since 2025-10-17
 */
public interface SmsService {

    /**
     * 发送验证码
     * 
     * @param phone 手机号
     * @param codeType 验证码类型：LOGIN, REGISTER, RESET_PWD
     * @return 是否发送成功
     */
    boolean sendVerifyCode(String phone, String codeType);

    /**
     * 验证验证码
     * 
     * @param phone 手机号
     * @param code 验证码
     * @param codeType 验证码类型
     * @return 是否验证通过
     */
    boolean verifyCode(String phone, String code, String codeType);

    /**
     * 发送订单通知短信
     * 
     * @param phone 手机号
     * @param orderNo 订单号
     * @param productName 商品名称
     * @return 是否发送成功
     */
    boolean sendOrderNotify(String phone, String orderNo, String productName);

    /**
     * 发送会员到期提醒
     * 
     * @param phone 手机号
     * @param expireDays 剩余天数
     * @return 是否发送成功
     */
    boolean sendVipExpireNotify(String phone, Integer expireDays);

    /**
     * 发送自定义短信（通用方法）
     * 
     * @param phone 手机号
     * @param templateId 模板ID
     * @param params 模板参数
     * @return 是否发送成功
     */
    boolean sendSms(String phone, String templateId, Map<String, String> params);

    /**
     * 检查发送频率限制
     * 
     * @param phone 手机号
     * @return 是否允许发送
     */
    boolean checkRateLimit(String phone, String codeType);
}

