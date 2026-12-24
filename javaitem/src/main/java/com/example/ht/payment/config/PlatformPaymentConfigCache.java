package com.example.ht.payment.config;

import com.example.ht.newdata.entity.SystemConfig;
import com.example.ht.newdata.service.SystemConfigService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.annotation.PostConstruct;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 平台支付配置缓存组件
 * 启动时从system_config表（group=5）加载配置，支持手动刷新
 *
 * @author BlackJack
 * @date 2026-01-14
 */
@Slf4j
@Component
public class PlatformPaymentConfigCache {

    private final SystemConfigService systemConfigService;

    /**
     * 配置缓存，使用volatile保证可见性
     */
    private volatile PlatformPayConfig cachedConfig;

    /**
     * 配置分组：支付配置
     */
    private static final int CONFIG_GROUP_PAYMENT = 5;

    // 配置键常量
    public static final String KEY_MCH_ID = "wechat_pay_config_code";
    public static final String KEY_APP_ID = "wechat_pay_config_appid";
    public static final String KEY_API_KEY = "wechat_pay_config_api_key";
    public static final String KEY_INTERFACE_MODE = "wechat_pay_config_interface_mode";

    /**
     * 微信支付固定回调路径
     */
    private static final String WECHAT_NOTIFY_PATH = "/api/platform-pay/notify/wechat";

    @Autowired
    public PlatformPaymentConfigCache(SystemConfigService systemConfigService) {
        this.systemConfigService = systemConfigService;
    }

    
    /**
     * 启动时加载配置
     *
     * @author BlackJack
     * @date 2026-01-14
     */
    @PostConstruct
    public void init() {
        refreshConfig();
    }
    
    /**
     * 刷新配置缓存
     * 使用synchronized保证线程安全
     *
     * @author BlackJack
     * @date 2026-01-14
     */
    public synchronized void refreshConfig() {
        try {
            List<SystemConfig> configs = systemConfigService.getConfigsByGroup(CONFIG_GROUP_PAYMENT);
            Map<String, String> configMap = configs.stream()
                .collect(Collectors.toMap(
                    SystemConfig::getConfigKey,
                    SystemConfig::getConfigValue,
                    (existing, replacement) -> existing // 处理重复键
                ));

            String baseDomain = systemConfigService.getBaseDomain();
            if (!StringUtils.hasText(baseDomain)) {
                throw new IllegalStateException("系统基础域名 base_domain 未配置，无法生成微信支付回调地址");
            }
            String notifyUrl = baseDomain + WECHAT_NOTIFY_PATH;

            PlatformPayConfig config = PlatformPayConfig.builder()
                .mchId(configMap.get(KEY_MCH_ID))
                .appId(configMap.get(KEY_APP_ID))
                .apiKey(configMap.get(KEY_API_KEY))
                .interfaceMode(parseIntOrDefault(configMap.get(KEY_INTERFACE_MODE), 0))
                .notifyUrl(notifyUrl)
                .build();

            this.cachedConfig = config;
            log.info("平台支付配置加载成功: mchId={}, appId={}", config.getMchId(), config.getAppId());
        } catch (Exception e) {
            log.error("平台支付配置加载失败", e);
        }
    }

    /**
     * 获取平台支付配置
     * 如果缓存为空则尝试刷新
     *
     * @return 平台支付配置
     * @author BlackJack
     * @date 2026-01-14
     */
    public PlatformPayConfig getConfig() {
        if (cachedConfig == null) {
            refreshConfig();
        }
        if (cachedConfig == null) {
            throw new IllegalStateException("平台支付配置加载失败，请检查 base_domain 和微信支付相关配置");
        }
        return cachedConfig;
    }
    
    /**
     * 检查配置是否有效
     * 商户号、AppID、API密钥必须都存在才视为配置有效
     *
     * @return true-配置有效，false-配置无效
     * @author BlackJack
     * @date 2026-01-14
     */
    public boolean isConfigValid() {
        PlatformPayConfig config = getConfig();
        return config != null
            && StringUtils.hasText(config.getMchId())
            && StringUtils.hasText(config.getAppId())
            && StringUtils.hasText(config.getApiKey())
            && StringUtils.hasText(config.getNotifyUrl());
    }
    
    /**
     * 解析整数，失败时返回默认值
     *
     * @param value 字符串值
     * @param defaultValue 默认值
     * @return 解析后的整数
     * @author BlackJack
     * @date 2026-01-14
     */
    private Integer parseIntOrDefault(String value, Integer defaultValue) {
        if (!StringUtils.hasText(value)) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
