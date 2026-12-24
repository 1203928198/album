package com.example.ht.service.impl;

import com.example.ht.dto.AdminStatisticsDTO;
import com.example.ht.enums.OrderStatus;
import com.example.ht.mapper.AdminStatisticsMapper;
import com.example.ht.mapper.DashboardStatisticsMapper;
import com.example.ht.service.AdminStatisticsService;
import com.example.ht.service.AdminUserService;
import com.example.ht.service.AdminProductService;
import com.example.ht.service.AdminOrderService;
import com.example.ht.service.AdminMerchantService;
import com.example.ht.util.ProductImageResolver;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 管理后台系统统计Service实现类
 *
 * <p>Dashboard（/admin/statistics/dashboard）统计已于本实现中改为真实数据库查询：
 * 清单指标按时间窗口（今日/昨日/近7日/近30日/自定义）统计，口径与首页统计
 * （DashboardStatisticsMapper，/admin/dashboard/statistics）保持一致，避免两套结果冲突。
 *
 * @author ht
 * @since 2024-01-01
 */
@Service
@Slf4j
@SuppressWarnings("unchecked")
public class AdminStatisticsServiceImpl implements AdminStatisticsService {

    /** 热销商品默认返回条数 */
    private static final int DEFAULT_HOT_TOP_N = 10;

    /** 热销商品分页默认 / 最大每页条数（需求13：管理端热销商品列表分页） */
    private static final int DEFAULT_HOT_PAGE_SIZE = 10;
    private static final int MAX_HOT_PAGE_SIZE = 100;

    /** 商品维度交易用户分页默认 / 最大每页条数 */
    private static final int DEFAULT_DEAL_USER_PAGE_SIZE = 10;
    private static final int MAX_DEAL_USER_PAGE_SIZE = 100;

    /** 日期格式 yyyy-MM-dd */
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Autowired
    private AdminUserService adminUserService;

    @Autowired
    private AdminProductService adminProductService;

    @Autowired
    private AdminOrderService adminOrderService;

    @Autowired
    private AdminMerchantService adminMerchantService;

    @Autowired
    private AdminStatisticsMapper adminStatisticsMapper;

    @Autowired
    private DashboardStatisticsMapper dashboardStatisticsMapper;

    @Override
    public Map<String, Object> getSystemOverview() {
        log.info("管理后台查询系统概览统计");

        Map<String, Object> result = new HashMap<>();

        // 获取各模块基础统计
        Map<String, Object> userStats = adminUserService.getUserStatistics();
        Map<String, Object> productStats = adminProductService.getProductStatistics();
        Map<String, Object> orderStats = adminOrderService.getOrderStatistics();
        Map<String, Object> merchantStats = adminMerchantService.getMerchantStatistics();

        // 系统概览数据
        result.put("totalUsers", userStats.get("totalUsers"));
        result.put("totalProducts", productStats.get("totalProducts"));
        result.put("totalOrders", orderStats.get("totalOrders"));
        result.put("totalMerchants", merchantStats.get("totalMerchants"));

        // 今日数据
        result.put("todayNewUsers", userStats.get("todayNewUsers"));
        result.put("todayNewProducts", productStats.get("todayNewProducts"));
        result.put("todayOrders", orderStats.get("todayOrders"));
        result.put("todayApplications", merchantStats.get("todayApplications"));

        // 关键指标
        result.put("userActiveRate", userStats.get("activeRate"));
        result.put("productPublishRate", productStats.get("publishRate"));
        result.put("orderCompletionRate", orderStats.get("completionRate"));
        result.put("merchantApprovalRate", merchantStats.get("approvalRate"));

        return result;
    }

