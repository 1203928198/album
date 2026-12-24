package com.example.ht.product.controller;

import com.example.ht.common.Result;
import com.example.ht.product.dto.*;
import com.example.ht.product.service.CartService;
import com.example.ht.security.SecurityUserUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;

/**
 * 购物车控制器
 * 提供购物车的基本操作接口，包括添加、查询、更新、删除等
 * 支持悲观锁和乐观锁两种并发策略
 *
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@RestController
@RequestMapping("/cart")
@RequiredArgsConstructor
@Tag(name = "购物车接口", description = "提供购物车的增删改查等操作，支持并发控制")
public class CartController {

    private final CartService cartService;

    /**
     * 添加商品到购物车
     * 前端调用：用户点击"加入购物车"时调用
     *
     * @param strategy 并发策略：pessimistic-悲观锁，optimistic-乐观锁，默认 pessimistic
     */
    @PostMapping("/add")
    @Operation(summary = "添加商品到购物车", description = "支持悲观锁和乐观锁两种并发策略")
    public Result<Boolean> addToCart(
            @Valid @RequestBody CartAddDTO dto,
            @RequestParam(defaultValue = "optimistic") @Parameter(description = "并发策略: pessimistic-悲观锁, optimistic-乐观锁") String strategy) {

        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        boolean success;
        if ("optimistic".equalsIgnoreCase(strategy)) {
            log.info("用户{}使用乐观锁策略添加商品{}到购物车", userId, dto.getProductId());
            success = cartService.addToCartWithOptimisticLock(userId, dto);
        } else {
            log.info("用户{}使用悲观锁策略添加商品{}到购物车", userId, dto.getProductId());
            success = cartService.addToCartWithPessimisticLock(userId, dto);
        }

        return success ? Result.success(true) : Result.error("添加到购物车失败");
    }

    /**
     * 获取购物车列表
     * 前端调用：进入购物车页面时调用
     *
     * @param keyword 搜索关键词，用于过滤商品名称或规格（可选）
     * @return 购物车列表（按卖家分组）
     * @author ysg - 资深架构师
     * @since 2025-11-27
     */
    @GetMapping("/list")
    @Operation(summary = "获取购物车列表", description = "支持关键词搜索，返回按卖家分组的购物车列表")
    public Result<List<SellerCartGroupDTO>> getCartList(
            @RequestParam(required = false) @Parameter(description = "搜索关键词（可选），用于过滤商品名称或规格") String keyword) {
        try {
            Long userId = SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(401, "未登录");
            }

            log.info("用户{}获取购物车列表，搜索关键词：{}", userId, keyword);

            // ✅ 调用Service层的搜索方法
            List<SellerCartGroupDTO> cartList = cartService.getCartList(userId, keyword);

            log.info("用户{}购物车列表获取成功，商品组数：{}", userId, cartList.size());
            return Result.success(cartList);

        } catch (Exception e) {
            log.error("获取购物车列表失败，用户ID：{}, 关键词：{}",
                SecurityUserUtil.currentUserIdOrNull(), keyword, e);
            return Result.error("获取购物车列表失败：" + e.getMessage());
        }
    }

    /**
     * 更新购物车项数量
     * 前端调用：用户修改商品数量时调用
     *
     * @param strategy 并发策略：pessimistic-悲观锁，optimistic-乐观锁，默认 pessimistic
     */
    @PostMapping("/update")
    @Operation(summary = "更新购物车项数量", description = "支持悲观锁和乐观锁两种并发策略")
    public Result<Boolean> updateCart(
            @Valid @RequestBody CartUpdateDTO dto,
            @RequestParam(defaultValue = "optimistic") @Parameter(description = "并发策略: pessimistic-悲观锁, optimistic-乐观锁") String strategy) {

        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        boolean success;
        if ("optimistic".equalsIgnoreCase(strategy)) {
            log.info("用户{}使用乐观锁策略更新购物车项{}", userId, dto.getCartItemId());
            success = cartService.updateCartWithOptimisticLock(userId, dto);
        } else {
            log.info("用户{}使用悲观锁策略更新购物车项{}", userId, dto.getCartItemId());
            success = cartService.updateCartWithPessimisticLock(userId, dto);
        }

        return success ? Result.success(true) : Result.error("更新购物车失败");
    }

    /**
     * 移除购物车项
     * 前端调用：用户删除购物车项时调用
     */
    @PostMapping("/remove")
    @Operation(summary = "移除购物车项")
    public Result<Boolean> removeFromCart(
            @RequestBody @Validated(CartRemoveDTO.SingleRemove.class) CartRemoveDTO dto) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        boolean success = cartService.removeFromCart(userId, dto);
        return success ? Result.success(true) : Result.error("移除购物车项失败");
    }
    /**
     * 移除购物车项
     * 前端调用：用户删除购物车项时调用
     */
    @PostMapping("/batchRemove")
    @Operation(summary = "批量移除购物车项")
    public Result<Boolean> batchRemoveFromCart(
            @RequestBody @Validated(CartRemoveDTO.BatchRemove.class) CartRemoveDTO dto) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        boolean success = cartService.removeFromCart(userId, dto);
        return success ? Result.success(true) : Result.error("移除购物车项失败");
    }

    /**
     * 清空购物车
     * 前端调用：用户点击"清空购物车"时调用
     */
    @PostMapping("/clear")
    @Operation(summary = "清空购物车")
    public Result<Boolean> clearCart() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        boolean success = cartService.clearCart(userId);
        return success ? Result.success(true) : Result.error("清空购物车失败");
    }

    /**
     * 获取购物车数量
     * 前端调用：页面顶部显示购物车商品数量时调用
     */
    @GetMapping("/count")
    @Operation(summary = "获取购物车数量")
    public Result<Integer> getCartCount() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.success(0);
        }

        Integer count = cartService.getCartCount(userId);
        return Result.success(count);
    }

    /**
     * 批量更新购物车选中状态
     * 前端调用：用户批量选择或取消选择商品时调用
     */
    @PostMapping("/batch-select")
    @Operation(summary = "批量更新购物车选中状态")
    public Result<Boolean> batchUpdateSelected(@Valid @RequestBody CartBatchSelectDTO dto) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        boolean success = cartService.batchUpdateSelected(userId, dto);
        return success ? Result.success(true) : Result.error("批量更新选中状态失败");
    }

    /**
     * 全选购物车
     * 前端调用：用户点击"全选"时调用
     */
    @PostMapping("/select-all")
    @Operation(summary = "全选购物车")
    public Result<Boolean> selectAll() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        boolean success = cartService.selectAll(userId);
        return success ? Result.success(true) : Result.error("全选失败");
    }

    /**
     * 取消全选购物车
     * 前端调用：用户点击"取消全选"时调用
     */
    @PostMapping("/unselect-all")
    @Operation(summary = "取消全选购物车")
    public Result<Boolean> unselectAll() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        boolean success = cartService.unselectAll(userId);
        return success ? Result.success(true) : Result.error("取消全选失败");
    }

    /**
     * 反选购物车
     * 前端调用：用户点击"反选"时调用
     */
    @PostMapping("/invert-selection")
    @Operation(summary = "反选购物车")
    public Result<Boolean> invertSelection() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        boolean success = cartService.invertSelection(userId);
        return success ? Result.success(true) : Result.error("反选失败");
    }

    /**
     * 获取选中的购物车项
     * 前端调用：用户点击"结算"时调用，获取选中的商品
     */
    @GetMapping("/selected")
    @Operation(summary = "获取选中的购物车项")
    public Result<List<CartItemDTO>> getSelectedCartItems() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        List<CartItemDTO> selectedItems = cartService.getSelectedCartItems(userId);
        return Result.success(selectedItems);
    }

    /**
     * 批量合并购物车
     * 前端调用：批量添加商品到购物车时调用
     *
     * @param strategy 并发策略：pessimistic-悲观锁，optimistic-乐观锁，默认 pessimistic
     */
    @PostMapping("/batch-merge")
    @Operation(summary = "批量合并购物车", description = "支持悲观锁和乐观锁两种并发策略")
    public Result<Boolean> batchMergeCart(
            @Valid @RequestBody @Parameter(description = "批量添加商品列表") List<CartAddDTO> dtoList,
            @RequestParam(defaultValue = "optimistic") @Parameter(description = "并发策略: pessimistic-悲观锁, optimistic-乐观锁") String strategy) {

        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        boolean success;
        if ("optimistic".equalsIgnoreCase(strategy)) {
            log.info("用户{}使用乐观锁策略批量合并购物车，商品数量:{}", userId, dtoList.size());
            success = cartService.batchMergeCartWithOptimisticLock(userId, dtoList);
        } else {
            log.info("用户{}使用悲观锁策略批量合并购物车，商品数量:{}", userId, dtoList.size());
            success = cartService.batchMergeCartWithPessimisticLock(userId, dtoList);
        }

        return success ? Result.success(true) : Result.error("批量合并购物车失败");
    }
}