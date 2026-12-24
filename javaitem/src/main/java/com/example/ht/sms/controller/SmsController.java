package com.example.ht.sms.controller;

import com.example.ht.common.Result;
import com.example.ht.sms.service.SmsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.util.Map;

/**
 * 短信服务控制器
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Slf4j
@RestController
@RequestMapping("/sms")
@RequiredArgsConstructor
@Tag(name = "SMS", description = "短信服务接口")
public class SmsController {

    private final SmsService smsService;

    @Operation(summary = "发送验证码", description = "向指定手机号发送验证码")
    @PostMapping("/send-code")
    public Result<Void> sendVerifyCode(
            @RequestBody Map<String, String> request,
            HttpServletRequest httpRequest) {
        
        String phone = request.get("phone");
        String codeType = request.getOrDefault("codeType", "LOGIN");
        
        log.info("发送验证码: phone={}, type={}, ip={}", phone, codeType, getClientIp(httpRequest));

        // 手机号格式验证
        if (!isValidPhone(phone)) {
            return Result.error(400, "手机号格式不正确");
        }

        boolean success = smsService.sendVerifyCode(phone, codeType);
        
        if (success) {
            return Result.success();
        } else {
            return Result.error(500, "验证码发送失败");
        }
    }

    @Operation(summary = "验证验证码", description = "验证手机验证码是否正确")
    @PostMapping("/verify-code")
    public Result<Boolean> verifyCode(@RequestBody Map<String, String> request) {
        String phone = request.get("phone");
        String code = request.get("code");
        String codeType = request.getOrDefault("codeType", "LOGIN");

        log.info("验证验证码: phone={}, code={}, type={}", phone, code, codeType);

        boolean valid = smsService.verifyCode(phone, code, codeType);
        
        if (valid) {
            return Result.success(true);
        } else {
            return Result.error(400, "验证码错误或已过期");
        }
    }

    // ======== 私有方法 ========

    /**
     * 验证手机号格式
     */
    private boolean isValidPhone(String phone) {
        if (phone == null || phone.isEmpty()) {
            return false;
        }
        // 中国大陆手机号正则
        return phone.matches("^1[3-9]\\d{9}$");
    }

    /**
     * 获取客户端IP
     */
    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        return ip;
    }
}

