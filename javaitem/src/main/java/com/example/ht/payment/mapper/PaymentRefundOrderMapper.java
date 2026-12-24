package com.example.ht.payment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.payment.entity.PaymentRefundOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 支付模块退款订单数据访问层接口
 *
 * @author ht
 * @since 2024-01-01
 *
 * @deprecated 此接口已废弃，请使用 {@link com.example.ht.mapper.RefundOrderMapper} 代替。
 * <p>废弃原因：</p>
 * <ul>
 *   <li>对应的实体类PaymentRefundOrder已废弃</li>
 *   <li>小程序前端已全部对接OrderRefundService (使用RefundOrderMapper)</li>
 *   <li>RefundOrderMapper有更完整的查询方法支持</li>
 * </ul>
 * <p>保留此接口仅用于历史数据兼容和退款回调处理。</p>
 * @see com.example.ht.mapper.RefundOrderMapper
 */
@Deprecated
@Mapper
public interface PaymentRefundOrderMapper extends BaseMapper<PaymentRefundOrder> {

    /**
     * 根据退款单号查询
     */
    @Select("SELECT * FROM refund_order WHERE refund_no = #{refundNo}")
    PaymentRefundOrder selectByRefundNo(@Param("refundNo") String refundNo);

    /**
     * 根据支付订单号查询退款记录
     */
    @Select("SELECT * FROM refund_order WHERE pay_order_no = #{payOrderNo} ORDER BY create_time DESC")
    List<PaymentRefundOrder> selectByPayOrderNo(@Param("payOrderNo") String payOrderNo);

    /**
     * 根据业务订单号查询退款记录
     */
    @Select("SELECT * FROM refund_order WHERE biz_order_no = #{bizOrderNo} ORDER BY create_time DESC")
    List<PaymentRefundOrder> selectByBizOrderNo(@Param("bizOrderNo") String bizOrderNo);

    /**
     * 更新退款状态
     */
    @Update("UPDATE refund_order SET refund_status = #{refundStatus}, update_time = NOW() " +
            "WHERE refund_no = #{refundNo} AND refund_status != #{refundStatus}")
    int updateRefundStatus(@Param("refundNo") String refundNo, @Param("refundStatus") Integer refundStatus);

    /**
     * 更新退款成功信息
     */
    @Update("UPDATE refund_order SET refund_status = 3, third_refund_no = #{thirdRefundNo}, " +
            "refund_time = NOW(), update_time = NOW() " +
            "WHERE refund_no = #{refundNo} AND refund_status IN (1, 2)")
    int updateRefundSuccess(@Param("refundNo") String refundNo, @Param("thirdRefundNo") String thirdRefundNo);

    /**
     * 增加回调次数
     */
    @Update("UPDATE refund_order SET callback_count = callback_count + 1, " +
            "last_callback_time = NOW(), update_time = NOW() " +
            "WHERE refund_no = #{refundNo}")
    int incrementCallbackCount(@Param("refundNo") String refundNo);

    /**
     * 查询用户的退款订单列表
     */
    @Select("SELECT * FROM refund_order WHERE user_id = #{userId} " +
            "ORDER BY create_time DESC LIMIT #{limit}")
    List<PaymentRefundOrder> selectByUserId(@Param("userId") Long userId, @Param("limit") Integer limit);
}
