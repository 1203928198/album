package com.example.ht.textregex;

import com.example.ht.common.Result;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.user.service.UserSettingsService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/user/recognition")
@RequiredArgsConstructor
public class CodeRecognitionController {
    private final CodeRecognitionService recognition;
    private final UserSettingsService settings;
    @Data public static class Request { private String kind; private String text; }

    @PostMapping("/text")
    public Result<Map<String, String>> recognize(@RequestBody Request request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) return Result.error(401, "请先登录");
        if (request == null || !Arrays.asList("barcode", "productCode").contains(request.getKind())) return Result.error(400, "不支持的识别类型");
        com.example.ht.user.dto.AiSettingsDTO flags = settings.getAiSettings(userId);
        boolean enabled = "barcode".equals(request.getKind()) ? Boolean.TRUE.equals(flags.getBarcodeEnabled()) : Boolean.TRUE.equals(flags.getProductCodeEnabled());
        if (!enabled) return Result.error(403, "请先在账号设置中启用该项识别");
        try {
            return Result.success(Collections.singletonMap("value", recognition.extract(request.getKind(), request.getText())));
        } catch (IllegalArgumentException e) { return Result.error(400, e.getMessage()); }
    }
}
