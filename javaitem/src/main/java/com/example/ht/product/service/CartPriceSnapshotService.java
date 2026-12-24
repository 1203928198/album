package com.example.ht.product.service;

import com.example.ht.product.dto.CartPriceSnapshotDTO;
import com.example.ht.product.dto.CartTotalPriceDTO;
import com.example.ht.product.dto.CouponApplicationResultDTO;

import java.util.List;

/**
 * 购物车价格快照服务接口
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface CartPriceSnapshotService {

    /**
     * 获取用户购物车的价格快照
     * 
     * @param userId 用户ID
     * @return 价格快照列表
     */
    List<CartPriceSnapshotDTO> getCartPriceSnapshot(Long userId);

    /**
     * 获取指定购物车项的价格快照
     * 
     * @param userId 用户ID
     * @param cartItemIds 购物车项ID列表
     * @return 价格快照列表
     */
    List<CartPriceSnapshotDTO> getCartItemsPriceSnapshot(Long userId, List<Long> cartItemIds);

    /**
     * 实时计算单个商品的价格信息
     * 
     * @param userId 用户ID
     * @param productId 商品ID
     * @param quantity 数量
     * @param productSpec 商品规格
     * @return 价格快照
     */
    CartPriceSnapshotDTO calculateProductPrice(Long userId, Long productId, Integer quantity, String productSpec);

    /**
     * 检查购物车项价格变动
     * 
     * @param userId 用户ID
     * @return 有价格变动的购物车项列表
     */
    List<CartPriceSnapshotDTO> checkPriceChanges(Long userId);

    /**
     * 获取购物车总价信息
     * 
     * @param userId 用户ID
     * @param selectedOnly 是否只计算选中的商品
     * @return 总价信息
     */
    CartTotalPriceDTO getCartTotalPrice(Long userId, Boolean selectedOnly);

    /**
     * 应用优惠券到购物车
     * 
     * @param userId 用户ID
     * @param userCouponId 用户优惠券ID
     * @param cartItemIds 购物车项ID列表（为空则应用到所有选中商品）
     * @return 应用结果
     */
    CouponApplicationResultDTO applyCouponToCart(Long userId, Long userCouponId, List<Long> cartItemIds);

    /**
     * 移除购物车中应用的优惠券
     * 
     * @param userId 用户ID
     * @param userCouponId 用户优惠券ID
     * @return 是否成功
     */
    boolean removeCouponFromCart(Long userId, Long userCouponId);
}