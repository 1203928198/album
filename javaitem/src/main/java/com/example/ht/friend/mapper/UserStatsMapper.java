package com.example.ht.friend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.friend.entity.UserStats;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 用户统计信息 Mapper 接口
 * 
 * @author ht
 * @since 2025-08-29
 */
@Mapper
public interface UserStatsMapper extends BaseMapper<UserStats> {

    /**
     * 增加关注数量
     * 
     * @param userId 用户ID
     * @return 影响行数
     */
    int increaseFollowCount(@Param("userId") Long userId);

    /**
     * 减少关注数量
     * 
     * @param userId 用户ID
     * @return 影响行数
     */
    int decreaseFollowCount(@Param("userId") Long userId);

    /**
     * 增加粉丝数量
     * 
     * @param userId 用户ID
     * @return 影响行数
     */
    int increaseFansCount(@Param("userId") Long userId);

    /**
     * 减少粉丝数量
     * 
     * @param userId 用户ID
     * @return 影响行数
     */
    int decreaseFansCount(@Param("userId") Long userId);

    /**
     * 增加相互关注数量
     * 
     * @param userId 用户ID
     * @return 影响行数
     */
    int increaseMutualFollowCount(@Param("userId") Long userId);

    /**
     * 减少相互关注数量
     * 
     * @param userId 用户ID
     * @return 影响行数
     */
    int decreaseMutualFollowCount(@Param("userId") Long userId);

    /**
     * 增加今日关注数量
     * 
     * @param userId 用户ID
     * @return 影响行数
     */
    int increaseTodayFollowCount(@Param("userId") Long userId);

    /**
     * 重置今日关注数量（每日定时任务使用）
     * 
     * @return 影响行数
     */
    int resetTodayFollowCount();

    /**
     * 初始化用户统计数据
     * 
     * @param userId 用户ID
     * @return 影响行数
     */
    int initUserStats(@Param("userId") Long userId);
}