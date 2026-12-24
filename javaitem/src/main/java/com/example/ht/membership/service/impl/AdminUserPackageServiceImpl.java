package com.example.ht.membership.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.common.ErrorCode;
import com.example.ht.common.PageResult;
import com.example.ht.exception.BusinessException;
import com.example.ht.membership.dto.AdminAgentUserVO;
import com.example.ht.membership.dto.AdminUpdateAgentPackageDTO;
import com.example.ht.membership.dto.AdminUpdateUserPackageDTO;
import com.example.ht.membership.dto.AdminUserMembershipVO;
import com.example.ht.membership.dto.AgentCardTransferVO;
import com.example.ht.membership.entity.AgentCardTransfer;
import com.example.ht.membership.entity.UserAgent;
import com.example.ht.membership.mapper.AgentCardTransferMapper;
import com.example.ht.membership.mapper.UserAgentMapper;
import com.example.ht.newdata.entity.AdminCardSecret;
import com.example.ht.newdata.entity.AdminPackage;
import com.example.ht.newdata.entity.AdminPackageCard;
import com.example.ht.newdata.mapper.AdminCardSecretMapper;
import com.example.ht.newdata.mapper.AdminPackageCardMapper;
import com.example.ht.newdata.mapper.AdminPackageMapper;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 管理端-会员/代理商用户管理 Service 实现
 * <p>只做管理端强改：会员改 sys_user.package_id/is_vip/vip_expire_time，
 * 代理商改 user_agent + 同步 sys_user.is_agent/agent_level。不动购买/激活链路。
 *
 * @author BlackJack
 * @date 2026-10-23
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminUserPackageServiceImpl implements com.example.ht.membership.service.AdminUserPackageService {

    private static final Pattern NUMERIC = Pattern.compile("^\\d+$");

    private final UserMapper userMapper;
    private final AdminPackageMapper adminPackageMapper;
    private final UserAgentMapper userAgentMapper;
    private final AdminPackageCardMapper adminPackageCardMapper;
    private final AdminCardSecretMapper adminCardSecretMapper;
    private final AgentCardTransferMapper agentCardTransferMapper;

    // ==================== 会员云空间：用户套餐管理 ====================

    @Override
    public PageResult<AdminUserMembershipVO> listUserMemberships(String keyword, Boolean onlyVip,
                                                                 Integer page, Integer pageSize) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        applyUserKeyword(wrapper, keyword);
        if (Boolean.TRUE.equals(onlyVip)) {
            wrapper.eq(User::getIsVip, 1);
        }
        wrapper.orderByDesc(User::getCreateTime);

        IPage<User> result = userMapper.selectPage(new Page<>(page, pageSize), wrapper);
        List<AdminUserMembershipVO> voList = convertToMembershipVOList(result.getRecords());
        return new PageResult<>(voList, result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    public AdminUserMembershipVO getUserMembership(Long userId) {
        User user = requireUser(userId);
        return convertToMembershipVOList(Collections.singletonList(user)).get(0);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateUserPackage(Long userId, AdminUpdateUserPackageDTO dto) {
        User user = requireUser(userId);
        LocalDateTime now = LocalDateTime.now();

        if (dto.getPackageId() == null || dto.getPackageId() <= 0) {
            // 取消会员：is_vip=0，套餐清空
            user.setIsVip(0);
            user.setPackageId(null);
            log.info("[管理端] 取消用户会员 userId={}", userId);
        } else {
            AdminPackage pkg = adminPackageMapper.selectById(dto.getPackageId());
            if (pkg == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "会员套餐不存在: " + dto.getPackageId());
            }
            user.setPackageId(pkg.getId().longValue());
            user.setIsVip(1);
            user.setVipExpireTime(resolveExpireTime(dto.getExpireTime(), user.getVipExpireTime(),
                    now, pkg.getValidDays() == null ? 30L : pkg.getValidDays().longValue()));
            log.info("[管理端] 修改用户会员套餐 userId={}, packageId={}, expireTime={}",
                    userId, pkg.getId(), user.getVipExpireTime());
        }
        userMapper.updateById(user);
    }

    // ==================== 代理商管理 ====================

    @Override
    public PageResult<AdminAgentUserVO> listAgentUsers(String keyword, Integer level, Integer status,
                                                       Integer page, Integer pageSize) {
        List<Long> matchedUserIds = null;
        if (StringUtils.hasText(keyword)) {
            matchedUserIds = searchUserIdsByKeyword(keyword);
            if (CollectionUtils.isEmpty(matchedUserIds)) {
                return new PageResult<>(new ArrayList<>(), 0L, page, pageSize);
            }
        }

        LambdaQueryWrapper<UserAgent> wrapper = new LambdaQueryWrapper<>();
        if (matchedUserIds != null) {
            wrapper.in(UserAgent::getUserId, matchedUserIds);
        }
        if (level != null) {
            wrapper.eq(UserAgent::getAgentLevel, level);
        }
        if (status != null) {
            wrapper.eq(UserAgent::getStatus, status);
        }
        wrapper.orderByDesc(UserAgent::getBecomeTime);

        IPage<UserAgent> result = userAgentMapper.selectPage(new Page<>(page, pageSize), wrapper);
        List<UserAgent> agents = result.getRecords();
        List<AdminAgentUserVO> voList = buildAgentUserVOList(agents);
        return new PageResult<>(voList, result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    public AdminAgentUserVO getAgentUser(Long userId) {
        UserAgent agent = userAgentMapper.selectByUserId(userId);
        if (agent == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "该用户不是代理商: " + userId);
        }
        return buildAgentUserVOList(Collections.singletonList(agent)).get(0);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateAgentPackage(Long userId, AdminUpdateAgentPackageDTO dto) {
        UserAgent agent = userAgentMapper.selectByUserId(userId);
        if (agent == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "该用户不是代理商: " + userId);
        }
        AdminPackageCard pkg = adminPackageCardMapper.selectById(dto.getAgentPackageId());
        if (pkg == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "代理商套餐不存在: " + dto.getAgentPackageId());
        }
        LocalDateTime now = LocalDateTime.now();

        agent.setAgentPackageId(pkg.getId());
        if (pkg.getAgentLevel() != null) {
            agent.setAgentLevel(pkg.getAgentLevel());
        }
        agent.setExpireTime(resolveExpireTime(dto.getExpireTime(), agent.getExpireTime(), now, resolveDurationDays(pkg)));
        userAgentMapper.updateById(agent);

        // 同步 sys_user 冗余字段（口径同 AgentPaymentSuccessHandler）
        User user = requireUser(userId);
        user.setIsAgent(1);
        if (pkg.getAgentLevel() != null) {
            user.setAgentLevel(pkg.getAgentLevel());
        }
        user.setAgentUpgradeTime(now);
        userMapper.updateById(user);

        log.info("[管理端] 修改代理商套餐 userId={}, agentPackageId={}, agentLevel={}, expireTime={}",
                userId, pkg.getId(), pkg.getAgentLevel(), agent.getExpireTime());
    }

    @Override
    public PageResult<AgentCardTransferVO> listAgentTransfers(Long agentUserId, Integer page, Integer pageSize) {
        LambdaQueryWrapper<AgentCardTransfer> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AgentCardTransfer::getAgentUserId, agentUserId);
        wrapper.orderByDesc(AgentCardTransfer::getCreateTime);

        IPage<AgentCardTransfer> result = agentCardTransferMapper.selectPage(new Page<>(page, pageSize), wrapper);
        List<AgentCardTransfer> records = result.getRecords();

        // 批量补接收方昵称/手机号
        List<Long> targetIds = records.stream()
                .map(AgentCardTransfer::getTargetUserId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, User> targetMap = batchGetUsers(targetIds);

        List<AgentCardTransferVO> voList = records.stream().map(t -> {
            AgentCardTransferVO vo = new AgentCardTransferVO();
            vo.setId(t.getId());
            vo.setOrderNo(t.getOrderNo());
            vo.setAgentUserId(t.getAgentUserId());
            vo.setTargetUserId(t.getTargetUserId());
            vo.setCardType(t.getCardType());
            vo.setPackageId(t.getPackageId());
            vo.setPackageName(t.getPackageName());
            vo.setPaymentMethod(t.getPaymentMethod());
            vo.setPaymentAmount(t.getPaymentAmount());
            vo.setStatus(t.getStatus());
            vo.setRemark(t.getRemark());
            vo.setCreateTime(t.getCreateTime());
            User target = targetMap.get(t.getTargetUserId());
            if (target != null) {
                vo.setTargetUserNickname(target.getNickname());
                vo.setTargetUserPhone(target.getPhone());
            }
            return vo;
        }).collect(Collectors.toList());

        return new PageResult<>(voList, result.getTotal(), result.getCurrent(), result.getSize());
    }

    // ==================== 私有工具 ====================

    /**
     * 到期时间处理：显式传了用传的；否则原到期时间仍有效则保留；否则按 now + durationDays 重算。
     */
    private LocalDateTime resolveExpireTime(LocalDateTime explicitExpire, LocalDateTime currentExpire,
                                            LocalDateTime now, long durationDays) {
        if (explicitExpire != null) {
            return explicitExpire;
        }
        if (currentExpire != null && currentExpire.isAfter(now)) {
            return currentExpire;
        }
        return now.plusDays(durationDays);
    }

    private User requireUser(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "用户不存在: " + userId);
        }
        return user;
    }

    private void applyUserKeyword(LambdaQueryWrapper<User> wrapper, String keyword) {
        if (!StringUtils.hasText(keyword)) {
            return;
        }
        String kw = keyword.trim();
        if (NUMERIC.matcher(kw).matches()) {
            wrapper.and(w -> w.eq(User::getId, Long.parseLong(kw))
                    .or().like(User::getNickname, kw)
                    .or().like(User::getPhone, kw)
                    .or().like(User::getUsername, kw));
        } else {
            wrapper.and(w -> w.like(User::getNickname, kw)
                    .or().like(User::getPhone, kw)
                    .or().like(User::getUsername, kw));
        }
    }

    private List<Long> searchUserIdsByKeyword(String keyword) {
        String kw = keyword.trim();
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(User::getId);
        if (NUMERIC.matcher(kw).matches()) {
            wrapper.and(w -> w.eq(User::getId, Long.parseLong(kw))
                    .or().like(User::getNickname, kw)
                    .or().like(User::getPhone, kw)
                    .or().like(User::getUsername, kw));
        } else {
            wrapper.and(w -> w.like(User::getNickname, kw)
                    .or().like(User::getPhone, kw)
                    .or().like(User::getUsername, kw));
        }
        return userMapper.selectList(wrapper).stream().map(User::getId).collect(Collectors.toList());
    }

    private List<AdminUserMembershipVO> convertToMembershipVOList(List<User> users) {
        if (CollectionUtils.isEmpty(users)) {
            return new ArrayList<>();
        }
        // 批量取套餐名/等级
        List<Long> packageIds = users.stream()
                .map(User::getPackageId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, AdminPackage> pkgMap = batchGetPackages(packageIds);

        return users.stream().map(u -> {
            AdminUserMembershipVO vo = new AdminUserMembershipVO();
            vo.setUserId(u.getId());
            vo.setUsername(u.getUsername());
            vo.setNickname(u.getNickname());
            vo.setPhone(u.getPhone());
            vo.setAvatarUrl(u.getAvatarUrl());
            vo.setStatus(u.getStatus());
            vo.setIsVip(u.getIsVip());
            vo.setVipExpireTime(u.getVipExpireTime());
            vo.setPackageId(u.getPackageId());
            vo.setCreateTime(u.getCreateTime());
            if (u.getPackageId() != null) {
                AdminPackage pkg = pkgMap.get(u.getPackageId());
                if (pkg != null) {
                    vo.setPackageName(pkg.getPackageName());
                    vo.setPackageLevel(pkg.getLevel());
                }
            }
            return vo;
        }).collect(Collectors.toList());
    }

    private List<AdminAgentUserVO> buildAgentUserVOList(List<UserAgent> agents) {
        if (CollectionUtils.isEmpty(agents)) {
            return new ArrayList<>();
        }
        List<Long> userIds = agents.stream().map(UserAgent::getUserId).collect(Collectors.toList());
        List<Long> packageIds = agents.stream()
                .map(UserAgent::getAgentPackageId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        Map<Long, User> userMap = batchGetUsers(userIds);
        Map<Long, AdminPackageCard> pkgMap = batchGetAgentPackages(packageIds);
        Map<Long, int[]> cardCountMap = batchCountCards(userIds);

        return agents.stream().map(a -> {
            AdminAgentUserVO vo = new AdminAgentUserVO();
            vo.setId(a.getId());
            vo.setUserId(a.getUserId());
            vo.setAgentLevel(a.getAgentLevel());
            vo.setAgentPackageId(a.getAgentPackageId());
            vo.setAgentStatus(a.getStatus());
            vo.setBecomeTime(a.getBecomeTime());
            vo.setExpireTime(a.getExpireTime());

            User u = userMap.get(a.getUserId());
            if (u != null) {
                vo.setUsername(u.getUsername());
                vo.setNickname(u.getNickname());
                vo.setPhone(u.getPhone());
                vo.setAvatarUrl(u.getAvatarUrl());
                vo.setStatus(u.getStatus());
                vo.setCreateTime(u.getCreateTime());
            }
            if (a.getAgentPackageId() != null) {
                AdminPackageCard pkg = pkgMap.get(a.getAgentPackageId());
                if (pkg != null) {
                    vo.setAgentPackageName(pkg.getPackageName());
                }
            }
            int[] counts = cardCountMap.getOrDefault(a.getUserId(), new int[]{0, 0});
            vo.setTotalCardCount(counts[0]);
            vo.setActivatedCardCount(counts[1]);
            vo.setAvailableCardCount(counts[0] - counts[1]);
            return vo;
        }).collect(Collectors.toList());
    }

    private Map<Long, User> batchGetUsers(Collection<Long> userIds) {
        if (CollectionUtils.isEmpty(userIds)) {
            return Collections.emptyMap();
        }
        return userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a));
    }

    private Map<Long, AdminPackage> batchGetPackages(Collection<Long> packageIds) {
        if (CollectionUtils.isEmpty(packageIds)) {
            return Collections.emptyMap();
        }
        return adminPackageMapper.selectBatchIds(packageIds).stream()
                .collect(Collectors.toMap(p -> p.getId().longValue(), p -> p, (a, b) -> a));
    }

    private Map<Long, AdminPackageCard> batchGetAgentPackages(Collection<Long> packageIds) {
        if (CollectionUtils.isEmpty(packageIds)) {
            return Collections.emptyMap();
        }
        return adminPackageCardMapper.selectBatchIds(packageIds).stream()
                .collect(Collectors.toMap(AdminPackageCard::getId, p -> p, (a, b) -> a));
    }

    /**
     * 批量统计名下卡密：key=userId，value=[总数, 已激活数]
     */
    private Map<Long, int[]> batchCountCards(Collection<Long> userIds) {
        if (CollectionUtils.isEmpty(userIds)) {
            return Collections.emptyMap();
        }
        QueryWrapper<AdminCardSecret> wrapper = new QueryWrapper<>();
        wrapper.select("current_owner_id", "is_activated", "count(*) as cnt")
                .eq("deleted", 0)
                .in("current_owner_id", userIds)
                .groupBy("current_owner_id", "is_activated");
        Map<Long, int[]> result = new HashMap<>();
        for (Map<String, Object> row : adminCardSecretMapper.selectMaps(wrapper)) {
            Long ownerId = ((Number) row.get("current_owner_id")).longValue();
            int cnt = ((Number) row.get("cnt")).intValue();
            // is_activated 是 tinyint(1)，JDBC 会按 Boolean 返回（tinyInt1isBit 默认开启），
            // 直接强转 Number 会抛 Boolean cannot be cast to Number，这里兼容两种类型
            Object activatedFlag = row.get("is_activated");
            boolean isActivated = Boolean.TRUE.equals(activatedFlag)
                    || (activatedFlag instanceof Number && ((Number) activatedFlag).intValue() == 1);
            int activated = isActivated ? cnt : 0;
            int[] arr = result.computeIfAbsent(ownerId, k -> new int[]{0, 0});
            arr[0] += cnt;
            arr[1] += activated;
        }
        return result;
    }

    /**
     * 代理商套餐时长折算天数（duration_type: 1天/2月/3年）
     */
    private long resolveDurationDays(AdminPackageCard pkg) {
        int value = pkg.getDurationValue() == null ? 1 : pkg.getDurationValue();
        Integer type = pkg.getDurationType();
        if (type == null || type == 1) {
            return value;
        }
        if (type == 2) {
            return value * 30L;
        }
        return value * 365L;
    }
}
