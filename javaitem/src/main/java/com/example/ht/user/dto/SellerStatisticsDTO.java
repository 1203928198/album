package com.example.ht.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 卖家统计数据DTO（小程序端 /user/seller/statistics）
 *
 * <p>口径说明（全部为真实聚合，不再有写死的 0/-1 占位值）：
 * <ul>
 *   <li>销售额/成交订单/成交人数/成交新用户：order_info 已支付口径
 *       （deleted=0 AND pay_status IN (1,2,3) AND pay_time 非空 AND order_status NOT IN (0,4,15,16)）；</li>
 *   <li>已结算金额 settledAmount：已满足结算条件、尚未打款的金额（钱包“余额 + 提现中冻结”快照）；</li>
 *   <li>待结算额 pendingSettlement：钱包待结算金额（尚未满足结算条件）；</li>
 *   <li>资金流入 fundInflow：充值流水（不是订单收入）；资金流出 fundOutflow：订单退款金额（不含提现）；</li>
 *   <li>利润 profit：商品成交额 - 拿货价成本（成本 = 明细数量 × sys_product.price1 拿货价）；</li>
 *   <li>资金加减 fundAdjust：资金加（商品销售+佣金+充值）- 资金减（提现+退款），其中含给商家的佣金；</li>
 *   <li>看货人数/访问人数/访问次数/分享人数/朋友圈分享次数：user_visit_log、share_log、product_share_record 真实统计。</li>
 * </ul>
 *
 * @author ht
 * @since 2025-12-06
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "卖家统计数据")
public class SellerStatisticsDTO {

    // ==================== 原有字段（保持兼容，前端 my-shop 已在用） ====================

    @Schema(description = "销售额（元，已支付订单总金额）", example = "12580.50")
    private String salesAmount;

    @Schema(description = "新增粉丝", example = "28")
    private String newFollowers;

    @Schema(description = "成交订单数", example = "156")
    private String completedOrders;

    @Schema(description = "待结算额（元，尚未满足结算条件）", example = "3200.00")
    private String pendingSettlement;

    @Schema(description = "售后投诉数", example = "2")
    private String complaints;

    @Schema(description = "成交人数（去重买家）", example = "50")
    private String dealPeople;

    @Schema(description = "成交新用户（窗口内首次支付买家，口径与管理端一致；只改取值来源，字段名不变）", example = "20")
    private String newUsers;

    @Schema(description = "客单价平均（销售额/成交订单数）", example = "128.50")
    private String avgPrice;

    @Schema(description = "提现金额（元，窗口内提现成功流水，不计入资金流出）", example = "500.00")
    private String withdrawAmount;

    @Schema(description = "已结算金额（元，已满足结算条件、待打款的金额；= 钱包余额 + 提现中冻结）", example = "1200.00")
    private String settledAmount;

    @Schema(description = "看货人数（去重；商品/店铺浏览人数）", example = "100")
    private String productViewers;

    @Schema(description = "分享人数（去重，含商品分享与店铺分享）", example = "30")
    private String sharers;

    @Schema(description = "加入人数（窗口内新增粉丝）", example = "15")
    private String joiners;

    @Schema(description = "访问人数（去重访客）", example = "200")
    private String visitors;

    @Schema(description = "访问次数（PV）", example = "350")
    private String visits;

    @Schema(description = "朋友圈分享次数", example = "25")
    private String momentsShares;

    // ==================== 本次补齐字段（管理端/小程序端统一口径，前端可逐步接入） ====================

    @Schema(description = "资金流入（元，充值流水；非订单收入）", example = "2000.00")
    private String fundInflow;

    @Schema(description = "资金流出（元，订单退款金额；不纳入提现）", example = "300.00")
    private String fundOutflow;

    @Schema(description = "利润（元，商品成交额 - 拿货价成本；成本按 sys_product.price1 拿货价 × 明细数量）", example = "860.50")
    private String profit;

    @Schema(description = "售后投诉数（与 complaints 同值，命名对齐甲方口径）", example = "2")
    private String afterSalesComplaint;

    @Schema(description = "资金加减（元，资金加 - 资金减，含给佣金）", example = "1700.00")
    private String fundAdjust;

    @Schema(description = "佣金入账（元，佣金记录已结算金额，即“给佣金”部分）", example = "120.00")
    private String commissionIncome;

    @Schema(description = "已结算入账金额（元，商品销售+佣金入账流水，不含提现）", example = "1100.00")
    private String settledIncomeAmount;

    @Schema(description = "订单数量（窗口内创建的全部订单，含未付款）", example = "180")
    private String orderCount;

    @Schema(description = "待付款订单数", example = "12")
    private String pendingPayment;

    @Schema(description = "待发货订单数", example = "20")
    private String pendingShipment;

    @Schema(description = "已发货订单数（窗口内创建、状态为待收货/已完成或已有发货时间的订单）", example = "35")
    private String shipped;

    @Schema(description = "商品销量（件，按订单明细数量汇总）", example = "420")
    private String productSalesVolume;

    @Schema(description = "分享次数（含商品/店铺分享，兼容历史商品分享记录）", example = "60")
    private String shareCount;

    @Schema(description = "微信端分享次数（share_log 微信好友分享 + 小程序商品分享记录）", example = "40")
    private String wechatShares;

    @Schema(description = "商品成本合计（元，拿货价口径，用于核对利润）", example = "5200.00")
    private String costAmount;

    @Schema(description = "统计窗口开始时间（yyyy-MM-dd HH:mm:ss，左闭）", example = "2026-09-12 00:00:00")
    private String startTime;

    @Schema(description = "统计窗口结束时间（yyyy-MM-dd HH:mm:ss，右开）", example = "2026-09-13 00:00:00")
    private String endTime;

    @Schema(description = "商品销售收入（元，窗口内 payment_order 支付成功实付金额；资金加的组成部分）",
            example = "8600.00")
    private String goodsIncomeAmount;

    @Schema(description = "已结算入账中的商品结算部分（元，payment_order.settlement_amt 口径；与佣金相加为 settledIncomeAmount）",
            example = "7800.00")
    private String settledGoodsAmount;

    @Schema(description = "日期范围标识：today/yesterday/week/month/custom", example = "today")
    private String dateRange;
}
