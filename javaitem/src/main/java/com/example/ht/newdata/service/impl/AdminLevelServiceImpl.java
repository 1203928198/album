package com.example.ht.newdata.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.newdata.entity.AdminLevel;
import com.example.ht.newdata.mapper.AdminLevelMapper;
import com.example.ht.newdata.service.AdminLevelService;
import com.example.ht.common.PageResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 等级规则表Service实现类
 */
@Slf4j
@Service
public class AdminLevelServiceImpl extends ServiceImpl<AdminLevelMapper, AdminLevel> implements AdminLevelService {

    @Override
    public PageResult<AdminLevel> getLevelList(Integer page, Integer pageSize) {
        log.info("查询等级列表，页码：{}，每页数量：{}", page, pageSize);
        
        LambdaQueryWrapper<AdminLevel> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AdminLevel::getDeleted, 0);
        queryWrapper.orderByAsc(AdminLevel::getMinSales);
        
        IPage<AdminLevel> pageResult = this.page(new Page<>(page, pageSize), queryWrapper);
        
        return new PageResult<>(pageResult.getRecords(), pageResult.getTotal(), pageResult.getSize(), pageResult.getCurrent());
    }

    @Override
    public AdminLevel getLevelByLevelName(String levelName) {
        log.info("根据等级名称查询等级信息，等级名称：{}", levelName);
        return baseMapper.findByLevelName(levelName);
    }

    @Override
    public AdminLevel getLevelBySalesAmount(BigDecimal salesAmount) {
        log.info("根据销售额查询对应等级，销售额：{}", salesAmount);
        return baseMapper.findBySalesAmount(salesAmount);
    }

    @Transactional
    @Override
    public boolean addLevel(AdminLevel level) {
        log.info("添加等级：{}", level);
        // 检查等级名称是否已存在
        AdminLevel existingLevel = this.getLevelByLevelName(level.getLevelName());
        if (existingLevel != null) {
            log.warn("等级名称已存在：{}", level.getLevelName());
            return false;
        }
        
        level.setCreateTime(LocalDateTime.now());
        level.setUpdateTime(LocalDateTime.now());
        level.setDeleted(0);
        return this.save(level);
    }

    @Transactional
    @Override
    public boolean updateLevel(AdminLevel level) {
        log.info("更新等级：{}", level);
        AdminLevel oldLevel = this.getById(level.getId());
        if (oldLevel == null || oldLevel.getDeleted() == 1) {
            log.warn("等级不存在或已删除，ID：{}", level.getId());
            return false;
        }
        
        // 检查等级名称是否已存在（排除当前记录）
        AdminLevel existingLevel = this.getLevelByLevelName(level.getLevelName());
        if (existingLevel != null && !existingLevel.getId().equals(level.getId())) {
            log.warn("等级名称已存在：{}", level.getLevelName());
            return false;
        }
        
        level.setUpdateTime(LocalDateTime.now());
        return this.updateById(level);
    }

    @Override
    public List<AdminLevel> getAllActiveLevels() {
        log.info("获取所有有效等级列表");
        
        LambdaQueryWrapper<AdminLevel> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AdminLevel::getDeleted, 0);
        queryWrapper.orderByAsc(AdminLevel::getMinSales);
        
        return this.list(queryWrapper);
    }
}