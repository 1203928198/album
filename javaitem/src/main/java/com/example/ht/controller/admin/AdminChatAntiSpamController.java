package com.example.ht.controller.admin;

import com.example.ht.chat.service.ChatAntiSpamService;
import com.example.ht.common.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 管理端聊天防刷管理接口
 * 
 * @author ht
 * @since 2024-01-01
 */
@Tag(name = "AdminChatAntiSpam", description = "管理端聊天防刷管理接口")
@RestController
@RequestMapping("/admin/chat/antispam")
@RequiredArgsConstructor
public class AdminChatAntiSpamController {

    private final ChatAntiSpamService antiSpamService;

    @GetMapping("/user/{userId}/status")
    @Operation(summary = "获取用户频控状态")
    public Result<Map<String, Object>> getUserRateLimitStatus(
            @Parameter(description = "用户ID") @PathVariable Long userId) {
        
        Map<String, Object> status = antiSpamService.getUserRateLimitStatus(userId);
        return Result.success(status);
    }

    @PostMapping("/user/{userId}/reset")
    @Operation(summary = "重置用户频控计数")
    public Result<Void> resetUserRateLimit(
            @Parameter(description = "用户ID") @PathVariable Long userId,
            @Parameter(description = "频控类型") @RequestParam(required = false) String type) {
        
        ChatAntiSpamService.RateLimitType rateLimitType = null;
        if (type != null && !type.trim().isEmpty()) {
            try {
                rateLimitType = ChatAntiSpamService.RateLimitType.valueOf(type.toUpperCase());
            } catch (IllegalArgumentException e) {
                return Result.error(400, "无效的频控类型: " + type);
            }
        }
        
        antiSpamService.resetUserRateLimit(userId, rateLimitType);
        return Result.success();
    }

    @PostMapping("/user/{userId}/blacklist")
    @Operation(summary = "将用户加入黑名单")
    public Result<Void> blacklistUser(
            @Parameter(description = "用户ID") @PathVariable Long userId,
            @Parameter(description = "封禁时长(分钟)") @RequestParam int durationMinutes,
            @Parameter(description = "封禁原因") @RequestParam String reason) {
        
        if (durationMinutes <= 0 || durationMinutes > 10080) { // 最多7天
            return Result.error(400, "封禁时长必须在1分钟到7天之间");
        }
        
        if (reason == null || reason.trim().length() < 2) {
            return Result.error(400, "封禁原因不能少于2个字符");
        }
        
        antiSpamService.blacklistUser(userId, durationMinutes, reason.trim());
        return Result.success();
    }

    @GetMapping("/user/{userId}/blacklist")
    @Operation(summary = "检查用户黑名单状态")
    public Result<Boolean> checkUserBlacklist(
            @Parameter(description = "用户ID") @PathVariable Long userId) {
        
        boolean isBlacklisted = antiSpamService.isUserBlacklisted(userId);
        return Result.success(isBlacklisted);
    }

    @GetMapping("/config")
    @Operation(summary = "获取所有频控配置")
    public Result<Map<String, Map<String, Object>>> getAllRateLimitConfigs() {
        
        Map<String, Map<String, Object>> configs = new java.util.HashMap<>();
        
        for (ChatAntiSpamService.RateLimitType type : ChatAntiSpamService.RateLimitType.values()) {
            configs.put(type.getCode(), antiSpamService.getRateLimitConfig(type));
        }
        
        return Result.success(configs);
    }

    @GetMapping("/config/{type}")
    @Operation(summary = "获取指定类型的频控配置")
    public Result<Map<String, Object>> getRateLimitConfig(
            @Parameter(description = "频控类型") @PathVariable String type) {
        
        try {
            ChatAntiSpamService.RateLimitType rateLimitType = 
                ChatAntiSpamService.RateLimitType.valueOf(type.toUpperCase());
            
            Map<String, Object> config = antiSpamService.getRateLimitConfig(rateLimitType);
            return Result.success(config);
            
        } catch (IllegalArgumentException e) {
            return Result.error(400, "无效的频控类型: " + type);
        }
    }

    @PostMapping("/content/spam-check")
    @Operation(summary = "测试内容垃圾检查")
    public Result<Boolean> testContentSpamCheck(
            @Parameter(description = "待检查内容") @RequestBody String content,
            @Parameter(description = "用户ID") @RequestParam Long userId) {
        
        boolean isSpam = !antiSpamService.checkContentSpam(content, userId);
        return Result.success(isSpam);
    }

    @PostMapping("/content/duplicate-check")
    @Operation(summary = "测试重复内容检查")
    public Result<Boolean> testDuplicateCheck(
            @Parameter(description = "待检查内容") @RequestBody String content,
            @Parameter(description = "用户ID") @RequestParam Long userId,
            @Parameter(description = "会话ID") @RequestParam String sessionId) {
        
        boolean isDuplicate = antiSpamService.checkDuplicateContent(content, userId, sessionId);
        return Result.success(isDuplicate);
    }
}