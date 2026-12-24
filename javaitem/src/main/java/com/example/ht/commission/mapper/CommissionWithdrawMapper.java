package com.example.ht.commission.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.commission.entity.CommissionWithdraw;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 佣金提现Mapper
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Mapper
public interface CommissionWithdrawMapper extends BaseMapper<CommissionWithdraw> {

    /**
     * 分页查询用户提现记录
     */
    IPage<CommissionWithdraw> selectWithdrawPage(
            Page<?> page,
            @Param("userId") Long userId,
            @Param("status") Integer status
    );

    /**
     * 统计指定时间段提现申请笔数
     */
    @org.apache.ibatis.annotations.Select("SELECT COUNT(*) FROM commission_withdraw WHERE create_time >= #{startTime} AND create_time < #{endTime}")
    Integer countWithdrawByDate(@Param("startTime") java.time.LocalDateTime startTime, @Param("endTime") java.time.LocalDateTime endTime);

    /**
     * 统计指定时间段提现申请金额
     */
    @org.apache.ibatis.annotations.Select("SELECT COALESCE(SUM(withdraw_amount), 0) FROM commission_withdraw WHERE create_time >= #{startTime} AND create_time < #{endTime}")
    java.math.BigDecimal sumWithdrawAmountByDate(@Param("startTime") java.time.LocalDateTime startTime, @Param("endTime") java.time.LocalDateTime endTime);

    /**
     * 统计指定时间段提现完成笔数
     */
    @org.apache.ibatis.annotations.Select("SELECT COUNT(*) FROM commission_withdraw WHERE status = 2 AND create_time >= #{startTime} AND create_time < #{endTime}")
    Integer countCompletedWithdrawByDate(@Param("startTime") java.time.LocalDateTime startTime, @Param("endTime") java.time.LocalDateTime endTime);

    /**
     * 统计指定时间段提现完成金额
     */
    @org.apache.ibatis.annotations.Select("SELECT COALESCE(SUM(withdraw_amount), 0) FROM commission_withdraw WHERE status = 2 AND create_time >= #{startTime} AND create_time < #{endTime}")
    java.math.BigDecimal sumCompletedWithdrawAmountByDate(@Param("startTime") java.time.LocalDateTime startTime, @Param("endTime") java.time.LocalDateTime endTime);
}

