package com.example.ht.user.controller;

import com.example.ht.common.Result;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.user.entity.UserOnlineStatus;
import com.example.ht.user.service.UserOnlineStatusService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@Slf4j
@RequestMapping("/user/online-status")
@RequiredArgsConstructor
@Tag(name = "用户在线状态管理")
public class UserOnlineStatusController {

    private final UserOnlineStatusService userOnlineStatusService;

    @GetMapping("/check/{userId}")
    @Operation(summary = "检查用户是否在线")
    public Result<Boolean> checkUserOnline(@PathVariable Long userId) {
        // 步骤1: 参数验证
        if (userId == null || userId <= 0) {
            return Result.error(400, "用户ID参数错误");
        }

        // 步骤2: 检查在线状态
        boolean isOnline = userOnlineStatusService.isUserOnline(userId);
        return Result.success(isOnline);
    }

    @GetMapping("/sessions/{userId}")
    @Operation(summary = "获取用户会话列表")
    public Result<List<UserOnlineStatus>> getUserSessions(@PathVariable Long userId) {
        // 步骤1: 参数验证
        if (userId == null || userId <= 0) {
            return Result.error(400, "用户ID参数错误");
        }

        // 步骤2: 获取会话列表
        List<UserOnlineStatus> sessions = userOnlineStatusService.getUserSessions(userId);
        return Result.success(sessions);
    }

    @GetMapping("/my-sessions")
    @Operation(summary = "获取当前用户会话列表")
    public Result<List<UserOnlineStatus>> getMySessions() {
        // 步骤1: 获取当前用户ID
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        // 步骤2: 获取会话列表
        List<UserOnlineStatus> sessions = userOnlineStatusService.getUserSessions(userId);
        return Result.success(sessions);
    }

    @DeleteMapping("/cleanup")
    @Operation(summary = "清理当前用户旧会话")
    public Result<Boolean> cleanupMySessions(@RequestParam(required = false) String keepSessionId) {
        // 步骤1: 获取当前用户ID
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        // 步骤2: 清理旧会话
        userOnlineStatusService.cleanupOldSessions(userId, keepSessionId);
        return Result.success(true);
    }

    @GetMapping("/online-count")
    @Operation(summary = "获取在线用户总数")
    public Result<Integer> getOnlineUsersCount() {
        // 获取在线用户总数
        int count = userOnlineStatusService.getOnlineUsersCount();
        return Result.success(count);
    }

    @PostMapping("/force-offline/{userId}")
    @Operation(summary = "强制用户下线（管理员）")
    public Result<Boolean> forceUserOffline(@PathVariable Long userId) {
        // 步骤1: 权限验证（这里简化处理，实际应该检查管理员权限）
        Long currentUserId = SecurityUserUtil.currentUserIdOrNull();
        if (currentUserId == null) {
            return Result.error(401, "未登录");
        }

        // 步骤2: 强制用户下线
        userOnlineStatusService.updateUserStatusToOffline(userId, null);
        return Result.success(true);
    }

    /**
     * 获取各客户端类型的在线用户统计 - 步骤:
     * 1. 验证管理员权限（可选）
     * 2. 调用服务获取统计数据
     * 3. 返回格式化结果
     */
    @GetMapping("/client-type")
    @Operation(summary = "获取各客户端在线用户统计")
    public Result<Map<String, Integer>> getOnlineUsersByClientType() {
        try {
            // 步骤1: 权限验证（这里简化，实际应该检查管理员权限）
            Long currentUserId = SecurityUserUtil.currentUserIdOrNull();
            if (currentUserId == null) {
                return Result.error(401, "未登录");
            }

            // 步骤2: 获取统计数据
            Map<String, Integer> stats = userOnlineStatusService.getOnlineUsersCountByClientType();

            // 步骤3: 确保所有客户端类型都有默认值
            Map<String, Integer> result = new HashMap<>();
            result.put("miniapp", stats.getOrDefault("miniapp", 0));
            result.put("web", stats.getOrDefault("web", 0));
            result.put("ios", stats.getOrDefault("ios", 0));
            result.put("android", stats.getOrDefault("android", 0));
            result.put("unknown", stats.getOrDefault("unknown", 0));
            result.put("total", stats.values().stream().mapToInt(Integer::intValue).sum());

            return Result.success(result);

        } catch (Exception e) {
            log.error("获取在线用户统计失败: {}", e.getMessage(), e);
            return Result.error(500, "获取统计信息失败");
        }
    }

