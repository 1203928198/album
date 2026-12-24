package com.example.ht.customertag.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.ht.common.Result;
import com.example.ht.customertag.dto.CustomerTagDTO;
import com.example.ht.customertag.dto.CustomerTagVO;
import com.example.ht.customertag.entity.CustomerTag;

import java.util.List;

/**
 * 客户标签Service接口
 */
public interface CustomerTagService extends IService<CustomerTag> {

    /**
     * 创建客户标签
     */
    CustomerTagVO createTag(Long userId, CustomerTagDTO tagDTO);

    /**
     * 更新客户标签
     */
    CustomerTagVO updateTag(Long userId, Long tagId, CustomerTagDTO tagDTO);

    /**
     * 删除客户标签
     */
    boolean deleteTag(Long userId, Long tagId);

    /**
     * 查询用户的所有标签
     */
    List<CustomerTagVO> listTagsByUserId(Long userId);

    /**
     * 根据ID查询标签详情
     */
    CustomerTagVO getTagById(Long userId, Long tagId);

    /**
     * 获取可选客户列表（粉丝列表）
     */
    Result<?> getAvailableCustomers(Long userId, int page, int size, String searchWords);

    /**
     * 获取供应商列表
     */
    Result<?> getSuppliers(Long userId, int page, int size, String searchWords);

    /**
     * 获取供应商列表数量
     */
    Long getSupplierCount(Long userId);
}



