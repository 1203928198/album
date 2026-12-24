package com.example.ht.websocket;

import com.example.ht.entity.FollowEvent;
import com.example.ht.service.MessageInfoService;
import com.example.ht.user.service.UserOnlineStatusService;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import static com.example.ht.entity.MessageInfo.MessageType.SYSTEM_NOTICE;
/**
 * 通知服务 - WebSocket消息处理
 * 功能：
 * - 处理关注事件通知
 * - 处理在线状态通知
 * - 发送系统消息
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final WebSocketService webSocketService;
    private final UserOnlineStatusService userOnlineStatusService;
    private final MessageInfoService messageInfoService;

    /**
     * 处理关注事件通知
     * 步骤:
     * 1. 确定通知类型（关注/取消关注）
     * 2. 构建通知消息
     * 3. 发送给目标用户
     * 4. 发送系统消息
     */
    public void handleFollowEvent(FollowEvent event) {
        try {
            String destination = "/queue/follows";
            String action = event.getAction();

            if ("follow".equals(action) || "unfollow".equals(action)) {
                // 发送实时通知
                FollowNotification notification = new FollowNotification(
                        event.getFollowerId(),
                        action,
                        System.currentTimeMillis()
                );
                webSocketService.sendToUser(event.getFollowingId(), destination, notification);

                // 构建系统消息
                sendFollowSystemMessage(event);

                log.info("关注事件处理成功: {} -> {}, action={}",
                        event.getFollowerId(), event.getFollowingId(), action);
            }
        } catch (Exception e) {
            log.error("处理关注事件失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 发送关注相关的系统消息
     */
    private void sendFollowSystemMessage(FollowEvent event) {
        String messageTitle;
        String messageContent;

        if ("follow".equals(event.getAction())) {
            messageTitle = "新粉丝关注";
            messageContent = String.format("用户 %s 关注了你，快去看看吧！", event.getFollowerId());
        } else {
            messageTitle = "粉丝取消关注";
            messageContent = String.format("用户 %s 取消了对你的关注", event.getFollowerId());
        }

        messageInfoService.sendSystemMessage(
                event.getFollowingId(),
                messageTitle,
                messageContent,
                SYSTEM_NOTICE.getCode()
        );
    }

    /**
     * 处理在线状态通知（带数据库更新）
     * 步骤:
     * 1. 更新数据库状态
     * 2. 构建状态事件消息
     * 3. 广播给所有订阅者
     *
     * 注意：这个方法用于直接调用，会更新数据库状态
     */
    public void handleOnlineStatusWithUpdate(Long userId, boolean online) {
        try {
            // 更新数据库状态
            Integer status = online ? 1 : 0;
            userOnlineStatusService.updateUserStatus(userId, status);

            // 发送实时通知
            sendOnlineStatusNotification(userId, online, status);

        } catch (Exception e) {
            log.error("处理在线状态更新失败: userId={}, online={}", userId, online, e);
            throw e;
        }
    }

    /**
     * 处理在线状态通知（不带数据库更新）
     * 步骤:
     * 1. 构建状态事件消息
     * 2. 广播给所有订阅者
     *
     * 注意：这个方法用于RabbitMQ消费者，数据库状态已经更新过了
     */
    public void handleOnlineStatusNotification(Long userId, boolean online, Integer onlineStatus) {
        try {
            // 直接发送通知，不更新数据库
            sendOnlineStatusNotification(userId, online, onlineStatus);

        } catch (Exception e) {
            log.error("处理在线状态通知失败: userId={}, online={}", userId, online, e);
            throw e;
        }
    }

    /**
     * 发送在线状态通知
     *
     * <p>消息体必须包含前端约定的 {@code type: 'ONLINE'|'OFFLINE'} 与 {@code userId}
     * 两个键（前端 handleUserStatusMessage → handleUserStatusChange 依赖），
     * 否则好友栏在线点无法刷新。</p>
     */
    private void sendOnlineStatusNotification(Long userId, boolean online, Integer onlineStatus) {
        UserOnlineEvent event = new UserOnlineEvent(
                userId,
                online,
                onlineStatus,
                LocalDateTime.now(),
                userOnlineStatusService.getOnlineUsersCount(),
                online ? "ONLINE" : "OFFLINE"
        );

        webSocketService.broadcast("/topic/user-status", event);
        log.info("用户状态变更通知: userId={}, status={}, onlineStatus={}",
                userId, online ? "ONLINE" : "OFFLINE", onlineStatus);
    }

    // 消息体定义

    /**
     * 关注通知消息体
     */
    @Data
    @AllArgsConstructor
    public static class FollowNotification {
        private Long userId;
        private String action;
        private long timestamp;
    }

    /**
     * 用户在线事件消息体
     *
     * <p>{@code type} 为前端约定键：'ONLINE' | 'OFFLINE'；{@code userId} 保留数字类型，
     * 前端已兼容数字/字符串 id。其余字段向后兼容保留。</p>
     */
    @Data
    @AllArgsConstructor
    public static class UserOnlineEvent {
        private Long userId;
        private boolean online;
        private Integer onlineStatus;
        private LocalDateTime lastActiveTime;
        private long onlineCount;
        private String type;
    }
}