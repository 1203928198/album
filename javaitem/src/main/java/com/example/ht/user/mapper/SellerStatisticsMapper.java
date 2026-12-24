package com.example.ht.user.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 小程序端（卖家）统计 Mapper —— 全部按真实表聚合，不使用占位值。
 *
 * <p>统一约定：
 * <ul>
 *   <li>时间窗口左闭右开 [{@code startTime}, {@code endTime})；</li>
 *   <li>“已支付/成交”订单口径：{@code order_info.deleted = 0 AND pay_status IN (1,2,3)
 *       AND pay_time IS NOT NULL AND order_status NOT IN (0,4,15,16)}
 *       （0=待付款，4=已取消，15=交易关闭，16=超时取消；见 {@code com.example.ht.enums.OrderStatus}）；</li>
 *   <li>“待付款”按 {@code order_status = 0 AND (pay_status IS NULL OR pay_status = 0)}；</li>
 *   <li>“已发货”按 {@code order_status IN (2,3) AND ship_time IS NOT NULL}
 *       （2=待收货即已发货，3=已完成；枚举见 OrderStatus）；</li>
 *   <li>金额一律为“元”。资金类指标已按真库体检换源（transaction_record 只有 21 行测试数据）：
 *       充值 = recharge_record(status=3)；提现 = withdraw_record(status IN (4,5)，amount_cent 为分)；
 *       佣金 = commission_record(status IN (1,2))；退款 = refund_order(refund_status=3)；
 *       商品销售收入 = payment_order(pay_status=3)。</li>
 * </ul>
 *
 * @author ht
 * @since 2026-09-12
 */
@Mapper
public interface SellerStatisticsMapper {

    /**
     * 交易/订单汇总（一次聚合查询返回多个指标，避免 N+1）。
     *
     * <p>返回键：salesAmount 销售额(元)、completedOrders 成交订单数、dealPeople 成交人数(去重买家)、
     * orderCount 下单总数(窗口内创建)、pendingPayment 待付款、pendingShipment 待发货、
     * shipped 已发货、productSalesVolume 商品销量(件)、goodsAmount 商品成交额(元，按订单明细)、
     * costAmount 拿货价成本(元，SUM(明细数量 × sys_product.price1))</p>
     *
     * @param sellerId  卖家用户ID（order_info.seller_id）
     * @param startTime 窗口开始（含）
     * @param endTime   窗口结束（不含）
     */
    Map<String, Object> selectTradeSummary(@Param("sellerId") Long sellerId,
                                           @Param("startTime") LocalDateTime startTime,
                                           @Param("endTime") LocalDateTime endTime);

    /**
     * 资金汇总（一次聚合查询）。
     *
     * <p>2026-09 真库体检后换源：transaction_record 在本系统只有 21 行测试数据（business_type 仅 4、6），
     * 故资金类指标以业务表为主来源。</p>
     *
     * <p>返回键：rechargeAmount 充值(元，资金流入；recharge_record status=3 + transaction_record(3) 未覆盖补计)、
     * withdrawAmount 提现(元；withdraw_record status IN (4,5)，amount_cent/100)、
     * commissionIncome 佣金入账(元；commission_record status IN (1,2))、
     * refundAmount 订单退款(元，资金流出口径)、
     * goodsIncomeAmount 商品销售收入(元；payment_order pay_status=3 实付金额)、
     * settledGoodsAmount 已结算商品部分(元；payment_order settlement_amt)。
     * 资金加 = 充值 + 佣金 + 商品销售收入、资金减 = 提现 + 退款、已结算入账 = 商品结算部分 + 佣金，
     * 均由 Service 用上述分量按公示组合计算。</p>
     *
     * @param userId    用户ID
     * @param startTime 窗口开始（含）
     * @param endTime   窗口结束（不含）
     */
    Map<String, Object> selectFundSummary(@Param("userId") Long userId,
                                          @Param("startTime") LocalDateTime startTime,
                                          @Param("endTime") LocalDateTime endTime);

