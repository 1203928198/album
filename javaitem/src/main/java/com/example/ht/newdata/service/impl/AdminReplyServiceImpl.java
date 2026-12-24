package com.example.ht.newdata.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.newdata.entity.AdminReply;
import com.example.ht.newdata.mapper.AdminReplyMapper;
import com.example.ht.newdata.service.AdminReplyService;
import com.example.ht.common.PageResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 自动回复信息表Service实现类
 */
@Slf4j
@Service
public class AdminReplyServiceImpl extends ServiceImpl<AdminReplyMapper, AdminReply> implements AdminReplyService {

    @Override
    public PageResult<AdminReply> getReplyList(Integer page, Integer pageSize) {
        log.info("查询回复列表，页码：{}，每页数量：{}", page, pageSize);
        
        LambdaQueryWrapper<AdminReply> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AdminReply::getDeleted, 0);
        queryWrapper.orderByDesc(AdminReply::getIsTop)
                   .orderByDesc(AdminReply::getCreateTime)
                   .orderByDesc(AdminReply::getUpdateTime);

        IPage<AdminReply> pageResult = this.page(new Page<>(page, pageSize), queryWrapper);
        
        return new PageResult<>(pageResult.getRecords(), pageResult.getTotal(), pageResult.getSize(), pageResult.getCurrent());
    }

    @Override
    public List<AdminReply> getTopReplies() {
        log.info("获取置顶回复列表");
        return baseMapper.findTopReplies();
    }

    @Override
    public List<AdminReply> getLatestReplies(Integer limit) {
        log.info("获取最新回复列表，数量限制：{}", limit);
        return baseMapper.findLatestReplies(limit);
    }

    @Transactional
    @Override
    public boolean addReply(AdminReply reply) {
        log.info("添加回复：{}", reply);
        reply.setCreateTime(LocalDateTime.now());
        reply.setUpdateTime(LocalDateTime.now());
        reply.setDeleted(0);
        return this.save(reply);
    }

    @Transactional
    @Override
    public boolean updateReply(AdminReply reply) {
        log.info("更新回复：{}", reply);
        AdminReply oldReply = this.getById(reply.getId());
        if (oldReply == null || oldReply.getDeleted() == 1) {
            log.warn("回复不存在或已删除，ID：{}", reply.getId());
            return false;
        }
        
        reply.setUpdateTime(LocalDateTime.now());
        return this.updateById(reply);
    }

    @Transactional
    @Override
    public boolean setReplyTop(Integer id, Integer isTop) {
        log.info("设置回复置顶状态，ID：{}，是否置顶：{}", id, isTop);
        
        AdminReply reply = this.getById(id);
        if (reply == null || reply.getDeleted() == 1) {
            log.warn("回复不存在或已删除，ID：{}", id);
            return false;
        }
        
        reply.setIsTop(isTop);
        reply.setUpdateTime(LocalDateTime.now());
        
        return this.updateById(reply);
    }
}