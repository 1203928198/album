package com.example.ht.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.entity.ShareLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;

/**
 * 分享日志Mapper
 *
 * @author ht
 * @since 2025-12-02
 */
@Mapper
public interface ShareLogMapper extends BaseMapper<ShareLog> {

    /**
     * 获取指定日期的分享次数
     */
    Long selectShareCount(@Param("statDate") LocalDate statDate);

    /**
     * 获取指定日期的朋友圈分享次数
     */
    Long selectMomentsShareCount(@Param("statDate") LocalDate statDate);

    /**
     * 获取总分享次数（所有时间）
     */
    Long selectTotalShareCount();

    /**
     * 获取总朋友圈分享次数（所有时间）
     */
    Long selectTotalMomentsShareCount();

    /**
     * 获取指定日期的分享人数
     */
    Long selectShareUserCount(@Param("statDate") LocalDate statDate);
}
