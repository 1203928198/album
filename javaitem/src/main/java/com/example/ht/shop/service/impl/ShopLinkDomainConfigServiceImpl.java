package com.example.ht.shop.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.shop.entity.ShopLinkDomainConfig;
import com.example.ht.shop.mapper.ShopLinkDomainConfigMapper;
import com.example.ht.shop.service.ShopLinkDomainConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ShopLinkDomainConfigServiceImpl
        extends ServiceImpl<ShopLinkDomainConfigMapper, ShopLinkDomainConfig>
        implements ShopLinkDomainConfigService {

    @Override
    public List<ShopLinkDomainConfig> listAll() {
        return list(new LambdaQueryWrapper<ShopLinkDomainConfig>()
                .orderByDesc(ShopLinkDomainConfig::getIsDefault)
                .orderByDesc(ShopLinkDomainConfig::getEnabled)
                .orderByAsc(ShopLinkDomainConfig::getSortOrder)
                .orderByAsc(ShopLinkDomainConfig::getId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ShopLinkDomainConfig createConfig(ShopLinkDomainConfig config) {
        config.setId(null);
        normalize(config);
        validateConfig(config);
        checkDomainNotDuplicate(config);
        save(config);
        applyDefault(config);
        return getById(config.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ShopLinkDomainConfig updateConfig(Long id, ShopLinkDomainConfig config) {
        ShopLinkDomainConfig existing = requireExisting(id);
        // 部分更新：只覆盖请求中提供的字段，未提供的字段保留数据库原值，
        // 这样只传 {id, enabled=false} 之类的局部更新（如启用/停用域名）也能生效，
        // 而不会被 normalize 用默认值/空值覆盖掉已有配置。
        mergeNonNull(config, existing);
        normalize(existing);
        validateConfig(existing);
        checkDomainNotDuplicate(existing);
        updateById(existing);
        applyDefault(existing);
        return getById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteConfig(Long id) {
        requireExisting(id);
        removeById(id);
    }

    @Override
    public String getDefaultBaseUrl() {
        ShopLinkDomainConfig config = getDefaultConfig();
        if (config != null && StringUtils.hasText(config.getBaseUrl())) {
            return normalizeBaseUrl(config.getBaseUrl());
        }
        return "";
    }

    @Override
    public ShopLinkDomainConfig getDefaultConfig() {
        ShopLinkDomainConfig config = getOne(new LambdaQueryWrapper<ShopLinkDomainConfig>()
                .eq(ShopLinkDomainConfig::getEnabled, Boolean.TRUE)
                .eq(ShopLinkDomainConfig::getIsDefault, Boolean.TRUE)
                .last("limit 1"), false);
        if (config == null) {
            config = getOne(new LambdaQueryWrapper<ShopLinkDomainConfig>()
                    .eq(ShopLinkDomainConfig::getEnabled, Boolean.TRUE)
                    .orderByAsc(ShopLinkDomainConfig::getSortOrder)
                    .orderByAsc(ShopLinkDomainConfig::getId)
                    .last("limit 1"), false);
        }
        return config;
    }

    @Override
    public String getDnsRecord() {
        ShopLinkDomainConfig config = getDefaultConfig();
        return config == null ? "" : config.getDnsRecord();
    }

    @Override
    public String getAuditMode() {
        ShopLinkDomainConfig config = getDefaultConfig();
        return config == null || !StringUtils.hasText(config.getAuditMode())
                ? "MANUAL" : config.getAuditMode().trim().toUpperCase();
    }

    @Override
    public String getVerificationPath() {
        ShopLinkDomainConfig config = getDefaultConfig();
        if (config == null || !StringUtils.hasText(config.getVerificationPath())) {
            return "/";
        }
        String path = config.getVerificationPath().trim();
        return path.startsWith("/") ? path : "/" + path;
    }

    private ShopLinkDomainConfig requireExisting(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("ID不能为空");
        }
        ShopLinkDomainConfig config = getById(id);
        if (config == null) {
            throw new IllegalArgumentException("店铺链接主域名配置不存在");
        }
        return config;
    }

    private void normalize(ShopLinkDomainConfig config) {
        if (config.getDomainName() != null) {
            config.setDomainName(config.getDomainName().trim());
        }
        if (config.getBaseUrl() != null) {
            config.setBaseUrl(normalizeBaseUrl(config.getBaseUrl()));
        }
        if (config.getEnabled() == null) {
            config.setEnabled(Boolean.TRUE);
        }
        if (config.getIsDefault() == null) {
            config.setIsDefault(Boolean.FALSE);
        }
        if (config.getSortOrder() == null) {
            config.setSortOrder(0);
        }
        if (config.getDnsRecord() != null) {
            config.setDnsRecord(config.getDnsRecord().trim());
        }
        if (!StringUtils.hasText(config.getAuditMode())) {
            config.setAuditMode("MANUAL");
        } else {
            config.setAuditMode(config.getAuditMode().trim().toUpperCase());
        }
        if (!StringUtils.hasText(config.getVerificationPath())) {
            config.setVerificationPath("/");
        } else {
            String path = config.getVerificationPath().trim();
            config.setVerificationPath(path.startsWith("/") ? path : "/" + path);
        }
    }

    private void validateConfig(ShopLinkDomainConfig config) {
        if (!StringUtils.hasText(config.getDomainName())) {
            throw new IllegalArgumentException("域名名称不能为空");
        }
        if (!StringUtils.hasText(config.getBaseUrl())) {
            throw new IllegalArgumentException("主域名不能为空");
        }
        if (!config.getBaseUrl().startsWith("http://") && !config.getBaseUrl().startsWith("https://")) {
            throw new IllegalArgumentException("主域名必须以 http:// 或 https:// 开头");
        }
        if (!"AUTO".equals(config.getAuditMode()) && !"MANUAL".equals(config.getAuditMode())) {
            throw new IllegalArgumentException("审核模式只能是 AUTO 或 MANUAL");
        }
        if ("AUTO".equals(config.getAuditMode()) && !StringUtils.hasText(config.getDnsRecord())) {
            throw new IllegalArgumentException("自动审核模式必须配置解析IP");
        }
    }

    private void applyDefault(ShopLinkDomainConfig config) {
        if (!Boolean.TRUE.equals(config.getIsDefault()) || config.getId() == null) {
            return;
        }
        ShopLinkDomainConfig update = new ShopLinkDomainConfig();
        update.setIsDefault(Boolean.FALSE);
        update(update, new LambdaQueryWrapper<ShopLinkDomainConfig>()
                .ne(ShopLinkDomainConfig::getId, config.getId())
                .eq(ShopLinkDomainConfig::getIsDefault, Boolean.TRUE));
    }

    /**
     * 将请求中非 null 字段合并到数据库已有记录上，支持局部更新。
     */
    private void mergeNonNull(ShopLinkDomainConfig source, ShopLinkDomainConfig target) {
        if (source == null) {
            return;
        }
        if (source.getDomainName() != null) {
            target.setDomainName(source.getDomainName());
        }
        if (source.getBaseUrl() != null) {
            target.setBaseUrl(source.getBaseUrl());
        }
        if (source.getDnsRecord() != null) {
            target.setDnsRecord(source.getDnsRecord());
        }
        if (source.getAuditMode() != null) {
            target.setAuditMode(source.getAuditMode());
        }
        if (source.getVerificationPath() != null) {
            target.setVerificationPath(source.getVerificationPath());
        }
        if (source.getEnabled() != null) {
            target.setEnabled(source.getEnabled());
        }
        if (source.getIsDefault() != null) {
            target.setIsDefault(source.getIsDefault());
        }
        if (source.getSortOrder() != null) {
            target.setSortOrder(source.getSortOrder());
        }
        if (source.getRemark() != null) {
            target.setRemark(source.getRemark());
        }
    }

    /**
     * 保存/更新前检查主域名是否已被其它配置记录占用，重复时给出可读提示，避免静默重复。
     */
    private void checkDomainNotDuplicate(ShopLinkDomainConfig config) {
        if (config == null || !StringUtils.hasText(config.getBaseUrl())) {
            return;
        }
        String normalized = normalizeBaseUrl(config.getBaseUrl());
        List<ShopLinkDomainConfig> all = list();
        if (all == null) {
            return;
        }
        for (ShopLinkDomainConfig row : all) {
            if (row.getId() != null && row.getId().equals(config.getId())) {
                continue;
            }
            if (StringUtils.hasText(row.getBaseUrl())
                    && normalizeBaseUrl(row.getBaseUrl()).equalsIgnoreCase(normalized)) {
                throw new IllegalArgumentException("该主域名已存在，请勿重复添加");
            }
        }
    }

    private String normalizeBaseUrl(String baseUrl) {
        if (baseUrl == null) {
            return "";
        }
        return baseUrl.trim().replaceAll("/+$", "");
    }
}
