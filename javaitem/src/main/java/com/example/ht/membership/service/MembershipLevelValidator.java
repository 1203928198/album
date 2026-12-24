package com.example.ht.membership.service;

import com.example.ht.membership.dto.LevelCheckResult;

/**
 * 会员等级校验器接口
 * 用于校验用户购买会员时的等级规则
 *
 * @author BlackJack
 * @date 2026-01-15
 */
public interface MembershipLevelValidator {

    /**
     * 校验用户购买套餐的等级
     * 根据用户当前会员等级和目标套餐等级，判断是否允许购买
     *
     * @param userId 用户ID
     * @param targetPackageId 目标套餐ID
     * @return 校验结果
     */
    LevelCheckResult checkPurchaseLevel(Long userId, Long targetPackageId);

    /**
     * 校验卡密激活的等级
     * 根据用户当前会员等级和卡密对应套餐等级，判断是否允许激活
     *
     * @param userId 用户ID
     * @param cardPackageId 卡密对应的套餐ID
     * @return 校验结果
     */
    LevelCheckResult checkCardActivationLevel(Long userId, Long cardPackageId);
}
