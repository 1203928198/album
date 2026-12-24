package com.example.ht.dashboard.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.commission.entity.CommissionAccount;
import com.example.ht.commission.mapper.CommissionAccountMapper;
import com.example.ht.dashboard.dto.DashboardStatsDTO;
import com.example.ht.dashboard.service.DashboardService;
import com.example.ht.entity.OrderInfo;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.product.entity.Product;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.shopstat.dto.ShopStatDTO;
import com.example.ht.shopstat.service.ShopStatService;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserFollowMapper;
import com.example.ht.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 数据看板服务实现
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private final UserMapper userMapper;
    private final ProductMapper productMapper;
    private final OrderInfoMapper orderInfoMapper;
    private final CommissionAccountMapper commissionAccountMapper;
    private final UserFollowMapper userFollowMapper;
    private final ShopStatService shopStatService;

    @Override
    public DashboardStatsDTO getUserOverview(Long userId) {
        log.info("获取用户 {} 的数据概览", userId);

        DashboardStatsDTO stats = new DashboardStatsDTO();
        stats.setUserId(userId);

        // 用户信息
        User user = userMapper.selectById(userId);
        if (user != null) {
            stats.setIsVip(user.getIsVip() == 1);
            stats.setVipExpireTime(user.getVipExpireTime() != null ? 
                    user.getVipExpireTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) : null);
            if (user.getVipExpireTime() != null) {
                long days = ChronoUnit.DAYS.between(LocalDateTime.now(), user.getVipExpireTime());
                stats.setVipRemainingDays((int) Math.max(0, days));
            }
        }

        // 商品统计（走 shop_stat 统计小表，禁止直查商品大表）
        ShopStatDTO shopStat = shopStatService.getByUserId(userId);
        stats.setTotalProducts(safeInt(shopStat.getProductTotal()));      // 全部商品数 = product_total
        stats.setOnlineProducts(safeInt(shopStat.getNewProductNum()));    // 在售/上新数 = new_product_num
        stats.setTodayNewProducts(safeInt(shopStat.getDynamicNum()));     // 今日动态数 = dynamic_num

        // 订单统计
        LambdaQueryWrapper<OrderInfo> orderWrapper = new LambdaQueryWrapper<>();
        orderWrapper.eq(OrderInfo::getSellerId, userId);
        Long totalOrderCount = orderInfoMapper.selectCount(orderWrapper);
        stats.setTotalOrders(totalOrderCount != null ? totalOrderCount.intValue() : 0);

        LambdaQueryWrapper<OrderInfo> pendingWrapper = new LambdaQueryWrapper<>();
        pendingWrapper.eq(OrderInfo::getSellerId, userId)
                     .eq(OrderInfo::getOrderStatus, 1); // 待发货
        Long pendingOrderCount = orderInfoMapper.selectCount(pendingWrapper);
        stats.setPendingOrders(pendingOrderCount != null ? pendingOrderCount.intValue() : 0);

        LambdaQueryWrapper<OrderInfo> completedWrapper = new LambdaQueryWrapper<>();
        completedWrapper.eq(OrderInfo::getSellerId, userId)
                       .eq(OrderInfo::getOrderStatus, 3); // 已完成
        Long completedOrderCount = orderInfoMapper.selectCount(completedWrapper);
        stats.setCompletedOrders(completedOrderCount != null ? completedOrderCount.intValue() : 0);

        LambdaQueryWrapper<OrderInfo> todayOrderWrapper = new LambdaQueryWrapper<>();
        todayOrderWrapper.eq(OrderInfo::getSellerId, userId)
                        .ge(OrderInfo::getCreateTime, LocalDate.now().atStartOfDay());
        Long todayOrderCount = orderInfoMapper.selectCount(todayOrderWrapper);
        stats.setTodayOrders(todayOrderCount != null ? todayOrderCount.intValue() : 0);

        // 销售额统计
        stats.setTotalSales(calculateTotalSales(userId, null, null));
        stats.setTodaySales(calculateTotalSales(userId, LocalDate.now().atStartOfDay(), null));
        stats.setMonthSales(calculateTotalSales(userId, LocalDate.now().withDayOfMonth(1).atStartOfDay(), null));

        // 粉丝统计
        Integer followingCount = userFollowMapper.countFollowing(userId);
        Integer fansCount = userFollowMapper.countFollowers(userId);
        stats.setFollowingCount(followingCount != null ? followingCount : 0);
        stats.setFansCount(fansCount != null ? fansCount : 0);

        // 佣金余额
        CommissionAccount commissionAccount = commissionAccountMapper.selectOne(
                new LambdaQueryWrapper<CommissionAccount>().eq(CommissionAccount::getUserId, userId));
        if (commissionAccount != null) {
            stats.setCommissionBalance(commissionAccount.getAvailableBalance());
        } else {
            stats.setCommissionBalance(BigDecimal.ZERO);
        }

        return stats;
    }

    @Override
    public List<Map<String, Object>> getSalesTrend(Long userId, Integer days) {
        List<Map<String, Object>> trend = new ArrayList<>();

        LocalDate endDate = LocalDate.now();
        LocalDate startDate = endDate.minusDays(days - 1);

        // P0-1 性能优化：一次 GROUP BY 查询取区间内每日销售额，避免按天循环 N 次查询
        LocalDateTime startTime = startDate.atStartOfDay();
        LocalDateTime endTimeExclusive = endDate.plusDays(1).atStartOfDay();
        Map<LocalDate, BigDecimal> salesByDay = new HashMap<>();
        List<Map<String, Object>> rows = orderInfoMapper.sumTotalAmountBySellerGroupByDay(userId, startTime, endTimeExclusive);
        if (rows != null) {
            for (Map<String, Object> row : rows) {
                Object dayStr = row.get("day");
                if (dayStr == null) {
                    continue;
                }
                try {
                    LocalDate date = LocalDate.parse(dayStr.toString());
                    BigDecimal sales = row.get("daySales") instanceof BigDecimal
                            ? (BigDecimal) row.get("daySales")
                            : new BigDecimal(String.valueOf(row.get("daySales")));
                    salesByDay.put(date, sales);
                } catch (Exception e) {
                    log.warn("销售额趋势按天结果解析失败: {}", dayStr);
                }
            }
        }

        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            Map<String, Object> dayData = new HashMap<>();
            dayData.put("date", date.format(DateTimeFormatter.ofPattern("MM-dd")));
            dayData.put("sales", salesByDay.getOrDefault(date, BigDecimal.ZERO));
            dayData.put("fullDate", date.toString());
            trend.add(dayData);
        }

        return trend;
    }

    @Override
    public List<Map<String, Object>> getTopProducts(Long userId, Integer topN) {
        // 查询用户的商品，按创建时间倒序（最新商品）
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Product::getCreateUserId, userId)
               .eq(Product::getDeleted, 0)
               .eq(Product::getStatus, 1)
               .orderByDesc(Product::getCreateTime)
               .last("LIMIT " + topN);

        List<Product> products = productMapper.selectList(wrapper);

        return products.stream()
                .map(p -> {
                    Map<String, Object> map = new HashMap<>();
                    map.put("productId", p.getId());
                    map.put("productName", p.getName());
                    map.put("price", p.getPrice());
                    map.put("imageList", p.getImageList());
                    map.put("createTime", p.getCreateTime());
                    return map;
                })
                .collect(Collectors.toList());
    }

    @Override
    public Map<String, Object> getRealtimeStats(Long userId) {
        Map<String, Object> stats = new HashMap<>();

        // 今日数据
        stats.put("todaySales", calculateTotalSales(userId, LocalDate.now().atStartOfDay(), null));
        stats.put("todayOrders", countOrders(userId, LocalDate.now().atStartOfDay(), null));
        stats.put("todayNewProducts", safeInt(shopStatService.getByUserId(userId).getDynamicNum()));

        // 本周数据
        LocalDate weekStart = LocalDate.now().minusDays(LocalDate.now().getDayOfWeek().getValue() - 1);
        stats.put("weekSales", calculateTotalSales(userId, weekStart.atStartOfDay(), null));
        stats.put("weekOrders", countOrders(userId, weekStart.atStartOfDay(), null));

        // 本月数据
        LocalDate monthStart = LocalDate.now().withDayOfMonth(1);
        stats.put("monthSales", calculateTotalSales(userId, monthStart.atStartOfDay(), null));
        stats.put("monthOrders", countOrders(userId, monthStart.atStartOfDay(), null));

        return stats;
    }

    // ======== 私有辅助方法 ========

    private BigDecimal calculateTotalSales(Long userId, LocalDateTime startTime, LocalDateTime endTime) {
        // P0-1 性能优化：改为 SQL 聚合 SUM，过滤条件与原先 selectList 完全一致
        BigDecimal sum = orderInfoMapper.sumTotalAmountBySeller(userId, startTime, endTime);
        return sum != null ? sum : BigDecimal.ZERO;
    }

    private Integer countOrders(Long userId, LocalDateTime startTime, LocalDateTime endTime) {
        LambdaQueryWrapper<OrderInfo> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OrderInfo::getSellerId, userId);

        if (startTime != null) {
            wrapper.ge(OrderInfo::getCreateTime, startTime);
        }
        if (endTime != null) {
            wrapper.lt(OrderInfo::getCreateTime, endTime);
        }

        Long count = orderInfoMapper.selectCount(wrapper);
        return count != null ? count.intValue() : 0;
    }

    private int safeInt(Long value) {
        return value != null ? value.intValue() : 0;
    }
}

