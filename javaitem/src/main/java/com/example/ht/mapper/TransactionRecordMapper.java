package com.example.ht.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.entity.TransactionRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 交易记录数据访问层接口
 */
@Mapper
public interface TransactionRecordMapper extends BaseMapper<TransactionRecord> {

    /** 自营明细展示：钱包流水与支付渠道实际手续费合并，手续费不写入钱包流水。 */
    List<TransactionRecord> pageSelfIncomeDisplay(@Param("userId") Long userId,
                                                  @Param("username") String username,
                                                  @Param("transactionType") Integer transactionType,
                                                  @Param("businessType") Integer businessType,
                                                  @Param("startTime") java.time.LocalDateTime startTime,
                                                  @Param("endTime") java.time.LocalDateTime endTime,
                                                  @Param("offset") int offset,
                                                  @Param("size") int size);

    long countSelfIncomeDisplay(@Param("userId") Long userId,
                                @Param("username") String username,
                                @Param("transactionType") Integer transactionType,
                                @Param("businessType") Integer businessType,
                                @Param("startTime") java.time.LocalDateTime startTime,
                                @Param("endTime") java.time.LocalDateTime endTime);

    @Select("<script>" +
            "SELECT t.* FROM transaction_record t WHERE t.account_type = 1 " +
            "<if test='username != null and username != \"\"'>" +
            "AND EXISTS (SELECT 1 FROM sys_user u WHERE u.id = t.user_id " +
            "AND u.username LIKE CONCAT('%', #{username}, '%')) </if>" +
            "<if test='transactionType != null'>AND t.transaction_type = #{transactionType} </if>" +
            "<if test='startTime != null'>AND t.create_time &gt;= #{startTime} </if>" +
            "<if test='endTime != null'>AND t.create_time &lt;= #{endTime} </if>" +
            "ORDER BY t.create_time DESC, t.id DESC LIMIT #{offset}, #{size}" +
            "</script>")
    List<TransactionRecord> pageAdminSelfIncome(@Param("username") String username,
                                                @Param("transactionType") Integer transactionType,
                                                @Param("startTime") java.time.LocalDateTime startTime,
                                                @Param("endTime") java.time.LocalDateTime endTime,
                                                @Param("offset") int offset,
                                                @Param("size") int size);

    @Select("<script>" +
            "SELECT COUNT(*) FROM transaction_record t WHERE t.account_type = 1 " +
            "<if test='username != null and username != \"\"'>" +
            "AND EXISTS (SELECT 1 FROM sys_user u WHERE u.id = t.user_id " +
            "AND u.username LIKE CONCAT('%', #{username}, '%')) </if>" +
            "<if test='transactionType != null'>AND t.transaction_type = #{transactionType} </if>" +
            "<if test='startTime != null'>AND t.create_time &gt;= #{startTime} </if>" +
            "<if test='endTime != null'>AND t.create_time &lt;= #{endTime} </if>" +
            "</script>")
    long countAdminSelfIncome(@Param("username") String username,
                              @Param("transactionType") Integer transactionType,
                              @Param("startTime") java.time.LocalDateTime startTime,
                              @Param("endTime") java.time.LocalDateTime endTime);

    /**
     * 根据用户ID查询最近交易记录
     */
    @Select("SELECT * FROM transaction_record WHERE user_id = #{userId} ORDER BY create_time DESC LIMIT #{limit}")
    List<TransactionRecord> findRecentByUserId(@Param("userId") Long userId, @Param("limit") Integer limit);

    /**
     * 根据用户ID和账户类型查询交易记录
     */
    @Select("SELECT * FROM transaction_record WHERE user_id = #{userId} AND account_type = #{accountType} " +
            "ORDER BY create_time DESC LIMIT #{limit}")
    List<TransactionRecord> findByUserIdAndType(@Param("userId") Long userId, @Param("accountType") Integer accountType, @Param("limit") Integer limit);

