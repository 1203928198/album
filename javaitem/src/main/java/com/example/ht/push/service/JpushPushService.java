package com.example.ht.push.service;

import java.util.List;
import java.util.Map;

/**
 * 极光推送（App 离线通知）
 */
public interface JpushPushService {

    boolean isEnabled();

    /**
     * 向指定用户已绑定的 RegistrationId 推送通知
     */
    boolean pushToUser(Long userId, String title, String content, Map<String, String> extras);

    /**
     * 向 registrationId 列表推送
     */
    boolean pushToRegistrationIds(List<String> registrationIds, String title, String content, Map<String, String> extras);
}
