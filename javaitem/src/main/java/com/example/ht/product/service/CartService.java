package com.example.ht.product.service;

import com.example.ht.product.dto.*;

import java.util.List;

/**
 * 购物车服务接口
 * 提供购物车的基本操作和并发控制策略
 *
 * @author ht
 * @since 2024-01-01
 */
public interface CartService {

    // 基本购物车操作
    boolean addToCart(Long userId, CartAddDTO dto);

    /**
     * 获取用户购物车列表（支持搜索）
     *
     * @param userId 用户ID
     * @param keyword 搜索关键词（可选），用于过滤商品名称或规格
     * @return 购物车列表（按卖家分组）
     * @author ysg - 资深架构师
     * @since 2025-11-27
     */
    List<SellerCartGroupDTO> getCartList(Long userId, String keyword);

    /**
     * 获取用户购物车列表（不带搜索）
     * 保留此方法以兼容旧代码
     *
     * @param userId 用户ID
     * @return 购物车列表（按卖家分组）
     */
    default List<SellerCartGroupDTO> getCartList(Long userId) {
        return getCartList(userId, null);
    }

    boolean updateCart(Long userId, CartUpdateDTO dto);
    boolean removeFromCart(Long userId, CartRemoveDTO dto);
    boolean clearCart(Long userId);
    Integer getCartCount(Long userId);
    boolean batchUpdateSelected(Long userId, CartBatchSelectDTO dto);
    boolean selectAll(Long userId);
    boolean unselectAll(Long userId);
    boolean invertSelection(Long userId);
    List<CartItemDTO> getSelectedCartItems(Long userId);

    // 并发控制策略
    boolean addToCartWithPessimisticLock(Long userId, CartAddDTO dto);
    boolean addToCartWithOptimisticLock(Long userId, CartAddDTO dto);
    boolean updateCartWithPessimisticLock(Long userId, CartUpdateDTO dto);
    boolean updateCartWithOptimisticLock(Long userId, CartUpdateDTO dto);
    boolean batchMergeCartWithPessimisticLock(Long userId, List<CartAddDTO> dtoList);
    boolean batchMergeCartWithOptimisticLock(Long userId, List<CartAddDTO> dtoList);
}