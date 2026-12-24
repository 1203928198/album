package com.example.ht.commission.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.commission.entity.CommissionDailyStats;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;

/**
 * 佣金每日统计Mapper
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Mapper
public interface CommissionDailyStatsMapper extends BaseMapper<CommissionDailyStats> {

    /**
     * 查询指定日期的统计数据
     */
    @Select("SELECT * FROM commission_daily_stats WHERE stat_date = #{statDate}")
    CommissionDailyStats selectByStatDate(@Param("statDate") LocalDate statDate);

    /**
     * 查询最近N天的统计数据
     */
    @Select("SELECT * FROM commission_daily_stats WHERE stat_date >= #{startDate} ORDER BY stat_date DESC LIMIT #{days}")
    java.util.List<CommissionDailyStats> selectRecentStats(@Param("startDate") LocalDate startDate, @Param("days") Integer days);
}
