package com.example.ht.controller;

import com.example.ht.common.Result;
import com.example.ht.dto.CouponConstraintResultDTO;
import com.example.ht.dto.CouponUsageSuggestionDTO;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.service.CouponConstraintService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 优惠券约束提示控制器
 * 
 * @author ht
 * @since 2024-01-01
 */
@Tag(name = "优惠券约束提示", description = "优惠券使用约束与提示接口")
@RestController
@RequestMapping("/coupon/constraint")
@RequiredArgsConstructor
@Slf4j
public class CouponConstraintController {

    private final CouponConstraintService couponConstraintService;

    /**
     * 验证优惠券使用约束
     */
    @Operation(summary = "验证优惠券使用约束", description = "验证指定优惠券在当前购物车中的使用约束")
    @PostMapping("/validate")
    public Result<CouponConstraintResultDTO> validateCouponConstraints(
            @Parameter(description = "优惠券ID", required = true) 
            @RequestParam Long couponId,
            @Parameter(description = "购物车项ID列表，为空则验证所有选中商品") 
            @RequestBody(required = false) List<Long> cartItemIds) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "用户未登录");
        }
        
        try {
            CouponConstraintResultDTO result = couponConstraintService.validateCouponConstraints(userId, couponId, cartItemIds);
            log.info("用户{}验证优惠券{}约束完成：{}", userId, couponId, result.getCanUse() ? "可用" : "不可用");
            return Result.success(result);
        } catch (Exception e) {
            log.error("验证优惠券约束失败", e);
            return Result.error(500, "验证约束失败: " + e.getMessage());
        }
    }

    /**
     * 验证用户优惠券使用约束
     */
    @Operation(summary = "验证用户优惠券约束", description = "验证用户已领取优惠券的使用约束")
    @PostMapping("/validate/user-coupon")
    public Result<CouponConstraintResultDTO> validateUserCouponConstraints(
            @Parameter(description = "用户优惠券ID", required = true) 
            @RequestParam Long userCouponId,
            @Parameter(description = "购物车项ID列表") 
            @RequestBody(required = false) List<Long> cartItemIds) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "用户未登录");
        }
        
        try {
            CouponConstraintResultDTO result = couponConstraintService.validateUserCouponConstraints(userId, userCouponId, cartItemIds);
            log.info("用户{}验证用户优惠券{}约束完成：{}", userId, userCouponId, result.getCanUse() ? "可用" : "不可用");
            return Result.success(result);
        } catch (Exception e) {
            log.error("验证用户优惠券约束失败", e);
            return Result.error(500, "验证约束失败: " + e.getMessage());
        }
    }

    /**
     * 获取商品优惠券约束提示
     */
    @Operation(summary = "获取商品优惠券约束提示", description = "获取指定商品的优惠券使用约束和提示信息")
    @GetMapping("/tips/product/{productId}")
    public Result<List<String>> getCouponConstraintTips(
            @Parameter(description = "商品ID", required = true) 
            @PathVariable Long productId) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "用户未登录");
        }
        
        try {
            List<String> tips = couponConstraintService.getCouponConstraintTips(userId, productId);
            log.info("用户{}获取商品{}优惠券约束提示完成，共{}条", userId, productId, tips.size());
            return Result.success(tips);
        } catch (Exception e) {
            log.error("获取优惠券约束提示失败", e);
            return Result.error(500, "获取约束提示失败: " + e.getMessage());
        }
    }

    /**
     * 获取优惠券叠加使用提示
     */
    @Operation(summary = "获取优惠券叠加提示", description = "获取多张优惠券叠加使用的规则和提示")
    @PostMapping("/tips/stacking")
    public Result<List<String>> getCouponStackingTips(
            @Parameter(description = "优惠券ID列表") 
            @RequestBody List<Long> couponIds) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "用户未登录");
        }
        
        try {
            List<String> tips = couponConstraintService.getCouponStackingTips(userId, couponIds);
            log.info("用户{}获取优惠券叠加提示完成，共{}条", userId, tips.size());
            return Result.success(tips);
        } catch (Exception e) {
            log.error("获取优惠券叠加提示失败", e);
            return Result.error(500, "获取叠加提示失败: " + e.getMessage());
        }
    }

    /**
     * 检查优惠券冲突
     */
    @Operation(summary = "检查优惠券冲突", description = "检查新优惠券与已应用优惠券是否存在冲突")
    @PostMapping("/check/conflicts")
    public Result<CouponConstraintResultDTO> checkCouponConflicts(
            @Parameter(description = "已应用的优惠券ID列表") 
            @RequestParam List<Long> appliedCouponIds,
            @Parameter(description = "新要应用的优惠券ID", required = true) 
            @RequestParam Long newCouponId) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "用户未登录");
        }
        
        try {
            CouponConstraintResultDTO result = couponConstraintService.checkCouponConflicts(userId, appliedCouponIds, newCouponId);
            log.info("用户{}检查优惠券冲突完成：{}", userId, result.getCanUse() ? "无冲突" : "有冲突");
            return Result.success(result);
        } catch (Exception e) {
            log.error("检查优惠券冲突失败", e);
            return Result.error(500, "检查冲突失败: " + e.getMessage());
        }
    }

    /**
     * 获取优惠券使用建议
     */
    @Operation(summary = "获取优惠券使用建议", description = "获取针对当前购物车的优惠券最优使用建议")
    @PostMapping("/suggestions")
    public Result<List<CouponUsageSuggestionDTO>> getCouponUsageSuggestions(
            @Parameter(description = "购物车项ID列表，为空则针对所有选中商品") 
            @RequestBody(required = false) List<Long> cartItemIds) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "用户未登录");
        }
        
        try {
            List<CouponUsageSuggestionDTO> suggestions = couponConstraintService.getCouponUsageSuggestions(userId, cartItemIds);
            log.info("用户{}获取优惠券使用建议完成，共{}条", userId, suggestions.size());
            return Result.success(suggestions);
        } catch (Exception e) {
            log.error("获取优惠券使用建议失败", e);
            return Result.error(500, "获取使用建议失败: " + e.getMessage());
        }
    }

    /**
     * 获取实时约束状态
     */
    @Operation(summary = "获取实时约束状态", description = "获取购物车中所有商品的实时优惠券约束状态")
    @GetMapping("/status/realtime")
    public Result<List<CouponConstraintResultDTO>> getRealtimeConstraintStatus() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "用户未登录");
        }
        
        try {
            // 这里可以返回购物车中所有商品的约束状态
            // 为了演示，返回一个模拟的结果
            List<CouponConstraintResultDTO> statusList = java.util.Arrays.asList(
                createMockConstraintResult(1L, "满100减10券", true, "可以使用"),
                createMockConstraintResult(2L, "8折优惠券", false, "金额不满足门槛")
            );
            
            log.info("用户{}获取实时约束状态完成，共{}个优惠券", userId, statusList.size());
            return Result.success(statusList);
        } catch (Exception e) {
            log.error("获取实时约束状态失败", e);
            return Result.error(500, "获取约束状态失败: " + e.getMessage());
        }
    }

    /**
     * 创建模拟约束结果
     */
    private CouponConstraintResultDTO createMockConstraintResult(Long couponId, String couponName, Boolean canUse, String reason) {
        CouponConstraintResultDTO result = new CouponConstraintResultDTO();
        result.setCouponId(couponId);
        result.setCouponName(couponName);
        result.setCanUse(canUse);
        result.setMainReason(reason);
        result.setConstraintChecks(new java.util.ArrayList<>());
        result.setTips(java.util.Arrays.asList("这是一个模拟的约束结果"));
        result.setWarnings(new java.util.ArrayList<>());
        return result;
    }
}