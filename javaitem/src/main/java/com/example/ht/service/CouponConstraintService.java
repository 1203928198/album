package com.example.ht.service;

import com.example.ht.dto.CouponConstraintResultDTO;
import com.example.ht.dto.CouponUsageSuggestionDTO;
import java.util.List;

/**
 * 优惠券约束验证服务接口
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface CouponConstraintService {

    /**
     * 验证优惠券使用约束
     * 
     * @param userId 用户ID
     * @param couponId 优惠券ID
     * @param cartItemIds 购物车项ID列表（为空则验证所有选中商品）
     * @return 约束验证结果
     */
    CouponConstraintResultDTO validateCouponConstraints(Long userId, Long couponId, List<Long> cartItemIds);

    /**
     * 验证用户优惠券使用约束
     * 
     * @param userId 用户ID
     * @param userCouponId 用户优惠券ID
     * @param cartItemIds 购物车项ID列表
     * @return 约束验证结果
     */
    CouponConstraintResultDTO validateUserCouponConstraints(Long userId, Long userCouponId, List<Long> cartItemIds);

    /**
     * 获取购物车商品的优惠券使用约束提示
     * 
     * @param userId 用户ID
     * @param productId 商品ID
     * @return 约束提示列表
     */
    List<String> getCouponConstraintTips(Long userId, Long productId);

    /**
     * 获取优惠券叠加使用规则提示
     * 
     * @param userId 用户ID
     * @param couponIds 优惠券ID列表
     * @return 叠加规则提示
     */
    List<String> getCouponStackingTips(Long userId, List<Long> couponIds);

    /**
     * 检查优惠券冲突
     * 
     * @param userId 用户ID
     * @param appliedCouponIds 已应用的优惠券ID列表
     * @param newCouponId 新要应用的优惠券ID
     * @return 冲突检查结果
     */
    CouponConstraintResultDTO checkCouponConflicts(Long userId, List<Long> appliedCouponIds, Long newCouponId);

    /**
     * 获取优惠券最优使用建议
     * 
     * @param userId 用户ID
     * @param cartItemIds 购物车项ID列表
     * @return 使用建议
     */
    List<CouponUsageSuggestionDTO> getCouponUsageSuggestions(Long userId, List<Long> cartItemIds);
}