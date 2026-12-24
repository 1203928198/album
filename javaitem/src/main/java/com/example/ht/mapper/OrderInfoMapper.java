package com.example.ht.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.entity.OrderInfo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 订单Mapper接口
 * 
 * @author ht
 * @since 2024-01-01
 */
@Mapper
public interface OrderInfoMapper extends BaseMapper<OrderInfo> {

    @Select("<script>" +
            "SELECT o.id AS orderId, o.order_no AS orderNo, o.seller_id AS sellerId, " +
            "o.create_time AS orderCreateTime, COALESCE(p.pay_time, o.pay_time) AS payTime, " +
            "o.total_amount AS orderAmount, p.payment_amount AS paymentAmount " +
            "FROM order_info o JOIN payment_order p ON p.biz_order_no = o.order_no COLLATE utf8mb4_unicode_ci " +
            "WHERE o.deleted = 0 AND o.order_type = 1 AND p.pay_status = 3 " +
            "AND p.id = (SELECT MAX(p2.id) FROM payment_order p2 " +
            "WHERE p2.biz_order_no = o.order_no COLLATE utf8mb4_unicode_ci AND p2.pay_status = 3) " +
            "<if test='sellerId != null'>AND o.seller_id = #{sellerId} </if>" +
            "<if test='orderNo != null and orderNo != \"\"'>AND o.order_no = #{orderNo} </if>" +
            "ORDER BY COALESCE(p.pay_time, o.pay_time) DESC, o.id DESC " +
            "LIMIT #{offset}, #{limit}" +
            "</script>")
    List<Map<String, Object>> selectSelfIncomePage(@Param("sellerId") Long sellerId,
                                                     @Param("orderNo") String orderNo,
                                                     @Param("offset") int offset,
                                                     @Param("limit") int limit);

    @Select("<script>" +
            "SELECT COUNT(*) FROM order_info o JOIN payment_order p ON p.biz_order_no = o.order_no COLLATE utf8mb4_unicode_ci " +
            "WHERE o.deleted = 0 AND o.order_type = 1 AND p.pay_status = 3 " +
            "AND p.id = (SELECT MAX(p2.id) FROM payment_order p2 " +
            "WHERE p2.biz_order_no = o.order_no COLLATE utf8mb4_unicode_ci AND p2.pay_status = 3) " +
            "<if test='sellerId != null'>AND o.seller_id = #{sellerId} </if>" +
            "<if test='orderNo != null and orderNo != \"\"'>AND o.order_no = #{orderNo} </if>" +
            "</script>")
    long countSelfIncome(@Param("sellerId") Long sellerId, @Param("orderNo") String orderNo);

    @Select("<script>" +
            "SELECT COALESCE(SUM(p.payment_amount), 0) AS totalAmount, " +
            "COUNT(*) AS orderCount, COUNT(DISTINCT o.seller_id) AS merchantCount " +
            "FROM order_info o JOIN payment_order p ON p.biz_order_no = o.order_no COLLATE utf8mb4_unicode_ci " +
            "WHERE o.deleted = 0 AND o.order_type = 1 AND p.pay_status = 3 " +
            "AND p.id = (SELECT MAX(p2.id) FROM payment_order p2 " +
            "WHERE p2.biz_order_no = o.order_no COLLATE utf8mb4_unicode_ci AND p2.pay_status = 3) " +
            "<if test='start != null'>AND COALESCE(p.pay_time, o.pay_time) &gt;= #{start} </if>" +
            "<if test='end != null'>AND COALESCE(p.pay_time, o.pay_time) &lt;= #{end} </if>" +
            "</script>")
    Map<String, Object> summarySelfIncome(@Param("start") LocalDateTime start,
                                          @Param("end") LocalDateTime end);

    /**
     * 根据订单号查询订单
     * 
     * @param orderNo 订单号
     * @return 订单信息
     */
    OrderInfo selectByOrderNo(@Param("orderNo") String orderNo);

