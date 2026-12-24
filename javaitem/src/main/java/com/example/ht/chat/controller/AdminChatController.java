package com.example.ht.chat.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.chat.dto.ChatSessionDTO;
import com.example.ht.chat.entity.ChatMessage;
import com.example.ht.chat.entity.ChatSession;
import com.example.ht.chat.mapper.ChatMessageMapper;
import com.example.ht.chat.mapper.ChatSessionMapper;
import com.example.ht.chat.convert.ChatConvert;
import com.example.ht.common.Result;
import com.example.ht.common.ErrorCode;
import com.example.ht.common.PageResult;
import com.example.ht.user.entity.User;
import com.example.ht.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.stream.Collectors;

/**
 * 管理端聊天管理控制器
 * 提供管理员查看所有用户聊天记录的功能
 */
@Slf4j
@RestController
@Tag(name = "AdminChat", description = "管理端聊天管理")
@RequestMapping("/admin/chat")
@RequiredArgsConstructor
public class AdminChatController {

    private final ChatSessionMapper sessionMapper;
    private final ChatMessageMapper messageMapper;
    
    @Autowired
    private UserService userService;

    @GetMapping("/sessions/all")
    @Operation(summary = "获取所有用户的会话列表（管理端）")
    public Result<?> getAllSessions(
            @Parameter(description = "页码") @RequestParam(required = false, defaultValue = "1") Integer page,
            @Parameter(description = "每页数量") @RequestParam(required = false, defaultValue = "20") Integer size,
            @Parameter(description = "用户ID过滤") @RequestParam(required = false) Long userId,
            @Parameter(description = "昵称关键词（匹配双方任意一方）") @RequestParam(required = false) String keyword,
            @Parameter(description = "会话类型：user2user/admin2user") @RequestParam(required = false) String sessionType,
            @Parameter(description = "返回总数及分页信息；默认保持数组响应") @RequestParam(defaultValue = "false") boolean paginated) {
        
        try {
            log.info("管理员查询会话列表: page={}, size={}, userId={}, keyword={}", page, size, userId, keyword);
            
            int currentPage = page == null ? 1 : Math.max(1, page);
            int pageSize = size == null ? 20 : Math.max(1, Math.min(200, size));
            Page<ChatSession> pageParam = new Page<>(currentPage, pageSize);
            LambdaQueryWrapper<ChatSession> wrapper = new LambdaQueryWrapper<>();
            
            if (userId != null) {
                wrapper.and(w -> w.eq(ChatSession::getUserA, userId).or().eq(ChatSession::getUserB, userId));
            }

            boolean hasKeyword = keyword != null && !keyword.trim().isEmpty();
            if (hasKeyword) {
                LambdaQueryWrapper<User> userWrapper = new LambdaQueryWrapper<>();
                String searchKeyword = keyword.trim();
                userWrapper.like(User::getNickname, searchKeyword);
                try {
                    Long searchUserId = Long.valueOf(searchKeyword);
                    userWrapper.or().eq(User::getId, searchUserId);
                } catch (NumberFormatException ignored) {
                    // 非数字关键词只匹配昵称。
                }
                List<User> matchedUsers = userService.list(userWrapper);
                List<Long> matchedIds = matchedUsers.stream().map(User::getId).collect(Collectors.toList());
                if (matchedIds.isEmpty()) {
                    return paginated
                            ? Result.success(new PageResult<ChatSessionDTO>(new ArrayList<>(), 0, currentPage, pageSize))
                            : Result.success(new ArrayList<ChatSessionDTO>());
                }
                wrapper.and(w -> w.in(ChatSession::getUserA, matchedIds).or().in(ChatSession::getUserB, matchedIds));
            }
            
            if ("admin2user".equals(sessionType)) {
                wrapper.and(w -> w.eq(ChatSession::getUserA, 0L).or().eq(ChatSession::getUserB, 0L));
            } else if ("user2user".equals(sessionType)) {
                wrapper.ne(ChatSession::getUserA, 0L).ne(ChatSession::getUserB, 0L);
            }
            wrapper.orderByDesc(ChatSession::getLastMsgTime).orderByDesc(ChatSession::getId);
            
            Page<ChatSession> sessionPage = sessionMapper.selectPage(pageParam, wrapper);
            List<ChatSession> sessions = sessionPage.getRecords();
            
            // 增强会话信息
            List<ChatSessionDTO> result = new ArrayList<>();
            for (ChatSession session : sessions) {
                ChatSessionDTO dto = ChatConvert.toDTO(session);
                
                // 获取双方用户信息
                User userA = userService.getById(session.getUserA());
                User userB = userService.getById(session.getUserB());
                
                if (userA != null) {
                    dto.setUserANickname(userA.getNickname());
                    dto.setUserAAvatar(userA.getAvatarName());
                }
                
                if (userB != null) {
                    dto.setUserBNickname(userB.getNickname());
                    dto.setUserBAvatar(userB.getAvatarName());
                }
                
                // 获取最后一条消息
                if (session.getLastMsgId() != null) {
                    ChatMessage lastMsg = messageMapper.selectById(session.getLastMsgId());
                    if (lastMsg != null) {
                        dto.setLastMessageContent(lastMsg.getContent());
                        dto.setLastMessageType(lastMsg.getMessageType());
                    }
                }
                
                result.add(dto);
            }
            
            log.info("返回会话列表，共{}个会话", result.size());
            return paginated
                    ? Result.success(new PageResult<>(result, sessionPage.getTotal(), currentPage, pageSize))
                    : Result.success(result);
        } catch (Exception e) {
            log.error("获取会话列表失败", e);
            return Result.error(ErrorCode.ERROR.code(), "获取会话列表失败: " + e.getMessage());
        }
    }

