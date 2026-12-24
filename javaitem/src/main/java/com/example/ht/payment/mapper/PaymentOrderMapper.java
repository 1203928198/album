package com.example.ht.payment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.payment.entity.PaymentOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 支付订单数据访问层接口
 * 
 * @author ht
 * @since 2024-01-01
 */
@Mapper
public interface PaymentOrderMapper extends BaseMapper<PaymentOrder> {

    /**
     * 根据支付订单号查询
     */
    @Select("SELECT * FROM payment_order WHERE pay_order_no = #{payOrderNo}")
    PaymentOrder selectByPayOrderNo(@Param("payOrderNo") String payOrderNo);

    /**
     * 根据业务订单号查询（取最新一笔，避免多次发起支付时多行歧义）
     */
    @Select("SELECT * FROM payment_order WHERE biz_order_no = #{bizOrderNo} ORDER BY id DESC LIMIT 1")
    PaymentOrder selectByBizOrderNo(@Param("bizOrderNo") String bizOrderNo);

    /**
     * 根据第三方支付流水号查询
     */
    @Select("SELECT * FROM payment_order WHERE third_pay_no = #{thirdPayNo}")
    PaymentOrder selectByThirdPayNo(@Param("thirdPayNo") String thirdPayNo);

    /**
     * 更新支付状态
     */
    @Update("UPDATE payment_order SET pay_status = #{payStatus}, update_time = NOW() " +
            "WHERE pay_order_no = #{payOrderNo} AND pay_status != #{payStatus}")
    int updatePayStatus(@Param("payOrderNo") String payOrderNo, @Param("payStatus") Integer payStatus);

    /**
     * 更新支付成功信息
     */
    @Update("UPDATE payment_order SET pay_status = 3, third_pay_no = #{thirdPayNo}, " +
            "pay_time = NOW(), update_time = NOW() " +
            "WHERE pay_order_no = #{payOrderNo} AND pay_status IN (1, 2)")
    int updatePaySuccess(@Param("payOrderNo") String payOrderNo, @Param("thirdPayNo") String thirdPayNo);

    /**
     * 增加回调次数
     */
    @Update("UPDATE payment_order SET callback_count = callback_count + 1, " +
            "last_callback_time = NOW(), update_time = NOW() " +
            "WHERE pay_order_no = #{payOrderNo}")
    int incrementCallbackCount(@Param("payOrderNo") String payOrderNo);

    /**
     * 查询用户的支付订单列表
     */
    @Select("SELECT * FROM payment_order WHERE user_id = #{userId} " +
            "ORDER BY create_time DESC LIMIT #{limit}")
    List<PaymentOrder> selectByUserId(@Param("userId") Long userId, @Param("limit") Integer limit);

    /**
     * 根据微信交易单号(channelTradeNo)模糊查询，返回对应的业务订单号列表
     */
    @Select("SELECT biz_order_no FROM payment_order WHERE channel_trade_no LIKE CONCAT('%', #{channelTradeNo}, '%')")
    List<String> selectBizOrderNosByChannelTradeNo(@Param("channelTradeNo") String channelTradeNo);

    /**
     * 查询过期的待支付订单
     */
    @Select("SELECT * FROM payment_order WHERE pay_status = 1 AND expire_time < NOW() LIMIT #{limit}")
    List<PaymentOrder> selectExpiredOrders(@Param("limit") Integer limit);
}