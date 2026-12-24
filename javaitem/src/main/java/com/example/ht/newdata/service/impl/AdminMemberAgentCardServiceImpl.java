package com.example.ht.newdata.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.newdata.entity.AdminMemberAgentCard;
import com.example.ht.newdata.mapper.AdminMemberAgentCardMapper;
import com.example.ht.newdata.service.AdminMemberAgentCardService;
import com.example.ht.common.PageResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 会员-代理商卡密关联表Service实现类
 */
@Slf4j
@Service
public class AdminMemberAgentCardServiceImpl extends ServiceImpl<AdminMemberAgentCardMapper, AdminMemberAgentCard> implements AdminMemberAgentCardService {

    @Override
    public PageResult<AdminMemberAgentCard> getMemberAgentCardList(Integer page, Integer pageSize) {
        log.info("查询会员-代理商卡密关联列表，页码：{}，每页数量：{}", page, pageSize);
        
        LambdaQueryWrapper<AdminMemberAgentCard> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.orderByDesc(AdminMemberAgentCard::getUpdateTime);
        
        IPage<AdminMemberAgentCard> pageResult = this.page(new Page<>(page, pageSize), queryWrapper);
        
        return new PageResult<>(pageResult.getRecords(), pageResult.getTotal(), pageResult.getSize(), pageResult.getCurrent());
    }

    @Override
    public List<AdminMemberAgentCard> getByMemberId(Integer memberId) {
        log.info("根据会员ID查询关联列表，会员ID：{}", memberId);
        return baseMapper.findByMemberId(memberId);
    }

    @Override
    public List<AdminMemberAgentCard> getByAgentId(Integer agentId) {
        log.info("根据代理商ID查询关联列表，代理商ID：{}", agentId);
        return baseMapper.findByAgentId(agentId);
    }

    @Override
    public AdminMemberAgentCard getByMemberIdAndAgentId(Integer memberId, Integer agentId) {
        log.info("根据会员ID和代理商ID查询关联信息，会员ID：{}，代理商ID：{}", memberId, agentId);
        return baseMapper.findByMemberIdAndAgentId(memberId, agentId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean addMemberAgentCard(AdminMemberAgentCard memberAgentCard) {
        log.info("添加会员-代理商卡密关联，会员ID：{}，代理商ID：{}", memberAgentCard.getMemberId(), memberAgentCard.getAgentId());
        return this.save(memberAgentCard);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateCardCount(Integer id, Integer cardCount) {
        log.info("更新卡密数量，记录ID：{}，卡密数量：{}", id, cardCount);
        AdminMemberAgentCard memberAgentCard = new AdminMemberAgentCard();
        memberAgentCard.setId(id);
        memberAgentCard.setCardCount(cardCount);
        return this.updateById(memberAgentCard);
    }
}