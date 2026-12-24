package com.example.ht.product.controller;

import com.example.ht.common.Result;
import com.example.ht.product.dto.CartPriceSnapshotDTO;
import com.example.ht.product.dto.CartTotalPriceDTO;
import com.example.ht.product.dto.CouponApplicationResultDTO;
import com.example.ht.product.service.CartPriceSnapshotService;
import com.example.ht.security.SecurityUserUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 购物车价格快照控制器
 * 
 * @author ht
 * @since 2024-01-01
 */
@Tag(name = "购物车价格快照", description = "购物车价格快照与促销优惠券接口")
@RestController
@RequestMapping({"/cart/price", "/api/cart/price"})
@RequiredArgsConstructor
@Slf4j
public class CartPriceSnapshotController {

    private final CartPriceSnapshotService cartPriceSnapshotService;

    /**
     * 获取购物车价格快照
     */
    @Operation(summary = "获取购物车价格快照", description = "获取用户购物车中所有商品的实时价格信息，包括促销优惠")
    @GetMapping("/snapshot")
    public Result<List<CartPriceSnapshotDTO>> getCartPriceSnapshot() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "用户未登录");
        }
        
        try {
            List<CartPriceSnapshotDTO> snapshots = cartPriceSnapshotService.getCartPriceSnapshot(userId);
            log.info("用户{}获取购物车价格快照成功，共{}项", userId, snapshots.size());
            return Result.success(snapshots);
        } catch (Exception e) {
            log.error("获取购物车价格快照失败", e);
            return Result.error(500, "获取价格快照失败: " + e.getMessage());
        }
    }

    /**
     * 获取指定购物车项的价格快照
     */
    @Operation(summary = "获取指定购物车项价格快照", description = "获取用户指定购物车项的实时价格信息")
    @PostMapping("/snapshot/items")
    public Result<List<CartPriceSnapshotDTO>> getCartItemsPriceSnapshot(
            @Parameter(description = "购物车项ID列表") 
            @RequestBody List<Long> cartItemIds) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "用户未登录");
        }
        
        try {
            List<CartPriceSnapshotDTO> snapshots = cartPriceSnapshotService.getCartItemsPriceSnapshot(userId, cartItemIds);
            log.info("用户{}获取指定购物车项价格快照成功，共{}项", userId, snapshots.size());
            return Result.success(snapshots);
        } catch (Exception e) {
            log.error("获取指定购物车项价格快照失败", e);
            return Result.error(500, "获取价格快照失败: " + e.getMessage());
        }
    }

    /**
     * 计算商品实时价格
     */
    @Operation(summary = "计算商品实时价格", description = "计算指定商品在指定数量下的实时价格信息")
    @GetMapping("/calculate")
    public Result<CartPriceSnapshotDTO> calculateProductPrice(
            @Parameter(description = "商品ID", required = true) 
            @RequestParam Long productId,
            @Parameter(description = "商品数量", required = true) 
            @RequestParam Integer quantity,
            @Parameter(description = "商品规格") 
            @RequestParam(required = false) String productSpec) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "用户未登录");
        }
        
        try {
            CartPriceSnapshotDTO snapshot = cartPriceSnapshotService.calculateProductPrice(userId, productId, quantity, productSpec);
            log.info("用户{}计算商品{}价格成功", userId, productId);
            return Result.success(snapshot);
        } catch (Exception e) {
            log.error("计算商品价格失败", e);
            return Result.error(500, "计算商品价格失败: " + e.getMessage());
        }
    }

    /**
     * 检查购物车价格变动
     */
    @Operation(summary = "检查购物车价格变动", description = "检查购物车中商品是否发生价格变动、库存变化等")
    @GetMapping("/changes")
    public Result<List<CartPriceSnapshotDTO>> checkPriceChanges() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "用户未登录");
        }
        
        try {
            List<CartPriceSnapshotDTO> changedItems = cartPriceSnapshotService.checkPriceChanges(userId);
            log.info("用户{}检查价格变动完成，{}项有变动", userId, changedItems.size());
            return Result.success(changedItems);
        } catch (Exception e) {
            log.error("检查价格变动失败", e);
            return Result.error(500, "检查价格变动失败: " + e.getMessage());
        }
    }

    /**
     * 获取购物车总价信息
     */
    @Operation(summary = "获取购物车总价信息", description = "计算购物车总价，包括促销优惠、优惠券等")
    @GetMapping("/total")
    public Result<CartTotalPriceDTO> getCartTotalPrice(
            @Parameter(description = "是否只计算选中商品") 
            @RequestParam(defaultValue = "true") Boolean selectedOnly) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "用户未登录");
        }
        
        try {
            CartTotalPriceDTO totalPrice = cartPriceSnapshotService.getCartTotalPrice(userId, selectedOnly);
            log.info("用户{}获取购物车总价成功：{}", userId, totalPrice.getFinalTotalAmount());
            return Result.success(totalPrice);
        } catch (Exception e) {
            log.error("获取购物车总价失败", e);
            return Result.error(500, "获取总价失败: " + e.getMessage());
        }
    }

    /**
     * 应用优惠券到购物车
     */
    @Operation(summary = "应用优惠券", description = "将优惠券应用到购物车或指定商品")
    @PostMapping("/coupon/apply")
    public Result<CouponApplicationResultDTO> applyCouponToCart(
            @Parameter(description = "用户优惠券ID", required = true) 
            @RequestParam Long userCouponId,
            @Parameter(description = "指定的购物车项ID列表，为空则应用到所有选中商品") 
            @RequestBody(required = false) List<Long> cartItemIds) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "用户未登录");
        }
        
        try {
            CouponApplicationResultDTO result = cartPriceSnapshotService.applyCouponToCart(userId, userCouponId, cartItemIds);
            if (result.getSuccess()) {
                log.info("用户{}应用优惠券{}成功，优惠金额:{}", userId, userCouponId, result.getDiscountAmount());
                return Result.success(result);
            } else {
                log.warn("用户{}应用优惠券{}失败：{}", userId, userCouponId, result.getErrorMessage());
                return Result.error(400, result.getErrorMessage());
            }
        } catch (Exception e) {
            log.error("应用优惠券失败", e);
            return Result.error(500, "应用优惠券失败: " + e.getMessage());
        }
    }

    /**
     * 移除购物车中的优惠券
     */
    @Operation(summary = "移除优惠券", description = "从购物车中移除已应用的优惠券")
    @DeleteMapping("/coupon/{userCouponId}")
    public Result<Boolean> removeCouponFromCart(
            @Parameter(description = "用户优惠券ID", required = true) 
            @PathVariable Long userCouponId) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "用户未登录");
        }
        
        try {
            boolean success = cartPriceSnapshotService.removeCouponFromCart(userId, userCouponId);
            if (success) {
                log.info("用户{}移除优惠券{}成功", userId, userCouponId);
                return Result.success(true);
            } else {
                log.warn("用户{}移除优惠券{}失败", userId, userCouponId);
                return Result.error(400, "移除优惠券失败");
            }
        } catch (Exception e) {
            log.error("移除优惠券失败", e);
            return Result.error(500, "移除优惠券失败: " + e.getMessage());
        }
    }

    /**
     * 获取实时价格提示
     */
    @Operation(summary = "获取实时价格提示", description = "获取购物车中商品的实时价格提示和约束信息")
    @GetMapping("/notices")
    public Result<List<String>> getPriceNotices() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "用户未登录");
        }
        
        try {
            CartTotalPriceDTO totalPrice = cartPriceSnapshotService.getCartTotalPrice(userId, true);
            log.info("用户{}获取价格提示成功", userId);
            return Result.success(totalPrice.getPriceNotices());
        } catch (Exception e) {
            log.error("获取价格提示失败", e);
            return Result.error(500, "获取价格提示失败: " + e.getMessage());
        }
    }
}