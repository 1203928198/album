package com.example.ht.membership.task;

import com.example.ht.membership.entity.UserAgent;
import com.example.ht.membership.mapper.UserAgentMapper;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 代理商过期定时任务
 * 每小时执行一次，标记过期的代理商记录并更新用户代理商状态
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AgentExpireTask {

    private final UserAgentMapper userAgentMapper;
    private final UserMapper userMapper;

    @Scheduled(cron = "0 0 * * * ?")
    @Transactional(rollbackFor = Exception.class)
    public void processExpiredAgents() {
        log.info("【代理商过期检查】开始执行");

        // 1. 查询已过期但状态仍为启用的代理商记录（expire_time=NULL表示永久，不处理）
        List<UserAgent> expiredList = userAgentMapper.selectExpiredActiveAgents();

        if (expiredList.isEmpty()) {
            log.info("【代理商过期检查】没有需要处理的过期记录");
            return;
        }

        log.info("【代理商过期检查】发现{}条过期记录", expiredList.size());

        // 2. 批量标记 status=0
        List<Long> expiredIds = expiredList.stream()
                .map(UserAgent::getId)
                .collect(Collectors.toList());
        userAgentMapper.batchMarkExpired(expiredIds);

        // 3. 更新每个用户的 sys_user.is_agent=0, agent_level=NULL
        int userCount = 0;
        for (UserAgent agent : expiredList) {
            Long userId = agent.getUserId();
            try {
                User user = userMapper.selectById(userId);
                if (user == null) continue;

                if (user.getIsAgent() != null && user.getIsAgent() == 1) {
                    user.setIsAgent(0);
                    user.setAgentLevel(null);
                    userMapper.updateById(user);
                    userCount++;
                    log.info("【代理商过期检查】用户{}代理商资格已过期(过期时间:{}), 已置is_agent=0",
                            userId, agent.getExpireTime());
                }
            } catch (Exception e) {
                log.error("【代理商过期检查】更新用户{}代理商状态失败", userId, e);
            }
        }

        log.info("【代理商过期检查】执行完毕, 处理{}条过期记录, 更新{}个用户代理商状态",
                expiredList.size(), userCount);
    }
}