    @Override
    public AdminStatisticsDTO getFullStatistics() {
        log.info("管理后台查询完整统计数据");

        AdminStatisticsDTO result = new AdminStatisticsDTO();

        // 用户统计
        AdminStatisticsDTO.UserStatistics userStats = new AdminStatisticsDTO.UserStatistics();
        Map<String, Object> userMap = adminUserService.getUserStatistics();
        userStats.setTotalUsers((Long) userMap.get("totalUsers"));
        userStats.setActiveUsers((Long) userMap.get("activeUsers"));
        userStats.setTodayNewUsers((Long) userMap.get("todayNewUsers"));
        userStats.setMonthNewUsers((Long) userMap.get("monthNewUsers"));
        userStats.setActiveRate((String) userMap.get("activeRate"));
        
        // 用户注册趋势
        Map<String, Object> userTrend = adminUserService.getUserRegistrationTrend(7);
        List<Map<String, Object>> registrationTrendList = new ArrayList<>();
        List<String> dates = (List<String>) userTrend.get("dates");
        List<Long> counts = (List<Long>) userTrend.get("counts");
        for (int i = 0; i < dates.size(); i++) {
            Map<String, Object> item = new HashMap<>();
            item.put("date", dates.get(i));
            item.put("count", counts.get(i));
            registrationTrendList.add(item);
        }
        userStats.setRegistrationTrend(registrationTrendList);
        result.setUserStatistics(userStats);

        // 商品统计
        AdminStatisticsDTO.ProductStatistics productStats = new AdminStatisticsDTO.ProductStatistics();
        Map<String, Object> productMap = adminProductService.getProductStatistics();
        productStats.setTotalProducts((Long) productMap.get("totalProducts"));
        productStats.setPublishedProducts((Long) productMap.get("publishedProducts"));
        productStats.setDraftProducts((Long) productMap.get("draftProducts"));
        productStats.setOfflineProducts((Long) productMap.get("offlineProducts"));
        productStats.setOutOfStockProducts((Long) productMap.get("outOfStockProducts"));
        productStats.setPublishRate((String) productMap.get("publishRate"));
        productStats.setCategoryDistribution(new ArrayList<>()); // TODO: 实现分类分布
        result.setProductStatistics(productStats);

        // 订单统计
        AdminStatisticsDTO.OrderStatistics orderStats = new AdminStatisticsDTO.OrderStatistics();
        Map<String, Object> orderMap = adminOrderService.getOrderStatistics();
        orderStats.setTotalOrders((Long) orderMap.get("totalOrders"));
        orderStats.setCompletedOrders((Long) orderMap.get("completedOrders"));
        orderStats.setPendingOrders((Long) orderMap.get("pendingOrders"));
        orderStats.setCancelledOrders((Long) orderMap.get("cancelledOrders"));
        orderStats.setCompletionRate((String) orderMap.get("completionRate"));
        
        // 订单状态分布
        Map<String, Object> orderStatusMap = adminOrderService.getOrderStatusStatistics();
        orderStats.setStatusDistribution((List<Map<String, Object>>) orderStatusMap.get("statusList"));
        
        // 订单趋势
        Map<String, Object> orderTrendMap = adminOrderService.getOrderTrend(7);
        List<Map<String, Object>> orderTrendList = new ArrayList<>();
        List<String> orderDates = (List<String>) orderTrendMap.get("dates");
        List<Long> orderCounts = (List<Long>) orderTrendMap.get("counts");
        for (int i = 0; i < orderDates.size(); i++) {
            Map<String, Object> item = new HashMap<>();
            item.put("date", orderDates.get(i));
            item.put("count", orderCounts.get(i));
            orderTrendList.add(item);
        }
        orderStats.setOrderTrend(orderTrendList);
        result.setOrderStatistics(orderStats);

        // 商家统计
        AdminStatisticsDTO.MerchantStatistics merchantStats = new AdminStatisticsDTO.MerchantStatistics();
        Map<String, Object> merchantMap = adminMerchantService.getMerchantStatistics();
        merchantStats.setTotalMerchants((Long) merchantMap.get("totalMerchants"));
        merchantStats.setApprovedMerchants((Long) merchantMap.get("approvedMerchants"));
        merchantStats.setPendingMerchants((Long) merchantMap.get("pendingMerchants"));
        merchantStats.setRejectedMerchants((Long) merchantMap.get("rejectedMerchants"));
        merchantStats.setApprovalRate((String) merchantMap.get("approvalRate"));
        
        // 商家进件趋势
        Map<String, Object> merchantTrendMap = adminMerchantService.getMerchantOnboardTrend(7);
        List<Map<String, Object>> onboardTrendList = new ArrayList<>();
        List<String> merchantDates = (List<String>) merchantTrendMap.get("dates");
        List<Long> merchantCounts = (List<Long>) merchantTrendMap.get("counts");
        for (int i = 0; i < merchantDates.size(); i++) {
            Map<String, Object> item = new HashMap<>();
            item.put("date", merchantDates.get(i));
            item.put("count", merchantCounts.get(i));
            onboardTrendList.add(item);
        }
        merchantStats.setOnboardTrend(onboardTrendList);
        result.setMerchantStatistics(merchantStats);

        return result;
    }

    @Override
    public Map<String, Object> getOperationData(int days) {
        log.info("管理后台查询运营数据统计: days={}", days);

        Map<String, Object> result = new HashMap<>();

        // 获取各模块趋势数据
        Map<String, Object> userTrend = adminUserService.getUserRegistrationTrend(days);
        Map<String, Object> orderTrend = adminOrderService.getOrderTrend(days);
        Map<String, Object> merchantTrend = adminMerchantService.getMerchantOnboardTrend(days);

        result.put("userTrend", userTrend);
        result.put("orderTrend", orderTrend);
        result.put("merchantTrend", merchantTrend);

        // 计算增长率
        List<Long> userCounts = (List<Long>) userTrend.get("counts");
        List<Long> orderCounts = (List<Long>) orderTrend.get("counts");
        List<Long> merchantCounts = (List<Long>) merchantTrend.get("counts");

        // 用户增长率
        if (userCounts.size() >= 2) {
            long currentUsers = userCounts.get(userCounts.size() - 1);
            long previousUsers = userCounts.get(userCounts.size() - 2);
            double userGrowthRate = previousUsers > 0 ? ((double) (currentUsers - previousUsers) / previousUsers * 100) : 0;
            result.put("userGrowthRate", String.format("%.1f%%", userGrowthRate));
        } else {
            result.put("userGrowthRate", "0%");
        }

        // 订单增长率
        if (orderCounts.size() >= 2) {
            long currentOrders = orderCounts.get(orderCounts.size() - 1);
            long previousOrders = orderCounts.get(orderCounts.size() - 2);
            double orderGrowthRate = previousOrders > 0 ? ((double) (currentOrders - previousOrders) / previousOrders * 100) : 0;
            result.put("orderGrowthRate", String.format("%.1f%%", orderGrowthRate));
        } else {
            result.put("orderGrowthRate", "0%");
        }

        return result;
    }

