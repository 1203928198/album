package com.example.ht.config.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.ht.config.entity.CustomerServiceInfo;
import com.example.ht.config.vo.CustomerServiceVO;

import java.util.List;

/**
 * 客服信息服务接口
 */
public interface CustomerServiceInfoService extends IService<CustomerServiceInfo> {

    /**
     * 获取所有启用的客服信息（小程序端使用）
     */
    List<CustomerServiceInfo> getEnabledList();

    /**
     * 获取所有客服信息（管理端使用）
     */
    List<CustomerServiceInfo> getAllList();

    /**
     * 获取用于前端展示的客服信息
     */
    List<CustomerServiceVO> getCustomerServiceForDisplay();

    /**
     * 根据ID获取客服信息
     */
    CustomerServiceInfo getById(Long id);

    /**
     * 新增客服信息
     */
    Long addCustomerService(CustomerServiceInfo customerServiceInfo);

    /**
     * 更新客服信息
     */
    boolean updateCustomerService(CustomerServiceInfo customerServiceInfo);

    /**
     * 删除客服信息（逻辑删除）
     */
    boolean deleteCustomerService(Long id);

    /**
     * 启用/禁用客服信息
     */
    boolean toggleStatus(Long id, Boolean enabled);
}