    /**
     * 获取指定用户的客户端会话列表 - 步骤:
     * 1. 验证参数有效性
     * 2. 获取用户会话数据
     * 3. 返回结果
     */
    @GetMapping("/{userId}/sessions/{clientType}")
    @Operation(summary = "获取用户指定客户端的会话列表")
    public Result<List<UserOnlineStatus>> getUserSessionsByClientType(
            @PathVariable Long userId,
            @PathVariable String clientType) {

        // 步骤1: 参数验证
        if (userId == null || userId <= 0) {
            return Result.error(400, "用户ID参数错误");
        }
        if (clientType == null || clientType.trim().isEmpty()) {
            return Result.error(400, "客户端类型参数错误");
        }

        // 步骤2: 权限验证（只能查看自己或管理员权限）
        Long currentUserId = SecurityUserUtil.currentUserIdOrNull();
        if (currentUserId == null) {
            return Result.error(401, "未登录");
        }
        if (!currentUserId.equals(userId)) {
            // 这里应该检查管理员权限，简化处理
            return Result.error(403, "无权限查看其他用户信息");
        }

        try {
            // 步骤3: 获取会话列表
            List<UserOnlineStatus> sessions = userOnlineStatusService
                    .getUserSessionsByClientType(userId, clientType);

            return Result.success(sessions);

        } catch (Exception e) {
            log.error("获取用户会话列表失败: userId={}, clientType={}", userId, clientType, e);
            return Result.error(500, "获取会话列表失败");
        }
    }

    /**
     * 获取总体在线统计信息 - 步骤:
     * 1. 获取各维度统计数据
     * 2. 组合成完整统计信息
     * 3. 返回结果
     */
    @GetMapping("/overview")
    @Operation(summary = "获取在线统计总览")
    public Result<Map<String, Object>> getOnlineOverview() {
        try {
            // 步骤1: 权限验证
            Long currentUserId = SecurityUserUtil.currentUserIdOrNull();
            if (currentUserId == null) {
                return Result.error(401, "未登录");
            }

            // 步骤2: 获取各维度数据
            int totalOnlineUsers = userOnlineStatusService.getOnlineUsersCount();
            Map<String, Integer> clientStats = userOnlineStatusService.getOnlineUsersCountByClientType();
            int totalSessions = userOnlineStatusService.getOnlineSessionCount(currentUserId);

            // 步骤3: 构建返回结果
            Map<String, Integer> clientTypeMap = new HashMap<>();
            clientTypeMap.put("miniapp", clientStats.getOrDefault("miniapp", 0));
            clientTypeMap.put("web", clientStats.getOrDefault("web", 0));
            clientTypeMap.put("ios", clientStats.getOrDefault("ios", 0));
            clientTypeMap.put("android", clientStats.getOrDefault("android", 0));
            clientTypeMap.put("unknown", clientStats.getOrDefault("unknown", 0));

            Map<String, Object> result = new HashMap<>();
            result.put("totalOnlineUsers", totalOnlineUsers);
            result.put("totalSessions", totalSessions);
            result.put("byClientType", clientTypeMap);
            result.put("timestamp", System.currentTimeMillis());

            return Result.success(result);

        } catch (Exception e) {
            log.error("获取在线统计总览失败: {}", e.getMessage(), e);
            return Result.error(500, "获取统计总览失败");
        }
    }

    /**
     * 获取当前用户的客户端统计 - 步骤:
     * 1. 获取当前用户ID
     * 2. 统计各客户端的会话数量
     * 3. 返回结果
     */
    @GetMapping("/my-client-stats")
    @Operation(summary = "获取当前用户的客户端统计")
    public Result<Map<String, Object>> getMyClientStats() {
        try {
            // 步骤1: 获取当前用户
            Long userId = SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(401, "未登录");
            }

            // 步骤2: 统计各客户端的会话
            Map<String, Long> clientSessionCounts = Arrays.asList("miniapp", "web", "ios", "android", "unknown")
                    .stream()
                    .collect(Collectors.toMap(
                            clientType -> clientType,
                            clientType -> (long) userOnlineStatusService
                                    .getUserSessionsByClientType(userId, clientType)
                                    .stream()
                                    .filter(session -> session.getOnlineStatus() == 1)
                                    .count()
                    ));

            // 步骤3: 构建结果
            Map<String, Object> result = new HashMap<>();
            result.put("userId", userId);
            result.put("clientSessionCounts", clientSessionCounts);
            result.put("totalActiveSessions", clientSessionCounts.values().stream().mapToLong(Long::longValue).sum());
            result.put("timestamp", System.currentTimeMillis());

            return Result.success(result);

        } catch (Exception e) {
            log.error("获取用户客户端统计失败: {}", e.getMessage(), e);
            return Result.error(500, "获取客户端统计失败");
        }
    }
}