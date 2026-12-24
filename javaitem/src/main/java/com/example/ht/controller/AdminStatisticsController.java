package com.example.ht.controller;

import com.example.ht.common.Result;
import com.example.ht.dto.AdminStatisticsDTO;
import com.example.ht.service.AdminStatisticsService;
import com.example.ht.util.AdminPermissionUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import com.example.ht.security.PermissionService;

/**
 * 管理后台系统统计Controller
 * 
 * @author ht
 * @since 2024-01-01
 */
@RestController
@RequestMapping("/admin/statistics")
@Tag(name = "管理后台-系统统计", description = "管理后台系统统计相关接口")
@Slf4j
public class AdminStatisticsController {

    @Autowired
    private AdminStatisticsService adminStatisticsService;

    @Autowired
    private AdminPermissionUtil adminPermissionUtil;

    /**
     * 获取系统概览统计
     */
    @GetMapping("/overview")
    @Operation(summary = "获取系统概览统计", description = "获取系统整体概览数据，包括用户、商品、订单、商家等关键指标")
    public Result<Map<String, Object>> getSystemOverview() {
        adminPermissionUtil.checkAdminPermission("系统概览查询", PermissionService.PERM_DASHBOARD_OVERVIEW);
        log.info("管理后台查询系统概览统计");
        
        Map<String, Object> result = adminStatisticsService.getSystemOverview();
        
        return Result.success(result);
    }

    /**
     * 获取完整统计数据
     */
    @GetMapping("/full")
    @Operation(summary = "获取完整统计数据", description = "获取包含所有模块的完整统计数据")
    public Result<AdminStatisticsDTO> getFullStatistics() {
        adminPermissionUtil.checkAdminPermission("完整统计查询", PermissionService.PERM_DASHBOARD_OVERVIEW);
        log.info("管理后台查询完整统计数据");
        
        AdminStatisticsDTO result = adminStatisticsService.getFullStatistics();
        
        return Result.success(result);
    }

    /**
     * 获取运营数据统计
     */
    @GetMapping("/operation")
    @Operation(summary = "获取运营数据统计", description = "获取指定天数内的运营数据统计和增长率")
    public Result<Map<String, Object>> getOperationData(
            @Parameter(description = "天数，默认30天") @RequestParam(defaultValue = "30") int days) {
        adminPermissionUtil.checkAdminPermission("运营数据查询", PermissionService.PERM_DASHBOARD_OVERVIEW);
        log.info("管理后台查询运营数据统计: days={}", days);
        
        if (days < 1 || days > 365) {
            return Result.error("天数范围应在1-365之间");
        }
        
        Map<String, Object> result = adminStatisticsService.getOperationData(days);
        
        return Result.success(result);
    }

    /**
     * 获取实时数据
     */
    @GetMapping("/realtime")
    @Operation(summary = "获取实时数据", description = "获取系统实时数据，包括今日新增、待处理等数据")
    public Result<Map<String, Object>> getRealTimeData() {
        adminPermissionUtil.checkAdminPermission("实时数据查询", PermissionService.PERM_DASHBOARD_OVERVIEW);
        log.info("管理后台查询实时数据");
        
        Map<String, Object> result = adminStatisticsService.getRealTimeData();
        
        return Result.success(result);
    }

    /**
     * 获取增长趋势数据
     */
    @GetMapping("/growth-trend")
    @Operation(summary = "获取增长趋势数据", description = "获取指定天数内各模块的增长趋势对比数据")
    public Result<Map<String, Object>> getGrowthTrend(
            @Parameter(description = "天数，默认7天") @RequestParam(defaultValue = "7") int days) {
        adminPermissionUtil.checkAdminPermission("增长趋势查询", PermissionService.PERM_DASHBOARD_OVERVIEW);
        log.info("管理后台查询增长趋势数据: days={}", days);
        
        if (days < 1 || days > 90) {
            return Result.error("天数范围应在1-90之间");
        }
        
        Map<String, Object> result = adminStatisticsService.getGrowthTrend(days);
        
        return Result.success(result);
    }