    @Override
    public Map<String, Object> getRealTimeData() {
        log.info("管理后台查询实时数据");

        Map<String, Object> result = new HashMap<>();

        // 获取今日实时数据
        Map<String, Object> userStats = adminUserService.getUserStatistics();
        Map<String, Object> productStats = adminProductService.getProductStatistics();
        Map<String, Object> orderStats = adminOrderService.getOrderStatistics();
        Map<String, Object> merchantStats = adminMerchantService.getMerchantStatistics();

        result.put("todayNewUsers", userStats.get("todayNewUsers"));
        result.put("todayNewProducts", productStats.get("todayNewProducts"));
        result.put("todayOrders", orderStats.get("todayOrders"));
        result.put("todayApplications", merchantStats.get("todayApplications"));

        // 待处理数据
        result.put("pendingOrders", orderStats.get("pendingOrders"));
        result.put("pendingMerchants", merchantStats.get("pendingMerchants"));

        // 系统状态
        result.put("systemStatus", "正常");
        result.put("lastUpdateTime", new Date());

        return result;
    }

    @Override
    public Map<String, Object> getGrowthTrend(int days) {
        log.info("管理后台查询增长趋势数据: days={}", days);

        Map<String, Object> result = new HashMap<>();

        // 获取各模块增长趋势
        Map<String, Object> userTrend = adminUserService.getUserRegistrationTrend(days);
        Map<String, Object> orderTrend = adminOrderService.getOrderTrend(days);
        Map<String, Object> merchantTrend = adminMerchantService.getMerchantOnboardTrend(days);

        // 合并数据
        List<String> dates = (List<String>) userTrend.get("dates");
        List<Long> userCounts = (List<Long>) userTrend.get("counts");
        List<Long> orderCounts = (List<Long>) orderTrend.get("counts");
        List<Long> merchantCounts = (List<Long>) merchantTrend.get("counts");

        List<Map<String, Object>> trendData = new ArrayList<>();
        for (int i = 0; i < dates.size(); i++) {
            Map<String, Object> item = new HashMap<>();
            item.put("date", dates.get(i));
            item.put("users", userCounts.get(i));
            item.put("orders", orderCounts.get(i));
            item.put("merchants", merchantCounts.get(i));
            trendData.add(item);
        }

        result.put("trendData", trendData);
        result.put("dates", dates);

        return result;
    }

