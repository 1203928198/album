package com.example.ht.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 管理后台统计 Mapper（按时间窗口的真实统计）
 *
 * <p>与 {@link DashboardStatisticsMapper} 的差异：DashboardStatisticsMapper 提供首页“累计/今日”口径；
 * 本 Mapper 提供支持 {startTime, endTime} 时间窗口（今日/昨日/近7日/近30日/自定义）的窗口化统计，
 * 供 /admin/statistics 系列接口使用。</p>
 *
 * <p><b>统一口径（2026-09 修正，见各方法注释）</b>：
 * <ul>
 *   <li>已支付/成交订单：{@code order_info.deleted = 0 AND pay_status IN (1,2,3)
 *       AND pay_time IS NOT NULL AND order_status NOT IN (0,4,15,16)}
 *       （0=待付款，4=已取消，15=交易关闭，16=超时取消；见 {@code com.example.ht.enums.OrderStatus}。
 *       旧口径 {@code order_status >= 1} 会把 4=已取消计入成交，已修正）；</li>
 *   <li>资金类（2026-09 真库体检后换源，transaction_record 在本系统只有 21 行测试数据，
 *       不能作为资金统计来源）：
 *       充值/资金流入 = recharge_record(status=3)；
 *       提现 = withdraw_record(status IN (4,5)，amount_cent 为分)；
 *       佣金 = commission_record(status IN (1,2))；
 *       退款/资金流出 = refund_order(refund_status=3)；
 *       商品销售收入 = payment_order(pay_status=3，无 status 列)；
 *       资金加 = 充值 + 佣金 + 商品销售收入，资金减 = 提现 + 退款，二者相减 = 资金加减；
 *       已结算入账 = payment_order 结算金额 + 佣金；</li>
 *   <li>利润 = 商品成交额（order_item 明细） - 拿货价成本
 *       （明细数量 × sys_product.price1_num；price1 是 varchar，不可直接参与乘法）。</li>
 * </ul>
 *
 * @author ht
 * @since 2025-01-01
 */
@Mapper
public interface AdminStatisticsMapper {

    // ==================== 销售/成交（order_info 口径） ====================

    /**
     * 窗口内销售额（元）：已支付订单按 pay_time 统计（含运费）
     */
    BigDecimal selectSalesAmount(@Param("startTime") LocalDateTime startTime,
                                 @Param("endTime") LocalDateTime endTime);

    /**
     * 窗口内成交订单数：已支付订单数
     */
    Long selectPaidOrderCount(@Param("startTime") LocalDateTime startTime,
                              @Param("endTime") LocalDateTime endTime);

    /**
     * 窗口内成交人数：已支付订单去重买家数
     */
    Long selectPaidUserCount(@Param("startTime") LocalDateTime startTime,
                             @Param("endTime") LocalDateTime endTime);

    /**
     * 窗口内成交新用户数：首次支付时间落在窗口内的买家数
     */
    Long selectFirstPayUserCount(@Param("startTime") LocalDateTime startTime,
                                 @Param("endTime") LocalDateTime endTime);

    /**
     * 窗口内新增注册用户数（sys_user.create_time）
     */
    Long selectRegisteredUserCount(@Param("startTime") LocalDateTime startTime,
                                   @Param("endTime") LocalDateTime endTime);

    /**
     * 窗口内商品销量（件）：已支付订单的订单明细 order_item.quantity 合计
     */
    Long selectProductSalesQuantity(@Param("startTime") LocalDateTime startTime,
                                    @Param("endTime") LocalDateTime endTime);

    /**
     * 窗口内热销商品 TopN（按成交额倒序），基于 order_item 明细按商品聚合。
     *
     * <p>返回键：productId、productName（明细快照优先，回退 sys_product.name）、
     * orderProductImage（明细快照图）、productImageList（sys_product.image_list 原始 JSON）、
     * productMainImage（sys_product.main_image）、productSpec（明细规格快照）、
     * orderCount（去重订单号）、salesQuantity（件）、salesAmount（元）。
     * 图片回退链（image_list 首图 → main_image → 订单快照）由服务层完成。</p>
     */
    List<Map<String, Object>> selectHotProducts(@Param("startTime") LocalDateTime startTime,
                                                @Param("endTime") LocalDateTime endTime,
                                                @Param("limit") int limit);

