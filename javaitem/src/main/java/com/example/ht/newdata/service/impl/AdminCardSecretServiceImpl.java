package com.example.ht.newdata.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.newdata.entity.AdminCardSecret;
import com.example.ht.newdata.mapper.AdminCardSecretMapper;
import com.example.ht.newdata.service.AdminCardSecretService;
import com.example.ht.common.PageResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 卡密信息表Service实现类
 */
@Slf4j
@Service
public class AdminCardSecretServiceImpl extends ServiceImpl<AdminCardSecretMapper, AdminCardSecret> implements AdminCardSecretService {

    @Override
    public PageResult<AdminCardSecret> getCardSecretList(Integer page, Integer pageSize, Integer isActivated) {
        log.info("查询卡密列表，页码：{}，每页数量：{}，激活状态：{}", page, pageSize, isActivated);
        
        LambdaQueryWrapper<AdminCardSecret> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AdminCardSecret::getDeleted, 0);
        
        if (isActivated != null) {
            queryWrapper.eq(AdminCardSecret::getIsActivated, isActivated);
        }
        
        queryWrapper.orderByDesc(AdminCardSecret::getCreateTime);
        
        IPage<AdminCardSecret> pageResult = this.page(new Page<>(page, pageSize), queryWrapper);
        
        return new PageResult<>(pageResult.getRecords(), pageResult.getTotal(), pageResult.getSize(), pageResult.getCurrent());
    }

    @Override
    public AdminCardSecret getCardSecretByCardAccount(String cardAccount) {
        log.info("根据卡密账户查询卡密信息，卡密账户：{}", cardAccount);
        return baseMapper.findByCardAccount(cardAccount);
    }

    @Override
    public List<AdminCardSecret> getCardSecretsByUserId(Integer userId) {
        log.info("根据用户ID查询卡密列表，用户ID：{}", userId);
        return baseMapper.findByUserId(userId);
    }

    @Transactional
    @Override
    public boolean addCardSecret(AdminCardSecret cardSecret) {
        log.info("添加卡密：{}", cardSecret);
        // 检查卡密账户是否已存在
        AdminCardSecret existingCard = this.getCardSecretByCardAccount(cardSecret.getCardAccount());
        if (existingCard != null) {
            log.warn("卡密账户已存在：{}", cardSecret.getCardAccount());
            return false;
        }
        
        cardSecret.setCreateTime(LocalDateTime.now());
        cardSecret.setUpdateTime(LocalDateTime.now());
        cardSecret.setDeleted(0);
        cardSecret.setIsActivated(0);
        return this.save(cardSecret);
    }

    @Transactional
    @Override
    public boolean batchAddCardSecrets(List<AdminCardSecret> cardSecrets) {
        log.info("批量添加卡密，数量：{}", cardSecrets.size());
        
        for (AdminCardSecret cardSecret : cardSecrets) {
            // 检查卡密账户是否已存在
            AdminCardSecret existingCard = this.getCardSecretByCardAccount(cardSecret.getCardAccount());
            if (existingCard != null) {
                log.warn("卡密账户已存在：{}", cardSecret.getCardAccount());
                return false;
            }
            
            cardSecret.setCreateTime(LocalDateTime.now());
            cardSecret.setUpdateTime(LocalDateTime.now());
            cardSecret.setDeleted(0);
            cardSecret.setIsActivated(0);
        }
        
        return this.saveBatch(cardSecrets);
    }

    @Transactional
    @Override
    public boolean activateCardSecret(String cardAccount, Long userId) {
        log.info("激活卡密，卡密账户：{}，用户ID：{}", cardAccount, userId);
        
        AdminCardSecret cardSecret = this.getCardSecretByCardAccount(cardAccount);
        if (cardSecret == null || cardSecret.getDeleted() == 1) {
            log.warn("卡密不存在或已删除，卡密账户：{}", cardAccount);
            return false;
        }
        
        if (cardSecret.getIsActivated() == 1) {
            log.warn("卡密已激活，卡密账户：{}", cardAccount);
            return false;
        }
        
        cardSecret.setIsActivated(1);
        cardSecret.setUserId(userId);
        cardSecret.setUpdateTime(LocalDateTime.now());
        
        return this.updateById(cardSecret);
    }

    @Override
    public List<AdminCardSecret> getCardSecretsByActivatedStatus(Integer isActivated) {
        log.info("根据激活状态查询卡密列表，激活状态：{}", isActivated);
        return baseMapper.findByActivatedStatus(isActivated);
    }
    
    @Override
    public PageResult<AdminCardSecret> getCardSecretsByAgentId(Long agentId, Integer page, Integer pageSize, Integer isActivated) {
        log.info("根据代理商套餐ID查询卡密列表，代理商套餐ID：{}，页码：{}，激活状态：{}", agentId, page, isActivated);
        
        LambdaQueryWrapper<AdminCardSecret> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AdminCardSecret::getDeleted, 0);
        queryWrapper.eq(AdminCardSecret::getAgentId, agentId);
        
        if (isActivated != null) {
            queryWrapper.eq(AdminCardSecret::getIsActivated, isActivated);
        }
        
        queryWrapper.orderByDesc(AdminCardSecret::getCreateTime);
        
        IPage<AdminCardSecret> pageResult = this.page(new Page<>(page, pageSize), queryWrapper);
        
        return new PageResult<>(pageResult.getRecords(), pageResult.getTotal(), pageResult.getSize(), pageResult.getCurrent());
    }
    
    @Override
    public PageResult<AdminCardSecret> getCardSecretsByMemberId(Long memberId, Integer page, Integer pageSize, Integer isActivated) {
        log.info("根据会员套餐ID查询卡密列表，会员套餐ID：{}，页码：{}，激活状态：{}", memberId, page, isActivated);
        
        LambdaQueryWrapper<AdminCardSecret> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AdminCardSecret::getDeleted, 0);
        queryWrapper.eq(AdminCardSecret::getMemberId, memberId);
        
        if (isActivated != null) {
            queryWrapper.eq(AdminCardSecret::getIsActivated, isActivated);
        }
        
        queryWrapper.orderByDesc(AdminCardSecret::getCreateTime);
        
        IPage<AdminCardSecret> pageResult = this.page(new Page<>(page, pageSize), queryWrapper);
        
        return new PageResult<>(pageResult.getRecords(), pageResult.getTotal(), pageResult.getSize(), pageResult.getCurrent());
    }
    
    @Override
    public List<AdminCardSecret> getCardSecretsForExport(Long agentId, Long memberId, Long userId, Integer isActivated) {
        log.info("查询导出卡密列表，代理商套餐ID：{}，会员套餐ID：{}，用户ID：{}，激活状态：{}", 
            agentId, memberId, userId, isActivated);
        
        LambdaQueryWrapper<AdminCardSecret> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AdminCardSecret::getDeleted, 0);
        
        if (agentId != null) {
            queryWrapper.eq(AdminCardSecret::getAgentId, agentId);
        }
        if (memberId != null) {
            queryWrapper.eq(AdminCardSecret::getMemberId, memberId);
        }
        if (userId != null) {
            queryWrapper.eq(AdminCardSecret::getUserId, userId);
        }
        if (isActivated != null) {
            queryWrapper.eq(AdminCardSecret::getIsActivated, isActivated);
        }
        
        queryWrapper.orderByDesc(AdminCardSecret::getCreateTime);
        
        return this.list(queryWrapper);
    }
    
    @Override
    public long countByCondition(Long agentId, Long memberId, Long userId, Integer isActivated) {
        LambdaQueryWrapper<AdminCardSecret> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AdminCardSecret::getDeleted, 0);
        
        if (agentId != null) {
            queryWrapper.eq(AdminCardSecret::getAgentId, agentId);
        }
        if (memberId != null) {
            queryWrapper.eq(AdminCardSecret::getMemberId, memberId);
        }
        if (userId != null) {
            queryWrapper.eq(AdminCardSecret::getUserId, userId);
        }
        if (isActivated != null) {
            queryWrapper.eq(AdminCardSecret::getIsActivated, isActivated);
        }
        
        return this.count(queryWrapper);
    }
}