    @Override
    public Map<String, Object> getDashboardData(String dateType, String startDate, String endDate) {
        log.info("管理后台查询Dashboard数据: dateType={}, startDate={}, endDate={}", dateType, startDate, endDate);

        Map<String, Object> result = new HashMap<>();

        // 解析统计时间窗口：今日/昨日/近7日/近30日/自定义，清单内指标统一按该窗口统计
        DateWindow window = resolveDateWindow(dateType, startDate, endDate);
        LocalDateTime startTime = window.start;
        LocalDateTime endTime = window.end;

        Map<String, Object> statistics = new HashMap<>();

        // ============ 销售 / 成交（order_info 已支付且未取消口径） ============
        BigDecimal salesAmount = safeDecimal(() -> adminStatisticsMapper.selectSalesAmount(startTime, endTime));
        long dealOrderCount = safeLong(() -> adminStatisticsMapper.selectPaidOrderCount(startTime, endTime));
        long dealUserCount = safeLong(() -> adminStatisticsMapper.selectPaidUserCount(startTime, endTime));
        long newDealUserCount = safeLong(() -> adminStatisticsMapper.selectFirstPayUserCount(startTime, endTime));
        long newRegisterUserCount = safeLong(() -> adminStatisticsMapper.selectRegisteredUserCount(startTime, endTime));
        BigDecimal avgOrderValue = dealOrderCount > 0
                ? salesAmount.divide(BigDecimal.valueOf(dealOrderCount), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        statistics.put("salesAmount", salesAmount);              // 窗口销售额（元）
        statistics.put("dealOrderCount", dealOrderCount);        // 成交订单数（窗口内已支付订单）
        statistics.put("dealUserCount", dealUserCount);          // 成交人数（窗口内去重买家）
        statistics.put("newDealUserCount", newDealUserCount);    // 成交新用户（窗口内首次支付买家）
        statistics.put("newRegisterUserCount", newRegisterUserCount); // 窗口内新增注册用户
        statistics.put("avgOrderValue", avgOrderValue);          // 客单价（窗口内销售额/成交订单数）

        // ============ 资金 ============
        // 真库体检后换源：transaction_record 在本系统只有 21 行测试数据（business_type 仅 4、6），
        // 因此资金类指标一律以业务表为主来源，见 AdminStatisticsMapper.xml 顶部口径说明。
        // 提现：withdraw_record 打款中(4)/打款完成(5)，单列展示，不计入资金流出（甲方口径：资金流出只算订单退款）
        BigDecimal withdrawAmount = safeDecimal(() -> adminStatisticsMapper.selectWithdrawAmount(startTime, endTime));
        // 资金流入 = 充值：recharge_record 支付成功 + transaction_record business_type=3 未覆盖部分的补计
        BigDecimal fundInflow = safeDecimal(() -> adminStatisticsMapper.selectRechargeAmount(startTime, endTime));
        // 资金流出：订单退款金额（refund_order 退款成功），不纳入提现
        BigDecimal fundOutflow = safeDecimal(() -> adminStatisticsMapper.selectFundOutAmount(startTime, endTime));
        // 佣金：commission_record 已结算/已提现（给到商家的佣金）
        BigDecimal commissionAmount = safeDecimal(() -> adminStatisticsMapper.selectCommissionAmount(startTime, endTime));
        // 商品销售收入：payment_order 支付成功（pay_status=3）实付金额，资金加的组成部分
        BigDecimal goodsIncomeAmount = safeDecimal(() -> adminStatisticsMapper.selectGoodsIncomeAmount(startTime, endTime));
        // 已结算入账（商品部分）：payment_order 结算金额；佣金部分用上面的 commissionAmount
        BigDecimal settledGoodsAmount = safeDecimal(() -> adminStatisticsMapper.selectSettledGoodsAmount(startTime, endTime));
        // 资金加 = 充值 + 佣金 + 商品销售收入；资金减 = 提现 + 退款；资金加减 = 资金加 − 资金减
        // （“资金加”是账户级流入合计：余额支付的订单其资金已在充值口径计入，见 Mapper 中的一行开关说明）
        BigDecimal fundIncrease = fundInflow.add(commissionAmount).add(goodsIncomeAmount);
        BigDecimal fundDecrease = withdrawAmount.add(fundOutflow);
        BigDecimal fundAdjust = fundIncrease.subtract(fundDecrease);
        // 已结算入账（窗口）= 商品结算部分 + 佣金已结算/已提现（不含提现打款）
        BigDecimal settledAmount = settledGoodsAmount.add(commissionAmount);
        // 已结算待打款（当前快照，不随时间窗变化）：自营账户余额 + 提现中冻结
        BigDecimal settledPendingAmount = safeDecimal(adminStatisticsMapper::selectSettledPendingAmount);
        // 佣金账户待打款（当前快照）：commission_account 可提现余额 + 冻结，独立单列避免与自营快照混为一谈
        BigDecimal commissionPendingAmount = safeDecimal(adminStatisticsMapper::selectCommissionPendingAmount);
        // 利润：商品成交额（订单明细） - 拿货价成本（明细数量 × sys_product.price1_num 拿货价）
        BigDecimal goodsAmount = safeDecimal(() -> adminStatisticsMapper.selectGoodsAmount(startTime, endTime));
        BigDecimal costAmount = safeDecimal(() -> adminStatisticsMapper.selectCostAmount(startTime, endTime));
        BigDecimal profitAmount = safeDecimal(() -> adminStatisticsMapper.selectProfitAmount(startTime, endTime));

        statistics.put("withdrawAmount", withdrawAmount);             // 提现金额（元，withdraw_record 打款中/已完成，单列）
        statistics.put("settledAmount", settledAmount);               // 已结算入账（元，窗口内 = 商品结算 + 佣金，不含提现）
        statistics.put("settledGoodsAmount", settledGoodsAmount);     // 已结算入账中的商品结算部分（元）
        statistics.put("fundInflow", fundInflow);                     // 资金流入（元，充值）
        statistics.put("rechargeAmount", fundInflow);                 // 充值（元，与资金流入同值，命名更直白）
        statistics.put("fundOutflow", fundOutflow);                   // 资金流出（元，订单退款，不含提现）
        statistics.put("refundAmount", fundOutflow);                  // 订单退款金额（与 fundOutflow 同口径）
        statistics.put("goodsIncomeAmount", goodsIncomeAmount);       // 商品销售收入（元，payment_order 支付成功）
        statistics.put("fundIncreaseAmount", fundIncrease);           // 资金加（元）= 充值 + 佣金 + 商品销售收入
        statistics.put("fundDecreaseAmount", fundDecrease);           // 资金减（元）= 提现 + 退款
        statistics.put("fundAdjust", fundAdjust);                     // 资金加减（元）= 资金加 − 资金减
        statistics.put("commissionAmount", commissionAmount);         // 佣金金额（元，commission_record 已结算/已提现）
        statistics.put("settledPendingAmount", settledPendingAmount); // 已结算待打款（元，wallet_account 快照）
        statistics.put("commissionPendingAmount", commissionPendingAmount);       // 佣金账户待打款（元，commission_account 快照）
        // 两账户待打款合计：是否把「已结算待打款」直接展示为该合计值由甲方确认，
        // 默认不改变原指标语义（避免 commission_account 与 wallet_account 佣金账户同源镜像时双算）
        statistics.put("settledPendingTotalAmount", settledPendingAmount.add(commissionPendingAmount));
        statistics.put("goodsAmount", goodsAmount);                   // 商品成交额（元，订单明细，不含运费）
        statistics.put("costAmount", costAmount);                     // 拿货价成本（元）
        statistics.put("profitAmount", profitAmount);                 // 利润（元，成交额 - 拿货价成本）
        // 兼容旧字段名（口径已修正）：fundInAmount=充值；fundOutAmount=退款；profit=利润
        statistics.put("fundInAmount", fundInflow);
        statistics.put("fundOutAmount", fundOutflow);
        statistics.put("profit", profitAmount);

        // ============ 售后投诉 ============
        long complaintCount = safeLong(() -> adminStatisticsMapper.selectComplaintCount(startTime, endTime));
        statistics.put("complaintCount", complaintCount);
        statistics.put("afterSalesComplaint", complaintCount);   // 甲方口径命名：售后投诉

        // ============ 流量 / 分享 ============
        long productViewerCount = safeLong(() -> adminStatisticsMapper.selectProductViewerCount(startTime, endTime)); // 看货人数
        long visitUserCount = safeLong(() -> adminStatisticsMapper.selectVisitUserCount(startTime, endTime));          // 访问人数(UV)
        long visitCount = safeLong(() -> adminStatisticsMapper.selectVisitCount(startTime, endTime));                  // 访问次数(PV)
        // 分享
        long shareUserCount = safeLong(() -> adminStatisticsMapper.selectShareUserCount(startTime, endTime));          // 分享人数
        long shareCount = safeLong(() -> adminStatisticsMapper.selectShareCount(startTime, endTime));                  // 分享次数
        long momentsShareCount = safeLong(() -> adminStatisticsMapper.selectMomentsShareCount(startTime, endTime));    // 朋友圈分享次数
        long wechatShareCount = safeLong(() -> adminStatisticsMapper.selectWechatShareCount(startTime, endTime));      // 微信分享次数
        statistics.put("productViewerCount", productViewerCount);
        statistics.put("productViewers", productViewerCount);
        statistics.put("visitUserCount", visitUserCount);
        statistics.put("visitors", visitUserCount);
        statistics.put("visitCount", visitCount);
        statistics.put("visits", visitCount);
        statistics.put("shareUserCount", shareUserCount);
        statistics.put("sharers", shareUserCount);
        statistics.put("shareCount", shareCount);
        statistics.put("momentsShareCount", momentsShareCount);
        statistics.put("momentsShares", momentsShareCount);
        statistics.put("wechatShareCount", wechatShareCount);
        statistics.put("wechatShares", wechatShareCount);

        // ============ 订单状态（窗口内创建订单，按当前状态计数） ============
        long createdOrderCount = safeLong(() -> adminStatisticsMapper.selectCreatedOrderCount(startTime, endTime));
        Map<Integer, Long> statusCounts = toStatusCountMap(safeList(() -> adminStatisticsMapper.selectOrderStatusCounts(startTime, endTime)));
        long pendingPayCount = statusCounts.getOrDefault(OrderStatus.PENDING_PAYMENT.getCode(), 0L);      // 待付款
        long pendingShipCount = statusCounts.getOrDefault(OrderStatus.PENDING_SHIPMENT.getCode(), 0L);    // 待发货
        // 已发货：与卖家侧口径统一 —— 待收货(2) ∪ 已完成(3) ∪ ship_time 非空，并排除已取消/交易关闭/超时取消。
        // 旧口径只取 PENDING_RECEIPT(2)，比卖家侧偏小；此处改用专用聚合查询，不再从状态分布里取单一状态。
        long shippedCount = safeLong(() -> adminStatisticsMapper.selectShippedCount(startTime, endTime));
        statistics.put("orderCount", createdOrderCount);
        statistics.put("pendingPayCount", pendingPayCount);
        statistics.put("pendingPayment", pendingPayCount);
        statistics.put("pendingShipCount", pendingShipCount);
        statistics.put("pendingShipment", pendingShipCount);
        statistics.put("shippedCount", shippedCount);
        statistics.put("shipped", shippedCount);
        statistics.put("orderStatusCounts", statusCounts);                                                              // 窗口内订单全状态分布

        // ============ 商品 ============
        long productSalesVolume = safeLong(() -> adminStatisticsMapper.selectProductSalesQuantity(startTime, endTime));
        statistics.put("productSalesQuantity", productSalesVolume); // 商品销量（件，按订单明细数量）
        statistics.put("productSalesVolume", productSalesVolume);
        // 热销商品：补规格 + 图片回退链（image_list 首图 → main_image → 订单快照），让列表看得出是什么商品
        List<Map<String, Object>> hotProducts = buildHotProducts(
                safeList(() -> adminStatisticsMapper.selectHotProducts(startTime, endTime, DEFAULT_HOT_TOP_N)));
        statistics.put("hotProducts", hotProducts);      // 热销商品（窗口内 Top10，真实数据）
        result.put("hotProducts", hotProducts);          // 兼容旧字段：顶层 hotProducts

        // ============ 兼容旧字段（保留 key；累计类字段与 /admin/dashboard/statistics 首页口径一致） ============
        statistics.put("todaySales", salesAmount);                  // 原“今日销售额”-> 现按窗口
        statistics.put("totalNewUsers", newRegisterUserCount);      // 原“今日新增用户”-> 现按窗口
        statistics.put("totalVisits", visitUserCount);              // 原访问人数(UV)
        statistics.put("totalVisitCount", visitCount);              // 原访问次数(PV)
        statistics.put("totalShares", momentsShareCount);           // 原朋友圈分享次数
        statistics.put("totalSales", safeDecimal(dashboardStatisticsMapper::selectTotalSales));       // 累计销售额
        statistics.put("totalOrders", safeLong(dashboardStatisticsMapper::selectTotalOrders));        // 累计成交订单数
        statistics.put("totalUsers", safeLong(dashboardStatisticsMapper::selectTotalUsers));          // 累计用户数
        BigDecimal selfWithdraw = safeDecimal(dashboardStatisticsMapper::selectSelfWithdrawAmount);
        BigDecimal commissionWithdraw = safeDecimal(dashboardStatisticsMapper::selectCommissionWithdrawAmount);
        statistics.put("totalWithdrawAmount", selfWithdraw.add(commissionWithdraw));                  // 累计提现金额
        BigDecimal selfSettled = safeDecimal(dashboardStatisticsMapper::selectSelfSettledAmount);
        BigDecimal commissionSettled = safeDecimal(dashboardStatisticsMapper::selectCommissionSettledAmount);
        statistics.put("totalSettledAmount", selfSettled.add(commissionSettled));                     // 累计已结算金额
        statistics.put("totalComplaints", safeLong(dashboardStatisticsMapper::selectComplaintCount)); // 累计售后投诉数

        result.put("statistics", statistics);

        // ============ 强类型指标对象（与 statistics Map 同值，供前端按字段对接） ============
        AdminStatisticsDTO.DashboardMetrics metrics = new AdminStatisticsDTO.DashboardMetrics();
        metrics.setSalesAmount(salesAmount);
        metrics.setDealOrderCount(dealOrderCount);
        metrics.setDealUserCount(dealUserCount);
        metrics.setNewDealUserCount(newDealUserCount);
        metrics.setNewRegisterUserCount(newRegisterUserCount);
        metrics.setAvgOrderValue(avgOrderValue);
        metrics.setWithdrawAmount(withdrawAmount);
        metrics.setSettledAmount(settledAmount);
        metrics.setSettledPendingAmount(settledPendingAmount);
        metrics.setCommissionPendingAmount(commissionPendingAmount);
        metrics.setSettledPendingTotalAmount(settledPendingAmount.add(commissionPendingAmount));
        metrics.setFundInflow(fundInflow);
        metrics.setFundOutflow(fundOutflow);
        metrics.setFundIncreaseAmount(fundIncrease);
        metrics.setFundDecreaseAmount(fundDecrease);
        metrics.setFundAdjust(fundAdjust);
        metrics.setCommissionAmount(commissionAmount);
        metrics.setGoodsIncomeAmount(goodsIncomeAmount);
        metrics.setSettledGoodsAmount(settledGoodsAmount);
        metrics.setProfit(profitAmount);
        metrics.setGoodsAmount(goodsAmount);
        metrics.setCostAmount(costAmount);
        metrics.setAfterSalesComplaint(complaintCount);
        metrics.setProductViewers(productViewerCount);
        metrics.setVisitors(visitUserCount);
        metrics.setVisits(visitCount);
        metrics.setSharers(shareUserCount);
        metrics.setShareCount(shareCount);
        metrics.setMomentsShares(momentsShareCount);
        metrics.setWechatShares(wechatShareCount);
        metrics.setOrderCount(createdOrderCount);
        metrics.setPendingPayment(pendingPayCount);
        metrics.setPendingShipment(pendingShipCount);
        metrics.setShipped(shippedCount);
        metrics.setProductSalesVolume(productSalesVolume);
        metrics.setDateType(dateType);
        metrics.setStartDate(startTime.toLocalDate().toString());
        metrics.setEndDate(endTime.toLocalDate().minusDays(1).toString());
        result.put("metrics", metrics);

        result.put("dateType", dateType == null || dateType.trim().isEmpty() ? "today" : dateType);
        result.put("startDate", startTime.toLocalDate().toString());
        result.put("endDate", endTime.toLocalDate().minusDays(1).toString());

        // ============ 趋势数据（窗口内按天真实聚合，替代原随机数） ============
        Map<String, Object> trendData = buildDailyTrend(window, startTime, endTime);
        result.put("trends", trendData);

        // 原 categoryData/channelData 为硬编码假数据且无真实数据源，已移除（不做臆造）
        log.info("Dashboard数据查询成功，返回统计项数: {}", statistics.size());
        return result;
    }

    @Override
    public List<Map<String, Object>> getHotProducts(String dateType, String startDate, String endDate, Integer topN) {
        DateWindow window = resolveDateWindow(dateType, startDate, endDate);
        int limit = (topN == null || topN <= 0) ? DEFAULT_HOT_TOP_N : Math.min(topN, 100);
        log.info("管理后台查询热销商品: dateType={}, startDate={}, endDate={}, topN={}", dateType, startDate, endDate, limit);
        return buildHotProducts(safeList(() -> adminStatisticsMapper.selectHotProducts(window.start, window.end, limit)));
    }

    @Override
    public Map<String, Object> getDealUsers(String dateType, String startDate, String endDate, int page, int size) {
        DateWindow window = resolveDateWindow(dateType, startDate, endDate);
        int safePage = Math.max(page, 1);
        int safeSize = (size <= 0) ? 10 : Math.min(size, 100);
        log.info("管理后台查询成交用户: dateType={}, startDate={}, endDate={}, page={}, size={}",
                dateType, startDate, endDate, safePage, safeSize);

        Map<String, Object> result = new HashMap<>();
        long total = safeLong(() -> adminStatisticsMapper.countDealUsers(window.start, window.end));
        int offset = (safePage - 1) * safeSize;
        List<Map<String, Object>> list = safeList(() -> adminStatisticsMapper.selectDealUserPage(window.start, window.end, offset, safeSize));

        result.put("total", total);
        result.put("page", safePage);
        result.put("size", safeSize);
        result.put("list", list);
        return result;
    }

    @Override
    public Map<String, Object> getHotProductsPage(String dateType, String startDate, String endDate,
                                                 String sortBy, int page, int size) {
        DateWindow window = resolveDateWindow(dateType, startDate, endDate);
        int safePage = Math.max(page, 1);
        int safeSize = (size <= 0) ? DEFAULT_HOT_PAGE_SIZE : Math.min(size, MAX_HOT_PAGE_SIZE);
        String safeSort = normalizeHotSortBy(sortBy);
        log.info("管理后台分页查询热销商品: dateType={}, startDate={}, endDate={}, sortBy={}, page={}, size={}",
                dateType, startDate, endDate, safeSort, safePage, safeSize);

        long total = safeLong(() -> adminStatisticsMapper.countHotProducts(window.start, window.end));
        int offset = (safePage - 1) * safeSize;
        List<Map<String, Object>> list = buildHotProducts(safeList(
                () -> adminStatisticsMapper.selectHotProductsPage(window.start, window.end, safeSort, offset, safeSize)));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("page", safePage);
        result.put("size", safeSize);
        result.put("sortBy", safeSort);
        result.put("list", list);
        return result;
    }

    @Override
    public Map<String, Object> getProductDealUsers(Long productId, String dateType, String startDate,
                                                   String endDate, int page, int size) {
        DateWindow window = resolveDateWindow(dateType, startDate, endDate);
        int safePage = Math.max(page, 1);
        int safeSize = (size <= 0) ? DEFAULT_DEAL_USER_PAGE_SIZE : Math.min(size, MAX_DEAL_USER_PAGE_SIZE);
        int offset = (safePage - 1) * safeSize;
        log.info("管理后台查询商品交易用户: productId={}, dateType={}, startDate={}, endDate={}, page={}, size={}",
                productId, dateType, startDate, endDate, safePage, safeSize);

        Map<String, Object> result = new LinkedHashMap<>();
        // productId 缺失/非法时返回空分页，避免退化成“全平台买家列表”误答
        if (productId == null || productId <= 0) {
            result.put("productId", null);
            result.put("total", 0L);
            result.put("page", safePage);
            result.put("size", safeSize);
            result.put("list", new ArrayList<>());
            return result;
        }

        long total = safeLong(() -> adminStatisticsMapper.countProductDealUsers(productId, window.start, window.end));
        List<Map<String, Object>> list = safeList(
                () -> adminStatisticsMapper.selectProductDealUserPage(productId, window.start, window.end, offset, safeSize));

        result.put("productId", productId);
        result.put("total", total);
        result.put("page", safePage);
        result.put("size", safeSize);
        result.put("list", list);
        return result;
    }

    /**
     * 热销商品排序字段白名单归一化：只允许 salesAmount / salesQuantity / orderCount，
     * 其它值（含大小写变体、null、注入串）一律回退 salesAmount，保证 SQL 里不出现外部拼接。
     */
    private String normalizeHotSortBy(String sortBy) {
        String value = sortBy == null ? "" : sortBy.trim();
        if ("salesQuantity".equalsIgnoreCase(value)) {
            return "salesQuantity";
        }
        if ("orderCount".equalsIgnoreCase(value)) {
            return "orderCount";
        }
        return "salesAmount";
    }

    // ==================== 私有辅助方法 ====================

    /**
     * 热销商品行加工：补规格 {productSpec} + 图片回退链（image_list 首图 → main_image → 订单快照），
     * 让榜单能直接看出是什么商品（甲方反馈）。
     *
     * <p>只输出对外契约字段，避免把 image_list / main_image / order_item 快照等中间素材列泄漏到接口。</p>
     */
    private List<Map<String, Object>> buildHotProducts(List<Map<String, Object>> rows) {
        List<Map<String, Object>> list = new ArrayList<>();
        if (rows == null) {
            return list;
        }
        for (Map<String, Object> row : rows) {
            if (row == null) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("productId", row.get("productId"));
            item.put("productName", trimToNull(row.get("productName")));
            item.put("productImage", ProductImageResolver.resolve(
                    asString(row.get("productImageList")),
                    asString(row.get("productMainImage")),
                    asString(row.get("orderProductImage"))));
            item.put("productSpec", trimToNull(row.get("productSpec")));
            item.put("orderCount", toLongValue(row.get("orderCount")));
            item.put("salesQuantity", toLongValue(row.get("salesQuantity")));
            item.put("salesAmount", toBigDecimalValue(row.get("salesAmount")));
            list.add(item);
        }
        return list;
    }

    /**
     * 按 dateType 解析统计时间窗口（左闭右开 [start, end)）
     * today=今日 0 点至次日 0 点；yesterday=昨日整天；last7days=含今日往前 7 天；
     * last30days=含今日往前 30 天；custom 按 startDate/endDate（yyyy-MM-dd，含当天）；
     * custom 参数非法/缺失时回退为今日，避免 SQL 全表无界统计。
     */
    private DateWindow resolveDateWindow(String dateType, String startDate, String endDate) {
        LocalDate today = LocalDate.now();
        String type = dateType == null ? "" : dateType.trim().toLowerCase();
        switch (type) {
            case "yesterday":
                return new DateWindow(today.minusDays(1).atStartOfDay(), today.atStartOfDay());
            case "last7days":
                return new DateWindow(today.minusDays(6).atStartOfDay(), today.plusDays(1).atStartOfDay());
            case "last30days":
                return new DateWindow(today.minusDays(29).atStartOfDay(), today.plusDays(1).atStartOfDay());
            case "custom": {
                LocalDate s = parseDateOrNull(startDate);
                LocalDate e = parseDateOrNull(endDate);
                if (s != null && e != null && !s.isAfter(e)) {
                    return new DateWindow(s.atStartOfDay(), e.plusDays(1).atStartOfDay());
                }
                log.warn("自定义时间范围非法(startDate={}, endDate={})，回退为今日窗口", startDate, endDate);
                return new DateWindow(today.atStartOfDay(), today.plusDays(1).atStartOfDay());
            }
            case "today":
            default:
                return new DateWindow(today.atStartOfDay(), today.plusDays(1).atStartOfDay());
        }
    }

    /**
     * 组装按天趋势数据（orders=已支付订单数、sales=销售额、users=新增注册用户），窗口内缺失日期补 0
     */
    private Map<String, Object> buildDailyTrend(DateWindow window, LocalDateTime startTime, LocalDateTime endTime) {
        List<Map<String, Object>> orderRows = safeList(() -> adminStatisticsMapper.selectDailyOrderTrend(startTime, endTime));
        List<Map<String, Object>> userRows = safeList(() -> adminStatisticsMapper.selectDailyUserTrend(startTime, endTime));

        Map<String, Map<String, Object>> orderByDay = new HashMap<>();
        if (orderRows != null) {
            for (Map<String, Object> row : orderRows) {
                Object day = row.get("day");
                if (day != null) {
                    orderByDay.put(String.valueOf(day), row);
                }
            }
        }
        Map<String, Long> userByDay = new HashMap<>();
        if (userRows != null) {
            for (Map<String, Object> row : userRows) {
                Object day = row.get("day");
                if (day != null) {
                    userByDay.put(String.valueOf(day), toLongValue(row.get("userCount")));
                }
            }
        }

        List<String> dates = new ArrayList<>();
        List<Map<String, Object>> dailyData = new ArrayList<>();
        LocalDate cursor = window.start.toLocalDate();
        LocalDate lastInclusive = window.end.toLocalDate().minusDays(1);
        while (!cursor.isAfter(lastInclusive)) {
            String fullDate = cursor.format(DATE_FORMATTER);
            String mmdd = cursor.format(DateTimeFormatter.ofPattern("MM-dd"));
            dates.add(mmdd);

            Map<String, Object> dayData = new HashMap<>();
            dayData.put("date", mmdd);
            dayData.put("fullDate", fullDate);
            Map<String, Object> orderRow = orderByDay.get(fullDate);
            dayData.put("orders", orderRow != null ? toLongValue(orderRow.get("orderCount")) : 0L);
            dayData.put("sales", orderRow != null ? toBigDecimalValue(orderRow.get("sales")) : BigDecimal.ZERO);
            dayData.put("users", userByDay.getOrDefault(fullDate, 0L));
            dailyData.add(dayData);

            cursor = cursor.plusDays(1);
        }

        Map<String, Object> trendData = new HashMap<>();
        trendData.put("dates", dates);
        trendData.put("dailyData", dailyData);
        return trendData;
    }

    /**
     * 订单状态分组结果转 Map<Integer,Long>：key=order_status，value=订单数
     */
    private Map<Integer, Long> toStatusCountMap(List<Map<String, Object>> rows) {
        Map<Integer, Long> map = new HashMap<>();
        if (rows == null) {
            return map;
        }
        for (Map<String, Object> row : rows) {
            if (row.get("orderStatus") == null) {
                continue;
            }
            int status = (int) toLongValue(row.get("orderStatus"));
            map.put(status, toLongValue(row.get("orderCount")));
        }
        return map;
    }

    private LocalDate parseDateOrNull(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(text.trim(), DATE_FORMATTER);
        } catch (Exception e) {
            log.warn("解析日期失败: {}", text);
            return null;
        }
    }

