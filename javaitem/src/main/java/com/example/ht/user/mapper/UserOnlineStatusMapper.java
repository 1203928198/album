package com.example.ht.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.user.entity.UserOnlineStatus;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 用户在线状态 Mapper 接口
 */
@Mapper
public interface UserOnlineStatusMapper extends BaseMapper<UserOnlineStatus> {

    /**
     * 根据用户ID和会话ID查询会话记录
     */
    @Select("SELECT * FROM user_online_status WHERE user_id = #{userId} AND session_key = #{sessionId}")
    UserOnlineStatus selectByUserIdAndSession(@Param("userId") Long userId, @Param("sessionId") String sessionId);

    /**
     * 查询过期的会话记录
     */
    @Select("SELECT * FROM user_online_status WHERE last_active_time < #{expireTime} OR online_status = 0")
    List<UserOnlineStatus> selectExpiredSessions(@Param("expireTime") LocalDateTime expireTime);

    /**
     * 统计不同在线用户数量（去重统计）
     */
    @Select("SELECT COUNT(DISTINCT user_id) FROM user_online_status " +
            "WHERE online_status = 1 AND last_active_time >= #{validTime}")
    int selectDistinctOnlineUsersCount(@Param("validTime") LocalDateTime validTime);

    /**
     * 批量查询在线用户ID列表
     */
    @Select({
            "<script>",
            "SELECT DISTINCT user_id FROM user_online_status ",
            "WHERE user_id IN ",
            "<foreach collection='userIds' item='userId' open='(' separator=',' close=')'>",
            "#{userId}",
            "</foreach>",
            "AND online_status = 1 AND last_active_time >= #{validTime}",
            "</script>"
    })
    List<Long> selectOnlineUserIds(@Param("userIds") List<Long> userIds,
                                   @Param("validTime") LocalDateTime validTime);

    /**
     * 按客户端类型统计在线用户数量
     */
    @Select("SELECT client_type, COUNT(DISTINCT user_id) as count FROM user_online_status " +
            "WHERE online_status = 1 AND last_active_time >= #{validTime} " +
            "GROUP BY client_type")
    Map<String, Integer> selectOnlineUsersCountByClientType(@Param("validTime") LocalDateTime validTime);

    /**
     * 根据用户ID删除所有会话（除当前会话外）
     */
    @Select({
            "<script>",
            "DELETE FROM user_online_status WHERE user_id = #{userId}",
            "<if test='currentSessionId != null'>",
            "AND session_key != #{currentSessionId}",
            "</if>",
            "</script>"
    })
    int deleteByUserIdExcludeSession(@Param("userId") Long userId,
                                     @Param("currentSessionId") String currentSessionId);
}