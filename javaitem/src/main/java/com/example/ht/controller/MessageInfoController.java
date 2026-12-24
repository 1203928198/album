package com.example.ht.controller;


import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.common.Result;
import com.example.ht.entity.MessageInfo;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.service.MessageInfoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/user/messages")
@RequiredArgsConstructor
@Tag(name = "用户消息管理")
public class MessageInfoController {

    private final MessageInfoService messageInfoService;

    @GetMapping
    @Operation(summary = "获取用户消息列表")
    public Result<Page<MessageInfo>> getMessages(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        Page<MessageInfo> messages = messageInfoService.getUserMessages(userId, page, size);
        return Result.success(messages);
    }

    @GetMapping("/unread/count")
    @Operation(summary = "获取未读消息数量")
    public Result<Integer> getUnreadCount() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        Integer count = messageInfoService.getUnreadCount(userId);
        return Result.success(count);
    }

    @PostMapping("/{messageId}/read")
    @Operation(summary = "标记消息为已读")
    public Result<Boolean> markAsRead(@PathVariable Long messageId) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        boolean success = messageInfoService.markAsRead(userId, messageId);
        return success ? Result.success(true) : Result.error(500, "操作失败");
    }

    @PostMapping("/read/all")
    @Operation(summary = "标记所有消息为已读")
    public Result<Boolean> markAllAsRead() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        boolean success = messageInfoService.markAllAsRead(userId);
        return success ? Result.success(true) : Result.error(500, "操作失败");
    }

    @DeleteMapping("/{messageId}")
    @Operation(summary = "删除消息")
    public Result<Boolean> deleteMessage(@PathVariable Long messageId) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        boolean success = messageInfoService.deleteMessage(userId, messageId);
        return success ? Result.success(true) : Result.error(500, "删除失败");
    }
}