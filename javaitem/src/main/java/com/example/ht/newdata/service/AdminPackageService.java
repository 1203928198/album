package com.example.ht.newdata.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.ht.newdata.entity.AdminPackage;
import com.example.ht.common.PageResult;
import com.example.ht.membership.dto.PackageBenefitDTO;

import java.util.List;

/**
 * 套餐信息表Service接口
 *
 * @author ht
 * @update BlackJack 2026-01-12 增加权益关联保存和查询方法
 */
public interface AdminPackageService extends IService<AdminPackage> {
    
    /**
     * 分页查询套餐列表
     * 
     * @param page 页码
     * @param pageSize 每页数量
     * @param status 状态（可选）
     * @return 套餐列表
     */
    PageResult<AdminPackage> getPackageList(Integer page, Integer pageSize, Integer status);
    
    /**
     * 根据状态查询套餐列表
     * 
     * @param status 状态
     * @return 套餐列表
     */
    List<AdminPackage> getByStatus(Integer status);
    
    /**
     * 根据套餐名称查询套餐
     * 
     * @param packageName 套餐名称
     * @return 套餐
     */
    AdminPackage getByPackageName(String packageName);
    
    /**
     * 添加套餐
     * 
     * @param adminPackage 套餐
     * @return 是否成功
     */
    boolean addPackage(AdminPackage adminPackage);
    
    /**
     * 更新套餐
     * 
     * @param adminPackage 套餐
     * @return 是否成功
     */
    boolean updatePackage(AdminPackage adminPackage);
    
    /**
     * 删除套餐
     * 
     * @param id 套餐ID
     * @return 是否成功
     */
    boolean deletePackage(Integer id);

    /**
     * 保存套餐及其权益关联
     *
     * @param adminPackage 套餐信息
     * @param benefits 权益关联列表
     * @return 保存后的套餐（包含ID）
     * @author BlackJack
     * @date 2026-01-12
     */
    AdminPackage savePackageWithBenefits(AdminPackage adminPackage, List<PackageBenefitDTO> benefits);

    /**
     * 更新套餐及其权益关联
     *
     * @param adminPackage 套餐信息
     * @param benefits 权益关联列表
     * @return 更新后的套餐
     * @author BlackJack
     * @date 2026-01-12
     */
    AdminPackage updatePackageWithBenefits(AdminPackage adminPackage, List<PackageBenefitDTO> benefits);

    /**
     * 获取套餐详情（包含权益列表）
     *
     * @param id 套餐ID
     * @return 套餐详情（包含权益列表）
     * @author BlackJack
     * @date 2026-01-12
     */
    AdminPackage getPackageWithBenefits(Integer id);

    /**
     * 获取套餐的权益列表
     *
     * @param packageId 套餐ID
     * @return 权益列表
     * @author BlackJack
     * @date 2026-01-12
     */
    List<PackageBenefitDTO> getPackageBenefits(Long packageId);

    /**
     * 更新套餐状态
     *
     * @param id 套餐ID
     * @param status 状态：0-禁用，1-启用
     * @return 是否成功
     * @author BlackJack
     * @date 2026-01-12
     */
    boolean updateStatus(Integer id, Integer status);

    /**
     * 更新套餐等级
     *
     * @param id 套餐ID
     * @param level 等级值（必须为正整数）
     * @return 是否成功
     * @author BlackJack
     * @date 2026-01-15
     */
    boolean updateLevel(Integer id, Integer level);

    /**
     * 单独更新微信道具ID（mp_product_id）。
     *
     * <p>为什么要单独一个方法：{@code updateById} 默认忽略 null 字段，所以"清空道具ID"
     * 用普通更新写不进去；而空串在唯一索引上会互相冲突。这里显式处理：
     * 有值就写入（trim 后），无值就置 NULL（唯一索引允许多个 NULL）。</p>
     *
     * @param id          套餐ID
     * @param mpProductId 微信道具ID；空白/null/空串 = 清空（置 NULL）
     * @return 是否更新成功
     */
    boolean updateMpProductId(Integer id, String mpProductId);
}