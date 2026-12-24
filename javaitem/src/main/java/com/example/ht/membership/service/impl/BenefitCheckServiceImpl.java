package com.example.ht.membership.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.membership.dto.BenefitDetailVO;
import com.example.ht.membership.dto.MembershipPackageVO;
import com.example.ht.membership.dto.PackageBenefitVO;
import com.example.ht.membership.dto.PageBenefitCheckResult;
import com.example.ht.membership.dto.UserBenefitVO;
import com.example.ht.membership.entity.MembershipBenefitDefine;
import com.example.ht.membership.entity.MembershipPackageBenefit;
import com.example.ht.membership.mapper.MembershipBenefitDefineMapper;
import com.example.ht.membership.mapper.MembershipPackageBenefitMapper;
import com.example.ht.membership.service.BenefitCheckService;
import com.example.ht.newdata.entity.AdminPackage;
import com.example.ht.newdata.mapper.AdminPackageMapper;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.AntPathMatcher;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 权益校验服务实现类
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BenefitCheckServiceImpl implements BenefitCheckService {

    private final MembershipBenefitDefineMapper benefitDefineMapper;
    private final MembershipPackageBenefitMapper packageBenefitMapper;
    private final AdminPackageMapper adminPackageMapper;
    private final UserMapper userMapper;

    private final AntPathMatcher pathMatcher = new AntPathMatcher();
    private volatile List<MembershipBenefitDefine> benefitDefineCache = Collections.emptyList();
    private volatile long benefitDefineCacheAt;

    /**
     * 获取用户权益列表
     * 根据用户会员套餐获取权益列表
     *
     * @param userId 用户ID
     * @return 用户权益列表
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public List<UserBenefitVO> getUserBenefitList(Long userId) {
        log.info("获取用户权益列表: userId={}", userId);

        // 1. 获取用户当前套餐ID
        Long packageId = getUserCurrentPackageId(userId);
        if (packageId == null) {
            log.info("用户 {} 不是会员，无权益", userId);
            return new ArrayList<>();
        }

        // 2. 查询套餐权益关联
        List<MembershipPackageBenefit> packageBenefits = packageBenefitMapper.selectByPackageId(packageId);
        if (packageBenefits.isEmpty()) {
            log.info("套餐 {} 无权益配置", packageId);
            return new ArrayList<>();
        }

        // 3. 获取启用的权益ID列表
        List<Long> enabledBenefitIds = packageBenefits.stream()
                .filter(pb -> pb.getIsEnabled() != null && pb.getIsEnabled() == 1)
                .map(MembershipPackageBenefit::getBenefitId)
                .collect(Collectors.toList());

        if (enabledBenefitIds.isEmpty()) {
            return new ArrayList<>();
        }

        // 4. 批量查询权益详情
        List<MembershipBenefitDefine> benefits = benefitDefineMapper.selectBatchIds(enabledBenefitIds);
        Map<Long, MembershipBenefitDefine> benefitMap = benefits.stream()
                .filter(b -> b.getStatus() == MembershipBenefitDefine.STATUS_ENABLED)
                .collect(Collectors.toMap(MembershipBenefitDefine::getId, b -> b));

        // 5. 组装结果
        Map<Long, MembershipPackageBenefit> pbMap = packageBenefits.stream()
                .collect(Collectors.toMap(MembershipPackageBenefit::getBenefitId, pb -> pb));

        return enabledBenefitIds.stream()
                .filter(benefitMap::containsKey)
                .map(benefitId -> {
                    MembershipBenefitDefine benefit = benefitMap.get(benefitId);
                    MembershipPackageBenefit pb = pbMap.get(benefitId);

                    UserBenefitVO vo = new UserBenefitVO();
                    vo.setBenefitId(benefit.getId());
                    vo.setBenefitName(benefit.getBenefitName());
                    vo.setBenefitDesc(benefit.getBenefitDesc());
                    vo.setBenefitIcon(benefit.getBenefitIcon());
                    vo.setBenefitValue(pb != null ? pb.getBenefitValue() : null);
                    vo.setPagePaths(benefit.getPagePaths());
                    vo.setApiPaths(benefit.getApiPaths());

                    return vo;
                }).collect(Collectors.toList());
    }


    /**
     * 检查用户是否拥有指定权益
     *
     * @param userId 用户ID
     * @param benefitId 权益ID
     * @return 是否拥有该权益
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public boolean hasUserBenefit(Long userId, Long benefitId) {
        log.debug("检查用户权益: userId={}, benefitId={}", userId, benefitId);

        // 1. 获取用户当前套餐ID
        Long packageId = getUserCurrentPackageId(userId);
        if (packageId == null) {
            log.debug("用户 {} 不是会员", userId);
            return false;
        }

        // 2. 查询套餐是否包含该权益
        List<MembershipPackageBenefit> packageBenefits = packageBenefitMapper.selectByPackageId(packageId);

        return packageBenefits.stream()
                .anyMatch(pb -> pb.getBenefitId().equals(benefitId)
                        && pb.getIsEnabled() != null
                        && pb.getIsEnabled() == 1);
    }

    /**
     * 检查用户是否拥有访问指定API路径的权益
     *
     * @param userId 用户ID
     * @param apiPath API路径
     * @return 是否拥有访问该API的权益
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public boolean hasApiAccessBenefit(Long userId, String apiPath) {
        log.debug("检查用户API访问权益: userId={}, apiPath={}", userId, apiPath);

        // 1. 查找该API需要的权益
        Long requiredBenefitId = findRequiredBenefitByApiPath(apiPath);
        if (requiredBenefitId == null) {
            // 该API不需要权益保护
            return true;
        }

        // 2. 检查用户是否拥有该权益
        return hasUserBenefit(userId, requiredBenefitId);
    }

    /**
     * 根据API路径查找所需的权益
     *
     * @param apiPath API路径
     * @return 所需权益ID，如果不需要权益则返回null
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public Long findRequiredBenefitByApiPath(String apiPath) {
        log.debug("查找API所需权益: apiPath={}", apiPath);

        // 查询所有启用的权益
        List<MembershipBenefitDefine> benefits = listCachedBenefitDefines();

        // 遍历权益，检查API路径匹配
        for (MembershipBenefitDefine benefit : benefits) {
            if (benefit.getStatus() == null || benefit.getStatus() != MembershipBenefitDefine.STATUS_ENABLED) {
                continue;
            }
            if (benefit.getApiPaths() != null && !benefit.getApiPaths().isEmpty()) {
                for (String pattern : benefit.getApiPaths()) {
                    if (pathMatches(apiPath, pattern)) {
                        log.debug("API {} 匹配权益 {} 的路径模式 {}", apiPath, benefit.getId(), pattern);
                        return benefit.getId();
                    }
                }
            }
        }

        return null;
    }

    /**
     * 获取权益详情
     *
     * @param benefitId 权益ID
     * @return 权益详情
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public BenefitDetailVO getBenefitDetail(Long benefitId) {
        log.info("获取权益详情: benefitId={}", benefitId);

        // 1. 查询权益信息
        MembershipBenefitDefine benefit = benefitDefineMapper.selectById(benefitId);
        if (benefit == null || benefit.getDeleted() == 1) {
            return null;
        }

        // 2. 构建基本信息
        BenefitDetailVO vo = new BenefitDetailVO();
        vo.setBenefitId(benefit.getId());
        vo.setBenefitName(benefit.getBenefitName());
        vo.setBenefitDesc(benefit.getBenefitDesc());
        vo.setBenefitIcon(benefit.getBenefitIcon());
        vo.setPagePaths(benefit.getPagePaths());
        vo.setApiPaths(benefit.getApiPaths());

        // 3. 查询包含该权益的套餐
        vo.setAvailablePackages(getPackagesContainingBenefit(benefitId));

        return vo;
    }

    /**
     * 获取用户当前会员套餐ID
     *
     * @param userId 用户ID
     * @return 套餐ID，如果用户不是会员则返回null
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public Long getUserCurrentPackageId(Long userId) {
        if (userId == null) {
            return null;
        }

        User user = userMapper.selectById(userId);
        if (user == null) {
            return null;
        }

        // 检查用户是否是VIP且未过期
        if (user.getIsVip() == null || user.getIsVip() != 1) {
            return null;
        }

        if (user.getVipExpireTime() == null || user.getVipExpireTime().isBefore(LocalDateTime.now())) {
            return null;
        }

        return user.getPackageId();
    }

    /**
     * 检查路径是否匹配模式
     * 支持Ant风格的通配符匹配
     *
     * @param path 请求路径
     * @param pattern 模式（支持 * 和 ** 通配符）
     * @return 是否匹配
     * @author BlackJack
     * @date 2026-01-12
     */
    private List<MembershipBenefitDefine> listCachedBenefitDefines() {
        long now = System.currentTimeMillis();
        if (now - benefitDefineCacheAt < 30000L && benefitDefineCache != null && !benefitDefineCache.isEmpty()) {
            return benefitDefineCache;
        }
        synchronized (this) {
            if (now - benefitDefineCacheAt < 30000L && benefitDefineCache != null && !benefitDefineCache.isEmpty()) {
                return benefitDefineCache;
            }
            LambdaQueryWrapper<MembershipBenefitDefine> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(MembershipBenefitDefine::getDeleted, 0);
            List<MembershipBenefitDefine> list = benefitDefineMapper.selectList(wrapper);
            benefitDefineCache = list == null ? Collections.emptyList() : list;
            benefitDefineCacheAt = System.currentTimeMillis();
            return benefitDefineCache;
        }
    }

    private boolean pathMatches(String path, String pattern) {
        if (path == null || pattern == null) {
            return false;
        }
        return pathMatcher.match(pattern, path);
    }

    /**
     * 获取包含指定权益的套餐列表
     *
     * @param benefitId 权益ID
     * @return 套餐列表
     * @author BlackJack
     * @date 2026-01-12
     */
    private List<MembershipPackageVO> getPackagesContainingBenefit(Long benefitId) {
        // 1. 查询所有启用的套餐
        LambdaQueryWrapper<AdminPackage> packageWrapper = new LambdaQueryWrapper<>();
        packageWrapper.eq(AdminPackage::getStatus, AdminPackage.STATUS_ENABLED)
                      .eq(AdminPackage::getDeleted, 0)
                      .orderByAsc(AdminPackage::getLevel);

        List<AdminPackage> packages = adminPackageMapper.selectList(packageWrapper);

        // 2. 筛选包含该权益的套餐
        List<MembershipPackageVO> result = new ArrayList<>();
        for (AdminPackage pkg : packages) {
            List<MembershipPackageBenefit> packageBenefits = packageBenefitMapper.selectByPackageId(pkg.getId().longValue());

            boolean containsBenefit = packageBenefits.stream()
                    .anyMatch(pb -> pb.getBenefitId().equals(benefitId)
                            && pb.getIsEnabled() != null
                            && pb.getIsEnabled() == 1);

            if (containsBenefit) {
                MembershipPackageVO vo = new MembershipPackageVO();
                vo.setId(pkg.getId().longValue());
                vo.setPackageName(pkg.getPackageName());
                vo.setLevel(pkg.getLevel());
                vo.setPrice(pkg.getPrice());
                vo.setValidDays(pkg.getValidDays());
                vo.setStorageSize(pkg.getStorageSize());
                vo.setDurationType(pkg.getDurationType());
                vo.setDescription(pkg.getDescription());

                // 获取该套餐的所有权益
                vo.setBenefits(getPackageBenefitVOs(pkg.getId().longValue()));

                result.add(vo);
            }
        }

        return result;
    }

    /**
     * 获取套餐的权益VO列表
     *
     * @param packageId 套餐ID
     * @return 权益VO列表
     * @author BlackJack
     * @date 2026-01-12
     */
    private List<PackageBenefitVO> getPackageBenefitVOs(Long packageId) {
        List<MembershipPackageBenefit> packageBenefits = packageBenefitMapper.selectByPackageId(packageId);
        if (packageBenefits.isEmpty()) {
            return new ArrayList<>();
        }

        List<Long> benefitIds = packageBenefits.stream()
                .filter(pb -> pb.getIsEnabled() != null && pb.getIsEnabled() == 1)
                .map(MembershipPackageBenefit::getBenefitId)
                .collect(Collectors.toList());

        if (benefitIds.isEmpty()) {
            return new ArrayList<>();
        }

        List<MembershipBenefitDefine> benefits = benefitDefineMapper.selectBatchIds(benefitIds);
        Map<Long, MembershipBenefitDefine> benefitMap = benefits.stream()
                .collect(Collectors.toMap(MembershipBenefitDefine::getId, b -> b));

        Map<Long, MembershipPackageBenefit> pbMap = packageBenefits.stream()
                .collect(Collectors.toMap(MembershipPackageBenefit::getBenefitId, pb -> pb));

        return benefitIds.stream()
                .filter(benefitMap::containsKey)
                .map(benefitId -> {
                    MembershipBenefitDefine benefit = benefitMap.get(benefitId);
                    MembershipPackageBenefit pb = pbMap.get(benefitId);

                    PackageBenefitVO vo = new PackageBenefitVO();
                    vo.setBenefitId(benefit.getId());
                    vo.setBenefitName(benefit.getBenefitName());
                    vo.setBenefitIcon(benefit.getBenefitIcon());
                    vo.setBenefitDesc(benefit.getBenefitDesc());
                    vo.setIsEnabled(true);
                    vo.setBenefitValue(pb != null ? pb.getBenefitValue() : null);

                    return vo;
                }).collect(Collectors.toList());
    }

    /**
     * 检查指定权益的VIP检查开关是否启用
     * 用于管理后台动态控制前端权益弹窗
     *
     * @param benefitCode 权益编码（如：PUBLISH_PRODUCT, BATCH_TRANSFER）
     * @return true-需要检查VIP（弹窗），false-不需要检查（直接放行）
     * @author Claude
     * @date 2026-02-12
     */
    @Override
    public boolean isBenefitCheckEnabled(String benefitCode) {
        if (benefitCode == null || benefitCode.trim().isEmpty()) {
            // 未传递权益编码，默认需要检查VIP
            log.debug("未传递权益编码，默认需要检查VIP");
            return true;
        }

        // 根据权益编码查询权益定义
        LambdaQueryWrapper<MembershipBenefitDefine> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MembershipBenefitDefine::getBenefitCode, benefitCode.trim())
               .eq(MembershipBenefitDefine::getDeleted, 0);

        MembershipBenefitDefine benefit = benefitDefineMapper.selectOne(wrapper);

        if (benefit == null) {
            // 权益编码不存在，默认需要检查VIP
            log.debug("权益编码 {} 不存在，默认需要检查VIP", benefitCode);
            return true;
        }

        // 检查权益状态：1-启用（需要检查VIP），0-禁用（不需要检查，直接放行）
        boolean checkEnabled = benefit.getStatus() != null && benefit.getStatus() == MembershipBenefitDefine.STATUS_ENABLED;
        log.debug("权益 {} 的VIP检查开关状态: {}", benefitCode, checkEnabled ? "启用" : "禁用");

        return checkEnabled;
    }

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
    @Override
    public PageBenefitCheckResult checkPageBenefit(String pagePath, Long userId) {
        log.info("检查页面权益: pagePath={}, userId={}", pagePath, userId);

        if (pagePath == null || pagePath.trim().isEmpty()) {
            log.debug("页面路径为空，不需要检查");
            return PageBenefitCheckResult.notMatched();
        }

        // 标准化路径（去除开头的/）
        String normalizedPath = pagePath.trim();
        if (normalizedPath.startsWith("/")) {
            normalizedPath = normalizedPath.substring(1);
        }

        // 查询所有未删除的权益定义
        List<MembershipBenefitDefine> benefits = listCachedBenefitDefines();

        // 遍历权益，检查页面路径匹配
        MembershipBenefitDefine matchedBenefit = null;
        for (MembershipBenefitDefine benefit : benefits) {
            List<String> pagePaths = benefit.getPagePaths();
            if (pagePaths != null && !pagePaths.isEmpty()) {
                for (String pattern : pagePaths) {
                    if (pagePathMatches(normalizedPath, pattern)) {
                        log.debug("页面 {} 匹配权益 {} 的路径模式 {}", pagePath, benefit.getBenefitName(), pattern);
                        matchedBenefit = benefit;
                        break;
                    }
                }
                if (matchedBenefit != null) {
                    break;
                }
            }
        }

        // 未匹配到任何权益，不需要检查
        if (matchedBenefit == null) {
            log.debug("页面 {} 未匹配到任何权益配置，不需要检查VIP", pagePath);
            return PageBenefitCheckResult.notMatched();
        }

        // 检查权益状态
        boolean needCheck = matchedBenefit.getStatus() != null
                && matchedBenefit.getStatus() == MembershipBenefitDefine.STATUS_ENABLED;

        // 检查用户VIP状态
        boolean isVip = false;
        boolean hasBenefit = false;
        String currentPackageName = "普通用户";
        if (userId != null) {
            User user = userMapper.selectById(userId);
            if (user != null) {
                isVip = user.getIsVip() != null && user.getIsVip() == 1
                        && user.getVipExpireTime() != null
                        && user.getVipExpireTime().isAfter(LocalDateTime.now());

                // 获取套餐名称
                if (isVip && user.getPackageId() != null) {
                    AdminPackage pkg = adminPackageMapper.selectById(user.getPackageId());
                    if (pkg != null) {
                        currentPackageName = pkg.getPackageName();
                    }
                    // 检查用户套餐是否包含该权益
                    hasBenefit = hasUserBenefit(userId, matchedBenefit.getId());
                }
            }
        }

        log.info("页面权益检查结果: pagePath={}, benefitName={}, needCheck={}, isVip={}, hasBenefit={}, shouldBlock={}",
                pagePath, matchedBenefit.getBenefitName(), needCheck, isVip, hasBenefit, needCheck && !(isVip && hasBenefit));

        return PageBenefitCheckResult.matched(
                matchedBenefit.getId(),
                matchedBenefit.getBenefitName(),
                matchedBenefit.getBenefitDesc(),
                needCheck,
                isVip,
                hasBenefit,
                currentPackageName
        );
    }

    /**
     * 根据权益名称检查用户是否拥有该权益
     *
     * @param benefitName 权益名称
     * @param userId 用户ID
     * @return 权益检查结果
     */
    @Override
    public PageBenefitCheckResult checkBenefitByName(String benefitName, Long userId) {
        log.info("检查权益(按名称): benefitName={}, userId={}", benefitName, userId);

        if (benefitName == null || benefitName.trim().isEmpty()) {
            return PageBenefitCheckResult.notMatched();
        }

        // 根据权益名称查询权益定义
        LambdaQueryWrapper<MembershipBenefitDefine> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MembershipBenefitDefine::getBenefitName, benefitName.trim())
               .eq(MembershipBenefitDefine::getDeleted, 0);

        List<MembershipBenefitDefine> benefits = benefitDefineMapper.selectList(wrapper);
        if (benefits.isEmpty()) {
            log.debug("权益名称 {} 未匹配到任何权益配置", benefitName);
            return PageBenefitCheckResult.notMatched();
        }

        MembershipBenefitDefine matchedBenefit = benefits.get(0);

        // 检查权益状态
        boolean needCheck = matchedBenefit.getStatus() != null
                && matchedBenefit.getStatus() == MembershipBenefitDefine.STATUS_ENABLED;

        // 检查用户VIP状态
        boolean isVip = false;
        boolean hasBenefit = false;
        String currentPackageName = "普通用户";
        if (userId != null) {
            User user = userMapper.selectById(userId);
            if (user != null) {
                isVip = user.getIsVip() != null && user.getIsVip() == 1
                        && user.getVipExpireTime() != null
                        && user.getVipExpireTime().isAfter(LocalDateTime.now());

                if (isVip && user.getPackageId() != null) {
                    AdminPackage pkg = adminPackageMapper.selectById(user.getPackageId());
                    if (pkg != null) {
                        currentPackageName = pkg.getPackageName();
                    }
                    hasBenefit = hasUserBenefit(userId, matchedBenefit.getId());
                }
            }
        }

        log.info("权益检查结果(按名称): benefitName={}, needCheck={}, isVip={}, hasBenefit={}, shouldBlock={}",
                benefitName, needCheck, isVip, hasBenefit, needCheck && !(isVip && hasBenefit));

        return PageBenefitCheckResult.matched(
                matchedBenefit.getId(),
                matchedBenefit.getBenefitName(),
                matchedBenefit.getBenefitDesc(),
                needCheck,
                isVip,
                hasBenefit,
                currentPackageName
        );
    }

    /**
     * 检查页面路径是否匹配模式
     * 支持精确匹配和通配符匹配
     *
     * @param path 请求路径
     * @param pattern 模式（支持 * 和 ** 通配符）
     * @return 是否匹配
     */
    private boolean pagePathMatches(String path, String pattern) {
        if (path == null || pattern == null) {
            return false;
        }

        // 标准化pattern
        String normalizedPattern = pattern.trim();
        if (normalizedPattern.startsWith("/")) {
            normalizedPattern = normalizedPattern.substring(1);
        }

        // 精确匹配
        if (path.equals(normalizedPattern)) {
            return true;
        }

        // 使用Ant风格路径匹配
        return pathMatcher.match(normalizedPattern, path);
    }

}
