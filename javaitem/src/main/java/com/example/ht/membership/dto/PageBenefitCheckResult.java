package com.example.ht.membership.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 页面权益检查结果
 * 用于前端根据页面路径自动检查VIP权益
 *
 * @author Claude
 * @date 2026-02-12
 */
@Data
@Schema(description = "页面权益检查结果")
public class PageBenefitCheckResult {

    /**
     * 是否匹配到权益配置
     * true-该页面配置了权益检查，false-该页面未配置权益检查
     */
    @Schema(description = "是否匹配到权益配置")
    private Boolean matched;

    /**
     * 是否需要检查VIP（权益开关是否启用）
     * true-需要检查VIP，false-不需要检查（直接放行）
     */
    @Schema(description = "是否需要检查VIP")
    private Boolean needCheck;

    /**
     * 用户是否是VIP
     */
    @Schema(description = "用户是否是VIP")
    private Boolean isVip;

    /**
     * 用户套餐是否包含该权益
     * true-套餐包含，false-套餐不包含（需要升级）
     */
    @Schema(description = "用户套餐是否包含该权益")
    private Boolean hasBenefit;

    /**
     * 最终是否要拦截（needCheck && !(isVip && hasBenefit)）
     * true-需要拦截并显示VIP弹窗，false-放行
     */
    @Schema(description = "是否需要拦截显示VIP弹窗")
    private Boolean shouldBlock;

    /**
     * 匹配到的权益ID
     */
    @Schema(description = "权益ID")
    private Long benefitId;

    /**
     * 匹配到的权益名称
     */
    @Schema(description = "权益名称")
    private String benefitName;

    /**
     * 匹配到的权益描述
     */
    @Schema(description = "权益描述")
    private String benefitDesc;

    /**
     * 当前用户套餐名称
     */
    @Schema(description = "当前套餐名称")
    private String currentPackageName;

    /**
     * 创建未匹配结果（页面未配置权益检查，直接放行）
     */
    public static PageBenefitCheckResult notMatched() {
        PageBenefitCheckResult result = new PageBenefitCheckResult();
        result.setMatched(false);
        result.setNeedCheck(false);
        result.setShouldBlock(false);
        return result;
    }

    /**
     * 创建匹配结果
     */
    public static PageBenefitCheckResult matched(Long benefitId, String benefitName, String benefitDesc,
                                                  boolean needCheck, boolean isVip, boolean hasBenefit, String currentPackageName) {
        PageBenefitCheckResult result = new PageBenefitCheckResult();
        result.setMatched(true);
        result.setBenefitId(benefitId);
        result.setBenefitName(benefitName);
        result.setBenefitDesc(benefitDesc);
        result.setNeedCheck(needCheck);
        result.setIsVip(isVip);
        result.setHasBenefit(hasBenefit);
        result.setCurrentPackageName(currentPackageName);
        // 需要检查 且 (不是VIP 或 套餐不含该权益) → 拦截
        result.setShouldBlock(needCheck && !(isVip && hasBenefit));
        return result;
    }
}
