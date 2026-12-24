package com.example.ht.wechat.mini;

import com.example.ht.common.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class MoveMiniNotificationController {
    private final MoveMiniNotificationConfigService configs;
    private final MoveMiniNotificationService notifications;

    @GetMapping("/move-notification/template")
    public Result<Map<String, String>> template() {
        MoveMiniNotificationConfig config = configs.get();
        return Result.success(Collections.singletonMap("templateId", config.isEnabled() ? config.getTemplateId() : ""));
    }

    @PostMapping("/internal/move-mini-notification")
    public Result<Void> send(@RequestHeader(value="X-Internal-Token", required=false) String token,
                             @RequestBody Map<String, String> body) {
        String expected = configs.internalToken();
        if (!StringUtils.hasText(expected) || token == null || !MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8), token.getBytes(StandardCharsets.UTF_8)))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "内部调用令牌无效");
        if (!StringUtils.hasText(body.get("taskId")))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "缺少搬家任务编号");
        notifications.send(body.get("taskId"));
        return Result.success();
    }
}
