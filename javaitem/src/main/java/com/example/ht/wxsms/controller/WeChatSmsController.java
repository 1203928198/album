package com.example.ht.wxsms.controller;

import com.example.ht.common.Result;
import com.example.ht.wxsms.config.WeChatSmsProperties;
import com.example.ht.wxsms.dto.WeChatSmsRequest;
import com.example.ht.wxsms.dto.WeChatSmsVerifyRequest;
import com.example.ht.wxsms.service.WeChatSmsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import java.util.HashMap;
import java.util.Map;

/**
 * 微信公众平台短信控制器
 * 完全独立的短信接口，不影响原有系统
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/wechat/sms")
@RequiredArgsConstructor
@Tag(name = "微信短信服务", description = "基于腾讯云短信服务的微信短信接口")
public class WeChatSmsController {

    private final WeChatSmsService weChatSmsService;
    private final WeChatSmsProperties properties;

    // ============ POST接口（正式使用）============

    @PostMapping("/sendVerifyCode")
    @Operation(summary = "发送验证码短信",
            description = "发送验证码短信到指定手机号")
    public Result<Map<String, Object>> sendVerifyCode(@Valid @RequestBody WeChatSmsRequest request) {
        try {
            log.info("发送验证码请求: phone={}, type={}",
                    maskPhone(request.getPhone()), request.getCodeType());

            // 检查频率限制
            if (!weChatSmsService.checkRateLimit(request.getPhone())) {
                return Result.error("发送频率过高，请稍后再试");
            }

            boolean success = weChatSmsService.sendVerifyCode(
                    request.getPhone(),
                    request.getCodeType()
            );

            Map<String, Object> data = new HashMap<>();
            data.put("success", success);
            data.put("phone", maskPhone(request.getPhone()));
            data.put("codeType", request.getCodeType());
            data.put("testMode", properties.isTestMode());

            // 测试模式下返回更多信息
            if (properties.isTestMode()) {
                data.put("testCode", properties.getTestCode());
                data.put("expireMinutes", properties.getCodeExpireMinutes());
                data.put("tip", "当前为测试模式，验证码已保存到Redis");
            }

            if (success) {
                return Result.success(data);
            } else {
                return Result.error("验证码发送失败");
            }

        } catch (Exception e) {
            log.error("发送验证码失败", e);
            return Result.error("系统异常，请稍后重试");
        }
    }

    @PostMapping("/verifyCode")
    @Operation(summary = "验证短信验证码",
            description = "验证手机号收到的短信验证码")
    public Result<Map<String, Object>> verifyCode(@Valid @RequestBody WeChatSmsVerifyRequest request) {
        try {
            log.info("验证验证码请求: phone={}, type={}",
                    maskPhone(request.getPhone()), request.getCodeType());

            boolean valid = weChatSmsService.verifyCode(
                    request.getPhone(),
                    request.getCode(),
                    request.getCodeType()
            );

            Map<String, Object> data = new HashMap<>();
            data.put("valid", valid);
            data.put("phone", maskPhone(request.getPhone()));
            data.put("codeType", request.getCodeType());

            if (valid) {
                return Result.success(data);
            } else {
                return Result.error("验证码错误或已过期");
            }

        } catch (Exception e) {
            log.error("验证验证码失败", e);
            return Result.error("验证失败");
        }
    }

    @PostMapping("/sendNotification")
    @Operation(summary = "发送通知短信",
            description = "发送通知类短信（功能暂未实现）")
    public Result<Map<String, Object>> sendNotification(@Valid @RequestBody WeChatSmsRequest request) {
        try {
            boolean success = weChatSmsService.sendNotification(
                    request.getPhone(),
                    request.getTemplateParams(),
                    request.getTemplateType()
            );

            Map<String, Object> data = new HashMap<>();
            data.put("success", success);
            data.put("phone", maskPhone(request.getPhone()));
            data.put("testMode", properties.isTestMode());

            if (success) {
                return Result.success(data);
            } else {
                return Result.error("短信发送失败，该功能暂未实现");
            }

        } catch (Exception e) {
            log.error("发送通知短信失败", e);
            return Result.error("系统异常");
        }
    }

    @GetMapping("/test/status")
    @Operation(summary = "测试获取服务状态",
            description = "获取短信服务状态信息")
    public Result<Map<String, Object>> testGetStatus() {
        Map<String, Object> status = new HashMap<>();

        // 服务状态
        status.put("service", "WeChat SMS Service");
        status.put("status", "RUNNING");
        status.put("timestamp", System.currentTimeMillis());

        // 配置信息
        status.put("enabled", properties.isEnabled());
        status.put("testMode", properties.isTestMode());

        if (properties.isTestMode()) {
            status.put("testCode", properties.getTestCode());
            status.put("tip", "当前为测试模式，验证码固定为：" + properties.getTestCode());
        }

        // 验证码配置
        status.put("codeLength", properties.getCodeLength());
        status.put("codeExpireMinutes", properties.getCodeExpireMinutes());

        // 频率限制配置
        Map<String, Integer> rateLimit = new HashMap<>();
        rateLimit.put("perMinute", properties.getRateLimitPerMinute());
        rateLimit.put("perHour", properties.getRateLimitPerHour());
        rateLimit.put("perDay", properties.getRateLimitPerDay());
        status.put("rateLimit", rateLimit);

        return Result.success(status);
    }

    @GetMapping("/test/clear/{phone}")
    @Operation(summary = "测试清除验证码",
            description = "清除指定手机号的验证码（仅测试环境使用）")
    public Result<Map<String, Object>> testClearCode(
            @Parameter(description = "手机号", required = true, example = "13800138000")
            @PathVariable @NotBlank @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
            String phone,

            @Parameter(description = "验证码类型", required = false, example = "LOGIN")
            @RequestParam(defaultValue = "LOGIN") String codeType) {

        // 验证码清除逻辑（这里简单返回成功）
        Map<String, Object> data = new HashMap<>();
        data.put("phone", maskPhone(phone));
        data.put("codeType", codeType);
        data.put("cleared", true);
        data.put("message", "验证码已清除（模拟操作）");

        log.info("测试清除验证码: phone={}, type={}", maskPhone(phone), codeType);

        return Result.success(data);
    }

    /**
     * 手机号脱敏处理
     */
    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return "***";
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    /**
     * 验证配置是否完整
     */
    private boolean validateConfig() {
        // 这里可以根据需要添加配置验证逻辑
        return properties.isEnabled();
    }
}