    /**
     * 测试接口 - 验证Controller是否正常工作
     */
    @GetMapping("/test")
    @Operation(summary = "测试接口", description = "测试AdminStatisticsController是否正常工作")
    public Result<String> test() {
        log.info("AdminStatisticsController测试接口被调用");
        return Result.success("AdminStatisticsController正常工作！当前时间：" + System.currentTimeMillis());
    }

    /**
     * 获取Dashboard完整数据
     */
    @GetMapping("/dashboard")
    @Operation(summary = "获取Dashboard完整数据", description = "获取管理端Dashboard页面所需的所有统计数据，包括12项核心指标和图表数据")
    public Result<Map<String, Object>> getDashboardData(
            @Parameter(description = "日期类型: today, yesterday, last7days, last30days, custom") 
            @RequestParam(defaultValue = "today") String dateType,
            @Parameter(description = "开始日期，格式：yyyy-MM-dd") 
            @RequestParam(required = false) String startDate,
            @Parameter(description = "结束日期，格式：yyyy-MM-dd") 
            @RequestParam(required = false) String endDate) {
        
        log.info("===== Dashboard接口被调用 =====");
        log.info("请求参数 - dateType: {}, startDate: {}, endDate: {}", dateType, startDate, endDate);
        
        try {
            adminPermissionUtil.checkAdminPermission("Dashboard数据查询", PermissionService.PERM_DASHBOARD_OVERVIEW);
            
            Map<String, Object> result = adminStatisticsService.getDashboardData(dateType, startDate, endDate);
            
            log.info("Dashboard数据查询成功，返回数据项数: {}", result.size());
            
            return Result.success(result);
        } catch (Exception e) {
            log.error("获取Dashboard数据失败", e);
            return Result.error("获取Dashboard数据失败: " + e.getMessage());
        }
    }

    /**
     * 获取热销商品列表（真实统计）
     * 按时间窗口内已支付订单的商品成交额倒序取 TopN
     */
    @GetMapping("/hot-products")
    @Operation(summary = "获取热销商品列表", description = "按时间窗口统计热销商品TopN（成交额/销量/订单数），时间筛选与Dashboard一致")
    public Result<List<Map<String, Object>>> getHotProducts(
            @Parameter(description = "日期类型: today, yesterday, last7days, last30days, custom")
            @RequestParam(defaultValue = "today") String dateType,
            @Parameter(description = "开始日期，格式：yyyy-MM-dd")
            @RequestParam(required = false) String startDate,
            @Parameter(description = "结束日期，格式：yyyy-MM-dd")
            @RequestParam(required = false) String endDate,
            @Parameter(description = "返回条数，默认10")
            @RequestParam(defaultValue = "10") Integer topN) {

        log.info("管理后台查询热销商品: dateType={}, startDate={}, endDate={}, topN={}", dateType, startDate, endDate, topN);
        try {
            adminPermissionUtil.checkAdminPermission("热销商品查询", PermissionService.PERM_DASHBOARD_HOT_PRODUCTS);
            List<Map<String, Object>> list = adminStatisticsService.getHotProducts(dateType, startDate, endDate, topN);
            return Result.success(list);
        } catch (Exception e) {
            log.error("获取热销商品失败", e);
            return Result.error("获取热销商品失败: " + e.getMessage());
        }
    }

    /**
     * 获取热销商品分页列表（需求13：时间范围 + 排序 + 分页）
     * 口径与 {@link #getHotProducts} 完全一致（窗口内已支付订单按商品聚合），仅 TopN → 分页 + 排序
     */
    @GetMapping("/hot-products/page")
    @Operation(summary = "获取热销商品分页列表",
            description = "按时间窗口统计热销商品，支持排序（salesAmount 成交额 / salesQuantity 销量 / orderCount 订单数）与分页")
    public Result<Map<String, Object>> getHotProductsPage(
            @Parameter(description = "日期类型: today, yesterday, last7days, last30days, custom")
            @RequestParam(defaultValue = "today") String dateType,
            @Parameter(description = "开始日期，格式：yyyy-MM-dd")
            @RequestParam(required = false) String startDate,
            @Parameter(description = "结束日期，格式：yyyy-MM-dd")
            @RequestParam(required = false) String endDate,
            @Parameter(description = "排序字段: salesAmount(默认)/salesQuantity/orderCount")
            @RequestParam(required = false, defaultValue = "salesAmount") String sortBy,
            @Parameter(description = "页码，从1开始") @RequestParam(defaultValue = "1") int page,
            @Parameter(description = "每页条数，默认10，最大100") @RequestParam(defaultValue = "10") int size) {

        log.info("管理后台分页查询热销商品: dateType={}, startDate={}, endDate={}, sortBy={}, page={}, size={}",
                dateType, startDate, endDate, sortBy, page, size);
        try {
            adminPermissionUtil.checkAdminPermission("热销商品查询", PermissionService.PERM_DASHBOARD_HOT_PRODUCTS);
            Map<String, Object> result = adminStatisticsService.getHotProductsPage(
                    dateType, startDate, endDate, sortBy, page, size);
            return Result.success(result);
        } catch (Exception e) {
            log.error("分页获取热销商品失败", e);
            return Result.error("获取热销商品失败: " + e.getMessage());
        }
    }

