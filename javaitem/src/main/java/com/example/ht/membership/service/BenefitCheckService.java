package com.example.ht.membership.service;

import com.example.ht.membership.dto.UserBenefitVO;
import com.example.ht.membership.dto.BenefitDetailVO;
import com.example.ht.membership.dto.PageBenefitCheckResult;

import java.util.List;

/**
 * 权益校验服务接口
 * 用于校验用户是否拥有指定权益
 *
 * @author BlackJack
 * @date 2026-01-12
 */
public interface BenefitCheckService {

    /**
     * 获取用户权益列表
     * 根据用户会员套餐获取权益列表
     *
     * @param userId 用户ID
     * @return 用户权益列表
     * @author BlackJack
     * @date 2026-01-12
     */
    List<UserBenefitVO> getUserBenefitList(Long userId);

    /**
     * 检查用户是否拥有指定权益
     *
     * @param userId 用户ID
     * @param benefitId 权益ID
     * @return 是否拥有该权益
     * @author BlackJack
     * @date 2026-01-12
     */
    boolean hasUserBenefit(Long userId, Long benefitId);

    /**
     * 检查用户是否拥有访问指定API路径的权益
     *
     * @param userId 用户ID
     * @param apiPath API路径
     * @return 是否拥有访问该API的权益
     * @author BlackJack
     * @date 2026-01-12
     */
    boolean hasApiAccessBenefit(Long userId, String apiPath);

    /**
     * 根据API路径查找所需的权益
     *
     * @param apiPath API路径
     * @return 所需权益ID，如果不需要权益则返回null
     * @author BlackJack
     * @date 2026-01-12
     */
    Long findRequiredBenefitByApiPath(String apiPath);

    /**
     * 获取权益详情
     *
     * @param benefitId 权益ID
     * @return 权益详情
     * @author BlackJack
     * @date 2026-01-12
     */
    BenefitDetailVO getBenefitDetail(Long benefitId);

    /**
     * 获取用户当前会员套餐ID
     *
     * @param userId 用户ID
     * @return 套餐ID，如果用户不是会员则返回null
     * @author BlackJack
     * @date 2026-01-12
     */
    Long getUserCurrentPackageId(Long userId);

    /**
     * 检查指定权益的VIP检查开关是否启用
     * 用于管理后台动态控制前端权益弹窗
     *
     * @param benefitCode 权益编码（如：PUBLISH_PRODUCT, BATCH_TRANSFER）
     * @return true-需要检查VIP（弹窗），false-不需要检查（直接放行）
     * @author Claude
     * @date 2026-02-12
     */
    boolean isBenefitCheckEnabled(String benefitCode);

    /**
     * 根据页面路径检查是否需要VIP权益校验
     * 用于前端自动检查，无需传递固定的benefitCode
     *
     * @param pagePath 页面路径（如：subpages/mine/maincertification/maincertification）
     * @param userId 用户ID
     * @return 页面权益检查结果
     * @author Claude
     * @date 2026-02-12
     */
    PageBenefitCheckResult checkPageBenefit(String pagePath, Long userId);

    /**
     * 根据权益名称检查用户是否拥有该权益
     * 用于前端手动检查指定权益（如：相册网址、数据查看等）
     *
     * @param benefitName 权益名称（如：相册网址、数据查看、推送动态、聊天功能）
     * @param userId 用户ID
     * @return 权益检查结果
     */
    PageBenefitCheckResult checkBenefitByName(String benefitName, Long userId);
}
