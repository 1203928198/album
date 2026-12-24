package com.example.ht.membership.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.membership.entity.UserAgent;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 代理商信息 Mapper 接口
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Mapper
public interface UserAgentMapper extends BaseMapper<UserAgent> {

    /**
     * 根据用户ID查询代理商信息
     *
     * @param userId 用户ID
     * @return 代理商信息
     * @author BlackJack
     * @date 2026-01-12
     */
    @Select("SELECT * FROM user_agent WHERE user_id = #{userId} AND status = 1")
    UserAgent selectByUserId(@Param("userId") Long userId);

    /**
     * 查询已过期但状态仍为启用的代理商记录（expire_time 为 NULL 表示永久，不处理）
     */
    @Select("SELECT * FROM user_agent WHERE status = 1 AND expire_time IS NOT NULL AND expire_time <= NOW()")
    List<UserAgent> selectExpiredActiveAgents();

    /**
     * 批量标记过期
     */
    @Update("<script>UPDATE user_agent SET status = 0, update_time = NOW() " +
            "WHERE id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    int batchMarkExpired(@Param("ids") List<Long> ids);
}
