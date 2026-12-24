package com.example.ht.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.entity.RefundOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 退款订单 Mapper
 * 与数据库 refund_order 表字段对应
 *
 * @author ysg
 * @date 2025-11-30
 * @update 2026-02-09 修复字段名与数据库一致
 */
@Mapper
public interface RefundOrderMapper extends BaseMapper<RefundOrder> {

    /**
     * 根据业务订单号查询最新退款单
     *
     * @param bizOrderNo 业务订单号
     * @return 退款订单
     */
    @Select("SELECT * FROM refund_order WHERE biz_order_no = #{bizOrderNo} ORDER BY create_time DESC LIMIT 1")
    RefundOrder selectByBizOrderNo(@Param("bizOrderNo") String bizOrderNo);

    /**
     * 根据退款编号查询退款单
     *
     * @param refundNo 退款编号
     * @return 退款订单
     */
    @Select("SELECT * FROM refund_order WHERE refund_no = #{refundNo}")
    RefundOrder selectByRefundNo(@Param("refundNo") String refundNo);

    /**
     * 根据微信退款流水号查询退款单。
     * third_refund_no 由支付渠道返回，退款查询接口可能只携带该标识。
     */
    @Select("SELECT * FROM refund_order WHERE third_refund_no = #{thirdRefundNo} ORDER BY create_time DESC LIMIT 1")
    RefundOrder selectByThirdRefundNo(@Param("thirdRefundNo") String thirdRefundNo);

    /**
     * 根据订单ID查询退款单列表
     *
     * @param orderId 订单ID
     * @return 退款订单列表
     */
    @Select("SELECT * FROM refund_order WHERE order_id = #{orderId} ORDER BY create_time DESC")
    List<RefundOrder> selectByOrderId(@Param("orderId") Long orderId);

    /**
     * 根据买家ID查询退款单列表
     *
     * @param userId 买家ID
     * @return 退款订单列表
     */
    @Select("SELECT * FROM refund_order WHERE user_id = #{userId} ORDER BY create_time DESC")
    List<RefundOrder> selectByUserId(@Param("userId") Long userId);

    /**
     * 根据卖家ID查询退款单列表
     *
     * @param sellerId 卖家ID
     * @return 退款订单列表
     */
    @Select("SELECT * FROM refund_order WHERE seller_id = #{sellerId} ORDER BY create_time DESC")
    List<RefundOrder> selectBySellerId(@Param("sellerId") Long sellerId);

    /**
     * 根据退款状态查询退款单列表
     *
     * @param refundStatus 退款状态
     * @return 退款订单列表
     */
    @Select("SELECT * FROM refund_order WHERE refund_status = #{refundStatus} ORDER BY create_time DESC")
    List<RefundOrder> selectByRefundStatus(@Param("refundStatus") Integer refundStatus);

    /**
     * 更新退款状态
     *
     * @param refundNo 退款单号
     * @param refundStatus 新状态
     * @return 更新行数
     */
    @Update("UPDATE refund_order SET refund_status = #{refundStatus}, update_time = NOW() WHERE refund_no = #{refundNo}")
    int updateRefundStatus(@Param("refundNo") String refundNo, @Param("refundStatus") Integer refundStatus);

    /**
     * 根据支付订单号查询退款单列表（管理端支付信息详情/退款关联用）
     * 关联键：refund_order.pay_order_no = payment_order.pay_order_no；
     * 一笔支付单可能多次部分退款，按创建时间倒序返回全部记录。
     *
     * @param payOrderNo 支付订单号（payment_order.pay_order_no）
     * @return 退款订单列表
     */
    @Select("SELECT * FROM refund_order WHERE pay_order_no = #{payOrderNo} ORDER BY create_time DESC, id DESC")
    List<RefundOrder> selectByPayOrderNo(@Param("payOrderNo") String payOrderNo);

    /**
     * 查询退货超时的退款单
     * 条件：退货退款类型(2)、退款中状态(2)、已填写退货物流、寄出时间超过阈值
     *
     * @param threshold 超时阈值时间点（return_ship_time <= 此时间 表示已超时）
     * @return 超时退款单列表
     */
    @Select("SELECT ro.* FROM refund_order ro " +
            "INNER JOIN order_info oi ON ro.order_id = oi.id " +
            "WHERE ro.refund_type = 2 AND ro.refund_status = 2 " +
            "AND ro.return_ship_time IS NOT NULL AND ro.return_ship_time <= #{threshold} " +
            "AND ro.return_express_no IS NOT NULL " +
            "AND oi.order_status = 9 AND oi.deleted = 0 " +
            "ORDER BY ro.return_ship_time ASC")
    List<RefundOrder> selectReturnTimeout(@Param("threshold") LocalDateTime threshold);

    /**
     * 兼容旧接口：根据订单号查询（映射到biz_order_no）
     * @deprecated 请使用 selectByBizOrderNo
     */
    @Deprecated
    default RefundOrder selectByOrderNo(String orderNo) {
        return selectByBizOrderNo(orderNo);
    }
}
