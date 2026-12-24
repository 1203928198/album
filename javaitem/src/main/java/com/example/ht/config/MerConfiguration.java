package com.example.ht.config;

import com.example.ht.newdata.service.SystemConfigService;
import com.huifu.bspay.sdk.opps.core.BasePay;
import com.huifu.bspay.sdk.opps.core.config.MerConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;

@Slf4j
@Component
@RequiredArgsConstructor
public class MerConfiguration {

    private final SystemConfigService systemConfigService;

    private volatile String sysId;

    @PostConstruct
    public void init() {
        refreshConfig();
    }

    public synchronized void refreshConfig() {
        try {
            this.sysId = systemConfigService.getConfigValueByKey("huifu_sys_id");

            if (sysId == null || sysId.isEmpty()) {
                log.warn("汇付SDK配置未找到 (huifu_sys_id 为空)，跳过SDK初始化");
                return;
            }

            String debugStr = systemConfigService.getConfigValueByKey("huifu_debug");
            BasePay.debug = "true".equalsIgnoreCase(debugStr);
            BasePay.prodMode = systemConfigService.getConfigValueByKey("huifu_pro_mode");

            MerConfig merConfig = new MerConfig();
            merConfig.setProcutId(systemConfigService.getConfigValueByKey("huifu_product_id"));
            merConfig.setSysId(sysId);
            merConfig.setRsaPrivateKey(systemConfigService.getConfigValueByKey("huifu_rsa_private_key"));
            merConfig.setRsaPublicKey(systemConfigService.getConfigValueByKey("huifu_rsa_public_key"));

            BasePay.initWithMerConfig(merConfig);
            log.info("汇付SDK配置刷新成功, sysId={}, prodMode={}", sysId, BasePay.prodMode);
        } catch (Exception e) {
            log.error("汇付SDK配置刷新失败", e);
        }
    }

    public String getSysId() {
        if (sysId == null) {
            refreshConfig();
        }
        return sysId;
    }
}