    /**
     * 获取单个商品的交易用户（需求13：热销商品行的“查看交易用户”下钻）
     * 返回 {productId, total(去重买家数), page, size, list}
     */
    @GetMapping("/hot-products/deal-users")
    @Operation(summary = "获取单个商品的交易用户",
            description = "按时间窗口统计买过该商品的去重买家数（total）与买家明细（该商品成交订单数/件数/成交额/首末支付时间），支持分页")
    public Result<Map<String, Object>> getProductDealUsers(
            @Parameter(description = "商品ID") @RequestParam Long productId,
            @Parameter(description = "日期类型: today, yesterday, last7days, last30days, custom")
            @RequestParam(defaultValue = "today") String dateType,
            @Parameter(description = "开始日期，格式：yyyy-MM-dd")
            @RequestParam(required = false) String startDate,
            @Parameter(description = "结束日期，格式：yyyy-MM-dd")
            @RequestParam(required = false) String endDate,
            @Parameter(description = "页码，从1开始") @RequestParam(defaultValue = "1") int page,
            @Parameter(description = "每页条数，默认10，最大100") @RequestParam(defaultValue = "10") int size) {

        log.info("管理后台查询商品交易用户: productId={}, dateType={}, startDate={}, endDate={}, page={}, size={}",
                productId, dateType, startDate, endDate, page, size);
        try {
            adminPermissionUtil.checkAdminPermission("商品交易用户查询", PermissionService.PERM_DASHBOARD_DEAL_USERS);
            Map<String, Object> result = adminStatisticsService.getProductDealUsers(
                    productId, dateType, startDate, endDate, page, size);
            return Result.success(result);
        } catch (Exception e) {
            log.error("获取商品交易用户失败", e);
            return Result.error("获取商品交易用户失败: " + e.getMessage());
        }
    }

    /**
     * 获取成交用户列表（真实统计）
     * 时间窗口内“下单且已支付”的用户聚合（订单数/支付金额/支付时间），支持分页
     */
    @GetMapping("/deal-users")
    @Operation(summary = "获取成交用户列表", description = "按时间窗口统计成交用户（下单且已支付），含订单数/金额/时间，支持分页")
    public Result<Map<String, Object>> getDealUsers(
            @Parameter(description = "日期类型: today, yesterday, last7days, last30days, custom")
            @RequestParam(defaultValue = "today") String dateType,
            @Parameter(description = "开始日期，格式：yyyy-MM-dd")
            @RequestParam(required = false) String startDate,
            @Parameter(description = "结束日期，格式：yyyy-MM-dd")
            @RequestParam(required = false) String endDate,
            @Parameter(description = "页码，从1开始") @RequestParam(defaultValue = "1") int page,
            @Parameter(description = "每页条数，默认10") @RequestParam(defaultValue = "10") int size) {

        log.info("管理后台查询成交用户: dateType={}, startDate={}, endDate={}, page={}, size={}", dateType, startDate, endDate, page, size);
        try {
            adminPermissionUtil.checkAdminPermission("成交用户查询", PermissionService.PERM_DASHBOARD_DEAL_USERS);
            Map<String, Object> result = adminStatisticsService.getDealUsers(dateType, startDate, endDate, page, size);
            return Result.success(result);
        } catch (Exception e) {
            log.error("获取成交用户列表失败", e);
            return Result.error("获取成交用户列表失败: " + e.getMessage());
        }
    }
}