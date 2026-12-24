package com.example.ht.user.service;

import com.example.ht.user.dto.SellerDealUserDTO;
import com.example.ht.user.dto.SellerHotProductDTO;

import java.util.List;
import java.util.Map;

/**
 * 卖家自己的热销商品 / 成交用户统计服务（小程序端“我的 → 更多数据”二级页）
 *
 * <p>与 {@link UserStatisticsService} 的区别：本服务只提供“卖家自己”维度的明细列表，
 * 全部口径都带 {@code order_info.seller_id = 当前登录用户} 过滤，与
 * {@code /admin/statistics/hot-products}、{@code /admin/statistics/deal-users} 的全平台口径保持一致。</p>
 *
 * @author ht
 * @since 2026-09-12
 */
public interface SellerStatisticsExtraService {

    /**
     * 卖家热销商品 TopN（窗口内已支付订单，按成交额倒序）
     *
     * @param sellerId  卖家用户ID（当前登录用户）
     * @param dateType  时间窗口类型：today/yesterday/week|last7days/month|last30days/custom
     * @param startDate 自定义开始日期（yyyy-MM-dd，dateType=custom 时生效）
     * @param endDate   自定义结束日期（yyyy-MM-dd，dateType=custom 时生效）
     * @param topN      返回条数（默认 10，最大 50）
     * @return 热销商品列表（含商品名称/图片/规格/成交数量/成交额/订单数）
     */
    List<SellerHotProductDTO> getHotProducts(Long sellerId, String dateType, String startDate, String endDate, Integer topN);

    /**
     * 卖家成交用户分页列表（窗口内已支付订单按买家聚合）
     *
     * @param sellerId  卖家用户ID（当前登录用户）
     * @param dateType  时间窗口类型：today/yesterday/week|last7days/month|last30days/custom
     * @param startDate 自定义开始日期（yyyy-MM-dd）
     * @param endDate   自定义结束日期（yyyy-MM-dd）
     * @param page      页码（从 1 开始）
     * @param size      每页条数（默认 10，最大 50）
     * @return {@code {list, total, page, size}}，list 为 {@link SellerDealUserDTO}
     */
    Map<String, Object> getDealUsers(Long sellerId, String dateType, String startDate, String endDate, int page, int size);

    /**
     * 卖家热销商品分页列表（需求13：小程序端“热销商品”支持加载更多 + 排序切换）。
     *
     * <p>口径与 {@link #getHotProducts} 完全一致，仅把 TopN 换成 offset/size 分页并支持排序字段。</p>
     *
     * @param sortBy 排序字段：salesAmount（成交额，默认）/ salesQuantity（销量）/ orderCount（订单数）
     * @return {@code {list, total, page, size, sortBy}}，list 为 {@link SellerHotProductDTO}
     */
    Map<String, Object> getHotProductsPage(Long sellerId, String dateType, String startDate, String endDate,
                                           String sortBy, int page, int size);

    /**
     * 卖家单个商品的交易用户（需求13：小程序端“热销商品 → 查看交易用户”下钻）。
     *
     * <p>限定 {@code seller_id = 当前登录卖家}，卖不到别人商品的买家；金额/件数只统计该商品本身。
     * 售后退款/利润不做商品级下沉——{@code refund_order} 无 product_id，无法可靠归因，故不返回。</p>
     *
     * @return {@code {list, total, page, size, productId}}，list 每行含 userId/nickname/avatarUrl/
     *         orderCount/salesQuantity/salesAmount/firstPayTime/lastPayTime
     */
    Map<String, Object> getProductDealUsers(Long sellerId, Long productId, String dateType, String startDate,
                                            String endDate, int page, int size);
}
