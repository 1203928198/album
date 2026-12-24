package com.example.ht.newdata.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.newdata.entity.AdminMemberAgentCard;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface AdminMemberAgentCardMapper extends BaseMapper<AdminMemberAgentCard> {
    @Select("select * from admin_member_agent_card where member_id = #{memberId}")
    List<AdminMemberAgentCard> findByMemberId(Integer memberId);

    @Select("select * from admin_member_agent_card where member_id = #{memberId}")
    IPage<AdminMemberAgentCard> selectUserCards(IPage<AdminMemberAgentCard> page,
                                                @Param("memberId") Long memberId);
    
    @Select("select * from admin_member_agent_card where agent_id = #{agentId}")
    List<AdminMemberAgentCard> findByAgentId(Integer agentId);
    
    @Select("select * from admin_member_agent_card where member_id = #{memberId} and agent_id = #{agentId}")
    AdminMemberAgentCard findByMemberIdAndAgentId(Integer memberId, Integer agentId);
}