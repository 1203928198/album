package com.example.ht.payment.mapper;

import com.example.ht.payment.dto.AdminPaymentInfoRowDTO;
import com.example.ht.payment.dto.AdminPaymentInfoStatsDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 管理端支付信息查询 Mapper（需求6：支付信息查看-只读）
 *
 * <p>SQL 见 resources/mapper/AdminPaymentInfoMapper.xml，统一使用
 * payment_order(po) + sys_user + refund_order 三表只读查询；金额字段均为元。</p>
 *
 * <p>筛选/口径与 AdminPaymentInfoServiceImpl 对齐：
 * <ul>
 *   <li>keyword 同时命中支付单号/业务订单号/第三方流水号/渠道交易号，或 sys_user（deleted=0）昵称/账号；</li>
 *   <li>userId/payStatus/payMethod 精确匹配 payment_order；</li>
 *   <li>startTime/endTime 为 'yyyy-MM-dd HH:mm:ss' 字符串，按 payment_order.create_time 闭区间筛选；</li>
 *   <li>列表默认 ORDER BY create_time DESC（sort/order 白名单映射，防注入）。</li>
 * </ul>
 */
@Mapper
public interface AdminPaymentInfoMapper {

    /**
     * 分页查询支付信息列表（含用户昵称、最新退款状态子查询）
     *
     * @param offset    偏移量（>=0）
     * @param size      每页条数（1-100，调用方已约束）
     */
    List<AdminPaymentInfoRowDTO> selectPayInfoPage(@Param("offset") long offset,
                                                   @Param("size") long size,
                                                   @Param("keyword") String keyword,
                                                   @Param("userId") Long userId,
                                                   @Param("payStatus") Integer payStatus,
                                                   @Param("payMethod") String payMethod,
                                                   @Param("startTime") String startTime,
                                                   @Param("endTime") String endTime,
                                                   @Param("sort") String sort,
                                                   @Param("order") String order);

    /**
     * 同条件总数
     */
    long countPayInfo(@Param("keyword") String keyword,
                      @Param("userId") Long userId,
                      @Param("payStatus") Integer payStatus,
                      @Param("payMethod") String payMethod,
                      @Param("startTime") String startTime,
                      @Param("endTime") String endTime);

    /**
     * 同条件汇总（页头卡：总数/成功金额/失败数/退款金额）
     */
    AdminPaymentInfoStatsDTO selectPayInfoStats(@Param("keyword") String keyword,
                                                @Param("userId") Long userId,
                                                @Param("payStatus") Integer payStatus,
                                                @Param("payMethod") String payMethod,
                                                @Param("startTime") String startTime,
                                                @Param("endTime") String endTime);
}
