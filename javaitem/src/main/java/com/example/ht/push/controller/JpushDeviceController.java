package com.example.ht.push.controller;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.Result;
import com.example.ht.push.entity.UserJpushDevice;
import com.example.ht.push.mapper.UserJpushDeviceMapper;
import com.example.ht.security.SecurityUserUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * App 端上报 / 解绑极光 RegistrationId
 */
@Slf4j
@RestController
@RequestMapping("/user/jpush")
@RequiredArgsConstructor
@Tag(name = "JPushDevice", description = "极光推送设备绑定")
public class JpushDeviceController {

    private final UserJpushDeviceMapper deviceMapper;

    @PostMapping("/bind")
    @Operation(summary = "绑定极光 RegistrationId")
    public Result<Boolean> bind(@RequestBody BindRequest request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        String rid = request == null ? null : StrUtil.trim(request.getRegistrationId());
        if (StrUtil.isBlank(rid)) {
            return Result.error(400, "registrationId 不能为空");
        }
        String platform = request.getPlatform();
        if (StrUtil.isBlank(platform)) {
            platform = "android";
        }

        UserJpushDevice existing = deviceMapper.selectOne(new LambdaQueryWrapper<UserJpushDevice>()
                .eq(UserJpushDevice::getRegistrationId, rid)
                .last("LIMIT 1"));
        LocalDateTime now = LocalDateTime.now();
        if (existing != null) {
            existing.setUserId(userId);
            existing.setPlatform(platform);
            existing.setUpdateTime(now);
            deviceMapper.updateById(existing);
        } else {
            UserJpushDevice row = new UserJpushDevice();
            row.setUserId(userId);
            row.setRegistrationId(rid);
            row.setPlatform(platform);
            row.setCreateTime(now);
            row.setUpdateTime(now);
            deviceMapper.insert(row);
        }
        log.info("[JPush] bind userId={} rid={} platform={}", userId, rid, platform);
        return Result.success(true);
    }

    @PostMapping("/unbind")
    @Operation(summary = "解绑极光 RegistrationId")
    public Result<Boolean> unbind(@RequestBody BindRequest request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        String rid = request == null ? null : StrUtil.trim(request.getRegistrationId());
        if (StrUtil.isBlank(rid)) {
            return Result.error(400, "registrationId 不能为空");
        }
        deviceMapper.delete(new LambdaQueryWrapper<UserJpushDevice>()
                .eq(UserJpushDevice::getUserId, userId)
                .eq(UserJpushDevice::getRegistrationId, rid));
        return Result.success(true);
    }

    @GetMapping("/status")
    @Operation(summary = "当前用户已绑定设备数")
    public Result<Map<String, Object>> status() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        Long count = deviceMapper.selectCount(new LambdaQueryWrapper<UserJpushDevice>()
                .eq(UserJpushDevice::getUserId, userId));
        Map<String, Object> data = new HashMap<>();
        data.put("deviceCount", count == null ? 0 : count);
        return Result.success(data);
    }

    @Data
    public static class BindRequest {
        private String registrationId;
        private String platform;
    }
}
