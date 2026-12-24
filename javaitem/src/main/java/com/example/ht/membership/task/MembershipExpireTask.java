package com.example.ht.membership.task;

import com.example.ht.membership.entity.UserMembership;
import com.example.ht.membership.mapper.UserMembershipMapper;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * VIP会员过期定时任务
 * 每小时执行一次，标记过期的会员记录并更新用户VIP状态
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MembershipExpireTask {

    private final UserMembershipMapper userMembershipMapper;
    private final UserMapper userMapper;

    @Scheduled(cron = "0 0 * * * ?")
    @Transactional(rollbackFor = Exception.class)
    public void processExpiredMemberships() {
        log.info("【会员过期检查】开始执行");

        // 1. 查询已过期但状态仍为生效中的会员记录
        List<UserMembership> expiredList = userMembershipMapper.selectExpiredActiveMemberships();

        if (expiredList.isEmpty()) {
            log.info("【会员过期检查】没有需要处理的过期记录");
            return;
        }

        log.info("【会员过期检查】发现{}条过期记录", expiredList.size());

        // 2. 批量标记 status=0
        List<Long> expiredIds = expiredList.stream()
                .map(UserMembership::getId)
                .collect(Collectors.toList());
        userMembershipMapper.batchMarkExpired(expiredIds);

        // 3. 收集受影响的 userId 集合
        Set<Long> affectedUserIds = expiredList.stream()
                .map(UserMembership::getUserId)
                .collect(Collectors.toSet());

        // 4. 对每个 userId，检查 sys_user.vip_expire_time 是否也已过期
        LocalDateTime now = LocalDateTime.now();
        int userCount = 0;
        for (Long userId : affectedUserIds) {
            try {
                User user = userMapper.selectById(userId);
                if (user == null) continue;

                // 只有当 vip_expire_time 也已过期时，才置 is_vip=0
                // （用户可能有多条 membership 记录，某条过期不代表 VIP 整体过期）
                if (user.getIsVip() != null && user.getIsVip() == 1
                        && (user.getVipExpireTime() == null || user.getVipExpireTime().isBefore(now))) {
                    user.setIsVip(0);
                    userMapper.updateById(user);
                    userCount++;
                    log.info("【会员过期检查】用户{}VIP已过期, 已置is_vip=0", userId);
                }
            } catch (Exception e) {
                log.error("【会员过期检查】更新用户{}VIP状态失败", userId, e);
            }
        }

        log.info("【会员过期检查】执行完毕, 处理{}条过期记录, 更新{}个用户VIP状态",
                expiredList.size(), userCount);
    }
}