    /**
     * 根据微信支付交易号查询业务订单，用于退款接口的归属校验。
     */
    @org.apache.ibatis.annotations.Select("SELECT * FROM order_info WHERE transaction_id = #{transactionId} AND (deleted IS NULL OR deleted = 0) LIMIT 1")
    OrderInfo selectByTransactionId(@Param("transactionId") String transactionId);

    /**
     * 根据用户ID分页查询订单
     * 
     * @param page 分页对象
     * @param userId 用户ID
     * @param orderStatus 订单状态（可选）
     * @return 订单分页列表
     */
    IPage<OrderInfo> selectByUserIdWithPage(Page<OrderInfo> page, 
                                           @Param("userId") Long userId, 
                                           @Param("orderStatus") Integer orderStatus,
                                           @Param("includePickupCompleted") Boolean includePickupCompleted);

    /**
     * 根据卖家ID分页查询订单
     * 
     * @param page 分页对象
     * @param sellerId 卖家ID
     * @param orderStatus 订单状态（可选）
     * @return 订单分页列表
     */
    IPage<OrderInfo> selectBySellerIdWithPage(Page<OrderInfo> page,
                                             @Param("sellerId") Long sellerId,
                                             @Param("orderStatus") Integer orderStatus,
                                             @Param("includePickupCompleted") Boolean includePickupCompleted);

    /**
     * 根据用户ID和多个状态分页查询订单
     */
    IPage<OrderInfo> selectByUserIdWithStatusList(Page<OrderInfo> page,
                                                  @Param("userId") Long userId,
                                                  @Param("statusList") List<Integer> statusList);

    /**
     * 根据卖家ID和多个状态分页查询订单
     */
    IPage<OrderInfo> selectBySellerIdWithStatusList(Page<OrderInfo> page,
                                                    @Param("sellerId") Long sellerId,
                                                    @Param("statusList") List<Integer> statusList);

    /**
     * 统计用户订单数量
     * 
     * @param userId 用户ID
     * @param orderStatus 订单状态（可选）
     * @return 订单数量
     */
    Long countByUserIdAndStatus(@Param("userId") Long userId, 
                               @Param("orderStatus") Integer orderStatus);

    /**
     * 查询用户的所有订单（买家订单+卖家订单）
     * 
     * @param page 分页对象
     * @param userId 用户ID
     * @param orderStatus 订单状态（可选）
     * @return 订单分页列表
     */
    IPage<OrderInfo> selectByUserIdOrSellerIdWithPage(Page<OrderInfo> page, 
                                                      @Param("userId") Long userId, 
                                                      @Param("orderStatus") Integer orderStatus);

    OrderInfo selectByOrderNoAndUserId(String orderNo, Long userId);

    /**
     * 查询买家有退款记录的订单（关联refund_order表）
     */
    IPage<OrderInfo> selectByUserIdWithRefund(Page<OrderInfo> page,
                                               @Param("userId") Long userId);

    /**
     * 查询卖家有退款记录的订单（关联refund_order表）
     */
    IPage<OrderInfo> selectBySellerIdWithRefund(Page<OrderInfo> page,
                                                 @Param("sellerId") Long sellerId);

    /**
     * 查询买家有退款记录的订单，按状态列表筛选
     */
    IPage<OrderInfo> selectByUserIdWithRefundAndStatusList(Page<OrderInfo> page,
                                                           @Param("userId") Long userId,
                                                           @Param("statusList") List<Integer> statusList);

    /**
     * 查询卖家有退款记录的订单，按状态列表筛选
     */
    IPage<OrderInfo> selectBySellerIdWithRefundAndStatusList(Page<OrderInfo> page,
                                                             @Param("sellerId") Long sellerId,
                                                             @Param("statusList") List<Integer> statusList);

    /**
     * 查询买家待发货商品订单+所有权益订单
     */
    IPage<OrderInfo> selectByUserIdUnshipWithRights(Page<OrderInfo> page,
                                                      @Param("userId") Long userId,
                                                      @Param("orderStatus") Integer orderStatus,
                                                      @Param("includePickupCompleted") Boolean includePickupCompleted);