    /**
     * 窗口内热销商品去重商品数（同一过滤条件，用于分页 total）。
     */
    Long countHotProducts(@Param("startTime") LocalDateTime startTime,
                          @Param("endTime") LocalDateTime endTime);

    /**
     * 窗口内热销商品分页列表（口径与 {@link #selectHotProducts} 完全一致，追加排序与分页）。
     *
     * <p>返回键同 {@link #selectHotProducts}。</p>
     *
     * @param sortBy 排序字段白名单：{@code salesAmount}（成交额，默认）/ {@code salesQuantity}（销量）/
     *               {@code orderCount}（订单数）；非法值按 salesAmount 处理
     * @param offset 偏移量
     * @param limit  每页条数
     */
    List<Map<String, Object>> selectHotProductsPage(@Param("startTime") LocalDateTime startTime,
                                                    @Param("endTime") LocalDateTime endTime,
                                                    @Param("sortBy") String sortBy,
                                                    @Param("offset") int offset,
                                                    @Param("limit") int limit);

    /**
     * 单商品维度交易用户去重数（窗口内已支付订单中买过该商品的去重买家数）。
     *
     * @param productId 商品ID（order_item.product_id）
     */
    Long countProductDealUsers(@Param("productId") Long productId,
                               @Param("startTime") LocalDateTime startTime,
                               @Param("endTime") LocalDateTime endTime);

    /**
     * 单商品维度交易用户分页明细。
     *
     * <p>返回键：userId、nickname、phone、avatarUrl、orderCount（该商品成交订单数）、
     * salesQuantity（该商品成交件数）、salesAmount（该商品成交额）、firstPayTime、lastPayTime。</p>
     */
    List<Map<String, Object>> selectProductDealUserPage(@Param("productId") Long productId,
                                                        @Param("startTime") LocalDateTime startTime,
                                                        @Param("endTime") LocalDateTime endTime,
                                                        @Param("offset") int offset,
                                                        @Param("limit") int limit);

    // ==================== 资金（transaction_record / refund_order / wallet_account） ====================

    /**
     * 窗口内提现金额（元）：withdraw_record 打款中(4)/打款完成(5) 的 amount_cent/100，按
     * {@code COALESCE(complete_time, create_time)} 归窗口。
     *
     * <p>提现属“已打款”，单独展示，不计入资金流出。真库体检后<b>不再读 transaction_record</b>：
     * 该表在本系统只有 21 行测试数据，且其 business_type=4 的行与 withdraw_record 极可能是同一批
     * 提现的同源记录，相加会双算。</p>
     */
    BigDecimal selectWithdrawAmount(@Param("startTime") LocalDateTime startTime,
                                    @Param("endTime") LocalDateTime endTime);

    /**
     * 窗口内充值金额（元，资金流入）：recharge_record（status=3 支付成功，按 pay_time 落窗）
     * + transaction_record business_type=3 中未被 recharge_record 覆盖的补计。
     *
     * <p>防双算：business_type=3 的流水按“同用户 + 同一天 + 同金额（差 &lt; 0.01）”与
     * recharge_record 比对，命中则视为同一笔充值已计入，不再补计。</p>
     */
    BigDecimal selectRechargeAmount(@Param("startTime") LocalDateTime startTime,
                                    @Param("endTime") LocalDateTime endTime);

    /**
     * 窗口内商品销售收入（元）：payment_order 支付成功（{@code pay_status=3}，该表无 status 列）的
     * 实付金额，按 pay_time 落窗。金额回退链 {@code actual_amount → payment_amount}。
     * 是“资金加”的组成部分。
     */
    BigDecimal selectGoodsIncomeAmount(@Param("startTime") LocalDateTime startTime,
                                       @Param("endTime") LocalDateTime endTime);

