package com.example.ht.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.entity.BaseVisitCountAdjustLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 店铺人气基数调整日志 Mapper
 *
 * @author ht
 * @since 2026-07-11
 */
@Mapper
public interface BaseVisitCountAdjustLogMapper extends BaseMapper<BaseVisitCountAdjustLog> {

    List<BaseVisitCountAdjustLog> selectHistoryPage(
            @Param("offset") long offset,
            @Param("limit") int limit,
            @Param("keyword") String keyword,
            @Param("userId") Long userId,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);

    long selectHistoryCount(
            @Param("keyword") String keyword,
            @Param("userId") Long userId,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);
}
