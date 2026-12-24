//package com.example.ht.service;
//
//import com.example.ht.dto.CartAddDTO;
//import com.example.ht.dto.CartUpdateDTO;
//
//import java.util.List;
//
///**
// * 购物车并发控制服务接口
// * 支持悲观锁和乐观锁两种策略处理并发场景
// *
// * @author ht
// * @since 2024-01-01
// */
//public interface CartConcurrencyService {
//
//    /**
//     * 使用悲观锁策略添加商品到购物车
//     * 适用场景：高并发、对数据一致性要求极高的场景
//     *
//     * @param userId 用户ID
//     * @param dto 添加请求
//     * @return 是否成功
//     */
//    boolean addToCartWithPessimisticLock(Long userId, CartAddDTO dto);
//
//    /**
//     * 使用乐观锁策略添加商品到购物车
//     * 适用场景：并发度中等、可以容忍重试的场景
//     *
//     * @param userId 用户ID
//     * @param dto 添加请求
//     * @return 是否成功
//     */
//    boolean addToCartWithOptimisticLock(Long userId, CartAddDTO dto);
//
//    /**
//     * 使用悲观锁策略更新购物车数量
//     *
//     * @param userId 用户ID
//     * @param dto 更新请求
//     * @return 是否成功
//     */
//    boolean updateCartWithPessimisticLock(Long userId, CartUpdateDTO dto);
//
//    /**
//     * 使用乐观锁策略更新购物车数量
//     *
//     * @param userId 用户ID
//     * @param dto 更新请求
//     * @return 是否成功
//     */
//    boolean updateCartWithOptimisticLock(Long userId, CartUpdateDTO dto);
//
//    /**
//     * 使用悲观锁策略批量合并购物车项
//     * 用于处理多个商品同时添加的场景
//     *
//     * @param userId 用户ID
//     * @param dtoList 批量添加请求列表
//     * @return 是否成功
//     */
//    boolean batchMergeCartWithPessimisticLock(Long userId, List<CartAddDTO> dtoList);
//}