package com.example.ht.chat.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.ht.chat.dto.ChatSendDTO;
import com.example.ht.chat.dto.ChatSessionDeleteDTO;
import com.example.ht.chat.dto.ReadDTO;
import com.example.ht.chat.convert.ChatConvert;
import com.example.ht.chat.dto.ChatMessageDTO;
import com.example.ht.chat.dto.ChatSessionDTO;
import com.example.ht.chat.entity.ChatMessage;
import com.example.ht.chat.entity.ChatSession;
import com.example.ht.chat.mapper.ChatMessageMapper;
import com.example.ht.chat.service.ChatService;
import com.example.ht.chat.service.ChatHistoryPagingService;
import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.common.ErrorCode;
import com.example.ht.exception.BusinessException;
import com.example.ht.websocket.WebSocketService;
import com.example.ht.chat.service.ChatConnectionService;
import com.example.ht.push.service.ChatRealtimePushService;
import com.example.ht.user.cache.UserInfoCacheService;
import com.example.ht.user.entity.User;
import com.example.ht.user.util.UserAvatarResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Parameter;

import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * ✅ 获取历史消息 (/chat/message/list) - 分页查询聊天记录
 *
 * ✅ 获取会话列表 (/chat/session/list) - 用户的所有会话
 *
 * ✅ 获取未读数量 (/chat/unread/count) - 总未读和会话未读
 *
 * ✅ HTTP消息发送 (/chat/send) - 备用的HTTP发送方式
 *
 * ✅ 批量已读操作 (/chat/message/batch-read) - 批量标记已读
 */
@Slf4j
@RestController
@Tag(name = "Chat", description = "聊天 HTTP 接口")
@RequestMapping("/chat")
@RequiredArgsConstructor
@Validated
public class ChatHttpController {

    private final ChatService chatService;
    private final WebSocketService webSocketService;
    private final ChatConnectionService chatConnectionService;
    private final ChatRealtimePushService chatRealtimePushService;

    @Autowired
    private UserInfoCacheService userInfoCacheService;

    @Autowired
    private UserAvatarResolver userAvatarResolver;

    @Autowired
    private ChatMessageMapper chatMessageMapper;

    @PostMapping("/send")
    @Operation(summary = "发送消息（持久化 + 未读维护）", description = "回包 data 为消息数据库主键 id（字符串化的 Long），供撤回 POST /chat/message/{id}/recall 使用")
    public Result<String> send(@RequestBody @Valid ChatSendDTO dto) {
        try {
            Long fromUserId = com.example.ht.security.SecurityUserUtil.currentUserIdOrNull();
            if (fromUserId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), "用户未登录");
            }

            // 参数校验
            if (dto.getToUserId() == null) {
                return Result.error(ErrorCode.BAD_REQUEST.code(), "接收用户ID不能为空");
            }

            if (dto.getClientMsgId() == null || dto.getClientMsgId().trim().isEmpty()) {
                return Result.error(ErrorCode.BAD_REQUEST.code(), "客户端消息ID不能为空");
            }

            // 根据消息类型验证内容
            // 1: 文本消息, 2: 图片, 3: 视频, 4: 语音, 5: 商品卡片（甲方 50.1-2「好友询价发送商品弹窗」）
            Integer messageType = dto.getMessageType();
            if (messageType == 1) {
                // 文本消息需要content
                if (dto.getContent() == null || dto.getContent().trim().isEmpty()) {
                    return Result.error(ErrorCode.BAD_REQUEST.code(), "消息内容不能为空");
                }
            } else if (messageType == 5) {
                // 商品卡片：商品 id / 名称 / 封面以 JSON 放在 content 里
                // （chat_message 表没有 product* 列，故不新增字段、不需要执行 DDL；
                //   编码规则与小程序端 utils/chatProductCard.js 一一对应）
                if (dto.getContent() == null || dto.getContent().trim().isEmpty()) {
                    return Result.error(ErrorCode.BAD_REQUEST.code(), "商品卡片内容不能为空");
                }
            } else if (messageType == 2 || messageType == 3 || messageType == 4) {
                // 媒体消息需要mediaUrl
                if (dto.getMediaUrl() == null || dto.getMediaUrl().trim().isEmpty()) {
                    if (dto.getContent() != null && !dto.getContent().trim().isEmpty()) {
                        dto.setMediaUrl(dto.getContent().trim());
                        dto.setContent(null);
                    } else {
                        return Result.error(ErrorCode.BAD_REQUEST.code(), "媒体地址不能为空");
                    }
                }
            } else {
                return Result.error(ErrorCode.BAD_REQUEST.code(), "不支持的消息类型");
            }

