package com.example.ht.membership.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.membership.entity.AgentPackageCardConfig;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 代理商套餐卡密配置 Mapper 接口
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Mapper
public interface AgentPackageCardConfigMapper extends BaseMapper<AgentPackageCardConfig> {

    /**
     * 根据代理商套餐ID查询卡密配置列表
     *
     * @param agentPackageId 代理商套餐ID
     * @return 卡密配置列表
     * @author BlackJack
     * @date 2026-01-12
     */
    @Select("SELECT * FROM agent_package_card_config WHERE agent_package_id = #{agentPackageId}")
    List<AgentPackageCardConfig> selectByAgentPackageId(@Param("agentPackageId") Long agentPackageId);

    /**
     * 根据代理商套餐ID删除卡密配置
     *
     * @param agentPackageId 代理商套餐ID
     * @return 删除的记录数
     * @author BlackJack
     * @date 2026-01-12
     */
    @Delete("DELETE FROM agent_package_card_config WHERE agent_package_id = #{agentPackageId}")
    int deleteByAgentPackageId(@Param("agentPackageId") Long agentPackageId);
}
