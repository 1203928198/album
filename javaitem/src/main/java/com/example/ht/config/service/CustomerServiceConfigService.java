package com.example.ht.config.service;

import com.example.ht.config.entity.CustomerServiceConfig;

import java.util.List;

/**
 * 客服配置服务接口
 *
 * @author ht
 * @since 2024-12-02
 */
public interface CustomerServiceConfigService {

    /**
     * 获取所有启用的客服配置
     *
     * @return 客服配置列表
     */
    List<CustomerServiceConfig> getEnabledList();

    /**
     * 获取所有客服配置（包含禁用的）
     *
     * @return 客服配置列表
     */
    List<CustomerServiceConfig> getAllList();

    /**
     * 根据ID获取客服配置
     *
     * @param id 配置ID
     * @return 客服配置
     */
    CustomerServiceConfig getById(Long id);

    /**
     * 更新客服配置
     *
     * @param config 客服配置
     * @return 是否更新成功
     */
    boolean updateConfig(CustomerServiceConfig config);

    /**
     * 删除客服配置
     *
     * @param id 配置ID
     * @return 是否删除成功
     */
    boolean deleteConfig(Long id);

    /**
     * 新增客服配置
     *
     * @param config 客服配置
     * @return 配置ID
     */
    Long addConfig(CustomerServiceConfig config);
}