            String serverMsgId = chatService.send(fromUserId, dto);

            // 回包回传数据库主键 id（不是 MSG 前缀的 serverMsgId）：
            // 前端把该值存进本地消息的 id，撤回 POST /chat/message/{id}/recall 的
            // @PathVariable 是 Long 主键；历史上回传 serverMsgId 会导致"当前会话刚发的消息"撤回报
            // NumberFormatException。Long 由全局 ToStringSerializer 按字符串序列化，前端无精度丢失。
            String clientFacingMessageId = serverMsgId;
            try {
                ChatMessage msg = chatMessageMapper.selectOne(Wrappers.<ChatMessage>lambdaQuery()
                        .eq(ChatMessage::getFromUserId, fromUserId)
                        .eq(ChatMessage::getClientMsgId, dto.getClientMsgId())
                        .last("limit 1"));

                if (msg != null) {
                    clientFacingMessageId = String.valueOf(msg.getId());

                    if (msg.getToUserId() != null) {
                        Map<String, Object> push = new HashMap<>();
                        push.put("id", msg.getId());
                        push.put("sessionId", msg.getSessionId());
                        push.put("fromUserId", msg.getFromUserId());
                        push.put("toUserId", msg.getToUserId());
                        push.put("clientMsgId", msg.getClientMsgId());
                        push.put("serverMsgId", msg.getServerMsgId());
                        push.put("messageType", msg.getMessageType());
                        push.put("content", msg.getContent());
                        push.put("mediaUrl", msg.getMediaUrl());
                        push.put("duration", msg.getDuration());
                        push.put("createTime", msg.getCreateTime() != null ? msg.getCreateTime().getTime() : System.currentTimeMillis());

                        webSocketService.sendToUser(msg.getToUserId(), "/queue/messages", push);

                        int unreadCount = chatService.getSessionUnreadCount(msg.getToUserId(), msg.getSessionId());
                        Map<String, Object> unreadUpdate = new HashMap<>();
                        unreadUpdate.put("type", "UNREAD_UPDATE");
                        unreadUpdate.put("sessionId", msg.getSessionId());
                        unreadUpdate.put("unreadCount", unreadCount);
                        unreadUpdate.put("totalUnreadCount", chatService.getTotalUnreadCount(msg.getToUserId()));
                        webSocketService.sendToUser(msg.getToUserId(), "/queue/unread", unreadUpdate);

                        boolean online = chatConnectionService.isUserOnline(msg.getToUserId());
                        String preview = msg.getContent();
                        if (preview == null || preview.isEmpty()) {
                            preview = msg.getMessageType() != null && msg.getMessageType() == 2 ? "[图片]" : "您收到一条新消息";
                        }
                        chatRealtimePushService.notifyOfflineIfEnabled(msg.getToUserId(), online, preview, msg.getSessionId());
                    }
                }
            } catch (Exception e) {
                log.warn("HTTP发送后推送实时消息失败: fromUserId={}, toUserId={}, clientMsgId={}",
                        fromUserId, dto.getToUserId(), dto.getClientMsgId(), e);
            }

