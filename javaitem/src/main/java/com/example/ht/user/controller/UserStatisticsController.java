package com.example.ht.user.controller;

import com.alibaba.fastjson.JSONObject;
import com.example.ht.common.Result;
import com.example.ht.mapper.UserVisitLogMapper;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.service.UserVisitLogService;
import com.example.ht.shop.entity.ShopInfo;
import com.example.ht.shop.mapper.ShopInfoMapper;
import com.example.ht.user.dto.UserStatisticsDTO;
import com.example.ht.user.dto.SellerStatisticsDTO;
import com.example.ht.user.service.UserStatisticsService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * 用户统计控制器
 *
 * @author ht
 * @since 2025-12-06
 */
@Slf4j
@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
@Tag(name = "用户统计", description = "用户统计数据相关接口")
public class  UserStatisticsController {
    private final UserStatisticsService userStatisticsService;
    private final UserVisitLogService userVisitLogService;

    /**
     * 获取用户统计数据
     * 包括：粉丝数、关注数、动态数、获赞数
     *
     * @return 用户统计数据
     */
    @GetMapping("/statistics")
    @Operation(summary = "获取用户统计数据", description = "获取当前用户的粉丝、关注、动态、获赞等统计数据")
    public Result<UserStatisticsDTO> getUserStatistics() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        log.info("获取用户统计数据, userId: {}", userId);

        try {
            UserStatisticsDTO statistics = userStatisticsService.getUserStatistics(userId);
            return Result.success(statistics);
        } catch (Exception e) {
            log.error("获取用户统计数据失败, userId: {}", userId, e);
            return Result.error(500, "获取统计数据失败");
        }
    }

    /**
     * 获取卖家统计数据
     * 包括：销售额、新增粉丝、成交订单、待结算额、售后投诉
     *
     * @return 卖家统计数据
     */
    @GetMapping("/seller/statistics")
    @Operation(summary = "获取卖家统计数据",
            description = "获取当前用户作为卖家的销售统计数据。时间窗口：today 今日 / yesterday 昨日 / "
                    + "week|last7days 近7日 / month|last30days 近30日 / custom 自定义（配合 startDate、endDate，含当天）")
    public Result<SellerStatisticsDTO> getSellerStatistics(
            @RequestParam(value = "dateRange", required = false, defaultValue = "today") String dateRange,
            @RequestParam(value = "startDate", required = false) String startDate,
            @RequestParam(value = "endDate", required = false) String endDate) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        log.info("获取卖家统计数据, userId: {}, dateRange: {}, startDate: {}, endDate: {}",
                userId, dateRange, startDate, endDate);

        try {
            SellerStatisticsDTO statistics = userStatisticsService.getSellerStatistics(userId, dateRange, startDate, endDate);
            return Result.success(statistics);
        } catch (Exception e) {
            log.error("获取卖家统计数据失败, userId: {}", userId, e);
            return Result.error(500, "获取统计数据失败");
        }
    }

    @GetMapping("/shop/visit-count")
    @Operation(summary = "获取店铺浏览总次数", description = "支持按目标用户ID查询店铺被浏览的总次数；未传userId时默认查询当前登录用户")
    public Result<Long> getShopVisitCount(@RequestParam(value = "userId", required = false) Long userId) {
        Long targetUserId = userId;
        if (targetUserId == null) {
            targetUserId = SecurityUserUtil.currentUserIdOrNull();
        }
        if (targetUserId == null) {
            return Result.error(401, "未登录");
        }

        try {
            JSONObject result = userVisitLogService.getShopVisitCount(targetUserId);
            Long count = result.getLong("visitCount");
            if (count == null) {
                count = 0L;
            }
            return Result.success(count);
        } catch (Exception e) {
            log.error("获取店铺浏览总次数失败, userId: {}", targetUserId, e);
            return Result.error(500, "获取统计数据失败");
        }
    }
}