    /**
     * 窗口内“已结算入账”中的商品结算部分（元）：payment_order 支付成功后的结算金额，
     * 回退链 {@code settlement_amt → actual_amount → payment_amount}；与佣金（commission_record）相加
     * 即为窗口内“已结算入账”（不含提现）。
     */
    BigDecimal selectSettledGoodsAmount(@Param("startTime") LocalDateTime startTime,
                                        @Param("endTime") LocalDateTime endTime);

    /**
     * 窗口内资金流出（元）：订单退款金额（refund_order 退款成功 refund_status=3，按 refund_time 归窗口）。
     * 甲方口径：资金流出统计订单退款，不纳入提现。
     */
    BigDecimal selectFundOutAmount(@Param("startTime") LocalDateTime startTime,
                                   @Param("endTime") LocalDateTime endTime);

    /**
     * 窗口内佣金金额（元）：commission_record 已结算/已提现（status IN (1,2)），
     * 按结算时间（无则创建时间）归窗口。
     */
    BigDecimal selectCommissionAmount(@Param("startTime") LocalDateTime startTime,
                                      @Param("endTime") LocalDateTime endTime);

    /**
     * 窗口内商品成交额（元，订单明细口径，不含运费）：利润分子
     */
    BigDecimal selectGoodsAmount(@Param("startTime") LocalDateTime startTime,
                                 @Param("endTime") LocalDateTime endTime);

    /**
     * 窗口内拿货价成本（元）：订单明细数量 × sys_product.price1（拿货价），利润分母
     */
    BigDecimal selectCostAmount(@Param("startTime") LocalDateTime startTime,
                                @Param("endTime") LocalDateTime endTime);

    /**
     * 窗口内利润（元）：商品成交额（order_item.total_amount） - 拿货价成本（数量 × sys_product.price1）。
     * 成本口径按甲方要求使用“拿货价”price1（price2=批发价、price3=打包价、price4=代发价不参与）。
     */
    BigDecimal selectProfitAmount(@Param("startTime") LocalDateTime startTime,
                                  @Param("endTime") LocalDateTime endTime);

    /**
     * 已结算待打款金额（元，当前快照，不随时间窗变化）：
     * wallet_account SUM(balance_cent + frozen_amount_cent)/100 —— 自营账户已满足结算条件、
     * 尚未实际打款的金额（balance=已结算入账余额，frozen=提现处理中冻结），不含已提现成功部分。
     */
    BigDecimal selectSettledPendingAmount();

    /**
     * 佣金账户待打款金额（元，当前快照，不随时间窗变化）：
     * commission_account SUM(available_balance + frozen_balance)（该表金额为 decimal 元，无 amount_cent）。
     *
     * <p>作为“佣金账户”独立口径单列；服务层另给 settledPendingTotalAmount = 本值 + 自营快照。
     * 注意：若该表与 wallet_account(account_type=2) 记录的是同一笔佣金（同源镜像），两者相加会双算，
     * 需先在真库确认 wallet_account 是否存在 account_type=2 行再决定是否合并展示。</p>
     */
    BigDecimal selectCommissionPendingAmount();

    // ==================== 订单状态（order_info 创建时间窗口） ====================

    /**
     * 窗口内创建订单总数（全状态，含未付款）
     */
    Long selectCreatedOrderCount(@Param("startTime") LocalDateTime startTime,
                                 @Param("endTime") LocalDateTime endTime);

    /**
     * 窗口内创建订单按 order_status 分组计数（key: orderStatus / orderCount）
     */
    List<Map<String, Object>> selectOrderStatusCounts(@Param("startTime") LocalDateTime startTime,
                                                      @Param("endTime") LocalDateTime endTime);

    /**
     * 窗口内“已发货”订单数：待收货(2) ∪ 已完成(3) ∪ {@code ship_time} 非空，口径与卖家侧完全一致；
     * 已显式排除待付款/已取消/交易关闭/超时取消(0,4,15,16)。按创建时间归窗口。
     */
    Long selectShippedCount(@Param("startTime") LocalDateTime startTime,
                            @Param("endTime") LocalDateTime endTime);

