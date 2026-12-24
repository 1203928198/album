package com.example.ht.newdata.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.common.PageResult;
import com.example.ht.newdata.entity.AdminDomainInfo;
import com.example.ht.newdata.mapper.AdminDomainInfoMapper;
import com.example.ht.newdata.service.AdminDomainInfoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 域名信息表Service实现类
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminDomainInfoServiceImpl extends ServiceImpl<AdminDomainInfoMapper, AdminDomainInfo> implements AdminDomainInfoService {

    @Override
    public PageResult<AdminDomainInfo> getDomainInfoList(Integer page, Integer pageSize, String domain, String type, String status) {
        log.info("查询域名列表，页码：{}，每页数量：{}，域名：{}，类型：{}，状态：{}", page, pageSize, domain, type, status);
        
        LambdaQueryWrapper<AdminDomainInfo> queryWrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(domain)) {
            queryWrapper.like(AdminDomainInfo::getDomain, domain);
        }
        if (StringUtils.hasText(type)) {
            queryWrapper.eq(AdminDomainInfo::getType, type);
        }
        if (StringUtils.hasText(status)) {
            queryWrapper.eq(AdminDomainInfo::getStatus, status);
        }
        queryWrapper.orderByDesc(AdminDomainInfo::getCreateTime);
        
        Page<AdminDomainInfo> domainPage = this.page(new Page<>(page, pageSize), queryWrapper);
        
        return new PageResult<>(domainPage.getRecords(),domainPage.getTotal());
    }

    @Override
    public AdminDomainInfo getByDomain(String domain) {
        log.info("根据域名获取域名信息，域名：{}", domain);
        
        if (!StringUtils.hasText(domain)) {
            log.warn("域名为空");
            return null;
        }
        
        return baseMapper.findByDomain(domain);
    }

    @Override
    public List<AdminDomainInfo> getByType(String type) {
        log.info("根据类型获取域名列表，类型：{}", type);
        
        if (!StringUtils.hasText(type)) {
            log.warn("类型为空");
            return null;
        }
        
        return baseMapper.findByType(type);
    }

    @Override
    public List<AdminDomainInfo> getBySslStatus(String sslStatus) {
        log.info("根据SSL状态获取域名列表，SSL状态：{}", sslStatus);
        
        if (!StringUtils.hasText(sslStatus)) {
            log.warn("SSL状态为空");
            return null;
        }
        
        return baseMapper.findBySslStatus(sslStatus);
    }

    @Override
    public List<AdminDomainInfo> getByStatus(String status) {
        log.info("根据状态获取域名列表，状态：{}", status);
        
        if (!StringUtils.hasText(status)) {
            log.warn("状态为空");
            return null;
        }
        
        return baseMapper.findByStatus(status);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean addDomainInfo(AdminDomainInfo domainInfo) {
        log.info("添加域名信息，域名：{}", domainInfo.getDomain());
        
        // 参数验证
        if (!StringUtils.hasText(domainInfo.getDomain())) {
            log.warn("域名为空");
            return false;
        }
        
        // 检查域名是否已存在
        AdminDomainInfo existingDomain = baseMapper.findByDomain(domainInfo.getDomain());
        if (existingDomain != null) {
            log.warn("域名已存在：{}", domainInfo.getDomain());
            return false;
        }
        
        // 设置创建时间
        domainInfo.setCreateTime(LocalDateTime.now());
        
        return this.save(domainInfo);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateDomainInfo(AdminDomainInfo domainInfo) {
        log.info("更新域名信息，ID：{}", domainInfo.getId());
        
        // 参数验证
        if (domainInfo.getId() == null) {
            log.warn("域名ID不能为空");
            return false;
        }
        
        // 检查域名是否存在
        AdminDomainInfo existingDomain = this.getById(domainInfo.getId());
        if (existingDomain == null) {
            log.warn("域名不存在，ID：{}", domainInfo.getId());
            return false;
        }
        
        // 检查域名是否已被其他记录使用
        if (StringUtils.hasText(domainInfo.getDomain()) && 
                !domainInfo.getDomain().equals(existingDomain.getDomain())) {
            AdminDomainInfo domainByDomain = baseMapper.findByDomain(domainInfo.getDomain());
            if (domainByDomain != null) {
                log.warn("域名已存在：{}", domainInfo.getDomain());
                return false;
            }
        }
        
        // 设置修改时间
        domainInfo.setModifyTime(LocalDateTime.now());
        
        return this.updateById(domainInfo);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteDomainInfo(Integer id) {
        log.info("删除域名信息，ID：{}", id);
        
        if (id == null) {
            log.warn("域名ID不能为空");
            return false;
        }
        
        // 检查域名是否存在
        /*if (!this.existsById(id)) {
            log.warn("域名不存在，ID：{}", id);
            return false;
        }*/
        
        return this.removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteDomainInfoBatch(List<Integer> ids) {
        log.info("批量删除域名信息，ID列表：{}", ids);
        
        if (ids == null || ids.isEmpty()) {
            log.warn("ID列表为空");
            return false;
        }
        
        // 检查所有域名是否存在
        List<AdminDomainInfo> domainList = this.listByIds(ids);
        if (domainList.size() != ids.size()) {
            log.warn("部分域名不存在");
            return false;
        }
        
        return this.removeByIds(ids);
    }
}