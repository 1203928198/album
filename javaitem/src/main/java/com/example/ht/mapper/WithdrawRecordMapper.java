package com.example.ht.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.entity.WithdrawRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 提现记录Mapper接口
 *
 * @author ht
 * @since 2024-01-01
 */
@Mapper
public interface WithdrawRecordMapper extends BaseMapper<WithdrawRecord> {

    /**
     * 根据提现单号查询记录
     */
    @Select("SELECT * FROM withdraw_record WHERE withdraw_no = #{withdrawNo}")
    WithdrawRecord selectByWithdrawNo(@Param("withdrawNo") String withdrawNo);

    /**
     * 查询用户今日提现总金额（分）
     */
    @Select("SELECT IFNULL(SUM(amount_cent), 0) FROM withdraw_record " +
            "WHERE user_id = #{userId} " +
            "AND account_type = 1 " +
            "AND status IN (1, 2, 4, 5) " +
            "AND DATE(create_time) = CURDATE()")
    Long getTodayWithdrawAmountCent(@Param("userId") Long userId);

    /**
     * 查询用户当月提现总金额（分）
     */
    @Select("SELECT IFNULL(SUM(amount_cent), 0) FROM withdraw_record " +
            "WHERE user_id = #{userId} " +
            "AND account_type = 1 " +
            "AND status IN (1, 2, 4, 5) " +
            "AND DATE_FORMAT(create_time, '%Y-%m') = DATE_FORMAT(NOW(), '%Y-%m')")
    Long getMonthWithdrawAmountCent(@Param("userId") Long userId);

    /**
     * 查询用户指定状态的提现记录数量
     */
    @Select("SELECT COUNT(*) FROM withdraw_record " +
            "WHERE user_id = #{userId} " +
            "AND status = #{status}")
    int countByUserIdAndStatus(@Param("userId") Long userId, @Param("status") Integer status);

    /**
     * 查询指定时间段内的提现记录数量
     */
    @Select("SELECT COUNT(*) FROM withdraw_record " +
            "WHERE create_time BETWEEN #{startTime} AND #{endTime} " +
            "AND status = #{status}")
    int countByTimeAndStatus(@Param("startTime") LocalDateTime startTime,
                           @Param("endTime") LocalDateTime endTime,
                           @Param("status") Integer status);

    /**
     * 统计指定日期的提现总额（分）
     */
    @Select("SELECT IFNULL(SUM(amount_cent), 0) FROM withdraw_record WHERE DATE(create_time) = #{date}")
    Long getDailyWithdrawAmountCent(@Param("date") java.time.LocalDate date);

    /**
     * 查询用户今日提现总金额（元）- 别名方法
     */
    default BigDecimal getTodayWithdrawAmount(@Param("userId") Long userId) {
        Long amountCent = getTodayWithdrawAmountCent(userId);
        return amountCent != null ? new BigDecimal(amountCent).divide(new BigDecimal(100)) : BigDecimal.ZERO;
    }

    /**
     * 统计指定日期的提现总额（元）- 别名方法
     */
    default BigDecimal getDailyWithdrawAmount(@Param("date") java.time.LocalDate date) {
        Long amountCent = getDailyWithdrawAmountCent(date);
        return amountCent != null ? new BigDecimal(amountCent).divide(new BigDecimal(100)) : BigDecimal.ZERO;
    }

    /**
     * 查询用户最近的提现记录
     */
    @Select("SELECT * FROM withdraw_record WHERE user_id = #{userId} ORDER BY create_time DESC LIMIT #{limit}")
    java.util.List<WithdrawRecord> findRecentByUserId(@Param("userId") Long userId, @Param("limit") int limit);

    @Select("<script>" +
            "SELECT IFNULL(SUM(CASE WHEN status = 5 THEN amount_cent ELSE 0 END), 0) AS completedCent, " +
            "       IFNULL(SUM(CASE WHEN status IN (1, 2, 4) THEN amount_cent ELSE 0 END), 0) AS pendingCent " +
            "FROM withdraw_record " +
            "WHERE account_type = 1 " +
            "<if test='start != null'> AND create_time &gt;= #{start} </if>" +
            "<if test='end != null'> AND create_time &lt;= #{end} </if>" +
            "</script>")
    java.util.Map<String, Object> sumByStatusCent(@Param("start") LocalDateTime start,
                                                   @Param("end") LocalDateTime end);

}