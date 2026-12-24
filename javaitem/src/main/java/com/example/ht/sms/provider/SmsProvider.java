package com.example.ht.sms.provider;

import java.util.Map;

/**
 * 短信服务提供商接口
 * 
 * @author Sky
 * @since 2025-10-17
 */
public interface SmsProvider {

    /**
     * 发送短信
     * 
     * @param phone 手机号
     * @param templateId 模板ID
     * @param params 模板参数
     * @return 是否发送成功
     */
    boolean send(String phone, String templateId, Map<String, String> params);

    /**
     * 获取服务商名称
     */
    String getProviderName();
}

