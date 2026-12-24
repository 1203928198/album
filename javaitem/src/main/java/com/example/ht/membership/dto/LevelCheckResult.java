package com.example.ht.membership.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 等级校验结果类
 * 用于会员购买时的等级校验，判断是新开通、续费、升级还是降级
 *
 * @author BlackJack
 * @date 2026-01-15
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LevelCheckResult {

    /**
     * 是否允许购买
     */
    private boolean allowed;

    /**
     * 购买类型：NEW（新开通）、RENEWAL（续费）、UPGRADE（升级）、DOWNGRADE（降级）
     */
    private String purchaseType;

    /**
     * 提示信息
     */
    private String message;

    /**
     * 用户当前套餐等级（无会员为null）
     */
    private Integer currentLevel;

    /**
     * 目标套餐等级
     */
    private Integer targetLevel;

    /**
     * 用户当前套餐名称（用于错误提示）
     */
    private String currentPackageName;

    /**
     * 购买类型常量：新开通
     */
    public static final String TYPE_NEW = "NEW";

    /**
     * 购买类型常量：续费
     */
    public static final String TYPE_RENEWAL = "RENEWAL";

    /**
     * 购买类型常量：升级
     */
    public static final String TYPE_UPGRADE = "UPGRADE";

    /**
     * 购买类型常量：降级
     */
    public static final String TYPE_DOWNGRADE = "DOWNGRADE";

    /**
     * 创建允许购买的结果
     *
     * @param purchaseType 购买类型
     * @param currentLevel 当前等级
     * @param targetLevel 目标等级
     * @return 校验结果
     */
    public static LevelCheckResult allowed(String purchaseType, Integer currentLevel, Integer targetLevel) {
        return LevelCheckResult.builder()
                .allowed(true)
                .purchaseType(purchaseType)
                .currentLevel(currentLevel)
                .targetLevel(targetLevel)
                .build();
    }

    /**
     * 创建拒绝购买的结果（降级）
     *
     * @param currentLevel 当前等级
     * @param targetLevel 目标等级
     * @param currentPackageName 当前套餐名称
     * @return 校验结果
     */
    public static LevelCheckResult rejected(Integer currentLevel, Integer targetLevel, String currentPackageName) {
        return LevelCheckResult.builder()
                .allowed(false)
                .purchaseType(TYPE_DOWNGRADE)
                .message("您当前是" + currentPackageName + "会员，不能购买更低等级的套餐")
                .currentLevel(currentLevel)
                .targetLevel(targetLevel)
                .currentPackageName(currentPackageName)
                .build();
    }

    /**
     * 创建卡密激活拒绝的结果（降级）
     *
     * @param currentLevel 当前等级
     * @param targetLevel 目标等级
     * @param currentPackageName 当前套餐名称
     * @return 校验结果
     */
    public static LevelCheckResult rejectedForCard(Integer currentLevel, Integer targetLevel, String currentPackageName) {
        return LevelCheckResult.builder()
                .allowed(false)
                .purchaseType(TYPE_DOWNGRADE)
                .message("您当前是" + currentPackageName + "会员，该卡密对应的套餐等级较低，无法激活")
                .currentLevel(currentLevel)
                .targetLevel(targetLevel)
                .currentPackageName(currentPackageName)
                .build();
    }
}
