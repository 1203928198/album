package com.example.ht.chat.service.impl;

import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.ht.chat.dto.ChatSendDTO;
import com.example.ht.chat.dto.ReadDTO;
import com.example.ht.chat.entity.ChatMessage;
import com.example.ht.chat.entity.ChatSession;
import com.example.ht.chat.mapper.ChatMessageMapper;
import com.example.ht.chat.mapper.ChatSessionMapper;
import com.example.ht.chat.service.ChatService;
import com.example.ht.chat.service.ChatHistoryPagingService;
import com.example.ht.chat.service.ChatAntiSpamService;
import com.example.ht.common.ErrorCode;
import com.example.ht.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatServiceImpl implements ChatService {

    private final ChatMessageMapper messageMapper;
    private final ChatSessionMapper sessionMapper;
    private final ChatHistoryPagingService historyPagingService;
    private final ChatAntiSpamService antiSpamService;

    @Transactional(rollbackFor = Exception.class)
    @Override
    public String send(Long fromUserId, ChatSendDTO dto) {
        // 1. 防刷检查
        Map<String, Object> antiSpamParams = new HashMap<>();
        antiSpamParams.put("sessionId", dto.getSessionId());
        antiSpamParams.put("messageType", dto.getMessageType());

        ChatAntiSpamService.RateLimitResult rateLimitResult =
            antiSpamService.checkRateLimit(fromUserId, ChatAntiSpamService.RateLimitType.MESSAGE_SEND, antiSpamParams);

        if (!rateLimitResult.isAllowed()) {
            throw new BusinessException(ErrorCode.CHAT_MESSAGE_RATE_LIMITED,
                "发送频率过快: " + rateLimitResult.getReason());
        }

        // 2. 内容检查（仅对文本消息进行检查）
        if (dto.getMessageType() == 1 && dto.getContent() != null && !dto.getContent().isEmpty()) {
            if (!antiSpamService.checkContentSpam(dto.getContent(), fromUserId)) {
                throw new BusinessException(ErrorCode.CHAT_MESSAGE_SPAM_DETECTED, "消息内容包含敏感信息，无法发送");
            }
        }

        // 3. 重复内容检查（仅对文本消息进行检查）
        String sessionId = dto.getSessionId();
        if (sessionId == null || sessionId.isEmpty()) {
            sessionId = genSessionId(fromUserId, dto.getToUserId());
        }

//        if (dto.getMessageType() == 1 && dto.getContent() != null && !dto.getContent().isEmpty()) {
//            if (antiSpamService.checkDuplicateContent(dto.getContent(), fromUserId, sessionId)) {
//                throw new BusinessException(ErrorCode.CHAT_MESSAGE_DUPLICATE, "请勿发送重复内容");
//            }
//        }

        // 4. 幂等去重
        ChatMessage exists = messageMapper.selectOne(Wrappers.<ChatMessage>lambdaQuery()
                .eq(ChatMessage::getFromUserId, fromUserId)
                .eq(ChatMessage::getClientMsgId, dto.getClientMsgId())
                .last("limit 1"));
        if (exists != null) {
            return exists.getServerMsgId();
        }
        // 使用上方已解析的 sessionId（避免重复声明）
        if (sessionId == null || sessionId.isEmpty()) {
            sessionId = genSessionId(fromUserId, dto.getToUserId());
        }
        String serverMsgId = "MSG" + IdUtil.getSnowflakeNextIdStr();

        // 处理mediaUrl：如果是完整URL，提取带/uploads/的路径
        String mediaUrl = dto.getMediaUrl();
        if (mediaUrl != null) {
            if (mediaUrl.contains("/api/files/")) {
                // 将 /api/files/ 替换为 /uploads/
                // http://192.168.1.3:9999/api/files/chat/... -> /uploads/chat/...
                int index = mediaUrl.indexOf("/api/files/");
                String pathAfterFiles = mediaUrl.substring(index + "/api/files/".length());
                mediaUrl = "/uploads/" + pathAfterFiles;
                log.info("mediaUrl转换: {} -> {}", dto.getMediaUrl(), mediaUrl);
            } else if (!mediaUrl.startsWith("/uploads/")) {
                // 如果既不包含完整URL，也不是以/uploads/开头，则添加/uploads/前缀
                mediaUrl = "/uploads/" + mediaUrl;
                log.info("mediaUrl添加前缀: {} -> {}", dto.getMediaUrl(), mediaUrl);
            }
        }

        ChatMessage m = new ChatMessage();
        m.setSessionId(sessionId);
        m.setFromUserId(fromUserId);
        m.setToUserId(dto.getToUserId());
        m.setClientMsgId(dto.getClientMsgId());
        m.setServerMsgId(serverMsgId);
        m.setMessageType(dto.getMessageType());
        m.setContent(dto.getContent());
        m.setMediaUrl(mediaUrl); // 保存格式: /uploads/chat/media/...
        m.setDuration(dto.getDuration());
        m.setIsRead(0);
        m.setCreateTime(new Date());
        messageMapper.insert(m);

        // 5. 记录防刷操作
        antiSpamService.recordOperation(fromUserId, ChatAntiSpamService.RateLimitType.MESSAGE_SEND, antiSpamParams);

        // 更新或创建会话并维护未读数
        ChatSession sess = sessionMapper.selectOne(Wrappers.<ChatSession>lambdaQuery()
                .eq(ChatSession::getSessionId, sessionId)
                .last("limit 1"));
        if (sess == null) {
            sess = new ChatSession();
            sess.setSessionId(sessionId);
            sess.setUserA(Math.min(fromUserId, dto.getToUserId()));
            sess.setUserB(Math.max(fromUserId, dto.getToUserId()));
            sess.setUnreadA(0); sess.setUnreadB(0);
            sess.setCreateTime(new Date());
            sess.setUpdateTime(new Date());
            sessionMapper.insert(sess);
        }
        sess.setLastMsgId(m.getId());
        sess.setLastMsgTime(new Date());
        if (sess.getUserA().equals(fromUserId)) {
            sess.setUnreadB((sess.getUnreadB() == null ? 0 : sess.getUnreadB()) + 1);
        } else {
            sess.setUnreadA((sess.getUnreadA() == null ? 0 : sess.getUnreadA()) + 1);
        }
        // 新消息让会话重新出现：复位「被隐藏」标记（P0-CHAT「清空会话」修复）
        // 1) 接收方那一侧必须复位：我删掉的会话，对方再发新消息时应重新出现在我的列表里
        // 2) 发送方自己那一侧一并复位：与微信一致（自己删掉会话后主动发起对话，会话回到自己的列表）
        if (sess.getUserA().equals(dto.getToUserId())) {
            sess.setHiddenA(0);
        } else {
            sess.setHiddenB(0);
        }
        if (sess.getUserA().equals(fromUserId)) {
            sess.setHiddenA(0);
        } else {
            sess.setHiddenB(0);
        }
        sess.setUpdateTime(new Date());
        sessionMapper.updateById(sess);
        return serverMsgId;
    }

    @Override
    public List<ChatMessage> history(String sessionId, Long lastId, Integer pageSize) {
        int size = pageSize == null ? 20 : Math.min(pageSize, 100);
        LambdaQueryWrapper<ChatMessage> qw = Wrappers.<ChatMessage>lambdaQuery()
                .eq(ChatMessage::getSessionId, sessionId)
                .orderByDesc(ChatMessage::getId)
                .last("limit " + size);
        if (lastId != null) {
            qw.lt(ChatMessage::getId, lastId);
        }
        return messageMapper.selectList(qw);
    }

    @Override
    public List<ChatMessage> historyWithAntiSpam(Long userId, String sessionId, Long lastId, Integer pageSize) {
        // 防刷检查
        Map<String, Object> antiSpamParams = new HashMap<>();
        antiSpamParams.put("sessionId", sessionId);
        antiSpamParams.put("pageSize", pageSize);

        ChatAntiSpamService.RateLimitResult rateLimitResult =
            antiSpamService.checkRateLimit(userId, ChatAntiSpamService.RateLimitType.HISTORY_FETCH, antiSpamParams);

        if (!rateLimitResult.isAllowed()) {
            throw new BusinessException(ErrorCode.CHAT_HISTORY_RATE_LIMITED,
                "拉取频率过快: " + rateLimitResult.getReason());
        }

        // 记录操作
        antiSpamService.recordOperation(userId, ChatAntiSpamService.RateLimitType.HISTORY_FETCH, antiSpamParams);

        // 执行查询
        return history(sessionId, lastId, pageSize);
    }

    @Override
    public ChatHistoryPagingService.HistoryPageResponse historyEnhanced(
            String sessionId, Long userId, Long lastId, Date lastTime,
            Integer pageSize, String strategy) {

        ChatHistoryPagingService.HistoryPageRequest request =
            new ChatHistoryPagingService.HistoryPageRequest();
        request.setSessionId(sessionId);
        request.setUserId(userId);
        request.setLastId(lastId);
        request.setLastTime(lastTime);
        request.setPageSize(pageSize);

        // 解析策略
        if (strategy != null && !strategy.trim().isEmpty()) {
            try {
                ChatHistoryPagingService.PagingStrategy pagingStrategy =
                    ChatHistoryPagingService.PagingStrategy.valueOf(strategy.toUpperCase());
                request.setStrategy(pagingStrategy);
            } catch (IllegalArgumentException e) {
                log.warn("无效的分页策略: {}, 将使用自动选择", strategy);
            }
        }

        return historyPagingService.getHistoryPage(request);
    }

    @Override
    public Long nextCursor(String sessionId, List<ChatMessage> pageItems) {
        if (pageItems == null || pageItems.isEmpty()) return null;
        // 由于倒序查询，下一页游标取当前最后一条的ID
        return pageItems.get(pageItems.size() - 1).getId();
    }

    @Override
    public List<ChatSession> sessions(Long userId) {
        // 过滤自己那侧已「删除」（隐藏）的会话：hidden_a / hidden_b 由 V20260921 迁移新增
        List<ChatSession> sessions = sessionMapper.selectList(Wrappers.<ChatSession>lambdaQuery()
                .apply(ChatSessionMapper.VISIBLE_SESSION_PREDICATE, userId)
                .orderByDesc(ChatSession::getLastMsgTime));

        log.info("用户{}的会话列表，共{}个会话", userId, sessions.size());
        return sessions;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void hideSession(Long userId, String sessionId) {
        if (sessionId == null || sessionId.trim().isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "会话ID不能为空");
        }
        String sid = sessionId.trim();
        ChatSession sess = sessionMapper.selectOne(Wrappers.<ChatSession>lambdaQuery()
                .eq(ChatSession::getSessionId, sid)
                .last("limit 1"));
        if (sess == null) {
            throw new BusinessException(ErrorCode.CHAT_SESSION_NOT_FOUND, "会话不存在");
        }
        boolean isA = sess.getUserA() != null && sess.getUserA().equals(userId);
        boolean isB = sess.getUserB() != null && sess.getUserB().equals(userId);
        if (!isA && !isB) {
            // 不属于自己的会话一律拒绝，避免越权隐藏他人会话
            throw new BusinessException(ErrorCode.FORBIDDEN, "无权操作该会话");
        }

        // 只改自己那一侧：hidden=1 并对自己的未读数清零（与"删除会话"语义一致），
        // 对方的 hidden 与未读数完全不受影响；不做物理删除，历史消息全部保留。
        UpdateWrapper<ChatSession> uw = new UpdateWrapper<>();
        uw.eq("id", sess.getId());
        if (isA) {
            uw.set("hidden_a", 1).set("unread_a", 0);
        } else {
            uw.set("hidden_b", 1).set("unread_b", 0);
        }
        uw.set("update_time", new Date());
        sessionMapper.update(null, uw);

        log.info("用户{}删除(隐藏)会话: sessionId={}, 归属侧={}", userId, sid, isA ? "A" : "B");
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void read(Long userId, ReadDTO dto) {
        ChatSession sess = sessionMapper.selectOne(Wrappers.<ChatSession>lambdaQuery()
                .eq(ChatSession::getSessionId, dto.getSessionId())
                .last("limit 1"));
        if (sess == null) {
            // 会话不存在时静默处理，不抛出异常
            log.info("会话不存在，静默处理: sessionId={}, userId={}", dto.getSessionId(), userId);
            return;
        }
        if (sess.getUserA().equals(userId)) {
            sess.setUnreadA(0);
        } else if (sess.getUserB().equals(userId)) {
            sess.setUnreadB(0);
        } else {
            // 用户无权限操作此会话时也静默处理
            log.info("用户无权限操作此会话: sessionId={}, userId={}", dto.getSessionId(), userId);
            return;
        }
        sess.setUpdateTime(new Date());
        sessionMapper.updateById(sess);
    }

    private String genSessionId(Long a, Long b) {
        long u1 = Math.min(a, b);
        long u2 = Math.max(a, b);
        return "S" + u1 + "_" + u2;
    }

    @Override
    public int getTotalUnreadCount(Long userId) {
        try {
            // 排除自己那侧已隐藏的会话，避免"清空会话后仍有红点"
            List<ChatSession> sessions = sessionMapper.selectList(Wrappers.<ChatSession>lambdaQuery()
                    .apply(ChatSessionMapper.VISIBLE_SESSION_PREDICATE, userId));
            return sessions.stream()
                    .mapToInt(s -> {
                        if (s.getUserA().equals(userId)) {
                            return s.getUnreadA() == null ? 0 : s.getUnreadA();
                        } else {
                            return s.getUnreadB() == null ? 0 : s.getUnreadB();
                        }
                    })
                    .sum();
        } catch (Exception e) {
            log.error("获取总未读数失败: userId={}", userId, e);
            throw new BusinessException(ErrorCode.CHAT_UNREAD_COUNT_FAILED, "获取未读数失败");
        }
    }

    @Override
    public List<ChatMessage> getNewMessages(Long userId, Date lastActiveTime) {
        try {
            return messageMapper.selectList(Wrappers.<ChatMessage>lambdaQuery()
                    .eq(ChatMessage::getToUserId, userId)
                    .gt(ChatMessage::getCreateTime, lastActiveTime)
                    .orderByAsc(ChatMessage::getCreateTime));
        } catch (Exception e) {
            log.error("获取新消息失败: userId={}, lastActiveTime={}", userId, lastActiveTime, e);
            throw new BusinessException(ErrorCode.CHAT_MESSAGE_NOT_FOUND, "获取新消息失败");
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void batchMarkAsRead(Long userId, List<String> serverMsgIds) {
        if (serverMsgIds == null || serverMsgIds.isEmpty()) {
            return;
        }
        try {
            // 批量更新消息已读状态（避免lambda缓存问题，使用列名）
            UpdateWrapper<ChatMessage> uw = new UpdateWrapper<>();
            uw.set("is_read", 1)
              .set("read_time", new Date())
              .in("server_msg_id", serverMsgIds)
              .eq("to_user_id", userId);
            messageMapper.update(null, uw);

            // 更新对应会话的未读数（需要重新计算）
            List<ChatMessage> messages = messageMapper.selectList(Wrappers.<ChatMessage>lambdaQuery()
                    .in(ChatMessage::getServerMsgId, serverMsgIds)
                    .eq(ChatMessage::getToUserId, userId));

            for (ChatMessage msg : messages) {
                ChatSession session = sessionMapper.selectOne(Wrappers.<ChatSession>lambdaQuery()
                        .eq(ChatSession::getSessionId, msg.getSessionId()));
                if (session != null) {
                    // 重新计算未读数
                    long unreadCount = messageMapper.selectCount(Wrappers.<ChatMessage>lambdaQuery()
                            .eq(ChatMessage::getSessionId, msg.getSessionId())
                            .eq(ChatMessage::getToUserId, userId)
                            .eq(ChatMessage::getIsRead, 0));
                    if (session.getUserA().equals(userId)) {
                        session.setUnreadA((int) unreadCount);
                    } else {
                        session.setUnreadB((int) unreadCount);
                    }
                    session.setUpdateTime(new Date());
                    sessionMapper.updateById(session);
                }
            }
        } catch (Exception e) {
            log.error("批量标记已读失败: userId={}, serverMsgIds={}", userId, serverMsgIds, e);
            throw new BusinessException(ErrorCode.CHAT_READ_RECEIPT_FAILED, "批量标记已读失败");
        }
    }

    @Override
    public int getSessionUnreadCount(Long userId, String sessionId) {
        try {
            ChatSession session = sessionMapper.selectOne(Wrappers.<ChatSession>lambdaQuery()
                    .eq(ChatSession::getSessionId, sessionId));
            if (session == null) {
                return 0;
            }
            if (session.getUserA().equals(userId)) {
                return session.getUnreadA() == null ? 0 : session.getUnreadA();
            } else if (session.getUserB().equals(userId)) {
                return session.getUnreadB() == null ? 0 : session.getUnreadB();
            }
            return 0;
        } catch (Exception e) {
            log.error("获取会话未读数失败: userId={}, sessionId={}", userId, sessionId, e);
            throw new BusinessException(ErrorCode.CHAT_UNREAD_COUNT_FAILED, "获取会话未读数失败");
        }
    }

    @Override
    public boolean messageExists(String serverMsgId) {
        try {
            return messageMapper.selectCount(Wrappers.<ChatMessage>lambdaQuery()
                    .eq(ChatMessage::getServerMsgId, serverMsgId)) > 0;
        } catch (Exception e) {
            log.error("检查消息是否存在失败: serverMsgId={}", serverMsgId, e);
            throw new BusinessException(ErrorCode.CHAT_MESSAGE_NOT_FOUND, "检查消息是否存在失败");
        }
    }

    /**
     * 消息可撤回的时间窗口：2 分钟（与微信一致）。
     */
    private static final long RECALL_WINDOW_MILLIS = 2 * 60 * 1000L;

    /**
     * 撤回消息
     *
     * 并发/重复撤回：用 `is_recalled = 0` 作为乐观条件更新，已撤回的消息再次撤回直接返回当前快照，
     * 不报错（用户重复点「撤回」或两端同时撤回都能幂等收敛）
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
    public ChatMessage recall(Long userId, Long messageId) {
        if (userId == null || messageId == null) {
            throw new BusinessException(ErrorCode.CHAT_MESSAGE_RECALL_FAILED, "参数不完整，无法撤回");
        }

        ChatMessage msg = messageMapper.selectById(messageId);
        if (msg == null) {
            throw new BusinessException(ErrorCode.CHAT_MESSAGE_NOT_FOUND, "消息不存在或已被删除");
        }
        if (!userId.equals(msg.getFromUserId())) {
            throw new BusinessException(ErrorCode.CHAT_MESSAGE_RECALL_DENIED, "只能撤回自己发送的消息");
        }
        // 已经撤回过的直接返回，保证幂等（不重复扣未读数）
        if (msg.getIsRecalled() != null && msg.getIsRecalled() == 1) {
            return msg;
        }

        Date createTime = msg.getCreateTime();
        if (createTime != null && System.currentTimeMillis() - createTime.getTime() > RECALL_WINDOW_MILLIS) {
            throw new BusinessException(ErrorCode.CHAT_MESSAGE_RECALL_EXPIRED, "超过2分钟的消息不能撤回");
        }

        Date now = new Date();
        // 避免并发撤回时重复扣减未读数。
        UpdateWrapper<ChatMessage> uw = new UpdateWrapper<>();
        uw.eq("id", messageId)
          .eq("is_recalled", 0)
          .set("is_recalled", 1)
          .set("recall_time", now)
          .set("content", null)
          .set("media_url", null)
          .set("duration", null);
        int updated = messageMapper.update(null, uw);

        // 未撤回成功（另一并发请求已撤回）→ 收敛为「已撤回」快照，不做后续扣减
        if (updated <= 0) {
            ChatMessage latest = messageMapper.selectById(messageId);
            return latest != null ? latest : msg;
        }

        // 接收方未读数校正：只在「对方还没读这条」时扣 1，且不小于 0
        Long toUserId = msg.getToUserId();
        if (toUserId != null && (msg.getIsRead() == null || msg.getIsRead() == 0)) {
            ChatSession sess = sessionMapper.selectOne(Wrappers.<ChatSession>lambdaQuery()
                    .eq(ChatSession::getSessionId, msg.getSessionId())
                    .last("limit 1"));
            if (sess != null) {
                boolean receiverIsA = sess.getUserA() != null && sess.getUserA().equals(toUserId);
                int current = receiverIsA
                        ? (sess.getUnreadA() == null ? 0 : sess.getUnreadA())
                        : (sess.getUnreadB() == null ? 0 : sess.getUnreadB());
                UpdateWrapper<ChatSession> suw = new UpdateWrapper<>();
                suw.eq("id", sess.getId());
                if (receiverIsA) {
                    suw.set("unread_a", Math.max(0, current - 1));
                } else {
                    suw.set("unread_b", Math.max(0, current - 1));
                }
                suw.set("update_time", now);
                sessionMapper.update(null, suw);
            }
        }

        // 返回撤回后的完整快照，供接口直接下发 / WS 广播
        ChatMessage recalled = messageMapper.selectById(messageId);
        return recalled != null ? recalled : msg;
    }
}
