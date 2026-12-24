package com.example.ht.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.entity.OrderComplaint;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

/**
 * 售后投诉Mapper
 *
 * @author ht
 * @since 2025-12-02
 */
@Mapper
public interface OrderComplaintMapper extends BaseMapper<OrderComplaint> {

    /**
     * 获取投诉总数
     */
    Long selectComplaintCount();

    /**
     * 获取已判决的投诉数
     */
    Long selectJudgedComplaintCount();

    /**
     * 获取指定时间范围内的投诉数
     */
    Long selectComplaintCountByTimeRange(@Param("startTime") LocalDateTime startTime,
                                         @Param("endTime") LocalDateTime endTime);

    /**
     * 获取指定时间范围内已判决的投诉数
     */
    Long selectJudgedComplaintCountByTimeRange(@Param("startTime") LocalDateTime startTime,
                                               @Param("endTime") LocalDateTime endTime);
}
