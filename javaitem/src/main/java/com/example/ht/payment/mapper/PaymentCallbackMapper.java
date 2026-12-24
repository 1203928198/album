package com.example.ht.payment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.payment.entity.PaymentCallback;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 支付回调记录数据访问层接口
 *
 * @author ht
 * @since 2024-01-01
 */
@Mapper
public interface PaymentCallbackMapper extends BaseMapper<PaymentCallback> {

    /**
     * 根据支付订单号查询回调记录
     */
    @Select("SELECT * FROM payment_callback WHERE pay_order_no = #{payOrderNo} ORDER BY create_time DESC")
    List<PaymentCallback> selectByPayOrderNo(@Param("payOrderNo") String payOrderNo);

    /**
     * 根据回调类型查询回调记录
     */
    @Select("SELECT * FROM payment_callback WHERE callback_type = #{callbackType} " +
            "ORDER BY create_time DESC LIMIT #{limit}")
    List<PaymentCallback> selectByCallbackType(@Param("callbackType") String callbackType,
                                             @Param("limit") Integer limit);

    /**
     * 查询指定支付订单的最新成功回调
     */
    @Select("SELECT * FROM payment_callback WHERE pay_order_no = #{payOrderNo} " +
            "AND process_result = 1 ORDER BY create_time DESC LIMIT 1")
    PaymentCallback selectLatestSuccessCallback(@Param("payOrderNo") String payOrderNo);

    /**
     * 检查是否存在相同的回调记录（用于幂等判断）
     */
    @Select("SELECT COUNT(*) FROM payment_callback WHERE pay_order_no = #{payOrderNo} " +
            "AND callback_type = #{callbackType} AND third_pay_no = #{thirdPayNo} " +
            "AND process_result = 1")
    int countSuccessCallback(@Param("payOrderNo") String payOrderNo,
                           @Param("callbackType") String callbackType,
                           @Param("thirdPayNo") String thirdPayNo);

    /**
     * 查询失败的回调记录（用于重试）
     * - 仅选择未标记为dead的记录
     * - 简单线性退避：至少等待 retry_count+1 分钟，最大10分钟
     */
    @Select("SELECT * FROM payment_callback \n" +
            "WHERE process_result = 2 AND (dead IS NULL OR dead = 0) \n" +
            "AND (last_retry_time IS NULL OR TIMESTAMPDIFF(MINUTE, last_retry_time, NOW()) >= LEAST(COALESCE(retry_count,0) + 1, 10)) \n" +
            "ORDER BY COALESCE(last_retry_time, create_time) ASC LIMIT #{limit}")
    List<PaymentCallback> selectFailedCallbacks(@Param("limit") Integer limit);

    /**
     * 失败重试后自增次数与更新时间，如达到阈值则标记dead
     */
    @org.apache.ibatis.annotations.Update("UPDATE payment_callback SET \n" +
            "retry_count = COALESCE(retry_count,0) + 1, \n" +
            "last_retry_time = NOW(), \n" +
            "process_result = 2, \n" +
            "process_msg = #{processMsg}, \n" +
            "dead = CASE WHEN COALESCE(retry_count,0) + 1 >= #{maxRetry} THEN 1 ELSE COALESCE(dead,0) END \n" +
            "WHERE id = #{id}")
    int incrementRetryOnFailure(@Param("id") Long id, @Param("processMsg") String processMsg, @Param("maxRetry") int maxRetry);

    /**
     * 删除过期的回调记录（仅删除 dead=1 或处理成功的老记录）
     */
    @org.apache.ibatis.annotations.Delete("DELETE FROM payment_callback \n" +
            "WHERE (dead = 1 OR process_result = 1) AND create_time < DATE_SUB(NOW(), INTERVAL #{days} DAY)")
    int deleteExpiredCallbacks(@Param("days") int days);

    /**
     * 基于XML的动态退避失败记录查询（线性）
     */
    List<PaymentCallback> selectFailedCallbacksDynamic(@Param("limit") Integer limit,
                                                       @Param("minBackoff") int minBackoff,
                                                       @Param("maxBackoff") int maxBackoff);

    /**
     * 基于XML的动态退避失败记录查询（指数）
     */
    List<PaymentCallback> selectFailedCallbacksDynamicExp(@Param("limit") Integer limit,
                                                          @Param("minBackoff") int minBackoff,
                                                          @Param("maxBackoff") int maxBackoff);


    /**
     * 查询死信回调（dead=1）
     */
    List<PaymentCallback> selectDeadCallbacks(@Param("limit") Integer limit);



    /**
     * 管理端分页查询回调记录
     */
    List<PaymentCallback> pageAdmin(@Param("offset") long offset,
                                    @Param("size") long size,
                                    @Param("channel") String channel,
                                    @Param("callbackType") String callbackType,
                                    @Param("processResult") Integer processResult,
                                    @Param("dead") Integer dead,
                                    @Param("startTime") String startTime,
                                    @Param("endTime") String endTime);

    /**
     * 管理端分页总数
     */
    long countAdmin(@Param("channel") String channel,
                    @Param("callbackType") String callbackType,
                    @Param("processResult") Integer processResult,
                    @Param("dead") Integer dead,
                    @Param("startTime") String startTime,
                    @Param("endTime") String endTime);

}