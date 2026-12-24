package com.example.ht.chat.service;

import com.example.ht.chat.dto.ChatSendDTO;
import com.example.ht.chat.dto.ReadDTO;
import com.example.ht.chat.entity.ChatMessage;
import com.example.ht.chat.entity.ChatSession;

import java.util.Date;
import java.util.List;

public interface ChatService {
    /**
     * 发送消息
     */
    String send(Long fromUserId, ChatSendDTO dto);

    /**
     * 获取聊天历史（游标分页）
     */
    List<ChatMessage> history(String sessionId, Long lastId, Integer pageSize);

    /**
     * 获取聊天历史（游标分页，带防刷检查）
     */
    List<ChatMessage> historyWithAntiSpam(Long userId, String sessionId, Long lastId, Integer pageSize);

    /**
     * 获取聊天历史（增强分页，支持多种策略）
     */
    com.example.ht.chat.service.ChatHistoryPagingService.HistoryPageResponse historyEnhanced(
        String sessionId, Long userId, Long lastId, java.util.Date lastTime,
        Integer pageSize, String strategy);

    /**
     * 获取用户会话列表
     */
    List<ChatSession> sessions(Long userId);

    /**
     * 删除（按用户隐藏）会话：只把自己那一侧 hidden 置 1，对方不受影响；同时清零自己的未读数。
     * 对方发来新消息时会话会重新出现（见 send 中的 hidden 复位）。
     *
     * @throws com.example.ht.exception.BusinessException 会话不存在或当前用户不属于该会话
     */
    void hideSession(Long userId, String sessionId);

    /**
     * 标记消息已读
     */
    void read(Long userId, ReadDTO dto);

    /**
     * 获取下一页游标
     */
    Long nextCursor(String sessionId, List<ChatMessage> pageItems);

    /**
     * 获取用户总未读数
     */
    int getTotalUnreadCount(Long userId);

    /**
     * 获取指定时间后的新消息（用于重连补偿）
     */
    List<ChatMessage> getNewMessages(Long userId, Date lastActiveTime);

    /**
     * 批量标记消息已读
     */
    void batchMarkAsRead(Long userId, List<String> serverMsgIds);

    /**
     * 获取会话未读数
     */
    int getSessionUnreadCount(Long userId, String sessionId);

    /**
     * 检查消息是否存在（用于ACK确认）
     */
    boolean messageExists(String serverMsgId);

    /**
     * 撤回消息
     *
     * @param userId  当前登录用户（必须是消息发送者）
     * @param messageId 消息主键 id
     * @return 撤回后的消息实体（已置 isRecalled=1）
     * @throws com.example.ht.exception.BusinessException 消息不存在 / 非本人发送 / 超过撤回时限
     */
    ChatMessage recall(Long userId, Long messageId);
}

