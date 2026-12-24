package com.example.ht.payment.service;

import com.example.ht.payment.entity.PaymentChannelConfig;

/**
 * 支付渠道配置服务接口
 * 提供 DOUGONG 渠道（汇付）配置的读取方法
 *
 * @author Claude
 * @since 2026-01-31
 */
public interface PaymentChannelConfigService {

    /**
     * 获取 DOUGONG 渠道配置
     * @return PaymentChannelConfig 配置对象
     */
    PaymentChannelConfig getDougongConfig();

    /**
     * 获取商户号（对应 mer.sysId）
     * @return 商户号
     */
    String getMerchantNo();

    /**
     * 获取私钥
     * @return RSA私钥
     */
    String getPrivateKey();

    /**
     * 获取公钥
     * @return RSA公钥
     */
    String getPublicKey();

    /**
     * 获取回调基础地址
     * @return 回调基础URL
     */
    String getNotifyUrl();

    /**
     * 获取完整回调地址（notify_url + path）
     * @param path 回调路径，如 "/payment/notify/huifu"
     * @return 完整回调地址
     */
    String getNotifyUrl(String path);

    /**
     * 获取支持的支付方式
     * @return 支付方式字符串，逗号分隔，如 "wechat,alipay"
     */
    String getSupportedPayments();

    /**
     * 刷新配置缓存
     */
    void refreshCache();
}
