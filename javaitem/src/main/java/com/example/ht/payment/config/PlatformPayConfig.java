package com.example.ht.payment.config;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 平台支付配置数据类
 * 用于存储从system_config表（group=5）加载的平台支付配置
 *
 * @author BlackJack
 * @date 2026-01-14
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlatformPayConfig {
    
    /**
     * 微信商户号
     */
    private String mchId;
    
    /**
     * 微信AppID
     */
    private String appId;
    
    /**
     * API密钥
     */
    private String apiKey;
    
    /**
     * 接口模式：0-普通模式，1-沙箱模式
     */
    private Integer interfaceMode;
    
    /**
     * 支付回调地址
     */
    private String notifyUrl;
}
