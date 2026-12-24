package com.example.ht.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.service.EventPublisherService;
import com.example.ht.user.entity.UserOnlineStatus;
import com.example.ht.user.mapper.UserOnlineStatusMapper;
import com.example.ht.user.service.UserOnlineStatusService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DeadlockLoserDataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.TimeUnit;

/**
 * 用户在线状态服务实现
 * 核心逻辑：
 * 1. 用户连接时创建会话记录，状态为在线
 * 2. 用户断开时更新会话状态为离线
 * 3. 心跳机制定期更新最后活跃时间
 * 4. 定时任务清理过期会话
 * 5. 用户在线状态 = 存在至少一个在线的有效会话
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserOnlineStatusServiceImpl extends ServiceImpl<UserOnlineStatusMapper, UserOnlineStatus>
        implements UserOnlineStatusService {

    private final UserOnlineStatusMapper userOnlineStatusMapper;
    private final EventPublisherService eventPublisherService;
    private final RedissonClient redissonClient;
    private final PlatformTransactionManager transactionManager;

    // 本地缓存，用于快速查询用户在线状态（可选）
    private final Map<Long, Boolean> onlineStatusCache = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, LocalDateTime> heartbeatWriteCache = new ConcurrentHashMap<>();

    // 会话超时时间（秒）
    @Value("${websocket.session.timeout:70}")
    private int sessionTimeoutSeconds;

    @Value("${websocket.heartbeat.db-write-interval-seconds:15}")
    private int heartbeatDbWriteIntervalSeconds;

    // 添加这个常量用于清理任务（分钟）
    private static final int CLEANUP_INTERVAL_MINUTES = 5;

    /** 兼容旧调用方的连接入口，内部统一使用原子会话替换。 */
    @Override
    public boolean userConnected(Long userId, String sessionId, String clientType) {
        // 兼容旧调用方：连接和清理必须走同一条原子链路。
        return replaceUserSession(userId, sessionId, clientType);
    }

    @Override
    public boolean replaceUserSession(Long userId, String sessionId, String clientType) {
        if (userId == null || sessionId == null) {
            log.warn("用户连接参数错误: userId={}, sessionId={}", userId, sessionId);
            return false;
        }
        final String resolvedClientType = clientType == null ? "unknown" : clientType;
        Boolean wasOffline = executeWithUserLock(userId, "替换用户会话", new TransactionCallback<Boolean>() {
            @Override
            public Boolean doInTransaction(org.springframework.transaction.TransactionStatus status) {
                boolean wasOnline = isUserReallyOnline(userId);
                UserOnlineStatus current = userOnlineStatusMapper.selectByUserIdAndSession(userId, sessionId);
                if (current == null) {
                    UserOnlineStatus newSession = new UserOnlineStatus();
                    newSession.setUserId(userId);
                    newSession.setSessionKey(sessionId);
                    newSession.setOnlineStatus(1);
                    newSession.setLastActiveTime(LocalDateTime.now());
                    newSession.setClientType(resolvedClientType);
                    newSession.setClientInfo("WebSocket-" + resolvedClientType);
                    userOnlineStatusMapper.insert(newSession);
                } else {
                    current.setOnlineStatus(1);
                    current.setLastActiveTime(LocalDateTime.now());
                    current.setClientType(resolvedClientType);
                    current.setClientInfo("WebSocket-" + resolvedClientType);
                    userOnlineStatusMapper.updateById(current);
                }

                QueryWrapper<UserOnlineStatus> oldSessions = new QueryWrapper<>();
                oldSessions.eq("user_id", userId).ne("session_key", sessionId);
                userOnlineStatusMapper.delete(oldSessions);
                return !wasOnline;
            }
        });
        if (wasOffline == null) {
            return false;
        }
        if (Boolean.TRUE.equals(wasOffline)) {
            try {
                eventPublisherService.publishOnlineStatusEvent(userId, true, 1, "user_connected");
            } catch (Exception e) {
                log.warn("发布用户上线事件失败: userId={}", userId, e);
            }
        }
        log.debug("用户会话替换完成: userId={}, sessionId={}, client={}", userId, sessionId, resolvedClientType);
        return true;
    }

    /**
     * 用户断开连接处理
     * 步骤：
     * 1. 参数验证
     * 2. 查找会话记录
     * 3. 更新为离线状态
     * 4. 检查用户是否真的离线，发布事件
     */
    @Override
    @Transactional
    public boolean userDisconnected(Long userId, String sessionId) {
        // 1. 参数验证
        if (userId == null || sessionId == null) {
            log.warn("用户断开连接参数错误: userId={}, sessionId={}", userId, sessionId);
            return false;
        }

        try {
            // 2. 查找会话记录
            UserOnlineStatus session = userOnlineStatusMapper.selectByUserIdAndSession(userId, sessionId);
            if (session == null) {
                log.warn("未找到会话记录: userId={}, sessionId={}", userId, sessionId);
                return false;
            }

            // 3. 更新为离线状态
            session.setOnlineStatus(0);
            session.setLastActiveTime(LocalDateTime.now());
            userOnlineStatusMapper.updateById(session);

            // 4. 检查用户是否真的离线
            checkAndPublishOfflineEvent(userId);

            log.debug("用户会话断开: userId={}, sessionId={}", userId, sessionId);
            return true;
        } catch (Exception e) {
            log.error("用户断开连接处理失败: userId={}, sessionId={}", userId, sessionId, e);
            return false;
        }
    }

    /**
     * 用户心跳更新
     * 步骤：
     * 1. 参数验证
     * 2. 更新最后活跃时间
     * 3. 维持在线状态
     */
    @Override
    @Transactional
    public boolean userHeartbeat(Long userId, String sessionId) {
        // 1. 参数验证
        if (userId == null || sessionId == null) {
            log.warn("心跳更新参数错误: userId={}, sessionId={}", userId, sessionId);
            return false;
        }

        try {
            if (!shouldWriteHeartbeat(sessionId)) {
                log.trace("跳过心跳写库: userId={}, sessionId={}", userId, sessionId);
                return true;
            }

            // 2. 查找会话记录
            UserOnlineStatus session = userOnlineStatusMapper.selectByUserIdAndSession(userId, sessionId);
            if (session == null) {
                log.warn("心跳更新失败，未找到会话: userId={}, sessionId={}", userId, sessionId);
                return false;
            }

            // 3. 更新最后活跃时间
            session.setLastActiveTime(LocalDateTime.now());
            // 确保状态是在线
            if (session.getOnlineStatus() != 1) {
                session.setOnlineStatus(1);
            }

            userOnlineStatusMapper.updateById(session);

            log.debug("心跳更新成功: userId={}, sessionId={}", userId, sessionId);
            return true;
        } catch (Exception e) {
            log.error("心跳更新失败: userId={}, sessionId={}", userId, sessionId, e);
            return false;
        }
    }

    // 使用秒而不是分钟
    private LocalDateTime getValidTime() {
        return LocalDateTime.now().minusSeconds(sessionTimeoutSeconds);
    }


    /**
     * 检查用户是否在线
     * 规则：用户至少有一个在线的有效会话（最后活跃时间在超时时间内）
     */
    @Override
    public boolean isUserOnline(Long userId) {
        if (userId == null) {
            return false;
        }

        try {
            // 计算有效时间点
            LocalDateTime validTime = getValidTime();  // 使用统一的方法

            QueryWrapper<UserOnlineStatus> wrapper = new QueryWrapper<>();
            wrapper.eq("user_id", userId)
                    .eq("online_status", 1)
                    .ge("last_active_time", validTime);

            return count(wrapper) > 0;
        } catch (Exception e) {
            log.error("检查用户在线状态失败: userId={}", userId, e);
            return false;
        }
    }

    /**
     * 获取用户的所有会话信息
     */
    @Override
    public List<UserOnlineStatus> getUserSessions(Long userId) {
        if (userId == null) {
            return Collections.emptyList();
        }

        QueryWrapper<UserOnlineStatus> wrapper = new QueryWrapper<>();
        wrapper.eq("user_id", userId)
                .orderByDesc("last_active_time");

        return list(wrapper);
    }

    /**
     * 获取在线用户总数
     * 去重统计：统计有多少个不同的用户有在线的有效会话
     */
    @Override
    public int getOnlineUsersCount() {
        try {
            // 计算有效时间点
            LocalDateTime validTime = getValidTime();  // 使用统一的方法

            return userOnlineStatusMapper.selectDistinctOnlineUsersCount(validTime);
        } catch (Exception e) {
            log.error("获取在线用户总数失败", e);
            return 0;
        }
    }

    /**
     * 获取在线会话总数
     */
    @Override
    public int getOnlineSessionCount(Long userId) {
        try {
            // 计算有效时间点
            LocalDateTime validTime = getValidTime();  // 使用统一的方法

            QueryWrapper<UserOnlineStatus> wrapper = new QueryWrapper<>();
            wrapper.eq("online_status", 1)
                    .ge("last_active_time", validTime);

            if (userId != null) {
                wrapper.eq("user_id", userId);
            }

            return (int) count(wrapper);
        } catch (Exception e) {
            log.error("获取在线会话总数失败", e);
            return 0;
        }
    }

    /**
     * 清理用户的旧会话（保留当前会话）
     * 用于用户重新连接时清理旧的无效会话
     */
    @Override
    public void cleanupOldSessions(Long userId, String currentSessionId) {
        if (userId == null) {
            return;
        }
        Integer deletedCount = executeWithUserLock(userId, "清理用户旧会话", new TransactionCallback<Integer>() {
            @Override
            public Integer doInTransaction(org.springframework.transaction.TransactionStatus status) {
                QueryWrapper<UserOnlineStatus> wrapper = new QueryWrapper<>();
                wrapper.eq("user_id", userId);
                if (currentSessionId != null) {
                    wrapper.ne("session_key", currentSessionId);
                }
                return userOnlineStatusMapper.delete(wrapper);
            }
        });
        if (deletedCount != null && deletedCount > 0) {
            log.info("清理用户旧会话: userId={}, 清理数量={}", userId, deletedCount);
            // 事务提交后再判断，避免在删除事务中发布错误的离线事件。
            checkAndPublishOfflineEvent(userId);
        }
    }

    /** 按用户串行化会话变更，并对 MySQL 1213/40001 做有限重试。 */
    private <T> T executeWithUserLock(Long userId, String operation, TransactionCallback<T> callback) {
        RLock lock = redissonClient.getLock("lock:user-online-status:" + userId);
        boolean locked = false;
        try {
            locked = lock.tryLock(5, 60, TimeUnit.SECONDS);
            if (!locked) {
                log.warn("获取用户会话锁超时: userId={}, operation={}", userId, operation);
                return null;
            }
            for (int attempt = 0; attempt < 3; attempt++) {
                try {
                    TransactionTemplate template = new TransactionTemplate(transactionManager);
                    template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
                    return template.execute(callback);
                } catch (RuntimeException e) {
                    if (!isDeadlock(e) || attempt == 2) {
                        log.error("{}失败: userId={}, attempt={}", operation, userId, attempt + 1, e);
                        return null;
                    }
                    long backoffMs = 30L * (attempt + 1);
                    log.warn("{}遇到数据库死锁，准备重试: userId={}, attempt={}, backoffMs={}",
                            operation, userId, attempt + 1, backoffMs);
                    try {
                        Thread.sleep(backoffMs);
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        return null;
                    }
                }
            }
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("获取用户会话锁被中断: userId={}, operation={}", userId, operation);
            return null;
        } catch (Exception e) {
            log.error("用户会话锁/事务执行失败: userId={}, operation={}", userId, operation, e);
            return null;
        } finally {
            if (locked && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    private boolean isDeadlock(Throwable error) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof DeadlockLoserDataAccessException) {
                return true;
            }
            String message = current.getMessage();
            if (message != null && (message.toLowerCase(Locale.ROOT).contains("deadlock")
                    || message.contains("try restarting transaction")
                    || message.contains("SQLState: 40001"))) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    /**
     * 定时清理过期会话
     * 每5分钟执行一次，清理超过超时时间的会话
     */
    @Override
    @Scheduled(fixedRate = CLEANUP_INTERVAL_MINUTES * 60 * 1000) // 5分钟
    @Transactional
    public void cleanupExpiredSessions() {
        try {
            // 计算过期时间点：当前时间减去会话超时时间
            LocalDateTime expireTime = LocalDateTime.now().minusSeconds(sessionTimeoutSeconds);

            QueryWrapper<UserOnlineStatus> wrapper = new QueryWrapper<>();
            wrapper.lt("last_active_time", expireTime) // 最后活跃时间 < 过期时间点（超过70秒未活跃）
                    .or()
                    .eq("online_status", 0); // 或者状态已经是离线

            List<UserOnlineStatus> expiredSessions = list(wrapper);

            int cleanedCount = 0;
            Set<Long> affectedUsers = new HashSet<>();

            // 清理过期会话
            for (UserOnlineStatus session : expiredSessions) {
                if (removeById(session.getId())) {
                    cleanedCount++;
                    affectedUsers.add(session.getUserId());
                }
            }

            // 检查受影响用户是否真的离线
            for (Long userId : affectedUsers) {
                checkAndPublishOfflineEvent(userId);
            }

            if (cleanedCount > 0) {
                log.info("清理过期会话完成: 数量={}, 影响用户={}", cleanedCount, affectedUsers.size());
            }
        } catch (Exception e) {
            log.error("清理过期会话失败", e);
        }
    }

    /**
     * 批量获取用户在线状态
     */
    @Override
    public Map<Long, Boolean> getBatchOnlineStatus(List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyMap();
        }

        try {
            // 计算有效时间点
            LocalDateTime validTime = getValidTime();  // 使用统一的方法

            // 批量查询在线用户
            List<Long> onlineUserIds = userOnlineStatusMapper.selectOnlineUserIds(userIds, validTime);

            // 构建状态映射
            Map<Long, Boolean> statusMap = new HashMap<>();
            for (Long userId : userIds) {
                statusMap.put(userId, onlineUserIds.contains(userId));
            }

            return statusMap;
        } catch (Exception e) {
            log.error("批量获取用户在线状态失败", e);
            return fallbackBatchOnlineStatus(userIds);
        }
    }

    /**
     * 获取指定客户端的在线会话
     */
    @Override
    public List<UserOnlineStatus> getUserSessionsByClientType(Long userId, String clientType) {
        if (userId == null || clientType == null) {
            return Collections.emptyList();
        }

        QueryWrapper<UserOnlineStatus> wrapper = new QueryWrapper<>();
        wrapper.eq("user_id", userId)
                .eq("client_type", clientType)
                .orderByDesc("last_active_time");

        return list(wrapper);
    }

    /**
     * 获取各客户端类型的在线用户统计
     */
    @Override
    public Map<String, Integer> getOnlineUsersCountByClientType() {
        try {
            // 计算有效时间点
            LocalDateTime validTime = getValidTime();  // 使用统一的方法

            return userOnlineStatusMapper.selectOnlineUsersCountByClientType(validTime);
        } catch (Exception e) {
            log.error("获取客户端类型统计失败", e);
            return Collections.emptyMap();
        }
    }

    /**
     * 更新用户状态（在线/离线）
     */
    @Override
    @Transactional
    public boolean updateUserStatus(Long userId, Integer status) {
        if (userId == null || status == null) {
            return false;
        }

        try {
            QueryWrapper<UserOnlineStatus> wrapper = new QueryWrapper<>();
            wrapper.eq("user_id", userId);

            List<UserOnlineStatus> sessions = list(wrapper);
            if (sessions.isEmpty()) {
                return false;
            }

            for (UserOnlineStatus session : sessions) {
                session.setOnlineStatus(status);
                session.setLastActiveTime(LocalDateTime.now());
                updateById(session);
            }

            // 发布状态变更事件
            if (status == 1) {
                eventPublisherService.publishOnlineStatusEvent(userId, true, 1, "user_status_updated");
            } else {
                eventPublisherService.publishOnlineStatusEvent(userId, false, 0, "user_status_updated");
            }

            return true;
        } catch (Exception e) {
            log.error("更新用户状态失败: userId={}, status={}", userId, status, e);
            return false;
        }
    }

    /**
     * 强制用户下线（清除所有会话）
     */
    @Override
    @Transactional
    public boolean updateUserStatusToOffline(Long userId, String excludeSessionId) {
        if (userId == null) {
            return false;
        }

        try {
            QueryWrapper<UserOnlineStatus> wrapper = new QueryWrapper<>();
            wrapper.eq("user_id", userId);

            if (excludeSessionId != null) {
                wrapper.ne("session_key", excludeSessionId);
            }

            List<UserOnlineStatus> sessions = list(wrapper);
            if (sessions.isEmpty()) {
                return false;
            }

            for (UserOnlineStatus session : sessions) {
                session.setOnlineStatus(0);
                session.setLastActiveTime(LocalDateTime.now());
                updateById(session);
            }

            // 发布离线事件
            eventPublisherService.publishOnlineStatusEvent(userId, false, 0, "user_forced_offline");

            log.info("强制用户下线: userId={}", userId);
            return true;
        } catch (Exception e) {
            log.error("强制用户下线失败: userId={}", userId, e);
            return false;
        }
    }

    // ============ 私有方法 ============

    /**
     * 检查用户是否真的在线
     */
    private boolean isUserReallyOnline(Long userId) {
        LocalDateTime validTime = getValidTime();  // 使用统一的方法

        QueryWrapper<UserOnlineStatus> wrapper = new QueryWrapper<>();
        wrapper.eq("user_id", userId)
                .eq("online_status", 1)
                .ge("last_active_time", validTime);

        return count(wrapper) > 0;
    }

    /**
     * 检查用户是否真的离线，如果是则发布离线事件
     */
    private void checkAndPublishOfflineEvent(Long userId) {
        if (!isUserReallyOnline(userId)) {
            eventPublisherService.publishOnlineStatusEvent(userId, false, 0, "user_offline");
            log.debug("发布用户离线事件: userId={}", userId);
        }
    }

    private boolean shouldWriteHeartbeat(String sessionId) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime lastWrite = heartbeatWriteCache.get(sessionId);
        if (lastWrite != null && lastWrite.plusSeconds(Math.max(1, heartbeatDbWriteIntervalSeconds)).isAfter(now)) {
            return false;
        }
        heartbeatWriteCache.put(sessionId, now);
        return true;
    }

    /**
     * 降级方法：逐个查询用户在线状态
     */
    private Map<Long, Boolean> fallbackBatchOnlineStatus(List<Long> userIds) {
        Map<Long, Boolean> statusMap = new HashMap<>();
        for (Long userId : userIds) {
            try {
                statusMap.put(userId, isUserOnline(userId));
            } catch (Exception e) {
                log.warn("降级查询用户在线状态失败: userId={}", userId, e);
                statusMap.put(userId, false);
            }
        }
        return statusMap;
    }
}
