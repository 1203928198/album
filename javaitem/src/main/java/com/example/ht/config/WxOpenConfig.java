package com.example.ht.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 微信开放平台配置（YAML 兜底配置）
 * <p>
 * 对应 application.yml 中 wx.open 段，作为 Redis 未命中时的默认值。
 * 运行时可通过管理后台 /admin/wx-open-config 接口读写 Redis 中的动态配置。
 * </p>
 *
 * @author ht
 * @since 2026-06-03
 */
@Data
@Component
@ConfigurationProperties(prefix = "wx.open")
public class WxOpenConfig {

    /**
     * 微信开放平台 appId（网站应用）
     */
    private String appId;

    /**
     * 微信开放平台 appSecret（网站应用）
     */
    private String appSecret;

    /**
     * 扫码登录回调地址
     */
    private String callbackUrl;

    /**
     * 签名密钥
     */
    private String signKey;

    /**
     * 允许的重定向域名列表（多域名支持）
     */
    private List<String> allowedRedirectHosts = new ArrayList<>();

    /**
     * 是否启用微信扫码登录
     */
    private Boolean enableScanLogin = true;

    /**
     * 登录 token 过期时间（秒），默认 7200（2小时）
     */
    private Integer tokenExpireSeconds = 7200;

    /**
     * 前端扫码登录入口地址（授权发起接口，如 https://example.com/api/wx/authorize）
     */
    private String authEntryUrl;

    /**
     * 前端扫码登录回调地址（微信回调接口，如 https://example.com/api/wx/callback）
     */
    private String authCallbackUrl;
}
