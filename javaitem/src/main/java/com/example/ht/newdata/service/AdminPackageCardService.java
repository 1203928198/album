package com.example.ht.newdata.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.ht.newdata.entity.AdminPackageCard;
import com.example.ht.common.PageResult;
import com.example.ht.newdata.entity.AdminPackageCardData;
import com.example.ht.newdata.entity.vo.AdminPackageCardVO;
import com.example.ht.payment.dto.VirtualPayResponseDto;

import java.util.List;

/**
 * 套餐卡密关联表Service接口
 */
public interface AdminPackageCardService extends IService<AdminPackageCard> {
    
    /**
     * 分页查询套餐卡密关联列表
     * 
     * @param page 页码
     * @param pageSize 每页数量
     * @param status 状态（可选）
     * @return 套餐卡密关联列表
     */
    PageResult<AdminPackageCard> getPackageCardList(Integer page, Integer pageSize, Integer status);
    
    /**
     * 根据状态查询套餐卡密关联列表
     * 
     * @param status 状态
     * @return 套餐卡密关联列表
     */
    List<AdminPackageCard> getByStatus(Integer status);
    
    /**
     * 根据套餐名称查询套餐卡密关联
     * 
     * @param packageName 套餐名称
     * @return 套餐卡密关联
     */
    AdminPackageCard getByPackageName(String packageName);
    
    /**
     * 添加套餐卡密关联
     * 
     * @param packageCard 套餐卡密关联
     * @return 是否成功
     */
    boolean addPackageCard(AdminPackageCard packageCard);
    boolean addPackageCardData(AdminPackageCardData packageCard);
    boolean savePackages(AdminPackageCardData packageCardData);

    /**
     * 更新套餐卡密关联
     * 
     * @param packageCard 套餐卡密关联
     * @return 是否成功
     */
    boolean updatePackageCard(AdminPackageCard packageCard);
    /**
     * 查询套餐卡密关联列表（VO）
     *
     * @param page 页码
     * @param pageSize 每页数量
     * @param status 状态
     * @return 套餐卡密关联列表
     */
    PageResult<AdminPackageCardVO> getPackageCardVOList(Integer page, Integer pageSize, Integer status);

    /**
     * 删除套餐卡密关联
     * 
     * @param id 记录ID
     * @return 是否成功
     */
    boolean deletePackageCard(Integer id);
}