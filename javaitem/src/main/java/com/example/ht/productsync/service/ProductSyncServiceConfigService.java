package com.example.ht.productsync.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.ht.productsync.entity.ProductSyncServiceConfig;

import java.util.List;
import java.util.Map;

/**
 * 产品同步服务配置管理
 */
public interface ProductSyncServiceConfigService extends IService<ProductSyncServiceConfig> {

    /**
     * 全部配置（按创建时间升序）
     */
    List<ProductSyncServiceConfig> listAll();

    /**
     * 新增配置
     */
    ProductSyncServiceConfig createConfig(ProductSyncServiceConfig config);

    /**
     * 更新配置
     */
    void updateConfig(Long id, ProductSyncServiceConfig config);

    /**
     * 删除配置
     */
    void deleteConfig(Long id);

    /**
     * 测试连接（GET baseUrl + syncProductsPath）
     */
    Map<String, Object> testConnection(Long id);
}
