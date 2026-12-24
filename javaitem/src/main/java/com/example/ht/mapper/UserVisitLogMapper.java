package com.example.ht.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.entity.UserVisitLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;

/**
 * 用户访问日志Mapper
 *
 * @author ht
 * @since 2025-12-02
 */
@Mapper
public interface UserVisitLogMapper extends BaseMapper<UserVisitLog> {

    /**
     * 获取指定日期的访问人数（UV）
     */
    Long selectVisitUserCount(@Param("statDate") LocalDate statDate);

    /**
     * 获取指定日期的访问次数（PV）
     */
    Long selectVisitCount(@Param("statDate") LocalDate statDate);

    /**
     * 获取总访问人数（所有时间）
     */
    Long selectTotalVisitUserCount();

    /**
     * 获取总访问次数（所有时间）
     */
    Long selectTotalVisitCount();

    Long selectVisitCountByTypeAndTarget(@Param("visitType") Integer visitType,
                                         @Param("targetId") Long targetId,
                                         @Param("statDate") LocalDate statDate);

    /**
     * 批量插入访问明细（MQ 批量消费端使用，降低大表写放大）
     */
    int batchInsert(@Param("list") java.util.List<UserVisitLog> list);

    /**
     * 按保留周期分批删除过期访问明细（3.2 热表瘦身，一次最多 limit 条）
     */
    int deleteExpired(@Param("cutoff") LocalDate cutoff, @Param("limit") int limit);
}
