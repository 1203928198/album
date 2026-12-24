package com.example.ht.payment.service.impl;

import com.example.ht.payment.entity.PaymentChannelConfig;
import com.example.ht.payment.mapper.PaymentChannelConfigMapper;
import com.example.ht.payment.service.PaymentChannelConfigService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;

/**
 * 支付渠道配置服务实现类
 * 从数据库读取 DOUGONG 渠道（汇付）配置
 *
 * @author Claude
 * @since 2026-01-31
 */
@Slf4j
@Service
public class PaymentChannelConfigServiceImpl implements PaymentChannelConfigService {

    private static final String DOUGONG_CHANNEL_CODE = "DOUGONG";

    @Resource
    private PaymentChannelConfigMapper channelConfigMapper;

    @Override
    @Cacheable(value = "paymentChannelConfig", key = "'DOUGONG'")
    public PaymentChannelConfig getDougongConfig() {
        log.info("从数据库加载DOUGONG渠道配置");
        PaymentChannelConfig config = channelConfigMapper.selectByChannelCode(DOUGONG_CHANNEL_CODE);
        if (config == null) {
            log.error("DOUGONG渠道配置不存在，请检查payment_channel_config表");
            throw new RuntimeException("DOUGONG渠道配置不存在");
        }
        return config;
    }

    /**
     * 刷新缓存
     */
    @Override
    @CacheEvict(value = "paymentChannelConfig", key = "'DOUGONG'")
    public void refreshCache() {
        log.info("清除DOUGONG渠道配置缓存");
    }

    @Override
    public String getMerchantNo() {
        return getDougongConfig().getMerchantNo();
    }

    @Override
    public String getPrivateKey() {
        return getDougongConfig().getPrivateKey();
    }

    @Override
    public String getPublicKey() {
        return getDougongConfig().getPublicKey();
    }

    @Override
    public String getNotifyUrl() {
        return getDougongConfig().getNotifyUrl();
    }

    @Override
    public String getNotifyUrl(String path) {
        String baseUrl = getNotifyUrl();
        if (baseUrl == null || baseUrl.isEmpty()) {
            log.warn("DOUGONG渠道回调地址未配置");
            return path;
        }
        // 去除baseUrl末尾的斜杠
        if (baseUrl.endsWith("/")) {
            baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
        }
        // 确保path以斜杠开头
        if (path != null && !path.startsWith("/")) {
            path = "/" + path;
        }
        return baseUrl + (path != null ? path : "");
    }

    @Override
    public String getSupportedPayments() {
        String payments = getDougongConfig().getSupportedPayments();
        // 默认返回 wechat
        return payments != null && !payments.isEmpty() ? payments : "wechat";
    }
}
