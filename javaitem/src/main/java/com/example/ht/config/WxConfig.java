package com.example.ht.config;

import com.example.ht.newdata.service.SystemConfigService;
import lombok.Data;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

/**
 * 微信配置类
 *
 * <p>取值优先级说明（与平台其它配置保持一致）：</p>
 * <p>小程序登录（{@code /user/auth/wxLogin} → jscode2session）使用的是 {@link #getAppid()} /
 * {@link #getAppSecret()}。这两个值原来只取 yml（{@code wx.appid} / {@code wx.app-secret}），
 * 导致在管理端「系统设置 → 小程序配置」里改 AppID/AppSecret 对登录无效；
 * 且一旦服务器上的 yml/环境变量里 secret 与 appid 不配对，微信会直接返回
 * {@code 40125 invalid appsecret}（在 code 校验之前），小程序就完全无法登录。</p>
 *
 * <p>现改为：<b>数据库（system_config）> yml/env</b>。数据库键沿用管理端「小程序配置」页面
 * 实际写入的两个键：{@code wechat_pay_config_appid}（AppID）与 {@code miniapp_app_secret}（AppSecret），
 * 因此管理端保存后立即对小程序登录生效，无需改服务器配置文件或重启。</p>
 *
 * @author ht
 * @since 2024-01-01
 */
@Data
@Component
@ConfigurationProperties(prefix = "wx")
public class WxConfig {

    /**
     * 数据库配置服务：用于优先读取管理端「小程序配置」保存的 AppID/AppSecret。
     * 使用 @Lazy 避免与配置类初始化顺序产生循环依赖。
     */
    @Lazy
    @Autowired(required = false)
    private SystemConfigService systemConfigService;

    /** 管理端「小程序配置」中的 AppID 键名 */
    private static final String KEY_MINIAPP_APPID = "wechat_pay_config_appid";
    /** 管理端「小程序配置」中的 AppSecret 键名 */
    private static final String KEY_MINIAPP_APPSECRET = "miniapp_app_secret";

    private String dbValue(String key) {
        if (systemConfigService == null || key == null) {
            return null;
        }
        try {
            String v = systemConfigService.getConfigValueByKey(key);
            if (v != null && !v.trim().isEmpty()) {
                return v.trim();
            }
        } catch (Exception ignore) {
            // 读库失败时静默回退到 yml/env，避免影响启动与登录链路
        }
        return null;
    }

    /**
     * 小程序 AppID：数据库优先（管理端可改），其次 yml/env。
     */
    public String getAppid() {
        String fromDb = dbValue(KEY_MINIAPP_APPID);
        return fromDb != null ? fromDb : appid;
    }

    /**
     * 小程序 AppSecret：数据库优先（管理端可改），其次 yml/env。
     */
    public String getAppSecret() {
        String fromDb = dbValue(KEY_MINIAPP_APPSECRET);
        return fromDb != null ? fromDb : appSecret;
    }
    
    /**
     * 微信小程序appid
     */
    private String appid;
    
    /**
     * 微信小程序appSecret
     */
    private String appSecret;

    /**
     * 微信APP应用appid
     */
    private String appAppid;

    /**
     * 微信APP应用appSecret
     */
    private String appAppSecret;

    /**
     * 微信服务号appid
     */
    private String serviceAppid;

    /**
     * 微信服务号appSecret
     */
    private String serviceAppSecret;

    /**
     * 微信网站应用appid
     */
    private String webAppid;

    /**
     * 微信网站应用appSecret
     */
    private String webAppSecret;

    /**
     * 微信登录接口地址
     */
    private String loginUrl;
}