    // ==================== 售后投诉 ====================

    /**
     * 窗口内售后投诉数（order_complaint 按创建时间，投诉即计入，不分状态）
     */
    Long selectComplaintCount(@Param("startTime") LocalDateTime startTime,
                              @Param("endTime") LocalDateTime endTime);

    // ==================== 访问 / 分享（行为日志） ====================

    /**
     * 窗口内看货人数：商品浏览(visit_type=1) ∪ 店铺浏览(visit_type=2) 去重用户数
     */
    Long selectProductViewerCount(@Param("startTime") LocalDateTime startTime,
                                  @Param("endTime") LocalDateTime endTime);

    /**
     * 窗口内访问人数(UV)：user_visit_log 去重用户数（user_id 非空）
     */
    Long selectVisitUserCount(@Param("startTime") LocalDateTime startTime,
                              @Param("endTime") LocalDateTime endTime);

    /**
     * 窗口内访问次数(PV)：user_visit_log 记录数
     */
    Long selectVisitCount(@Param("startTime") LocalDateTime startTime,
                          @Param("endTime") LocalDateTime endTime);

    /**
     * 窗口内分享人数：share_log ∪ product_share_record 去重分享用户数
     */
    Long selectShareUserCount(@Param("startTime") LocalDateTime startTime,
                              @Param("endTime") LocalDateTime endTime);

    /**
     * 窗口内分享次数：share_log 全部 + 仅存在于 product_share_record 的历史商品分享
     */
    Long selectShareCount(@Param("startTime") LocalDateTime startTime,
                          @Param("endTime") LocalDateTime endTime);

    /**
     * 窗口内朋友圈(MOMENTS)分享成功次数
     */
    Long selectMomentsShareCount(@Param("startTime") LocalDateTime startTime,
                                 @Param("endTime") LocalDateTime endTime);

    /**
     * 窗口内微信好友(WECHAT)分享成功次数（含历史商品分享记录，小程序端均属微信端分享）
     */
    Long selectWechatShareCount(@Param("startTime") LocalDateTime startTime,
                                @Param("endTime") LocalDateTime endTime);

    // ==================== 趋势（按天，供图表） ====================

    /**
     * 窗口内已支付订单按天聚合：day(yyyy-MM-dd)/orderCount/sales
     */
    List<Map<String, Object>> selectDailyOrderTrend(@Param("startTime") LocalDateTime startTime,
                                                    @Param("endTime") LocalDateTime endTime);

    /**
     * 窗口内注册用户按天聚合：day(yyyy-MM-dd)/userCount
     */
    List<Map<String, Object>> selectDailyUserTrend(@Param("startTime") LocalDateTime startTime,
                                                   @Param("endTime") LocalDateTime endTime);

    // ==================== 成交用户列表 ====================

    /**
     * 窗口内成交用户总数（去重买家数），用于分页 total
     */
    Long countDealUsers(@Param("startTime") LocalDateTime startTime,
                        @Param("endTime") LocalDateTime endTime);

    /**
     * 窗口内成交用户分页列表：买家（订单维度）× 买家（明细利润维度）× 买家（售后维度）三张派生表一次 JOIN
     * + 用户基础信息。口径与卖家侧 {@code SellerStatisticsMapper#selectDealUserPageBySeller} 一致（无 seller_id 过滤）。
     *
     * <p>返回键：userId、nickname、phone、avatarUrl、orderCount（销售订单）、payAmount（成交额）、
     * pendingShipment（待发货）、shipped（已发货）、afterSalesCount（售后）、refundAmount（退款）、
     * profitAmount（利润）、firstPayTime、lastPayTime</p>
     */
    List<Map<String, Object>> selectDealUserPage(@Param("startTime") LocalDateTime startTime,
                                                 @Param("endTime") LocalDateTime endTime,
                                                 @Param("offset") int offset,
                                                 @Param("limit") int limit);
}
