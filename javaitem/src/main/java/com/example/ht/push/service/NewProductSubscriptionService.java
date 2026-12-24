package com.example.ht.push.service;


import java.util.List;
import java.util.Map;

/**
 * 上新订阅服务接口
 */
public interface NewProductSubscriptionService {

    /**
     * 订阅店铺上新通知
     */
    boolean subscribe(Long userId, Long shopUserId);

    /**
     * 取消订阅
     */
    boolean unsubscribe(Long userId, Long shopUserId);

    /**
     * 查询是否已订阅
     */
    boolean isSubscribed(Long userId, Long shopUserId);

    /**
     * 增加订阅次数（用户每次授权订阅消息时调用）
     */
    void addSubscribeCount(Long userId, Long shopUserId, int count);

    /**
     * 获取活跃订阅者ID列表（status=1 且 remainCount>0）
     */
    List<Long> getActiveSubscriberIds(Long shopUserId);

    /**
     * 获取订阅者总数
     */
    int getSubscriberCount(Long shopUserId);

    /**
     * 消耗一次订阅次数
     */
    void consumeSubscribeCount(Long userId, Long shopUserId);

    /**
     * 获取订阅者列表（带用户信息）
     */
    List<Map<String, Object>> getSubscriberList(Long shopUserId);
}
