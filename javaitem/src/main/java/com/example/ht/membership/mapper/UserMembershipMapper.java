package com.example.ht.membership.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.membership.entity.UserMembership;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 用户会员记录 Mapper 接口
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Mapper
public interface UserMembershipMapper extends BaseMapper<UserMembership> {

    /**
     * 根据用户ID查询会员记录列表
     *
     * @param userId 用户ID
     * @return 会员记录列表
     * @author BlackJack
     * @date 2026-01-12
     */
    @Select("SELECT * FROM user_membership WHERE user_id = #{userId} ORDER BY create_time DESC")
    List<UserMembership> selectByUserId(@Param("userId") Long userId);

    /**
     * 根据用户ID查询当前生效的会员记录
     *
     * @param userId 用户ID
     * @return 当前生效的会员记录
     * @author BlackJack
     * @date 2026-01-12
     */
    @Select("SELECT * FROM user_membership WHERE user_id = #{userId} AND status = 1 ORDER BY end_time DESC LIMIT 1")
    UserMembership selectActiveByUserId(@Param("userId") Long userId);

    /**
     * 查询已过期但状态仍为生效中的会员记录
     */
    @Select("SELECT * FROM user_membership WHERE status = 1 AND end_time <= NOW()")
    List<UserMembership> selectExpiredActiveMemberships();

    /**
     * 批量标记过期
     */
    @Update("<script>UPDATE user_membership SET status = 0, update_time = NOW() " +
            "WHERE id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    int batchMarkExpired(@Param("ids") List<Long> ids);
}
