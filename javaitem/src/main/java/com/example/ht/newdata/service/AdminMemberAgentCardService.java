package com.example.ht.newdata.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.ht.newdata.entity.AdminMemberAgentCard;
import com.example.ht.common.PageResult;

import java.util.List;

/**
 * 会员-代理商卡密关联表Service接口
 */
public interface AdminMemberAgentCardService extends IService<AdminMemberAgentCard> {
    
    /**
     * 分页查询会员-代理商卡密关联列表
     * 
     * @param page 页码
     * @param pageSize 每页数量
     * @return 关联列表
     */
    PageResult<AdminMemberAgentCard> getMemberAgentCardList(Integer page, Integer pageSize);
    
    /**
     * 根据会员ID查询关联列表
     * 
     * @param memberId 会员ID
     * @return 关联列表
     */
    List<AdminMemberAgentCard> getByMemberId(Integer memberId);
    
    /**
     * 根据代理商ID查询关联列表
     * 
     * @param agentId 代理商ID
     * @return 关联列表
     */
    List<AdminMemberAgentCard> getByAgentId(Integer agentId);
    
    /**
     * 根据会员ID和代理商ID查询关联信息
     * 
     * @param memberId 会员ID
     * @param agentId 代理商ID
     * @return 关联信息
     */
    AdminMemberAgentCard getByMemberIdAndAgentId(Integer memberId, Integer agentId);
    
    /**
     * 添加会员-代理商卡密关联
     * 
     * @param memberAgentCard 关联信息
     * @return 是否成功
     */
    boolean addMemberAgentCard(AdminMemberAgentCard memberAgentCard);
    
    /**
     * 更新卡密数量
     * 
     * @param id 记录ID
     * @param cardCount 卡密数量
     * @return 是否成功
     */
    boolean updateCardCount(Integer id, Integer cardCount);
}