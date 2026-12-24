package com.example.ht.user.service;

import com.example.ht.user.entity.UserOnlineStatus;

import java.util.List;
import java.util.Map;

/**
 * 用户在线状态服务接口
 * 功能：管理用户在线状态和会话信息
 */
public interface UserOnlineStatusService {

    /**
     * 用户连接处理
     * @param userId 用户ID
     * @param sessionId 会话ID
     * @param clientType 客户端类型
     * @return 是否成功
     */
    boolean userConnected(Long userId, String sessionId, String clientType);

    /**
     * 原子替换用户会话：创建/更新当前会话，并清理同一用户的其他会话。
     * WebSocket 握手必须使用此方法，避免“先清理、后创建”与并发重连互相持锁。
     */
    boolean replaceUserSession(Long userId, String sessionId, String clientType);

    /**
     * 用户断开处理
     * @param userId 用户ID
     * @param sessionId 会话ID
     * @return 是否成功
     */
    boolean userDisconnected(Long userId, String sessionId);

    /**
     * 用户心跳更新
     * @param userId 用户ID
     * @param sessionId 会话ID
     * @return 是否成功
     */
    boolean userHeartbeat(Long userId, String sessionId);

    /**
     * 检查用户是否在线
     * @param userId 用户ID
     * @return 在线状态
     */
    boolean isUserOnline(Long userId);

    /**
     * 获取用户的所有会话信息
     * @param userId 用户ID
     * @return 会话列表
     */
    List<UserOnlineStatus> getUserSessions(Long userId);

    /**
     * 获取在线用户总数
     * @return 在线用户数量
     */
    int getOnlineUsersCount();

    /**
     * 获取在线会话总数
     * @param userId 用户ID（可选，为null时获取所有用户的会话数）
     * @return 在线会话数量
     */
    int getOnlineSessionCount(Long userId);

    /**
     * 清理用户的旧会话（保留当前会话）
     * @param userId 用户ID
     * @param currentSessionId 当前会话ID
     */
    void cleanupOldSessions(Long userId, String currentSessionId);

    /**
     * 定时清理过期会话
     */
    void cleanupExpiredSessions();

    /**
     * 批量获取用户在线状态
     * @param userIds 用户ID列表
     * @return 用户ID到在线状态的映射
     */
    Map<Long, Boolean> getBatchOnlineStatus(List<Long> userIds);

    /**
     * 获取指定客户端的在线会话
     * @param userId 用户ID
     * @param clientType 客户端类型
     * @return 会话列表
     */
    List<UserOnlineStatus> getUserSessionsByClientType(Long userId, String clientType);

    /**
     * 获取各客户端类型的在线用户统计
     * @return 客户端类型到用户数量的映射
     */
    Map<String, Integer> getOnlineUsersCountByClientType();

    /**
     * 更新用户状态（在线/离线）
     * @param userId 用户ID
     * @param status 状态（1=在线，0=离线）
     * @return 是否成功
     */
    boolean updateUserStatus(Long userId, Integer status);

    /**
     * 强制用户下线（清除所有会话）
     * @param userId 用户ID
     * @param excludeSessionId 要排除的会话ID（可选）
     * @return 是否成功
     */
    boolean updateUserStatusToOffline(Long userId, String excludeSessionId);
}
