package com.example.ht.consumer;

import com.example.ht.config.RabbitMQConfig;
import com.example.ht.entity.FollowEvent;
import com.example.ht.entity.UserOnlineStatusEvent;
import com.example.ht.user.service.UserOnlineStatusService;
import com.example.ht.websocket.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * RabbitMQ消息消费者
 * 处理步骤:
 * 1. 监听关注队列，处理关注/取消关注事件
 * 2. 监听在线状态队列，处理用户在线状态变化
 * 3. 事件去重和验证，避免重复处理
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EventConsumer {

    private final NotificationService notificationService;
    private final UserOnlineStatusService userOnlineStatusService;

    /**
     * 处理关注事件 - 步骤:
     * 1. 接收关注事件消息
     * 2. 调用通知服务发送WebSocket通知
     * 3. 异常处理和日志记录
     */
    @RabbitListener(queues = RabbitMQConfig.FOLLOW_QUEUE)
    public void handleFollowEvent(FollowEvent event) {
        log.info("Received follow event: {}", event);

        try {
            notificationService.handleFollowEvent(event);
        } catch (Exception e) {
            log.error("Failed to process follow event: {}", e.getMessage(), e);
        }
    }

    /**
     * 处理在线状态事件 - 步骤:
     * 1. 接收在线状态事件
     * 2. 验证事件有效性
     * 3. 检查是否需要处理（去重逻辑）
     * 4. 发送WebSocket通知（不重复更新数据库）
     */
    @RabbitListener(queues = RabbitMQConfig.ONLINE_QUEUE)
    public void handleOnlineStatusEvent(UserOnlineStatusEvent event) {
        log.debug("Received online status event 在线状态事件: {}", event);

        try {
            if (event.getUserId() == null) {
                log.warn("Invalid online status event: userId is null");
                return;
            }

            if (shouldProcessEvent(event)) {
                // 直接发送状态变化通知，不再重复更新数据库
                // 数据库状态已经在发布事件前更新过了
                notificationService.handleOnlineStatusNotification(
                        event.getUserId(),
                        event.getOnlineStatus() == 1,
                        event.getOnlineStatus()
                );
            }

        } catch (Exception e) {
            log.error("Failed to process online status event: {}", e.getMessage(), e);
        }
    }

    /**
     * 事件去重逻辑 - 避免重复处理相同事件
     */
    private boolean shouldProcessEvent(UserOnlineStatusEvent event) {
        // 跳过过期事件（5分钟前的）
        if (event.getLastActiveTime() != null &&
                event.getLastActiveTime().isBefore(LocalDateTime.now().minusMinutes(5))) {
            log.debug("Skip expired event: {}", event);
            return false;
        }

        return true;
    }
}