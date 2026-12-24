package com.example.ht.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 管理后台系统统计DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class AdminStatisticsDTO {

    /**
     * 用户统计
     */
    private UserStatistics userStatistics;

    /**
     * 商品统计
     */
    private ProductStatistics productStatistics;

    /**
     * 订单统计
     */
    private OrderStatistics orderStatistics;

    /**
     * 商家统计
     */
    private MerchantStatistics merchantStatistics;

    /**
     * Dashboard（/admin/statistics/dashboard）窗口统计指标（强类型版本）。
     *
     * <p>与接口返回 Map 中的 statistics/fundInflow/fundOutflow/profit 等字段一一对应，
     * 供前端后续按强类型对接；口径说明：
     * <ul>
     *   <li>销售/成交：order_info 已支付口径（deleted=0 AND pay_status IN (1,2,3)
     *       AND pay_time 非空 AND order_status NOT IN (0,4,15,16)）；</li>
     *   <li>已结算入账 settledAmount：窗口内 = payment_order 结算金额（商品部分）
     *       + commission_record 已结算/已提现（佣金部分），不含提现；
     *       settledPendingAmount：已满足结算条件、尚未打款的金额（wallet_account 余额+冻结，当前快照）；
     *       commissionPendingAmount：佣金账户待打款（commission_account 可提现余额+冻结，当前快照）；
     *       settledPendingTotalAmount：上面两项之和（是否并为一列由甲方确认）；</li>
     *   <li>资金流入 fundInflow：充值（recharge_record 支付成功）；资金流出 fundOutflow：订单退款（不含提现）；
     *       goodsIncomeAmount：商品销售收入（payment_order 支付成功）；
     *       fundIncreaseAmount = 充值 + 佣金 + 商品销售收入；fundDecreaseAmount = 提现 + 退款；
     *       fundAdjust = 资金加 − 资金减；commissionAmount：给商家的佣金（commission_record 已结算/已提现）；</li>
     *   <li>提现 withdrawAmount：withdraw_record 打款中(4)/打款完成(5)（不再读 transaction_record）；
     *       资金类指标已换源，原因见 AdminStatisticsMapper.xml 顶部的真库体检结论；</li>
     *   <li>profit：商品成交额 - 拿货价成本（明细数量 × sys_product.price1_num；price1 是 varchar）。</li>
     * </ul>
     */
    @Data
    public static class DashboardMetrics {
        /** 销售额（元） */
        private BigDecimal salesAmount;
        /** 成交订单数 */
        private Long dealOrderCount;
        /** 成交人数（去重买家） */
        private Long dealUserCount;
        /** 成交新用户（窗口内首次支付） */
        private Long newDealUserCount;
        /** 新增注册用户 */
        private Long newRegisterUserCount;
        /** 客单价（元） */
        private BigDecimal avgOrderValue;
        /** 提现金额（元，withdraw_record 打款中/已完成，单列，不计入资金流出） */
        private BigDecimal withdrawAmount;
        /** 已结算入账金额（元，窗口内 = 商品结算 + 佣金，不含提现） */
        private BigDecimal settledAmount;
        /** 已结算待打款金额（元，快照；= wallet_account 余额 + 提现中冻结） */
        private BigDecimal settledPendingAmount;
        /** 佣金账户待打款金额（元，快照；= commission_account 可提现余额 + 冻结） */
        private BigDecimal commissionPendingAmount;
        /** 两账户待打款合计（元，快照；= settledPendingAmount + commissionPendingAmount） */
        private BigDecimal settledPendingTotalAmount;
        /** 资金流入（元，充值：recharge_record 支付成功） */
        private BigDecimal fundInflow;
        /** 资金流出（元，订单退款，不纳入提现） */
        private BigDecimal fundOutflow;
        /** 资金加（元）= 充值 + 佣金 + 商品销售收入 */
        private BigDecimal fundIncreaseAmount;
        /** 资金减（元）= 提现 + 退款 */
        private BigDecimal fundDecreaseAmount;
        /** 资金加减净额（元）= 资金加 − 资金减 */
        private BigDecimal fundAdjust;
        /** 佣金金额（元，commission_record 已结算/已提现） */
        private BigDecimal commissionAmount;
        /** 商品销售收入（元，payment_order 支付成功实付金额） */
        private BigDecimal goodsIncomeAmount;
        /** 已结算入账中的商品结算部分（元，payment_order 结算金额） */
        private BigDecimal settledGoodsAmount;
        /** 利润（元，商品成交额 - 拿货价成本） */
        private BigDecimal profit;
        /** 商品成交额（元，订单明细口径，不含运费） */
        private BigDecimal goodsAmount;
        /** 拿货价成本（元） */
        private BigDecimal costAmount;
        /** 售后投诉数 */
        private Long afterSalesComplaint;
        /** 看货人数（去重） */
        private Long productViewers;
        /** 访问人数（UV，去重） */
        private Long visitors;
        /** 访问次数（PV） */
        private Long visits;
        /** 分享人数（去重） */
        private Long sharers;
        /** 分享次数 */
        private Long shareCount;
        /** 朋友圈分享次数 */
        private Long momentsShares;
        /** 微信端分享次数 */
        private Long wechatShares;
        /** 订单数量（窗口内创建，含未付款） */
        private Long orderCount;
        /** 待付款订单数 */
        private Long pendingPayment;
        /** 待发货订单数 */
        private Long pendingShipment;
        /** 已发货订单数 */
        private Long shipped;
        /** 商品销量（件，按订单明细） */
        private Long productSalesVolume;
        /** 日期类型：today/yesterday/last7days/last30days/custom */
        private String dateType;
        /** 统计开始日期 yyyy-MM-dd */
        private String startDate;
        /** 统计结束日期 yyyy-MM-dd */
        private String endDate;
    }

    /**
     * 用户统计数据
     */
    @Data
    public static class UserStatistics {
        private Long totalUsers;
        private Long activeUsers;
        private Long todayNewUsers;
        private Long monthNewUsers;
        private String activeRate;
        private List<Map<String, Object>> registrationTrend;
    }

    /**
     * 商品统计数据
     */
    @Data
    public static class ProductStatistics {
        private Long totalProducts;
        private Long publishedProducts;
        private Long draftProducts;
        private Long offlineProducts;
        private Long outOfStockProducts;
        private String publishRate;
        private List<Map<String, Object>> categoryDistribution;
    }

    /**
     * 订单统计数据
     */
    @Data
    public static class OrderStatistics {
        private Long totalOrders;
        private Long completedOrders;
        private Long pendingOrders;
        private Long cancelledOrders;
        private String completionRate;
        private List<Map<String, Object>> statusDistribution;
        private List<Map<String, Object>> orderTrend;
    }

    /**
     * 商家统计数据
     */
    @Data
    public static class MerchantStatistics {
        private Long totalMerchants;
        private Long approvedMerchants;
        private Long pendingMerchants;
        private Long rejectedMerchants;
        private String approvalRate;
        private List<Map<String, Object>> onboardTrend;
    }
}