            return Result.success(clientFacingMessageId);
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            return Result.error(ErrorCode.ERROR.code(), "发送消息失败");
        }
    }

    @GetMapping("/message/list")
    @Operation(summary = "会话历史（游标分页 items + nextCursor）")
    public Result<PageResult<ChatMessageDTO>> history(
            @Parameter(description = "会话ID") @RequestParam @NotBlank String sessionId,
            @Parameter(description = "上一页最后一条消息ID") @RequestParam(required = false) Long lastId,
            @Parameter(description = "分页大小") @RequestParam(required = false) Integer pageSize) {

        try {
            Long userId = com.example.ht.security.SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), "用户未登录");
            }

            // 使用带防刷的历史查询
            List<ChatMessage> list = chatService.historyWithAntiSpam(userId, sessionId, lastId, pageSize);
            Long next = chatService.nextCursor(sessionId, list);
            return Result.success(PageResult.of(ChatConvert.toMessageDTOs(list), next));
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            return Result.error(ErrorCode.ERROR.code(), "获取聊天历史失败");
        }
    }

    @GetMapping("/message/list/enhanced")
    @Operation(summary = "会话历史（增强分页，支持多种策略）")
    public Result<ChatHistoryPagingService.HistoryPageResponse> historyEnhanced(
            @Parameter(description = "会话ID") @RequestParam @NotBlank String sessionId,
            @Parameter(description = "上一页最后一条消息ID") @RequestParam(required = false) Long lastId,
            @Parameter(description = "上一页最后一条消息时间") @RequestParam(required = false) Long lastTime,
            @Parameter(description = "分页大小") @RequestParam(required = false) Integer pageSize,
            @Parameter(description = "分页策略") @RequestParam(required = false) String strategy) {

        try {
            Long userId = com.example.ht.security.SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), "用户未登录");
            }

            Date lastTimeDate = lastTime != null ? new Date(lastTime) : null;

            ChatHistoryPagingService.HistoryPageResponse response = chatService.historyEnhanced(
                sessionId, userId, lastId, lastTimeDate, pageSize, strategy);

            return Result.success(response);
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            return Result.error(ErrorCode.ERROR.code(), "获取聊天历史失败");
        }
    }

    @GetMapping("/session/list")
    @Operation(summary = "我的会话列表（按最近消息时间倒序）")
    public Result<List<ChatSessionDTO>> sessions() {
        try {
            Long userId = com.example.ht.security.SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), "用户未登录");
            }

            List<ChatSession> list = chatService.sessions(userId);
            List<ChatSessionDTO> result = new ArrayList<>();
            java.util.Set<Long> otherUserIds = new java.util.HashSet<>();
            for (ChatSession session : list) {
                if (session.getUserA() != null && session.getUserB() != null) {
                    otherUserIds.add(session.getUserA().equals(userId) ? session.getUserB() : session.getUserA());
                }
            }
            Map<Long, User> otherUserMap = userInfoCacheService.batchGetUsers(otherUserIds);
            Map<Long, String> avatarMap = userAvatarResolver.resolveByUserId(otherUserMap.values());

            // 增强会话信息，添加对方用户信息和最后一条消息
            for (ChatSession session : list) {
                ChatSessionDTO dto = ChatConvert.toDTO(session);

                // 确定对方用户ID
                Long otherUserId = session.getUserA().equals(userId) ? session.getUserB() : session.getUserA();
                dto.setOtherUserId(otherUserId);

                User otherUser = otherUserMap.get(otherUserId);
                if (otherUser != null) {
                    dto.setOtherUserNickname(otherUser.getNickname());
                    dto.setOtherUserAvatar(avatarMap.get(otherUserId));
                }

                // 获取最后一条消息
                if (session.getLastMsgId() != null) {
                    ChatMessage lastMsg = chatMessageMapper.selectById(session.getLastMsgId());
                    if (lastMsg != null) {
                        boolean lastRecalled = lastMsg.getIsRecalled() != null && lastMsg.getIsRecalled() == 1;
                        // 已撤回的消息不能再把原文当预览发出去（DB 里 content 已被置空，
                        dto.setLastMessageContent(lastRecalled ? null : lastMsg.getContent());
                        dto.setLastMessageType(lastMsg.getMessageType());
                        dto.setLastMessageRecalled(lastRecalled ? 1 : 0);
                    }
                }

                // 设置当前用户的未读数
                dto.setMyUnreadCount(session.getUserA().equals(userId) ? session.getUnreadA() : session.getUnreadB());

                result.add(dto);
            }

            log.info("返回用户{}的会话列表，共{}个会话", userId, result.size());
            return Result.success(result);
        } catch (Exception e) {
            log.error("获取会话列表失败", e);
            return Result.error(ErrorCode.ERROR.code(), "获取会话列表失败: " + e.getMessage());
        }
    }

    @PostMapping("/session/delete")
    @Operation(summary = "删除会话（按用户隐藏：只对自己生效，对方不受影响；对方发新消息后会话恢复）")
    public Result<Void> deleteSession(@RequestBody @Valid ChatSessionDeleteDTO dto) {
        try {
            Long userId = com.example.ht.security.SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), "用户未登录");
            }

            if (dto.getSessionId() == null || dto.getSessionId().trim().isEmpty()) {
                return Result.error(ErrorCode.BAD_REQUEST.code(), "会话ID不能为空");
            }

            chatService.hideSession(userId, dto.getSessionId());
            return Result.success();
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("删除会话失败: userId={}, sessionId={}",
                    com.example.ht.security.SecurityUserUtil.currentUserIdOrNull(),
                    dto == null ? null : dto.getSessionId(), e);
            return Result.error(ErrorCode.ERROR.code(), "删除会话失败");
        }
    }

    @PostMapping("/message/read")
    @Operation(summary = "已读回执（清零当前用户的未读数）")
    public Result<Void> read(@RequestBody @Valid ReadDTO dto) {
        try {
            Long userId = com.example.ht.security.SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), "用户未登录");
            }

            if (dto.getSessionId() == null || dto.getSessionId().trim().isEmpty()) {
                return Result.error(ErrorCode.BAD_REQUEST.code(), "会话ID不能为空");
            }

            chatService.read(userId, dto);
            return Result.success();
        } catch (Exception e) {
            log.error("标记已读失败: userId={}, sessionId={}",
                com.example.ht.security.SecurityUserUtil.currentUserIdOrNull(), dto.getSessionId(), e);
            return Result.success(); // 即使失败也返回成功，避免前端显示错误
        }
    }

    @GetMapping("/unread/count")
    @Operation(summary = "获取总未读消息数")
    public Result<Integer> getTotalUnreadCount() {
        try {
            Long userId = com.example.ht.security.SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), "用户未登录");
            }

            int count = chatService.getTotalUnreadCount(userId);
            return Result.success(count);
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            return Result.error(ErrorCode.ERROR.code(), "获取未读数失败");
        }
    }

    @GetMapping("/session/{sessionId}/unread")
    @Operation(summary = "获取指定会话未读数")
    public Result<Integer> getSessionUnreadCount(
            @Parameter(description = "会话ID") @PathVariable @NotBlank String sessionId) {
        try {
            Long userId = com.example.ht.security.SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), "用户未登录");
            }

            int count = chatService.getSessionUnreadCount(userId, sessionId);
            return Result.success(count);
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            return Result.error(ErrorCode.ERROR.code(), "获取会话未读数失败");
        }
    }

    @GetMapping("/message/new")
    @Operation(summary = "获取指定时间后的新消息（重连补偿）")
    public Result<List<ChatMessageDTO>> getNewMessages(
            @Parameter(description = "上次活跃时间戳") @RequestParam @NotNull Long lastActiveTime) {
        try {
            Long userId = com.example.ht.security.SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), "用户未登录");
            }

            Date lastActive = new Date(lastActiveTime);
            List<ChatMessage> messages = chatService.getNewMessages(userId, lastActive);
            return Result.success(ChatConvert.toMessageDTOs(messages));
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            return Result.error(ErrorCode.ERROR.code(), "获取新消息失败");
        }
    }

    @PostMapping("/message/batch-read")
    @Operation(summary = "批量标记消息已读")
    public Result<Void> batchMarkAsRead(@RequestBody List<String> serverMsgIds) {
        try {
            Long userId = com.example.ht.security.SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), "用户未登录");
            }

            if (serverMsgIds == null || serverMsgIds.isEmpty()) {
                return Result.error(ErrorCode.BAD_REQUEST.code(), "消息ID列表不能为空");
            }

            chatService.batchMarkAsRead(userId, serverMsgIds);
            return Result.success();
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            return Result.error(ErrorCode.ERROR.code(), "批量标记已读失败");
        }
    }

    @GetMapping("/message/{serverMsgId}/exists")
    @Operation(summary = "检查消息是否存在（用于ACK确认）")
    public Result<Boolean> messageExists(
            @Parameter(description = "服务端消息ID") @PathVariable @NotBlank String serverMsgId) {
        try {
            boolean exists = chatService.messageExists(serverMsgId);
            return Result.success(exists);
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            return Result.error(ErrorCode.ERROR.code(), "检查消息失败");
        }
    }

    /**
     *
     *
     * 注意：媒体文件的物理删除不在本接口做（COS/本地文件的对象存储清理属于运营策略），
     * 这里只保证「业务不可见」：DB 里的 media_url 已置空，接口下发的 DTO 也不会带出去。
     */
    @PostMapping("/message/{messageId}/recall")
    @Operation(summary = "撤回消息（仅限本人 + 2 分钟内）")
    public Result<ChatMessageDTO> recall(
            @Parameter(description = "消息ID") @PathVariable @NotNull Long messageId) {
        try {
            Long userId = com.example.ht.security.SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), "用户未登录");
            }

            ChatMessage recalled = chatService.recall(userId, messageId);
            ChatMessageDTO dto = ChatConvert.toDTO(recalled);

            // ---- 实时通知（失败不影响撤回结果，撤回已经落库）----
            try {
                Long fromUserId = recalled.getFromUserId();
                Long toUserId = recalled.getToUserId();
                String sessionId = recalled.getSessionId();

                Map<String, Object> push = new HashMap<>();
                push.put("type", "RECALL");
                push.put("id", recalled.getId());
                push.put("sessionId", sessionId);
                push.put("fromUserId", fromUserId);
                push.put("toUserId", toUserId);
                push.put("messageType", recalled.getMessageType());
                push.put("isRecalled", 1);
                push.put("recalledBy", userId);
                push.put("recallTime", recalled.getRecallTime() != null
                        ? recalled.getRecallTime().getTime() : System.currentTimeMillis());

                // 推给对方（在线会话里立即替换气泡）
                if (toUserId != null) {
                    webSocketService.sendToUser(toUserId, "/queue/messages", push);
                }
                // 也推给自己：多端登录（App + 小程序同时在线）时其他端也能同步撤回
                webSocketService.sendToUser(fromUserId, "/queue/messages", push);

                // 未读数收敛
                if (toUserId != null) {
                    Map<String, Object> unreadUpdate = new HashMap<>();
                    unreadUpdate.put("type", "UNREAD_UPDATE");
                    unreadUpdate.put("sessionId", sessionId);
                    unreadUpdate.put("unreadCount", chatService.getSessionUnreadCount(toUserId, sessionId));
                    unreadUpdate.put("totalUnreadCount", chatService.getTotalUnreadCount(toUserId));
                    webSocketService.sendToUser(toUserId, "/queue/unread", unreadUpdate);
                }
            } catch (Exception e) {
                log.warn("撤回消息后推送实时事件失败: messageId={}, userId={}", messageId, userId, e);
            }

            return Result.success(dto);
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("撤回消息失败: messageId={}", messageId, e);
            return Result.error(ErrorCode.CHAT_MESSAGE_RECALL_FAILED.code(), "撤回失败，请稍后重试");
        }
    }

    @GetMapping("/session/get-or-create")
    @Operation(summary = "获取或创建会话")
    public Result<String> getOrCreateSession(
            @Parameter(description = "对方用户ID") @RequestParam @NotNull Long toUserId) {
        try {
            Long userId = com.example.ht.security.SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), "用户未登录");
            }

            if (toUserId.equals(userId)) {
                return Result.error(ErrorCode.BAD_REQUEST.code(), "不能与自己聊天");
            }

            // 生成会话ID
            long u1 = Math.min(userId, toUserId);
            long u2 = Math.max(userId, toUserId);
            String sessionId = "S" + u1 + "_" + u2;

            return Result.success(sessionId);
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            return Result.error(ErrorCode.ERROR.code(), "获取会话失败");
        }
    }
}
