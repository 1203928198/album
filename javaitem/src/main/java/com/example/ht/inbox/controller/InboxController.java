package com.example.ht.inbox.controller;

import com.example.ht.annotation.AdminRequired;
import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.inbox.dto.InboxItemDTO;
import com.example.ht.inbox.dto.InboxItemOrderDTO;
import com.example.ht.inbox.dto.InboxQueryDTO;
import com.example.ht.inbox.service.InboxService;
import com.example.ht.security.SecurityUserUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.constraints.NotNull;
import java.util.List;

/**
 * 信箱控制器
 */
@RestController
@RequestMapping("/inbox")
@Tag(name = "Inbox", description = "信箱管理")
@RequiredArgsConstructor
public class InboxController {
    
    private final InboxService inboxService;
    
    @GetMapping("/list")
    @Operation(summary = "分页查询信箱消息")
    public Result<PageResult<InboxItemDTO>> getInboxItems(@Validated InboxQueryDTO queryDTO) {
        // 管理端：如果DTO中指定了userId则使用指定的，否则查询所有
        // 普通用户端：从安全上下文获取当前用户ID
        Long userId = queryDTO.getUserId();
        if (userId == null) {
            // 如果没有指定userId，尝试从安全上下文获取（普通用户场景）
            userId = SecurityUserUtil.currentUserIdOrNull();
        }
        PageResult<InboxItemDTO> result = inboxService.getInboxItems(userId, queryDTO);
        return Result.success(result);
    }

    @GetMapping("/getOrderInboxItems")
    @Operation(summary = "分页查询订单信箱消息")
    public Result<PageResult<InboxItemOrderDTO>> getOrderInboxItems(@Validated InboxQueryDTO queryDTO) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        PageResult<InboxItemOrderDTO> result = inboxService.findOrderMessage(userId, queryDTO);
        return Result.success(result);
    }
    
    @GetMapping("/stats")
    @Operation(summary = "获取信箱统计信息")
    public Result<Object> getInboxStats(@RequestParam(required = false) Integer audience) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        // 需求 50.1-4（缺口2）：可选 audience 仅作用于 item_type=4（官方公告）的未读数，
        // 不传时与改动前完全一致（不按受众过滤），兼容老客户端。
        Object stats = inboxService.getInboxStats(userId, audience);
        return Result.success(stats);
    }

    @GetMapping("/unread/count")
    @Operation(summary = "获取未读消息数")
    public Result<Integer> getUnreadCount() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        int count = inboxService.getUnreadCount(userId);
        return Result.success(count);
    }

    @GetMapping("/unread/{type}")
    @Operation(summary = "按类型获取未读消息数")
    public Result<Integer> getUnreadCountByType(@PathVariable Integer type,
                                                @RequestParam(required = false) Integer audience) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        // 需求 50.1-4（缺口2）：可选 audience 仅当 type=4（官方公告）时生效，
        // 与 /inbox/list 的过滤口径一致；不传时与改动前完全一致。
        int count = inboxService.getUnreadCountByType(userId, type, audience);
        return Result.success(count);
    }

    @PostMapping("/mark-read")
    @Operation(summary = "标记消息已读")
    public Result<Void> markAsRead(@RequestBody @NotNull List<Long> ids) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        inboxService.markAsRead(userId, ids);
        return Result.success();
    }

    @PostMapping("/delete")
    @Operation(summary = "删除消息")
    public Result<Void> deleteItems(@RequestBody @NotNull List<Long> ids) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        inboxService.deleteItems(userId, ids);
        return Result.success();
    }

    @PostMapping("/system-notification")
    @Operation(summary = "创建系统通知（仅限管理员）")
    @AdminRequired("创建系统通知") // ✅ P0 #18修复
    public Result<Long> createSystemNotification(
            @RequestParam Long targetUserId,
            @RequestParam String title,
            @RequestParam String content,
            @RequestParam(defaultValue = "1") Integer priority) {
        Long id = inboxService.createSystemNotification(targetUserId, title, content, priority);
        return Result.success(id);
    }

    @PostMapping("/announcement")
    @Operation(summary = "创建官方公告（仅限管理员）")
    @AdminRequired("创建官方公告") // ✅ P0 #18修复
    public Result<Long> createAnnouncement(
            @RequestParam Long targetUserId,
            @RequestParam String title,
            @RequestParam String content,
            @RequestParam(defaultValue = "2") Integer priority,
            @RequestParam(required = false) Integer audience) {
        Long id = inboxService.createAnnouncement(targetUserId, title, content, priority, audience);
        return Result.success(id);
    }
}