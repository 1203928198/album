package com.example.ht.config;

import com.example.ht.newdata.service.SystemConfigService;
import lombok.Data;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 微信小程序配置
 */
@Data
@Component
@ConfigurationProperties(prefix = "wechat.miniapp", ignoreInvalidFields = true)
public class WeChatMiniAppConfig {

    @Autowired
    private SystemConfigService systemConfigService;

    // ---- 以下保持 yml 配置 ----

    /**
     * 小程序访问令牌刷新间隔（秒）
     */
    private Integer accessTokenRefreshSeconds = 7000;

    /**
     * 小程序码宽度
     */
    private Integer qrCodeWidth = 430;

    /**
     * 默认小程序页面路径
     */
    private String defaultPagePath = "pages/index/index";

    /**
     * 关注页面路径
     */
    private String followPagePath = "pages/index/index";

    /**
     * 是否使用透明背景
     */
    private Boolean isHyaline = true;

    /**
     * 小程序码类型：unlimited-无限制小程序码，acode-普通小程序码
     */
    private String qrCodeType = "unlimited";

    private String serverToken;
    private String encodingAesKey;

    // ---- 以下从数据库动态读取 ----

    public String getAppId() {
        return systemConfigService.getConfigValueByKey("wechat_pay_config_appid");
    }

    public String getAppSecret() {
        return systemConfigService.getConfigValueByKey("miniapp_app_secret");
    }

    public String getEnvVersion() {
        String val = systemConfigService.getConfigValueByKey("miniapp_env_version");
        return (val != null && !val.isEmpty()) ? val : "trial";
    }

    /**
     * 微信虚拟支付环境
     * @return
     */
    public String getVirtualPayEnv() {
        String value = systemConfigService.getConfigValueByKey("wechat_virtual_pay_env");
        if (value != null && !value.isEmpty()) {
            return value;
        }
        return "1"; // 未配置返回沙箱环境
    }

    /**
     * 微信虚拟支付offerId
     * @return
     */
    public String getVirtualPayOfferId() {
        return systemConfigService.getConfigValueByKey("wechat_virtual_pay_offer_id");
    }

    /**
     * 微信虚拟支付沙箱appKey
     * @return
     */
    public String getVirtualPaySandboxAppKey() {
        return systemConfigService.getConfigValueByKey("wechat_virtual_pay_sandbox_app_key");
    }

    /**
     * 微信虚拟支付正式环境appKey
     * @return
     */
    public String getVirtualPayProdAppKey() {
        String value = systemConfigService.getConfigValueByKey("wechat_virtual_pay_prod_app_key");
        return value;
    }

    /**
     * 消息推送token
     */
    public String getMsgToken() {
        String value = systemConfigService.getConfigValueByKey("wechat_miniapp_msg_token");
        return value;
    }

    /**
     * 消息推送密钥
     */
    public String getMsgAesKey() {
        String value = systemConfigService.getConfigValueByKey("wechat_miniapp_msg_aes_key");
        return value;
    }
}
