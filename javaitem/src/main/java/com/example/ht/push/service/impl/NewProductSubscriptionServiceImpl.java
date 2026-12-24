package com.example.ht.push.service.impl;


import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.ht.push.entity.NewProductSubscription;
import com.example.ht.push.mapper.NewProductSubscriptionMapper;
import com.example.ht.push.service.NewProductSubscriptionService;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class NewProductSubscriptionServiceImpl implements NewProductSubscriptionService {

    private final NewProductSubscriptionMapper subscriptionMapper;
    private final UserMapper userMapper;

    @Override
    @Transactional
    public boolean subscribe(Long userId, Long shopUserId) {
        NewProductSubscription existing = getSubscription(userId, shopUserId);
        if (existing != null) {
            if (existing.getStatus() == 1) {
                return true; // 已订阅
            }
            existing.setStatus(1);
            existing.setUpdateTime(LocalDateTime.now());
            return subscriptionMapper.updateById(existing) > 0;
        }

        NewProductSubscription subscription = new NewProductSubscription();
        subscription.setUserId(userId);
        subscription.setShopUserId(shopUserId);
        subscription.setStatus(1);
        subscription.setRemainCount(0);
        subscription.setCreateTime(LocalDateTime.now());
        subscription.setUpdateTime(LocalDateTime.now());
        return subscriptionMapper.insert(subscription) > 0;
    }

    @Override
    @Transactional
    public boolean unsubscribe(Long userId, Long shopUserId) {
        NewProductSubscription existing = getSubscription(userId, shopUserId);
        if (existing == null || existing.getStatus() == 0) {
            return true;
        }
        existing.setStatus(0);
        existing.setRemainCount(0);
        existing.setUpdateTime(LocalDateTime.now());
        return subscriptionMapper.updateById(existing) > 0;
    }

    @Override
    public boolean isSubscribed(Long userId, Long shopUserId) {
        NewProductSubscription existing = getSubscription(userId, shopUserId);
        return existing != null && existing.getStatus() == 1;
    }

    @Override
    @Transactional
    public void addSubscribeCount(Long userId, Long shopUserId, int count) {
        NewProductSubscription existing = getSubscription(userId, shopUserId);
        if (existing != null) {
            existing.setRemainCount(existing.getRemainCount() + count);
            existing.setUpdateTime(LocalDateTime.now());
            subscriptionMapper.updateById(existing);
        } else {
            // 自动创建订阅记录
            NewProductSubscription subscription = new NewProductSubscription();
            subscription.setUserId(userId);
            subscription.setShopUserId(shopUserId);
            subscription.setStatus(1);
            subscription.setRemainCount(count);
            subscription.setCreateTime(LocalDateTime.now());
            subscription.setUpdateTime(LocalDateTime.now());
            subscriptionMapper.insert(subscription);
        }
    }

    @Override
    public List<Long> getActiveSubscriberIds(Long shopUserId) {
        LambdaQueryWrapper<NewProductSubscription> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewProductSubscription::getShopUserId, shopUserId)
                .eq(NewProductSubscription::getStatus, 1)
                .gt(NewProductSubscription::getRemainCount, 0)
                .select(NewProductSubscription::getUserId);
        return subscriptionMapper.selectList(wrapper)
                .stream()
                .map(NewProductSubscription::getUserId)
                .collect(Collectors.toList());
    }

    @Override
    public int getSubscriberCount(Long shopUserId) {
        LambdaQueryWrapper<NewProductSubscription> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewProductSubscription::getShopUserId, shopUserId)
                .eq(NewProductSubscription::getStatus, 1);
        return Math.toIntExact(subscriptionMapper.selectCount(wrapper));
    }

    @Override
    @Transactional
    public void consumeSubscribeCount(Long userId, Long shopUserId) {
        LambdaUpdateWrapper<NewProductSubscription> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(NewProductSubscription::getUserId, userId)
                .eq(NewProductSubscription::getShopUserId, shopUserId)
                .gt(NewProductSubscription::getRemainCount, 0)
                .setSql("remain_count = remain_count - 1")
                .set(NewProductSubscription::getUpdateTime, LocalDateTime.now());
        subscriptionMapper.update(null, wrapper);
    }

    @Override
    public List<Map<String, Object>> getSubscriberList(Long shopUserId) {
        // 查询所有订阅者
        LambdaQueryWrapper<NewProductSubscription> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewProductSubscription::getShopUserId, shopUserId)
                .eq(NewProductSubscription::getStatus, 1)
                .orderByDesc(NewProductSubscription::getCreateTime);
        List<NewProductSubscription> subscriptions = subscriptionMapper.selectList(wrapper);

        if (subscriptions.isEmpty()) {
            return Collections.emptyList();
        }

        // 批量查询用户信息
        List<Long> userIds = subscriptions.stream()
                .map(NewProductSubscription::getUserId)
                .collect(Collectors.toList());
        List<User> users = userMapper.selectBatchIds(userIds);
        Map<Long, User> userMap = users.stream()
                .collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a));

        // 组装结果
        List<Map<String, Object>> result = new ArrayList<>();
        for (NewProductSubscription sub : subscriptions) {
            Map<String, Object> item = new HashMap<>();
            item.put("userId", sub.getUserId());
            item.put("remainCount", sub.getRemainCount());
            item.put("subscribeTime", sub.getCreateTime());

            User user = userMap.get(sub.getUserId());
            if (user != null) {
                item.put("nickname", user.getNickname());
                item.put("avatarName", user.getAvatarName());
                item.put("avatarUrl", user.getAvatarUrl());
            }
            result.add(item);
        }
        return result;
    }

    private NewProductSubscription getSubscription(Long userId, Long shopUserId) {
        LambdaQueryWrapper<NewProductSubscription> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewProductSubscription::getUserId, userId)
                .eq(NewProductSubscription::getShopUserId, shopUserId);
        return subscriptionMapper.selectOne(wrapper);
    }
}