    /**
     * 查询卖家待发货商品订单+所有权益订单
     */
    IPage<OrderInfo> selectBySellerIdUnshipWithRights(Page<OrderInfo> page,
                                                        @Param("sellerId") Long sellerId,
                                                        @Param("orderStatus") Integer orderStatus,
                                                        @Param("includePickupCompleted") Boolean includePickupCompleted);

    /**
     * 更新微信物流token
     *
     * @param orderNo 订单号
     * @param waybillToken 微信物流token
     * @param deliveryId 运力公司编码
     * @return 更新行数
     */
    int updateWaybillToken(@Param("orderNo") String orderNo,
                          @Param("waybillToken") String waybillToken,
                          @Param("deliveryId") String deliveryId);

    /**
     * 更新物流状态
     *
     * @param orderNo 订单号
     * @param logisticsStatus 物流状态
     * @return 更新行数
     */
    int updateLogisticsStatus(@Param("orderNo") String orderNo,
                             @Param("logisticsStatus") Integer logisticsStatus);

    /**
     * 性能优化：卖家已支付订单销售额合计（SQL 聚合，替代全表拉到内存求和）。
     * 过滤条件与原 MP selectList 逻辑保持一致：deleted=0 + order_status IN (1,2,3) [+ 可选 create_time 区间]。
     *
     * @param sellerId 卖家ID
     * @param startTime 开始时间（含，可空）
     * @param endTime 结束时间（不含，可空）
     * @return 销售额合计（元）
     */
    @Select("<script>" +
            "SELECT COALESCE(SUM(total_amount), 0) FROM order_info " +
            "WHERE deleted = 0 AND seller_id = #{sellerId} AND order_status IN (1, 2, 3) " +
            "<if test='startTime != null'> AND create_time &gt;= #{startTime}</if>" +
            "<if test='endTime != null'> AND create_time &lt; #{endTime}</if>" +
            "</script>")
    BigDecimal sumTotalAmountBySeller(@Param("sellerId") Long sellerId,
                                      @Param("startTime") LocalDateTime startTime,
                                      @Param("endTime") LocalDateTime endTime);

    /**
     * 性能优化：按天分组统计卖家销售额（单次 GROUP BY 查询替代按天循环查询）。
     * 返回 Map：key "day"=yyyy-MM-dd 字符串，key "daySales"=BigDecimal 当日销售额。
     *
     * @param sellerId 卖家ID
     * @param startTime 开始时间（含）
     * @param endTime 结束时间（不含）
     * @return 按天销售额列表
     */
    @Select("SELECT DATE_FORMAT(create_time, '%Y-%m-%d') AS day, COALESCE(SUM(total_amount), 0) AS daySales " +
            "FROM order_info " +
            "WHERE deleted = 0 AND seller_id = #{sellerId} AND order_status IN (1, 2, 3) " +
            "AND create_time &gt;= #{startTime} AND create_time &lt; #{endTime} " +
            "GROUP BY DATE_FORMAT(create_time, '%Y-%m-%d')")
    List<Map<String, Object>> sumTotalAmountBySellerGroupByDay(@Param("sellerId") Long sellerId,
                                                               @Param("startTime") LocalDateTime startTime,
                                                               @Param("endTime") LocalDateTime endTime);

    @Select("<script>" +
            "SELECT IFNULL(SUM(CASE WHEN order_status IN (1, 2, 3) THEN total_amount ELSE 0 END), 0) AS completedAmount, " +
            "       COUNT(CASE WHEN order_status IN (1, 2, 3) THEN 1 END) AS orderCount, " +
            "       IFNULL(SUM(CASE WHEN order_status IN (1, 2) THEN total_amount ELSE 0 END), 0) AS pendingSettlement " +
            "FROM order_info WHERE deleted = 0 " +
            "<if test='start != null'> AND create_time &gt;= #{start} </if>" +
            "<if test='end != null'> AND create_time &lt;= #{end} </if>" +
            "</script>")
    Map<String, Object> summaryAmountAndCount(@Param("start") LocalDateTime start,
                                               @Param("end") LocalDateTime end);

}