    /**
     * 访问量汇总（一次聚合查询，user_visit_log 为真实埋点数据源）。
     *
     * <p>返回键：visitors 访问人数(去重)、visits 访问次数(PV)、productViewers 看货人数(去重)。
     * 看货口径 = 店铺浏览(visit_type=2，target_id=店铺ID) ∪ 商品浏览(visit_type=1，target_id=商品ID
     * 且商品属于该卖家)。当前小程序只在店铺维度埋点，故看货人数与访问人数同源；
     * 一旦商品详情页接入 visit_type=1 埋点，看货人数会自动包含商品浏览，无需再改 SQL。</p>
     *
     * @param sellerId  卖家用户ID（商品归属 sys_product.create_user_id）
     * @param shopId    卖家店铺ID（可为 null：无店铺时仅按商品维度统计）
     * @param startTime 窗口开始（含）
     * @param endTime   窗口结束（不含）
     */
    Map<String, Object> selectVisitSummary(@Param("sellerId") Long sellerId,
                                           @Param("shopId") Long shopId,
                                           @Param("startTime") LocalDateTime startTime,
                                           @Param("endTime") LocalDateTime endTime);

    /**
     * 分享汇总（一次聚合查询）。
     *
     * <p>数据源：{@code share_log}（多目标分享记录，含 share_target=MOMENTS/WECHAT）∪
     * {@code product_share_record}（商品分享接口真实落库记录，同一用户同一商品只保留最近一次时间）。
     * 两者取并集，并对仅在 product_share_record 中存在的历史数据补计，避免同一分享重复计数。</p>
     *
     * <p>返回键：sharers 分享人数(去重)、shareCount 分享次数、momentsShares 朋友圈分享次数、
     * wechatShares 微信端分享次数</p>
     *
     * @param sellerId  卖家用户ID
     * @param shopId    卖家店铺ID（可为 null）
     * @param startTime 窗口开始（含）
     * @param endTime   窗口结束（不含）
     */
    Map<String, Object> selectShareSummary(@Param("sellerId") Long sellerId,
                                           @Param("shopId") Long shopId,
                                           @Param("startTime") LocalDateTime startTime,
                                           @Param("endTime") LocalDateTime endTime);

    /**
     * 卖家侧“成交新用户”数：窗口内首次支付买家数（与管理端
     * {@code AdminStatisticsMapper#selectFirstPayUserCount} 同口径，仅增加 seller_id 过滤）。
     *
     * <p>买家在该卖家成交订单中的首次支付时间（MIN(pay_time)）落在窗口内，即计为 1 个成交新用户。</p>
     *
     * @param sellerId  卖家用户ID（order_info.seller_id）
     * @param startTime 窗口开始（含）
     * @param endTime   窗口结束（不含）
     */
    Long selectFirstPayUserCountBySeller(@Param("sellerId") Long sellerId,
                                         @Param("startTime") LocalDateTime startTime,
                                         @Param("endTime") LocalDateTime endTime);

    /**
     * 售后投诉数：窗口内 order_complaint 中属于该卖家的投诉（优先按订单归属，兼容按店铺归属）。
     *
     * @param sellerId  卖家用户ID
     * @param shopId    卖家店铺ID（可为 null）
     * @param startTime 窗口开始（含）
     * @param endTime   窗口结束（不含）
     */
    Long selectComplaintCount(@Param("sellerId") Long sellerId,
                              @Param("shopId") Long shopId,
                              @Param("startTime") LocalDateTime startTime,
                              @Param("endTime") LocalDateTime endTime);

