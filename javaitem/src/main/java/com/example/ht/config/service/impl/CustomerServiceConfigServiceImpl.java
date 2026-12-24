package com.example.ht.config.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.config.entity.CustomerServiceConfig;
import com.example.ht.config.mapper.CustomerServiceConfigMapper;
import com.example.ht.config.service.CustomerServiceConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 客服配置服务实现类
 *
 * @author ht
 * @since 2024-12-02
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerServiceConfigServiceImpl implements CustomerServiceConfigService {

    private final CustomerServiceConfigMapper customerServiceConfigMapper;

    @Override
    public List<CustomerServiceConfig> getEnabledList() {
        log.debug("查询启用的客服配置列表");
        return customerServiceConfigMapper.selectEnabledList();
    }

    @Override
    public List<CustomerServiceConfig> getAllList() {
        log.debug("查询所有客服配置列表");

        LambdaQueryWrapper<CustomerServiceConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByAsc(CustomerServiceConfig::getSortOrder);

        return customerServiceConfigMapper.selectList(wrapper);
    }

    @Override
    public CustomerServiceConfig getById(Long id) {
        log.debug("查询客服配置，id: {}", id);

        if (id == null) {
            throw new IllegalArgumentException("配置ID不能为空");
        }

        return customerServiceConfigMapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateConfig(CustomerServiceConfig config) {
        log.info("更新客服配置，id: {}, type: {}", config.getId(), config.getServiceType());

        if (config.getId() == null) {
            throw new IllegalArgumentException("配置ID不能为空");
        }

        config.setUpdateTime(LocalDateTime.now());

        int updated = customerServiceConfigMapper.updateById(config);
        boolean success = updated > 0;

        log.info("客服配置更新结果: {}", success);
        return success;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteConfig(Long id) {
        log.info("删除客服配置，id: {}", id);

        if (id == null) {
            throw new IllegalArgumentException("配置ID不能为空");
        }

        // 逻辑删除
        int deleted = customerServiceConfigMapper.deleteById(id);
        boolean success = deleted > 0;

        log.info("客服配置删除结果: {}", success);
        return success;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addConfig(CustomerServiceConfig config) {
        log.info("新增客服配置，type: {}", config.getServiceType());

        if (config.getServiceType() == null || config.getServiceType().trim().isEmpty()) {
            throw new IllegalArgumentException("客服类型不能为空");
        }

        if (config.getServiceValue() == null || config.getServiceValue().trim().isEmpty()) {
            throw new IllegalArgumentException("客服信息不能为空");
        }

        // 检查是否已存在相同类型
        LambdaQueryWrapper<CustomerServiceConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CustomerServiceConfig::getServiceType, config.getServiceType());

        CustomerServiceConfig existing = customerServiceConfigMapper.selectOne(wrapper);
        if (existing != null) {
            throw new IllegalArgumentException("该客服类型已存在");
        }

        config.setCreateTime(LocalDateTime.now());
        config.setUpdateTime(LocalDateTime.now());

        if (config.getIsEnabled() == null) {
            config.setIsEnabled(1);
        }

        if (config.getSortOrder() == null) {
            config.setSortOrder(0);
        }

        customerServiceConfigMapper.insert(config);

        log.info("客服配置新增成功，id: {}", config.getId());
        return config.getId();
    }
}
