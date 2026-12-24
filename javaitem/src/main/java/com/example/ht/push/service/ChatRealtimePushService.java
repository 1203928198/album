package com.example.ht.push.service;

/**
 * 聊天离线极光推送：受用户「APP 实时通知」开关控制。
 */
public interface ChatRealtimePushService {

    /**
     * 接收方不在线且未关闭实时通知时，推送一条聊天提醒。
     */
    void notifyOfflineIfEnabled(Long toUserId, boolean recipientOnline, String preview, String sessionId);
}
