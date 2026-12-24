package com.example.ht.config;

import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.payment.config.PlatformPaymentConfigCache;
import com.example.ht.payment.config.PlatformPayConfig;
import com.github.binarywang.wxpay.config.WxPayConfig;
import com.github.binarywang.wxpay.service.WxPayService;
import com.github.binarywang.wxpay.service.impl.WxPayServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Slf4j
@Configuration
@ConditionalOnClass(WxPayService.class)
@RequiredArgsConstructor
public class WxPayConfiguration {

    private final PlatformPaymentConfigCache paymentConfigCache;
    private final SystemConfigService systemConfigService;

    private WxPayService wxPayServiceInstance;

    @Bean
    @ConditionalOnMissingBean
    public WxPayService wxService() {
        WxPayService wxPayService = new WxPayServiceImpl();
        this.wxPayServiceInstance = wxPayService;
        applyConfig(wxPayService);
        return wxPayService;
    }

    /**
     * 刷新微信支付配置，从缓存和数据库重新读取后设置到 WxPayService
     */
    public void refreshWxPayConfig() {
        if (wxPayServiceInstance == null) {
            log.warn("WxPayService 未初始化，跳过刷新");
            return;
        }
        applyConfig(wxPayServiceInstance);
        log.info("WxPayService配置刷新完成");
    }

    private void applyConfig(WxPayService wxPayService) {
        PlatformPayConfig config = paymentConfigCache.getConfig();

        WxPayConfig payConfig = new WxPayConfig();
        payConfig.setAppId(config.getAppId());
        payConfig.setMchId(config.getMchId());
        payConfig.setMchKey(config.getApiKey());
        payConfig.setNotifyUrl(config.getNotifyUrl());

        // V3 配置从数据库读取
        payConfig.setApiV3Key(StringUtils.trimToNull(
                systemConfigService.getConfigValueByKey("wechat_pay_config_apiv3_key")));
        payConfig.setCertSerialNo(StringUtils.trimToNull(
                systemConfigService.getConfigValueByKey("wechat_pay_config_cert_serial_no")));

        String privateKey = systemConfigService.getConfigValueByKey("wechat_pay_config_private_key");
        if (StringUtils.isNotBlank(privateKey)) {
            payConfig.setPrivateKeyPath(StringUtils.trimToNull(privateKey));
        }

        payConfig.setUseSandboxEnv(false);

        wxPayService.setConfig(payConfig);
        log.info("WxPayService配置已应用, appId={}, mchId={}", config.getAppId(), config.getMchId());
    }
}