    @GetMapping("/messages/search")
    @Operation(summary = "搜索聊天消息（管理端）")
    public Result<PageResult<ChatMessage>> searchMessages(
            @Parameter(description = "会话ID") @RequestParam(required = false) String sessionId,
            @Parameter(description = "用户ID") @RequestParam(required = false) Long userId,
            @Parameter(description = "消息类型") @RequestParam(required = false) Integer messageType,
            @Parameter(description = "已读状态：0未读，1已读") @RequestParam(required = false) Integer isRead,
            @Parameter(description = "关键词") @RequestParam(required = false) String keyword,
            @Parameter(description = "开始时间") @RequestParam(required = false) String startTime,
            @Parameter(description = "结束时间") @RequestParam(required = false) String endTime,
            @Parameter(description = "页码") @RequestParam(required = false, defaultValue = "1") Integer page,
            @Parameter(description = "每页数量") @RequestParam(required = false, defaultValue = "20") Integer size) {
        
        try {
            log.info("管理员搜索聊天消息: sessionId={}, userId={}, messageType={}, keyword={}", 
                sessionId, userId, messageType, keyword);
            
            if (isRead != null && isRead != 0 && isRead != 1) {
                return Result.error(ErrorCode.BAD_REQUEST.code(), "已读状态必须为0或1");
            }
            int currentPage = page == null ? 1 : Math.max(1, page);
            int pageSize = size == null ? 20 : Math.max(1, Math.min(200, size));
            Page<ChatMessage> pageParam = new Page<>(currentPage, pageSize);
            LambdaQueryWrapper<ChatMessage> wrapper = new LambdaQueryWrapper<>();
            
            // 会话ID过滤
            if (sessionId != null && !sessionId.trim().isEmpty()) {
                wrapper.eq(ChatMessage::getSessionId, sessionId.trim());
            }
            
            // 用户ID过滤（发送者或接收者）
            if (userId != null) {
                wrapper.and(w -> w.eq(ChatMessage::getFromUserId, userId)
                                  .or()
                                  .eq(ChatMessage::getToUserId, userId));
            }
            
            // 消息类型过滤
            if (messageType != null) {
                wrapper.eq(ChatMessage::getMessageType, messageType);
            }
            
            if (isRead != null) {
                wrapper.eq(ChatMessage::getIsRead, isRead);
            }

            // 关键词过滤（内容或媒体URL）
            if (keyword != null && !keyword.trim().isEmpty()) {
                wrapper.and(w -> w.like(ChatMessage::getContent, keyword.trim())
                                  .or()
                                  .like(ChatMessage::getMediaUrl, keyword.trim()));
            }
            
            // 时间范围过滤
            if (startTime != null && !startTime.trim().isEmpty()) {
                wrapper.ge(ChatMessage::getCreateTime, startTime);
            }
            if (endTime != null && !endTime.trim().isEmpty()) {
                wrapper.le(ChatMessage::getCreateTime, endTime);
            }
            
            // 按时间倒序
            wrapper.orderByDesc(ChatMessage::getCreateTime).orderByDesc(ChatMessage::getId);
            
            Page<ChatMessage> messagePage = messageMapper.selectPage(pageParam, wrapper);
            
            log.info("搜索到{}条消息", messagePage.getTotal());
            return Result.success(new PageResult<>(
                messagePage.getRecords(), messagePage.getTotal(), currentPage, pageSize
            ));
        } catch (Exception e) {
            log.error("搜索聊天消息失败", e);
            return Result.error(ErrorCode.ERROR.code(), "搜索聊天消息失败: " + e.getMessage());
        }
    }

