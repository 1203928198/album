package com.example.ht.push.service.impl;

import cn.hutool.core.util.StrUtil;
import com.example.ht.push.service.ChatRealtimePushService;
import com.example.ht.push.service.JpushPushService;
import com.example.ht.user.service.UserSettingsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatRealtimePushServiceImpl implements ChatRealtimePushService {

    public static final String SETTING_TYPE = "push";
    public static final String SETTING_KEY = "chatRealtime";

    private final JpushPushService jpushPushService;
    private final UserSettingsService userSettingsService;

    @Override
    @Async
    public void notifyOfflineIfEnabled(Long toUserId, boolean recipientOnline, String preview, String sessionId) {
        if (toUserId == null || toUserId <= 0 || recipientOnline) {
            return;
        }
        if (!jpushPushService.isEnabled()) {
            return;
        }
        try {
            String stored = userSettingsService.getSettingValue(toUserId, SETTING_TYPE, SETTING_KEY);
            if (stored != null && "false".equalsIgnoreCase(stored.trim())) {
                return;
            }
            String content = StrUtil.blankToDefault(preview, "您收到一条新消息");
            if (content.length() > 80) {
                content = content.substring(0, 80);
            }
            Map<String, String> extras = new HashMap<>();
            extras.put("type", "CHAT");
            extras.put("sessionId", sessionId == null ? "" : sessionId);
            jpushPushService.pushToUser(toUserId, "新消息", content, extras);
        } catch (Exception e) {
            log.warn("聊天离线推送失败 toUserId={}: {}", toUserId, e.getMessage());
        }
    }
}
