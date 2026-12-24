package com.example.ht.service;

import com.example.ht.dto.AdminStatisticsDTO;

import java.util.List;
import java.util.Map;

/**
 * 管理后台系统统计Service接口
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface AdminStatisticsService {

    /**
     * 获取系统概览统计
     * 
     * @return 系统概览数据
     */
    Map<String, Object> getSystemOverview();

    /**
     * 获取完整统计数据
     * 
     * @return 完整统计数据
     */
    AdminStatisticsDTO getFullStatistics();

    /**
     * 获取运营数据统计
     * 
     * @param days 天数
     * @return 运营数据
     */
    Map<String, Object> getOperationData(int days);

    /**
     * 获取实时数据
     * 
     * @return 实时数据
     */
    Map<String, Object> getRealTimeData();

    /**
     * 获取增长趋势数据
     * 
     * @param days 天数
     * @return 增长趋势
     */
    Map<String, Object> getGrowthTrend(int days);

    /**
     * 获取Dashboard所需的完整数据
     * 包含12项核心指标和图表数据
     * 
     * @param dateType 日期类型：today, yesterday, last7days, last30days, custom
     * @param startDate 开始日期（custom时使用）
     * @param endDate 结束日期（custom时使用）
     * @return Dashboard完整数据
     */
    Map<String, Object> getDashboardData(String dateType, String startDate, String endDate);

    /**
     * 获取热销商品列表（真实统计，替换原 Dashboard 中的假数据）
     * 口径：时间窗口内已支付订单按商品聚合成交额，按成交额倒序取 TopN
     *
     * @param dateType  日期类型：today, yesterday, last7days, last30days, custom
     * @param startDate 开始日期（custom时使用，yyyy-MM-dd）
     * @param endDate   结束日期（custom时使用，yyyy-MM-dd）
     * @param topN      返回条数，默认10
     * @return 热销商品列表（productId/productName/salesQuantity/salesAmount/orderCount）
     */
    List<Map<String, Object>> getHotProducts(String dateType, String startDate, String endDate, Integer topN);

    /**
     * 获取成交用户列表（真实统计：下单且已支付的用户，按时间窗口过滤并分页）
     *
     * @param dateType  日期类型：today, yesterday, last7days, last30days, custom
     * @param startDate 开始日期（custom时使用，yyyy-MM-dd）
     * @param endDate   结束日期（custom时使用，yyyy-MM-dd）
     * @param page      页码，从1开始
     * @param size      每页条数
     * @return 分页结果 map：total/page/size/list
     */
    Map<String, Object> getDealUsers(String dateType, String startDate, String endDate, int page, int size);

    /**
     * 获取热销商品分页列表（需求13：管理端“热销商品列表”支持时间范围 + 排序 + 分页）。
     *
     * <p>口径与 {@link #getHotProducts} 完全一致（见 {@code AdminStatisticsMapper#selectHotProductsPage}），
     * 只是把 TopN 换成 offset/size 分页并支持排序字段。</p>
     *
     * @param dateType  日期类型：today, yesterday, last7days, last30days, custom
     * @param startDate 开始日期（custom时使用，yyyy-MM-dd）
     * @param endDate   结束日期（custom时使用，yyyy-MM-dd）
     * @param sortBy    排序字段：salesAmount（成交额，默认）/ salesQuantity（销量）/ orderCount（订单数）
     * @param page      页码，从1开始
     * @param size      每页条数（默认10，最大100）
     * @return 分页结果 map：total/page/size/sortBy/list
     */
    Map<String, Object> getHotProductsPage(String dateType, String startDate, String endDate,
                                           String sortBy, int page, int size);

    /**
     * 获取单个商品的交易用户（需求13：管理端“热销商品 → 交易用户查看/计算”下钻）。
     *
     * <p>口径：时间窗口内已支付订单里买过该商品（{@code order_item.product_id}）的去重买家，
     * 金额/件数只统计该商品本身。去重买家数由 {@code COUNT(DISTINCT user_id)} 直接计算，
     * 与 SQL 手算一致（见报告交叉验证）。</p>
     *
     * @param productId 商品ID
     * @return 分页结果 map：productId/total/page/size/list
     */
    Map<String, Object> getProductDealUsers(Long productId, String dateType, String startDate,
                                            String endDate, int page, int size);
}