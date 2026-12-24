package com.example.ht.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 首页统计数据Mapper接口
 * 提供各类业务指标的统计查询
 *
 * @author ht
 * @since 2025-01-01
 */
@Mapper
public interface DashboardStatisticsMapper {

    /**
     * 统计总销售额（已支付订单）
     *
     * @return 总销售额
     */
    BigDecimal selectTotalSales();

    /**
     * 统计总订单数量（已支付订单）
     *
     * @return 总订单数
     */
    Long selectTotalOrders();

    /**
     * 统计总用户数量
     *
     * @return 总用户数
     */
    Long selectTotalUsers();

    /**
     * 统计今日销售额
     *
     * @param startTime 今日开始时间
     * @param endTime   今日结束时间
     * @return 今日销售额
     */
    BigDecimal selectTodaySales(@Param("startTime") LocalDateTime startTime,
                                 @Param("endTime") LocalDateTime endTime);

    /**
     * 统计成交新用户数量（首次下单并支付的用户）
     *
     * @return 新用户数
     */
    Long selectNewTransactedUsers();

    /**
     * 统计访问人数（需要有用户行为日志表）
     * 注意：此功能需要用户访问日志表支持，如果没有则返回0
     *
     * @return 访问人数
     */
    Long selectVisitUsers();

    /**
     * 统计访问次数（需要有用户行为日志表）
     * 注意：此功能需要用户访问日志表支持，如果没有则返回0
     *
     * @return 访问次数
     */
    Long selectVisitCount();

    Long selectVisitCountByType(@Param("visitType") Integer visitType,
                                @Param("statDate") LocalDate statDate);

    /**
     * 统计朋友圈分享次数（需要有分享记录表）
     * 注意：此功能需要分享记录表支持，如果没有则返回0
     *
     * @return 分享次数
     */
    Long selectShareCount();

    /**
     * 统计客单价平均值（已支付订单）
     *
     * @return 平均客单价
     */
    BigDecimal selectAvgOrderValue();

    /**
     * 统计自营账户提现金额
     *
     * @return 自营提现金额
     */
    BigDecimal selectSelfWithdrawAmount();

    /**
     * 统计自营账户已结算金额
     *
     * @return 自营已结算金额
     */
    BigDecimal selectSelfSettledAmount();

    /**
     * 统计佣金账户提现金额
     *
     * @return 佣金提现金额
     */
    BigDecimal selectCommissionWithdrawAmount();

    /**
     * 统计佣金账户已结算金额
     *
     * @return 佣金已结算金额
     */
    BigDecimal selectCommissionSettledAmount();

    /**
     * 统计订单投诉数量（需要有投诉表）
     * 注意：此功能需要投诉表支持，如果没有则返回0
     *
     * @return 投诉数量
     */
    Long selectComplaintCount();

    /**
     * 统计判决订单数量（已处理的投诉）
     * 注意：此功能需要投诉表支持，如果没有则返回0
     *
     * @return 判决数量
     */
    Long selectJudgedComplaintCount();
}
