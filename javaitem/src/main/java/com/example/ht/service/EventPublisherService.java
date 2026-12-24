package com.example.ht.service;

import com.example.ht.config.RabbitMQConfig;
import com.example.ht.entity.FollowEvent;
import com.example.ht.entity.UserOnlineStatusEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 事件发布服务 - 统一的事件发布入口
 * 发布步骤:
 * 1. 构建事件对象
 * 2. 设置事件时间戳
 * 3. 发送到对应的RabbitMQ交换器
 * 4. 记录发布日志
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class EventPublisherService {

    private final RabbitTemplate rabbitTemplate;

    /**
     * 发布关注事件 - 步骤:
     * 1. 构建关注事件对象
     * 2. 发送到关注交换器
     * 3. 记录发布日志
     */
    public void publishFollowEvent(Long followerId, Long followingId, String action, String remark) {
        FollowEvent event = new FollowEvent();
        event.setFollowerId(followerId);
        event.setFollowingId(followingId);
        event.setAction(action);
        event.setEventTime(LocalDateTime.now());
        event.setRemark(remark);

        rabbitTemplate.convertAndSend(
                RabbitMQConfig.FOLLOW_EXCHANGE,
                RabbitMQConfig.FOLLOW_ROUTING_KEY,
                event
        );

        log.debug("Published follow event: {} {} {}", followerId, action, followingId);
    }

    /**
     * 发布在线状态事件 - 步骤:
     * 1. 构建在线状态事件对象
     * 2. 发送到在线状态交换器
     * 3. 记录发布日志
     */
    public void publishOnlineStatusEvent(Long userId, boolean online, Integer onlineStatus, String sessionKey) {
        UserOnlineStatusEvent event = new UserOnlineStatusEvent();
        event.setUserId(userId);
        event.setOnline(online);
        event.setOnlineStatus(onlineStatus);
        event.setLastActiveTime(LocalDateTime.now());
        event.setSessionKey(sessionKey);

        rabbitTemplate.convertAndSend(
                RabbitMQConfig.ONLINE_EXCHANGE,
                RabbitMQConfig.ONLINE_ROUTING_KEY,
                event
        );

        log.debug("Published online status event: user {} is {}", userId, online ? "online" : "offline");
    }
}