    private BigDecimal nz(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private long nzl(Long value) {
        return value != null ? value : 0L;
    }

    /**
     * 安全查询：单个金额统计失败时记 warn 并返回 0，保证单个指标异常不致整页失败
     * （与 DashboardStatisticsServiceImpl 的 safeGet* 降级策略一致）
     */
    private BigDecimal safeDecimal(java.util.function.Supplier<BigDecimal> supplier) {
        try {
            return nz(supplier.get());
        } catch (Exception e) {
            log.warn("统计金额指标查询异常，返回0: {}", e.getMessage());
            return BigDecimal.ZERO;
        }
    }

    /**
     * 安全查询：单个计数统计失败时记 warn 并返回 0
     */
    private long safeLong(java.util.function.Supplier<Long> supplier) {
        try {
            return nzl(supplier.get());
        } catch (Exception e) {
            log.warn("统计计数指标查询异常，返回0: {}", e.getMessage());
            return 0L;
        }
    }

    /**
     * 安全查询：列表统计失败时记 warn 并返回空列表
     */
    private List<Map<String, Object>> safeList(java.util.function.Supplier<List<Map<String, Object>>> supplier) {
        try {
            List<Map<String, Object>> list = supplier.get();
            return list != null ? list : new ArrayList<>();
        } catch (Exception e) {
            log.warn("统计列表查询异常，返回空列表: {}", e.getMessage());
            return new ArrayList<>();
        }
    }

    private long toLongValue(Object value) {
        if (value == null) {
            return 0L;
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private BigDecimal toBigDecimalValue(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal) {
            return (BigDecimal) value;
        }
        if (value instanceof Number) {
            return new BigDecimal(value.toString());
        }
        try {
            return new BigDecimal(String.valueOf(value));
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    private String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private String trimToNull(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    /** 统计时间窗口（左闭右开），end 恒大于 start */
    private static final class DateWindow {
        private final LocalDateTime start;
        private final LocalDateTime end;

        private DateWindow(LocalDateTime start, LocalDateTime end) {
            this.start = start;
            this.end = end;
        }
    }
}