    /**
     * 卖家热销商品 TopN：窗口内该卖家已支付订单的订单明细聚合，按商品成交额倒序（一次聚合，无 N+1）。
     *
     * <p>返回键：productId、productName（明细快照优先，回退 sys_product.name）、
     * orderProductImage（明细快照图）、productMainImage（sys_product.main_image）、
     * productImageList（sys_product.image_list 原始 JSON，由服务层取首图）、
     * productSpec（明细规格快照）、orderCount（去重订单号）、salesQuantity（件）、salesAmount（元）。</p>
     *
     * @param sellerId  卖家用户ID（order_info.seller_id）
     * @param startTime 窗口开始（含）
     * @param endTime   窗口结束（不含）
     * @param limit     返回条数
     */
    List<Map<String, Object>> selectHotProductsBySeller(@Param("sellerId") Long sellerId,
                                                        @Param("startTime") LocalDateTime startTime,
                                                        @Param("endTime") LocalDateTime endTime,
                                                        @Param("limit") int limit);

    /**
     * 卖家热销商品去重商品数（与 {@link #selectHotProductsPageBySeller} 同源同过滤，用于分页 total）。
     */
    Long countHotProductsBySeller(@Param("sellerId") Long sellerId,
                                  @Param("startTime") LocalDateTime startTime,
                                  @Param("endTime") LocalDateTime endTime);

    /**
     * 卖家热销商品分页列表（口径与 {@link #selectHotProductsBySeller} 完全一致，追加排序与分页）。
     *
     * <p>返回键同 {@link #selectHotProductsBySeller}。</p>
     *
     * @param sortBy 排序白名单：{@code salesAmount}（默认）/ {@code salesQuantity} / {@code orderCount}；
     *               非法值按 salesAmount 处理
     * @param offset 偏移量
     * @param limit  每页条数
     */
    List<Map<String, Object>> selectHotProductsPageBySeller(@Param("sellerId") Long sellerId,
                                                            @Param("startTime") LocalDateTime startTime,
                                                            @Param("endTime") LocalDateTime endTime,
                                                            @Param("sortBy") String sortBy,
                                                            @Param("offset") int offset,
                                                            @Param("limit") int limit);

    /**
     * 卖家单商品维度交易用户去重数（窗口内该卖家已支付订单中买过该商品的去重买家数）。
     */
    Long countProductDealUsersBySeller(@Param("sellerId") Long sellerId,
                                       @Param("productId") Long productId,
                                       @Param("startTime") LocalDateTime startTime,
                                       @Param("endTime") LocalDateTime endTime);

    /**
     * 卖家单商品维度交易用户分页明细。
     *
     * <p>返回键：userId、nickname、avatarUrl、orderCount（该商品成交订单数）、
     * salesQuantity（该商品成交件数）、salesAmount（该商品成交额）、firstPayTime、lastPayTime。</p>
     */
    List<Map<String, Object>> selectProductDealUserPageBySeller(@Param("sellerId") Long sellerId,
                                                                @Param("productId") Long productId,
                                                                @Param("startTime") LocalDateTime startTime,
                                                                @Param("endTime") LocalDateTime endTime,
                                                                @Param("offset") int offset,
                                                                @Param("limit") int limit);

    /**
     * 卖家成交用户总数（窗口内该卖家的去重买家数），用于分页 total。
     *
     * @param sellerId  卖家用户ID
     * @param startTime 窗口开始（含）
     * @param endTime   窗口结束（不含）
     */
    Long countDealUsersBySeller(@Param("sellerId") Long sellerId,
                                @Param("startTime") LocalDateTime startTime,
                                @Param("endTime") LocalDateTime endTime);

    /**
     * 卖家成交用户分页列表：一位买家一行，含订单数/成交额/待发货/已发货/售后数/退款金额/利润。
     *
     * <p>返回键：userId、nickname、avatarUrl、orderCount、salesAmount、
     * pendingShipment、shipped、afterSalesCount、refundAmount、profitAmount。</p>
     *
     * @param sellerId  卖家用户ID
     * @param startTime 窗口开始（含）
     * @param endTime   窗口结束（不含）
     * @param offset    偏移量
     * @param limit     每页条数
     */
    List<Map<String, Object>> selectDealUserPageBySeller(@Param("sellerId") Long sellerId,
                                                         @Param("startTime") LocalDateTime startTime,
                                                         @Param("endTime") LocalDateTime endTime,
                                                         @Param("offset") int offset,
                                                         @Param("limit") int limit);
}
