package com.example.ht.newdata.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.newdata.entity.AdminComplaintOrder;
import com.example.ht.newdata.mapper.AdminComplaintOrderMapper;
import com.example.ht.newdata.service.AdminComplaintOrderService;
import com.example.ht.common.PageResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 电商平台投诉订单表Service实现类
 */
@Slf4j
@Service
public class AdminComplaintOrderServiceImpl extends ServiceImpl<AdminComplaintOrderMapper, AdminComplaintOrder> implements AdminComplaintOrderService {

    @Override
    public PageResult<AdminComplaintOrder> getComplaintOrderList(Integer page, Integer pageSize, String handleStatus) {
        log.info("查询投诉订单列表，页码：{}，每页数量：{}，处理状态：{}", page, pageSize, handleStatus);
        
        LambdaQueryWrapper<AdminComplaintOrder> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AdminComplaintOrder::getDeleted, 0);
        
        if (StringUtils.hasText(handleStatus)) {
            queryWrapper.eq(AdminComplaintOrder::getHandleStatus, handleStatus);
        }
        
        queryWrapper.orderByDesc(AdminComplaintOrder::getCreateTime);
        
        IPage<AdminComplaintOrder> pageResult = this.page(new Page<>(page, pageSize), queryWrapper);
        
        return new PageResult<>(pageResult.getRecords(), pageResult.getTotal(), pageResult.getSize(), pageResult.getCurrent());
    }

    @Override
    public AdminComplaintOrder getComplaintOrderByOrderNo(String orderNo) {
        log.info("根据原订单号查询投诉订单，订单号：{}", orderNo);
        return baseMapper.findByOrderNo(orderNo);
    }

    @Override
    public AdminComplaintOrder getComplaintOrderByComplaintNo(String complaintOrderNo) {
        log.info("根据投诉订单号查询投诉订单，投诉订单号：{}", complaintOrderNo);
        return baseMapper.findByComplaintOrderNo(complaintOrderNo);
    }

    @Transactional
    @Override
    public boolean addComplaintOrder(AdminComplaintOrder complaintOrder) {
        log.info("添加投诉订单：{}", complaintOrder);
        complaintOrder.setCreateTime(LocalDateTime.now());
        complaintOrder.setUpdateTime(LocalDateTime.now());
        complaintOrder.setDeleted(0);
        return this.save(complaintOrder);
    }

    @Transactional
    @Override
    public boolean updateComplaintOrderStatus(Long id, String handleStatus, Double judgmentAmount, String judgmentReason, String platformNotice, String orderStatus) {
        log.info("更新投诉订单处理状态，ID：{}，处理状态：{}", id, handleStatus);
        
        AdminComplaintOrder complaintOrder = this.getById(id);
        if (complaintOrder == null || complaintOrder.getDeleted() == 1) {
            log.warn("投诉订单不存在或已删除，ID：{}", id);
            return false;
        }
        
        complaintOrder.setHandleStatus(handleStatus);
        if (judgmentAmount != null) {
            complaintOrder.setJudgmentAmount(BigDecimal.valueOf(judgmentAmount));
        }
        complaintOrder.setJudgmentReason(judgmentReason);
        complaintOrder.setPlatformNotice(platformNotice);
        complaintOrder.setOrderStatus(orderStatus);
        complaintOrder.setUpdateTime(LocalDateTime.now());
        
        return this.updateById(complaintOrder);
    }

    @Override
    public List<AdminComplaintOrder> getComplaintOrdersByIds(List<Long> ids) {
        log.info("批量获取投诉订单列表，IDs：{}", ids);
        
        LambdaQueryWrapper<AdminComplaintOrder> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.in(AdminComplaintOrder::getId, ids);
        queryWrapper.eq(AdminComplaintOrder::getDeleted, 0);
        
        return this.list(queryWrapper);
    }
}