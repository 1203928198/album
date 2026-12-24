package com.example.ht.membership.service.impl;

import com.example.ht.membership.dto.LevelCheckResult;
import com.example.ht.membership.service.MembershipLevelValidator;
import com.example.ht.newdata.entity.AdminPackage;
import com.example.ht.newdata.mapper.AdminPackageMapper;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 会员等级校验器实现类
 * 实现会员购买时的等级校验逻辑：
 * - 无会员用户：允许购买任何套餐（NEW）
 * - 同级套餐：允许续费（RENEWAL）
 * - 高级套餐：允许升级（UPGRADE）
 * - 低级套餐：禁止降级（DOWNGRADE）
 *
 * @author BlackJack
 * @date 2026-01-15
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MembershipLevelValidatorImpl implements MembershipLevelValidator {

    private final UserMapper userMapper;
    private final AdminPackageMapper adminPackageMapper;

    /**
     * 校验用户购买套餐的等级
     *
     * @param userId 用户ID
     * @param targetPackageId 目标套餐ID
     * @return 校验结果
     */
    @Override
    public LevelCheckResult checkPurchaseLevel(Long userId, Long targetPackageId) {
        log.info("校验用户购买等级: userId={}, targetPackageId={}", userId, targetPackageId);

        // 1. 查询目标套餐信息
        AdminPackage targetPackage = adminPackageMapper.selectById(targetPackageId.intValue());
        if (targetPackage == null) {
            log.warn("目标套餐不存在: packageId={}", targetPackageId);
            return LevelCheckResult.builder()
                    .allowed(false)
                    .message("套餐不存在")
                    .build();
        }

        Integer targetLevel = targetPackage.getLevel();
        if (targetLevel == null) {
            log.warn("目标套餐未设置等级: packageId={}", targetPackageId);
            // 如果套餐未设置等级，默认允许购买（向后兼容）
            return LevelCheckResult.allowed(LevelCheckResult.TYPE_NEW, null, null);
        }

        // 2. 查询用户信息
        User user = userMapper.selectById(userId);
        if (user == null) {
            log.warn("用户不存在: userId={}", userId);
            return LevelCheckResult.builder()
                    .allowed(false)
                    .message("用户不存在")
                    .build();
        }

        // 3. 判断用户是否有有效会员
        boolean hasActiveMembership = isUserVipActive(user);
        
        if (!hasActiveMembership) {
            // 无会员或已过期：允许购买任何套餐
            log.info("用户无有效会员，允许购买: userId={}", userId);
            return LevelCheckResult.allowed(LevelCheckResult.TYPE_NEW, null, targetLevel);
        }

        // 4. 查询用户当前套餐信息
        Long currentPackageId = user.getPackageId();
        if (currentPackageId == null) {
            // 有VIP状态但无套餐ID，视为新用户
            log.info("用户有VIP状态但无套餐ID，允许购买: userId={}", userId);
            return LevelCheckResult.allowed(LevelCheckResult.TYPE_NEW, null, targetLevel);
        }

        AdminPackage currentPackage = adminPackageMapper.selectById(currentPackageId.intValue());
        if (currentPackage == null) {
            // 当前套餐不存在，视为新用户
            log.info("用户当前套餐不存在，允许购买: userId={}", userId);
            return LevelCheckResult.allowed(LevelCheckResult.TYPE_NEW, null, targetLevel);
        }

        Integer currentLevel = currentPackage.getLevel();
        if (currentLevel == null) {
            // 当前套餐未设置等级，允许购买
            log.info("用户当前套餐未设置等级，允许购买: userId={}", userId);
            return LevelCheckResult.allowed(LevelCheckResult.TYPE_NEW, null, targetLevel);
        }

        // 5. 比较等级
        return compareLevel(currentLevel, targetLevel, currentPackage.getPackageName());
    }

    /**
     * 校验卡密激活的等级
     *
     * @param userId 用户ID
     * @param cardPackageId 卡密对应的套餐ID
     * @return 校验结果
     */
    @Override
    public LevelCheckResult checkCardActivationLevel(Long userId, Long cardPackageId) {
        log.info("校验卡密激活等级: userId={}, cardPackageId={}", userId, cardPackageId);

        // 复用购买等级校验逻辑
        LevelCheckResult result = checkPurchaseLevel(userId, cardPackageId);

        // 如果是降级，修改错误信息为卡密专用提示
        if (!result.isAllowed() && LevelCheckResult.TYPE_DOWNGRADE.equals(result.getPurchaseType())) {
            return LevelCheckResult.rejectedForCard(
                    result.getCurrentLevel(),
                    result.getTargetLevel(),
                    result.getCurrentPackageName()
            );
        }

        return result;
    }

    /**
     * 判断用户VIP是否有效
     *
     * @param user 用户实体
     * @return 是否有效
     */
    private boolean isUserVipActive(User user) {
        if (user.getIsVip() == null || user.getIsVip() != 1) {
            return false;
        }
        if (user.getVipExpireTime() == null) {
            return false;
        }
        return user.getVipExpireTime().isAfter(LocalDateTime.now());
    }

    /**
     * 比较等级并返回校验结果
     *
     * @param currentLevel 当前等级
     * @param targetLevel 目标等级
     * @param currentPackageName 当前套餐名称
     * @return 校验结果
     */
    private LevelCheckResult compareLevel(Integer currentLevel, Integer targetLevel, String currentPackageName) {
        if (targetLevel > currentLevel) {
            // 升级：允许
            log.info("等级校验通过（升级）: currentLevel={}, targetLevel={}", currentLevel, targetLevel);
            return LevelCheckResult.allowed(LevelCheckResult.TYPE_UPGRADE, currentLevel, targetLevel);
        } else if (targetLevel.equals(currentLevel)) {
            // 同级：续费
            log.info("等级校验通过（续费）: currentLevel={}, targetLevel={}", currentLevel, targetLevel);
            return LevelCheckResult.allowed(LevelCheckResult.TYPE_RENEWAL, currentLevel, targetLevel);
        } else {
            // 降级：拒绝
            log.info("等级校验失败（降级）: currentLevel={}, targetLevel={}", currentLevel, targetLevel);
            return LevelCheckResult.rejected(currentLevel, targetLevel, currentPackageName);
        }
    }
}
