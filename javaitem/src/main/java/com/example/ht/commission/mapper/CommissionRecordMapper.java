package com.example.ht.commission.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.commission.entity.CommissionRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 佣金记录Mapper
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Mapper
public interface CommissionRecordMapper extends BaseMapper<CommissionRecord> {

    /**
     * 分页查询用户佣金记录（带用户信息）
     */
    IPage<java.util.Map<String, Object>> selectEarningsPage(
            Page<?> page,
            @Param("userId") Long userId,
            @Param("commissionType") String commissionType,
            @Param("sourceType") Integer sourceType,
            @Param("sourceTypes") List<Integer> sourceTypes,
            @Param("status") Integer status,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime
    );

    /**
     * 查询代理商卡密相关收益（source_type = 5, 6, 7）
     */
    IPage<java.util.Map<String, Object>> selectAgentCardEarningsPage(
            Page<?> page,
            @Param("userId") Long userId,
            @Param("sourceTypes") List<Integer> sourceTypes,
            @Param("status") Integer status,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime
    );

    /**
     * 统计代理商卡密相关收益总额
     */
    BigDecimal sumAgentCardEarnings(
            @Param("userId") Long userId,
            @Param("sourceTypes") List<Integer> sourceTypes,
            @Param("status") Integer status,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime
    );
    /**
     * 统计用户累计佣金（包含待结算和已结算）
     */
    @Select("SELECT COALESCE(SUM(commission_amount), 0) FROM commission_record " +
            "WHERE user_id = #{userId} AND status IN (0, 1)")
    BigDecimal sumTotalCommission(@Param("userId") Long userId);
    /**
     * 统计用户本月佣金
     */
    @Select("SELECT COALESCE(SUM(commission_amount), 0) FROM commission_record " +
            "WHERE user_id = #{userId} AND status = 1 " +
            "AND DATE_FORMAT(create_time, '%Y-%m') = DATE_FORMAT(NOW(), '%Y-%m')")
    BigDecimal sumMonthCommission(@Param("userId") Long userId);

    /**
     * 统计用户今日佣金
     */
    @Select("SELECT COALESCE(SUM(commission_amount), 0) FROM commission_record " +
            "WHERE user_id = #{userId} AND status = 1 " +
            "AND DATE(create_time) = CURDATE()")
    BigDecimal sumTodayCommission(@Param("userId") Long userId);

    /**
     * 统计用户待结算佣金
     */
    @Select("SELECT COALESCE(SUM(commission_amount), 0) FROM commission_record " +
            "WHERE user_id = #{userId} AND status = 0")
    BigDecimal sumPendingCommission(@Param("userId") Long userId);

    /**
     * 根据订单号查询佣金记录
     */
    @Select("SELECT * FROM commission_record WHERE order_no = #{orderNo}")
    java.util.List<CommissionRecord> selectByOrderNo(@Param("orderNo") String orderNo);

    /**
     * 统计指定时间段佣金总额
     */
    @Select("SELECT COALESCE(SUM(commission_amount), 0) FROM commission_record " +
            "WHERE status = 1 AND create_time >= #{startTime} AND create_time < #{endTime}")
    BigDecimal sumCommissionByDate(@Param("startTime") java.time.LocalDateTime startTime, @Param("endTime") java.time.LocalDateTime endTime);

    /**
     * 统计指定时间段直推佣金
     */
    @Select("SELECT COALESCE(SUM(commission_amount), 0) FROM commission_record " +
            "WHERE status = 1 AND commission_type = 'DIRECT' AND create_time >= #{startTime} AND create_time < #{endTime}")
    BigDecimal sumDirectCommissionByDate(@Param("startTime") java.time.LocalDateTime startTime, @Param("endTime") java.time.LocalDateTime endTime);

    /**
     * 统计指定时间段间推佣金
     */
    @Select("SELECT COALESCE(SUM(commission_amount), 0) FROM commission_record " +
            "WHERE status = 1 AND commission_type = 'INDIRECT' AND create_time >= #{startTime} AND create_time < #{endTime}")
    BigDecimal sumIndirectCommissionByDate(@Param("startTime") java.time.LocalDateTime startTime, @Param("endTime") java.time.LocalDateTime endTime);

    /**
     * 统计指定时间段结算佣金笔数
     */
    @Select("SELECT COUNT(*) FROM commission_record " +
            "WHERE status = 1 AND create_time >= #{startTime} AND create_time < #{endTime}")
    Integer countSettledCommissionByDate(@Param("startTime") java.time.LocalDateTime startTime, @Param("endTime") java.time.LocalDateTime endTime);

    /**
     * 统计指定时间段活跃推荐人数
     */
    @Select("SELECT COUNT(DISTINCT user_id) FROM commission_record " +
            "WHERE status = 1 AND create_time >= #{startTime} AND create_time < #{endTime}")
    Integer countActiveReferrersByDate(@Param("startTime") java.time.LocalDateTime startTime, @Param("endTime") java.time.LocalDateTime endTime);

    /**
     * 分页查询待结算佣金记录（优化版本）
     */
    @Select("SELECT * FROM commission_record " +
            "WHERE status = 0 " +
            "AND (expected_settle_time IS NULL OR expected_settle_time <= NOW()) " +
            "ORDER BY create_time ASC, id ASC " +
            "LIMIT #{offset}, #{limit}")
    java.util.List<CommissionRecord> selectPendingCommissionsPage(@Param("offset") Integer offset, @Param("limit") Integer limit);

    /**
     * 分页查询待结算佣金记录（按用户分组优化）
     */
    @Select("SELECT * FROM commission_record " +
            "WHERE status = 0 " +
            "AND (expected_settle_time IS NULL OR expected_settle_time <= NOW()) " +
            "ORDER BY user_id ASC, create_time ASC " +
            "LIMIT #{offset}, #{limit}")
    java.util.List<CommissionRecord> selectPendingCommissionsPageByUser(@Param("offset") Integer offset, @Param("limit") Integer limit);

    /**
     * 批量更新佣金记录状态
     */
    @org.apache.ibatis.annotations.Update("<script>" +
            "UPDATE commission_record SET status = 1, settle_time = NOW(), update_time = NOW() " +
            "WHERE id IN " +
            "<foreach collection='recordIds' item='recordId' open='(' separator=',' close=')'>" +
            "#{recordId}" +
            "</foreach>" +
            "</script>")
    int batchUpdateSettledStatus(@Param("recordIds") java.util.List<Long> recordIds);

    /**
     * 单用户批量更新佣金记录状态（优化版本）
     */
    @org.apache.ibatis.annotations.Update("<script>" +
            "UPDATE commission_record SET " +
            "status = 1, settle_time = NOW(), update_time = NOW() " +
            "WHERE user_id = #{userId} AND status = 0 AND id IN " +
            "<foreach collection='recordIds' item='recordId' open='(' separator=',' close=')'>" +
            "#{recordId}" +
            "</foreach>" +
            "</script>")
    int batchUpdateSettledStatusByUser(@Param("userId") Long userId, @Param("recordIds") java.util.List<Long> recordIds);
}

