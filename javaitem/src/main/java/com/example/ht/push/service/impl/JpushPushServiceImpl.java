package com.example.ht.push.service.impl;

import cn.hutool.core.codec.Base64;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.config.JiguangPushProperties;
import com.example.ht.push.config.JiguangPushConfig;
import com.example.ht.push.config.JiguangPushConfigService;
import com.example.ht.push.entity.UserJpushDevice;
import com.example.ht.push.mapper.UserJpushDeviceMapper;
import com.example.ht.push.service.JpushPushService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class JpushPushServiceImpl implements JpushPushService {

    private final JiguangPushProperties properties;
    private final JiguangPushConfigService jiguangPushConfigService;
    private final UserJpushDeviceMapper deviceMapper;

    @Override
    public boolean isEnabled() {
        JiguangPushConfig cfg = jiguangPushConfigService.effective();
        return cfg.isEnabled()
                && StrUtil.isNotBlank(cfg.getAppKey())
                && StrUtil.isNotBlank(cfg.getMasterSecret());
    }

    @Override
    public boolean pushToUser(Long userId, String title, String content, Map<String, String> extras) {
        if (userId == null || !isEnabled()) {
            return false;
        }
        List<UserJpushDevice> devices = deviceMapper.selectList(new LambdaQueryWrapper<UserJpushDevice>()
                .eq(UserJpushDevice::getUserId, userId));
        if (devices == null || devices.isEmpty()) {
            log.debug("[JPush] 用户无绑定设备 userId={}", userId);
            return false;
        }
        List<String> rids = devices.stream()
                .map(UserJpushDevice::getRegistrationId)
                .filter(StrUtil::isNotBlank)
                .distinct()
                .collect(Collectors.toList());
        return pushToRegistrationIds(rids, title, content, extras);
    }

    @Override
    public boolean pushToRegistrationIds(List<String> registrationIds, String title, String content,
                                         Map<String, String> extras) {
        if (!isEnabled() || registrationIds == null || registrationIds.isEmpty()) {
            return false;
        }
        try {
            // JPush audience.registration_id 单次建议不超过 1000
            List<String> ids = registrationIds.stream()
                    .filter(StrUtil::isNotBlank)
                    .distinct()
                    .limit(1000)
                    .collect(Collectors.toList());
            if (ids.isEmpty()) {
                return false;
            }

            JSONObject audience = new JSONObject();
            audience.set("registration_id", ids);

            JSONObject android = new JSONObject();
            android.set("alert", content);
            android.set("title", StrUtil.blankToDefault(title, "通知"));
            if (extras != null && !extras.isEmpty()) {
                android.set("extras", extras);
            }

            JSONObject ios = new JSONObject();
            JSONObject iosAlert = new JSONObject();
            iosAlert.set("title", StrUtil.blankToDefault(title, "通知"));
            iosAlert.set("body", content);
            ios.set("alert", iosAlert);
            ios.set("sound", "default");
            if (extras != null && !extras.isEmpty()) {
                ios.set("extras", extras);
            }

            JSONObject notification = new JSONObject();
            notification.set("alert", content);
            notification.set("android", android);
            notification.set("ios", ios);

            JSONObject body = new JSONObject();
            body.set("platform", "all");
            body.set("audience", audience);
            body.set("notification", notification);
            // 生产环境用 "product"；若需测 APNs 开发证书可改为 "false"
            JSONObject options = new JSONObject();
            options.set("apns_production", true);
            body.set("options", options);

            JiguangPushConfig cfg = jiguangPushConfigService.effective();
            String auth = Base64.encode((cfg.getAppKey() + ":" + cfg.getMasterSecret())
                    .getBytes(StandardCharsets.UTF_8));
            String url = StrUtil.blankToDefault(cfg.getApiUrl(), "https://api.jpush.cn/v3/push");

            HttpResponse resp = HttpRequest.post(url)
                    .header("Authorization", "Basic " + auth)
                    .header("Content-Type", "application/json")
                    .timeout(Math.max(properties.getConnectTimeout(), properties.getReadTimeout()))
                    .body(body.toString())
                    .execute();

            String respBody = resp.body();
            log.info("[JPush] push status={} body={}", resp.getStatus(), respBody);
            if (!resp.isOk()) {
                return false;
            }
            JSONObject json = JSONUtil.parseObj(respBody);
            return json.containsKey("msg_id") || "0".equals(String.valueOf(json.get("error")));
        } catch (Exception e) {
            log.warn("[JPush] 推送失败: {}", e.getMessage());
            return false;
        }
    }
}
