package com.example.ht.shop.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.ht.shop.entity.ShopLinkDomainConfig;

import java.util.List;

public interface ShopLinkDomainConfigService extends IService<ShopLinkDomainConfig> {

    List<ShopLinkDomainConfig> listAll();

    ShopLinkDomainConfig createConfig(ShopLinkDomainConfig config);

    ShopLinkDomainConfig updateConfig(Long id, ShopLinkDomainConfig config);

    void deleteConfig(Long id);

    String getDefaultBaseUrl();

    ShopLinkDomainConfig getDefaultConfig();

    String getDnsRecord();

    String getAuditMode();

    String getVerificationPath();
}