    /**
     * 根据订单号查询交易记录
     */
    @Select("SELECT * FROM transaction_record WHERE order_no = #{orderNo}")
    TransactionRecord findByOrderNo(@Param("orderNo") String orderNo);

    /**
     * 分页查询用户交易记录（SQL在XML中定义）
     */
    List<TransactionRecord> pageTransactionRecords(@Param("userId") Long userId,
                                                  @Param("accountType") Integer accountType,
                                                  @Param("transactionType") Integer transactionType,
                                                  @Param("businessType") Integer businessType,
                                                  @Param("startTime") java.time.LocalDateTime startTime,
                                                  @Param("endTime") java.time.LocalDateTime endTime,
                                                  @Param("offset") Integer offset,
                                                  @Param("size") Integer size);

    /**
     * 统计用户交易记录数量（SQL在XML中定义）
     */
    long countTransactionRecords(@Param("userId") Long userId,
                                @Param("accountType") Integer accountType,
                                @Param("transactionType") Integer transactionType,
                                @Param("businessType") Integer businessType,
                                @Param("startTime") java.time.LocalDateTime startTime,
                                @Param("endTime") java.time.LocalDateTime endTime);

    /**
     * 统计用户指定时间范围内的收入总金额（SQL在XML中定义）
     */
    java.math.BigDecimal sumIncomeAmount(@Param("userId") Long userId,
                                        @Param("accountType") Integer accountType,
                                        @Param("startTime") java.time.LocalDateTime startTime,
                                        @Param("endTime") java.time.LocalDateTime endTime);

    /**
     * 统计用户指定时间范围内的支出总金额（SQL在XML中定义）
     */
    java.math.BigDecimal sumExpenseAmount(@Param("userId") Long userId,
                                         @Param("accountType") Integer accountType,
                                         @Param("startTime") java.time.LocalDateTime startTime,
                                         @Param("endTime") java.time.LocalDateTime endTime);

    /**
     * 查询用户最近一次交易记录
     */
    @Select("SELECT * FROM transaction_record WHERE user_id = #{userId} " +
            "ORDER BY create_time DESC LIMIT 1")
    TransactionRecord findLatestByUserId(@Param("userId") Long userId);

    /**
     * 按业务类型统计用户交易金额（SQL在XML中定义）
     */
    List<java.util.Map<String, Object>> statisticsByBusinessType(@Param("userId") Long userId,
                                                                @Param("accountType") Integer accountType,
                                                                @Param("startTime") java.time.LocalDateTime startTime,
                                                                @Param("endTime") java.time.LocalDateTime endTime);

    /**
     * 统计指定日期的交易总额
     */
    @Select("SELECT IFNULL(SUM(amount), 0) FROM transaction_record WHERE DATE(create_time) = #{date}")
    java.math.BigDecimal getDailyTotalAmount(@Param("date") java.time.LocalDate date);

    /**
     * 统计指定日期的各业务类型交易金额
     */
    @Select("SELECT business_type, SUM(amount) AS total_amount, COUNT(*) AS count FROM transaction_record " +
            "WHERE DATE(create_time) = #{date} GROUP BY business_type ORDER BY total_amount DESC")
    java.util.List<java.util.Map<String, Object>> getDailyBusinessStats(@Param("date") java.time.LocalDate date);

    @Select("<script>" +
            "SELECT business_type, IFNULL(SUM(amount_cent), 0) AS totalCent " +
            "FROM transaction_record " +
            "WHERE account_type = 1 AND status = 1 " +
            "AND business_type IN (1, 3) " +
            "<if test='start != null'> AND create_time &gt;= #{start} </if>" +
            "<if test='end != null'> AND create_time &lt;= #{end} </if>" +
            "GROUP BY business_type" +
            "</script>")
    java.util.List<java.util.Map<String, Object>> sumByBusinessTypeCent(@Param("start") java.time.LocalDateTime start,
                                                                          @Param("end") java.time.LocalDateTime end);

}
