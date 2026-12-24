package com.example.ht.user.controller;

import com.example.ht.common.Result;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.user.dto.SellerDealUserDTO;
import com.example.ht.user.dto.SellerHotProductDTO;
import com.example.ht.user.service.SellerStatisticsExtraService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 卖家统计扩展控制器（小程序端“我的 → 更多数据”明细页）
 *
 * <p>请求前缀与 {@code /user/seller/statistics} 保持一致，均为 {@code /user/seller/...}：
 * <ul>
 *   <li>{@code GET /user/seller/hot-products} 我的热销商品（按成交额 TopN）；</li>
 *   <li>{@code GET /user/seller/deal-users} 我的交易用户（分页）。</li>
 * </ul>
 *
 * <p>管理端的对应全平台接口为 {@code /admin/statistics/hot-products} 与
 * {@code /admin/statistics/deal-users}（甲方要求管理端与小程序端都要有）。</p>
 *
 * @author ht
 * @since 2026-09-12
 */
@Slf4j
@RestController
@RequestMapping("/user/seller")
@RequiredArgsConstructor
@Tag(name = "卖家统计扩展", description = "小程序端卖家的热销商品与交易用户明细统计")
public class SellerStatisticsExtraController {

    private final SellerStatisticsExtraService sellerStatisticsExtraService;

    /**
     * 我的热销商品（时间窗口内已支付订单，按成交额倒序 TopN）
     */
    @GetMapping("/hot-products")
    @Operation(summary = "获取我的热销商品",
            description = "按当前登录卖家统计热销商品TopN（商品名称/图片/规格/成交数量/成交额/订单数）。"
                    + "时间窗口：today 今日 / yesterday 昨日 / week|last7days 近7日 / "
                    + "month|last30days 近30日 / custom 自定义（配合 startDate、endDate，含当天）")
    public Result<List<SellerHotProductDTO>> getHotProducts(
            @Parameter(description = "日期类型: today, yesterday, week|last7days, month|last30days, custom")
            @RequestParam(value = "dateType", required = false, defaultValue = "today") String dateType,
            @Parameter(description = "开始日期，格式：yyyy-MM-dd")
            @RequestParam(value = "startDate", required = false) String startDate,
            @Parameter(description = "结束日期，格式：yyyy-MM-dd")
            @RequestParam(value = "endDate", required = false) String endDate,
            @Parameter(description = "返回条数，默认10，最大50")
            @RequestParam(value = "topN", required = false, defaultValue = "10") Integer topN) {

        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        log.info("获取我的热销商品, userId: {}, dateType: {}, startDate: {}, endDate: {}, topN: {}",
                userId, dateType, startDate, endDate, topN);
        try {
            List<SellerHotProductDTO> list = sellerStatisticsExtraService.getHotProducts(
                    userId, dateType, startDate, endDate, topN);
            return Result.success(list);
        } catch (Exception e) {
            log.error("获取我的热销商品失败, userId: {}", userId, e);
            return Result.error(500, "获取热销商品失败");
        }
    }

    /**
     * 我的热销商品分页列表（需求13：小程序端“热销商品”加载更多 + 排序切换）
     */
    @GetMapping("/hot-products/page")
    @Operation(summary = "分页获取我的热销商品",
            description = "按当前登录卖家分页统计热销商品，支持排序（salesAmount 成交额 / salesQuantity 销量 / "
                    + "orderCount 订单数）与分页；时间窗口同 /hot-products")
    public Result<Map<String, Object>> getHotProductsPage(
            @Parameter(description = "日期类型: today, yesterday, week|last7days, month|last30days, custom")
            @RequestParam(value = "dateType", required = false, defaultValue = "today") String dateType,
            @Parameter(description = "开始日期，格式：yyyy-MM-dd")
            @RequestParam(value = "startDate", required = false) String startDate,
            @Parameter(description = "结束日期，格式：yyyy-MM-dd")
            @RequestParam(value = "endDate", required = false) String endDate,
            @Parameter(description = "排序字段: salesAmount(默认)/salesQuantity/orderCount")
            @RequestParam(value = "sortBy", required = false, defaultValue = "salesAmount") String sortBy,
            @Parameter(description = "页码，从1开始")
            @RequestParam(value = "page", required = false, defaultValue = "1") int page,
            @Parameter(description = "每页条数，默认10，最大50")
            @RequestParam(value = "size", required = false, defaultValue = "10") int size) {

        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        log.info("分页获取我的热销商品, userId: {}, dateType: {}, sortBy: {}, page: {}, size: {}",
                userId, dateType, sortBy, page, size);
        try {
            Map<String, Object> result = sellerStatisticsExtraService.getHotProductsPage(
                    userId, dateType, startDate, endDate, sortBy, page, size);
            return Result.success(result);
        } catch (Exception e) {
            log.error("分页获取我的热销商品失败, userId: {}", userId, e);
            return Result.error(500, "获取热销商品失败");
        }
    }

