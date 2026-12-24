//package com.example.ht.controller;
//
//import com.example.ht.common.Result;
//import com.example.ht.dto.CartAddDTO;
//import com.example.ht.dto.CartUpdateDTO;
//import com.example.ht.service.CartConcurrencyService;
//import com.example.ht.security.SecurityUserUtil;
//import io.swagger.v3.oas.annotations.Operation;
//import io.swagger.v3.oas.annotations.Parameter;
//import io.swagger.v3.oas.annotations.tags.Tag;
//import lombok.RequiredArgsConstructor;
//import lombok.extern.slf4j.Slf4j;
//import org.springframework.web.bind.annotation.*;
//
//import javax.servlet.http.HttpServletRequest;
//import javax.validation.Valid;
//import java.util.List;
//
///**
// * 购物车并发控制Controller
// * 提供悲观锁和乐观锁两种策略的接口
// *
// * @author ht
// * @since 2024-01-01
// */
//@RestController
//@RequestMapping("/cart/concurrency")
//@Tag(name = "购物车并发控制", description = "购物车并发场景处理接口")
//@Slf4j
//@RequiredArgsConstructor
//public class CartConcurrencyController {
//
//    private final CartConcurrencyService cartConcurrencyService;
//
//    /**
//     * 使用悲观锁策略添加商品到购物车
//     */
//    @PostMapping("/pessimistic/add")
//    @Operation(summary = "悲观锁添加商品到购物车", description = "使用悲观锁策略处理并发添加，保证数据强一致性")
//    public Result<Boolean> addToCartWithPessimisticLock(
//            @Valid @RequestBody CartAddDTO dto,
//            HttpServletRequest request) {
//
//        Long userId = SecurityUserUtil.currentUserIdOrNull();
//        log.info("用户{}使用悲观锁策略添加商品{}到购物车", userId, dto.getProductId());
//
//        boolean success = cartConcurrencyService.addToCartWithPessimisticLock(userId, dto);
//        return Result.success(success);
//    }
//
//    /**
//     * 使用乐观锁策略添加商品到购物车
//     */
//    @PostMapping("/optimistic/add")
//    @Operation(summary = "乐观锁添加商品到购物车", description = "使用乐观锁策略处理并发添加，支持自动重试")
//    public Result<Boolean> addToCartWithOptimisticLock(
//            @Valid @RequestBody CartAddDTO dto,
//            HttpServletRequest request) {
//
//        Long userId = SecurityUserUtil.currentUserIdOrNull();
//        log.info("用户{}使用乐观锁策略添加商品{}到购物车", userId, dto.getProductId());
//
//        boolean success = cartConcurrencyService.addToCartWithOptimisticLock(userId, dto);
//        return Result.success(success);
//    }
//
//    /**
//     * 使用悲观锁策略更新购物车数量
//     */
//    @PutMapping("/pessimistic/update")
//    @Operation(summary = "悲观锁更新购物车数量", description = "使用悲观锁策略处理并发更新")
//    public Result<Boolean> updateCartWithPessimisticLock(
//            @Valid @RequestBody CartUpdateDTO dto,
//            HttpServletRequest request) {
//
//        Long userId = SecurityUserUtil.currentUserIdOrNull();
//        log.info("用户{}使用悲观锁策略更新购物车项{}", userId, dto.getCartItemId());
//
//        boolean success = cartConcurrencyService.updateCartWithPessimisticLock(userId, dto);
//        return Result.success(success);
//    }
//
//    /**
//     * 使用乐观锁策略更新购物车数量
//     */
//    @PutMapping("/optimistic/update")
//    @Operation(summary = "乐观锁更新购物车数量", description = "使用乐观锁策略处理并发更新，支持自动重试")
//    public Result<Boolean> updateCartWithOptimisticLock(
//            @Valid @RequestBody CartUpdateDTO dto,
//            HttpServletRequest request) {
//
//        Long userId = SecurityUserUtil.currentUserIdOrNull();
//        log.info("用户{}使用乐观锁策略更新购物车项{}", userId, dto.getCartItemId());
//
//        boolean success = cartConcurrencyService.updateCartWithOptimisticLock(userId, dto);
//        return Result.success(success);
//    }
//
//    /**
//     * 使用悲观锁策略批量合并购物车
//     */
//    @PostMapping("/pessimistic/batch-merge")
//    @Operation(summary = "悲观锁批量合并购物车", description = "使用悲观锁策略处理批量商品添加")
//    public Result<Boolean> batchMergeCartWithPessimisticLock(
//            @Valid @RequestBody @Parameter(description = "批量添加商品列表") List<CartAddDTO> dtoList,
//            HttpServletRequest request) {
//
//        Long userId = SecurityUserUtil.currentUserIdOrNull();
//        log.info("用户{}使用悲观锁策略批量合并购物车，商品数量:{}", userId, dtoList.size());
//
//        boolean success = cartConcurrencyService.batchMergeCartWithPessimisticLock(userId, dtoList);
//        return Result.success(success);
//    }
//}