    @GetMapping("/statistics")
    @Operation(summary = "获取聊天统计信息（管理端）")
    public Result<Map<String, Object>> getChatStatistics() {
        try {
            Map<String, Object> statistics = new HashMap<>();
            
            // 总会话数
            Long totalSessions = sessionMapper.selectCount(null);
            statistics.put("totalSessions", totalSessions);
            
            // 总消息数
            Long totalMessages = messageMapper.selectCount(null);
            statistics.put("totalMessages", totalMessages);
            
            // 今日消息数
            LambdaQueryWrapper<ChatMessage> todayWrapper = new LambdaQueryWrapper<>();
            todayWrapper.ge(ChatMessage::getCreateTime, 
                java.time.LocalDate.now().atStartOfDay());
            Long todayMessages = messageMapper.selectCount(todayWrapper);
            statistics.put("todayMessages", todayMessages);
            
            // 未读消息数
            LambdaQueryWrapper<ChatMessage> unreadWrapper = new LambdaQueryWrapper<>();
            unreadWrapper.eq(ChatMessage::getIsRead, 0);
            Long unreadMessages = messageMapper.selectCount(unreadWrapper);
            statistics.put("unreadMessages", unreadMessages);
            
            // 按类型统计消息
            Map<Integer, Long> messagesByType = new HashMap<>();
            for (int type = 1; type <= 4; type++) {
                LambdaQueryWrapper<ChatMessage> typeWrapper = new LambdaQueryWrapper<>();
                typeWrapper.eq(ChatMessage::getMessageType, type);
                Long count = messageMapper.selectCount(typeWrapper);
                messagesByType.put(type, count);
            }
            statistics.put("messagesByType", messagesByType);
            
            log.info("获取聊天统计信息成功");
            return Result.success(statistics);
        } catch (Exception e) {
            log.error("获取聊天统计信息失败", e);
            return Result.error(ErrorCode.ERROR.code(), "获取聊天统计信息失败: " + e.getMessage());
        }
    }

    @GetMapping("/session/{sessionId}/detail")
    @Operation(summary = "获取会话详细信息（管理端）")
    public Result<Map<String, Object>> getSessionDetail(
            @Parameter(description = "会话ID") @PathVariable String sessionId) {
        
        try {
            log.info("管理员查询会话详情: sessionId={}", sessionId);
            
            LambdaQueryWrapper<ChatSession> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(ChatSession::getSessionId, sessionId);
            ChatSession session = sessionMapper.selectOne(wrapper);
            
            if (session == null) {
                return Result.error(ErrorCode.NOT_FOUND.code(), "会话不存在");
            }
            
            Map<String, Object> detail = new HashMap<>();
            detail.put("session", session);
            
            // 获取用户信息
            User userA = userService.getById(session.getUserA());
            User userB = userService.getById(session.getUserB());
            detail.put("userA", userA);
            detail.put("userB", userB);
            
            // 获取消息统计
            LambdaQueryWrapper<ChatMessage> msgWrapper = new LambdaQueryWrapper<>();
            msgWrapper.eq(ChatMessage::getSessionId, sessionId);
            Long messageCount = messageMapper.selectCount(msgWrapper);
            detail.put("messageCount", messageCount);
            
            // 获取未读消息数
            LambdaQueryWrapper<ChatMessage> unreadWrapper = new LambdaQueryWrapper<>();
            unreadWrapper.eq(ChatMessage::getSessionId, sessionId)
                        .eq(ChatMessage::getIsRead, 0);
            Long unreadCount = messageMapper.selectCount(unreadWrapper);
            detail.put("unreadCount", unreadCount);
            
            log.info("获取会话详情成功");
            return Result.success(detail);
        } catch (Exception e) {
            log.error("获取会话详情失败", e);
            return Result.error(ErrorCode.ERROR.code(), "获取会话详情失败: " + e.getMessage());
        }
    }

    @DeleteMapping("/message/{messageId}")
    @Operation(summary = "删除聊天消息（管理端）")
    public Result<Void> deleteMessage(
            @Parameter(description = "消息ID") @PathVariable Long messageId) {
        
        try {
            log.info("管理员删除消息: messageId={}", messageId);
            
            int deleted = messageMapper.deleteById(messageId);
            if (deleted > 0) {
                log.info("删除消息成功");
                return Result.success();
            } else {
                return Result.error(ErrorCode.NOT_FOUND.code(), "消息不存在");
            }
        } catch (Exception e) {
            log.error("删除消息失败", e);
            return Result.error(ErrorCode.ERROR.code(), "删除消息失败: " + e.getMessage());
        }
    }
}