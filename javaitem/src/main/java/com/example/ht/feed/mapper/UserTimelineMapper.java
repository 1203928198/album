package com.example.ht.feed.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.feed.entity.UserTimeline;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 用户时间线 Mapper 接口
 * 
 * @author ht
 * @since 2025-08-29
 */
@Mapper
public interface UserTimelineMapper extends BaseMapper<UserTimeline> {

    /**
     * 批量插入时间线数据
     * 
     * @param timelineList 时间线数据列表
     * @return 影响行数
     */
    int batchInsert(@Param("list") List<UserTimeline> timelineList);

    /**
     * 清理用户过期的时间线数据
     * 
     * @param userId 用户ID
     * @param keepDays 保留天数
     * @return 影响行数
     */
    int cleanExpiredTimeline(@Param("userId") Long userId, @Param("keepDays") Integer keepDays);
}