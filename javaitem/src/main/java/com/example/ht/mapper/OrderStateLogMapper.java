package com.example.ht.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.entity.OrderStateLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 订单状态变更日志 Mapper
 *
 * @author ysg
 * @date 2025-11-30
 */
@Mapper
public interface OrderStateLogMapper extends BaseMapper<OrderStateLog> {

    /**
     * 根据订单ID查询状态变更历史
     *
     * @param orderId 订单ID
     * @return 状态变更日志列表
     */
    @Select("SELECT * FROM order_state_log WHERE order_id = #{orderId} ORDER BY create_time DESC")
    List<OrderStateLog> selectByOrderId(@Param("orderId") Long orderId);

    /**
     * 根据订单号查询状态变更历史
     *
     * @param orderNo 订单号
     * @return 状态变更日志列表
     */
    @Select("SELECT * FROM order_state_log WHERE order_no = #{orderNo} ORDER BY create_time DESC")
    List<OrderStateLog> selectByOrderNo(@Param("orderNo") String orderNo);

    /**
     * 查询订单最后一次流转到指定状态的日志
     *
     * @param orderNo 订单号
     * @param toStatus 目标状态码
     * @return 状态变更日志（取最近一条）
     */
    @Select("SELECT * FROM order_state_log WHERE order_no = #{orderNo} AND to_status = #{toStatus} ORDER BY id DESC LIMIT 1")
    OrderStateLog selectLastTransitionTo(@Param("orderNo") String orderNo, @Param("toStatus") Integer toStatus);
}