    /**
     * 我的单个商品的交易用户（需求13：热销商品行“查看交易用户”下钻）
     */
    @GetMapping("/hot-products/deal-users")
    @Operation(summary = "获取我的单个商品的交易用户",
            description = "按当前登录卖家统计买过该商品的去重买家数（total，即“交易用户计算”）与买家明细"
                    + "（该商品成交订单数/件数/成交额/首末支付时间），支持分页")
    public Result<Map<String, Object>> getProductDealUsers(
            @Parameter(description = "商品ID") @RequestParam(value = "productId") Long productId,
            @Parameter(description = "日期类型: today, yesterday, week|last7days, month|last30days, custom")
            @RequestParam(value = "dateType", required = false, defaultValue = "today") String dateType,
            @Parameter(description = "开始日期，格式：yyyy-MM-dd")
            @RequestParam(value = "startDate", required = false) String startDate,
            @Parameter(description = "结束日期，格式：yyyy-MM-dd")
            @RequestParam(value = "endDate", required = false) String endDate,
            @Parameter(description = "页码，从1开始")
            @RequestParam(value = "page", required = false, defaultValue = "1") int page,
            @Parameter(description = "每页条数，默认10，最大50")
            @RequestParam(value = "size", required = false, defaultValue = "10") int size) {

        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        log.info("获取我的商品交易用户, userId: {}, productId: {}, dateType: {}, page: {}, size: {}",
                userId, productId, dateType, page, size);
        try {
            Map<String, Object> result = sellerStatisticsExtraService.getProductDealUsers(
                    userId, productId, dateType, startDate, endDate, page, size);
            return Result.success(result);
        } catch (Exception e) {
            log.error("获取我的商品交易用户失败, userId: {}, productId: {}", userId, productId, e);
            return Result.error(500, "获取交易用户失败");
        }
    }

    /**
     * 我的交易用户（时间窗口内已支付订单按买家聚合，分页）
     */
    @GetMapping("/deal-users")
    @Operation(summary = "获取我的交易用户",
            description = "按当前登录卖家统计成交买家（销售订单数/待发货/已发货/售后数/退款金额/利润），支持分页。"
                    + "时间窗口：today 今日 / yesterday 昨日 / week|last7days 近7日 / "
                    + "month|last30days 近30日 / custom 自定义（配合 startDate、endDate，含当天）")
    public Result<Map<String, Object>> getDealUsers(
            @Parameter(description = "日期类型: today, yesterday, week|last7days, month|last30days, custom")
            @RequestParam(value = "dateType", required = false, defaultValue = "today") String dateType,
            @Parameter(description = "开始日期，格式：yyyy-MM-dd")
            @RequestParam(value = "startDate", required = false) String startDate,
            @Parameter(description = "结束日期，格式：yyyy-MM-dd")
            @RequestParam(value = "endDate", required = false) String endDate,
            @Parameter(description = "页码，从1开始")
            @RequestParam(value = "page", required = false, defaultValue = "1") int page,
            @Parameter(description = "每页条数，默认10，最大50")
            @RequestParam(value = "size", required = false, defaultValue = "10") int size) {

        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        log.info("获取我的交易用户, userId: {}, dateType: {}, startDate: {}, endDate: {}, page: {}, size: {}",
                userId, dateType, startDate, endDate, page, size);
        try {
            Map<String, Object> result = sellerStatisticsExtraService.getDealUsers(
                    userId, dateType, startDate, endDate, page, size);
            return Result.success(result);
        } catch (Exception e) {
            log.error("获取我的交易用户失败, userId: {}", userId, e);
            return Result.error(500, "获取交易用户失败");
        }
    }
}
