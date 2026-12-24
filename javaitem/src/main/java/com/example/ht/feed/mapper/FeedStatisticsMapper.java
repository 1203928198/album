package com.example.ht.feed.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.feed.dto.FeedStatsDTO;
import com.example.ht.feed.entity.FeedStatistics;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;

/**
 * 动态统计 Mapper 接口
 * 
 * @author ht
 * @since 2025-08-29
 */
@Mapper
public interface FeedStatisticsMapper extends BaseMapper<FeedStatistics> {

    /**
     * 获取用户今日统计数据
     * 
     * @param userId 用户ID
     * @return 今日统计数据
     */
    FeedStatsDTO selectTodayStats(@Param("userId") Long userId);

    /**
     * 获取用户指定日期统计数据
     * 
     * @param userId 用户ID
     * @param statDate 统计日期
     * @return 统计数据
     */
    FeedStatsDTO selectStatsByDate(@Param("userId") Long userId, @Param("statDate") LocalDate statDate);

    /**
     * 获取用户累计统计数据
     * 
     * @param userId 用户ID
     * @return 累计统计数据
     */
    FeedStatsDTO selectTotalStats(@Param("userId") Long userId);

    /**
     * 初始化用户今日统计数据
     * 
     * @param userId 用户ID
     * @return 影响行数
     */
    int initTodayStats(@Param("userId") Long userId);

    /**
     * 增加发布动态数
     * 
     * @param userId 用户ID
     * @param feedType 动态类型
     * @return 影响行数
     */
    int incrementPublishCount(@Param("userId") Long userId, @Param("feedType") Integer feedType);

    /**
     * 增加获得互动数（点赞/评论/浏览）
     * 
     * @param userId 用户ID
     * @param interactionType 互动类型
     * @return 影响行数
     */
    int incrementReceivedCount(@Param("userId") Long userId, @Param("interactionType") Integer interactionType);

    /**
     * 统计用户某个时间段的数据
     * 
     * @param userId 用户ID
     * @param startDate 开始日期
     * @param endDate 结束日期
     * @return 统计数据
     */
    @Select("SELECT " +
            "SUM(publish_count) as publishCount, " +
            "SUM(product_publish_count) as productPublishCount, " +
            "SUM(product_purchase_count) as productPurchaseCount, " +
            "SUM(follow_count) as followCount, " +
            "SUM(like_received_count) as likeReceivedCount, " +
            "SUM(comment_received_count) as commentReceivedCount, " +
            "SUM(view_received_count) as viewReceivedCount " +
            "FROM feed_statistics " +
            "WHERE user_id = #{userId} " +
            "AND stat_date BETWEEN #{startDate} AND #{endDate}")
    FeedStatsDTO selectStatsByDateRange(
            @Param("userId") Long userId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );
}