package com.example.ht.newdata.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.ht.newdata.entity.AdminLevel;
import com.example.ht.common.PageResult;

import java.math.BigDecimal;
import java.util.List;

/**
 * 等级规则表Service接口
 */
public interface AdminLevelService extends IService<AdminLevel> {

    /**
     * 分页查询等级列表
     * 
     * @param page 页码
     * @param pageSize 每页数量
     * @return 等级列表
     */
    PageResult<AdminLevel> getLevelList(Integer page, Integer pageSize);

    /**
     * 根据等级名称查询等级信息
     * 
     * @param levelName 等级名称
     * @return 等级信息
     */
    AdminLevel getLevelByLevelName(String levelName);

    /**
     * 根据销售额查询对应等级
     * 
     * @param salesAmount 销售额
     * @return 等级信息
     */
    AdminLevel getLevelBySalesAmount(BigDecimal salesAmount);

    /**
     * 添加等级
     * 
     * @param level 等级信息
     * @return 是否成功
     */
    boolean addLevel(AdminLevel level);

    /**
     * 更新等级
     * 
     * @param level 等级信息
     * @return 是否成功
     */
    boolean updateLevel(AdminLevel level);

    /**
     * 获取所有有效等级列表
     * 
     * @return 等级列表
     */
    List<AdminLevel> getAllActiveLevels();
}