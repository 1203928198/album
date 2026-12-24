package com.example.ht.chat.convert;

import com.example.ht.chat.dto.ChatMessageDTO;
import com.example.ht.chat.dto.ChatSessionDTO;
import com.example.ht.chat.entity.ChatMessage;
import com.example.ht.chat.entity.ChatSession;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

public class ChatConvert {
    private static final ThreadLocal<SimpleDateFormat> SDF = ThreadLocal.withInitial(() -> new SimpleDateFormat("yyyy-MM-dd HH:mm:ss"));

    private static String fmt(Date d) { return d == null ? null : SDF.get().format(d); }

    public static ChatMessageDTO toDTO(ChatMessage m) {
        ChatMessageDTO dto = new ChatMessageDTO();
        dto.setId(m.getId());
        dto.setSessionId(m.getSessionId());
        dto.setFromUserId(m.getFromUserId());
        dto.setToUserId(m.getToUserId());
        dto.setServerMsgId(m.getServerMsgId());
        dto.setMessageType(m.getMessageType());
        dto.setContent(m.getContent());
        dto.setMediaUrl(m.getMediaUrl());
        dto.setDuration(m.getDuration());
        dto.setIsRead(m.getIsRead());
        dto.setCreateTime(fmt(m.getCreateTime()));
        dto.setReadTime(fmt(m.getReadTime()));
        // 消息撤回：撤回后内容/媒体一律不出网，只下发给前端一个「已撤回」标记，
        // 避免老数据（未清空的）在客户端被还原出来。
        boolean recalled = m.getIsRecalled() != null && m.getIsRecalled() == 1;
        dto.setIsRecalled(recalled ? 1 : 0);
        dto.setRecallTime(fmt(m.getRecallTime()));
        if (recalled) {
            dto.setContent(null);
            dto.setMediaUrl(null);
            dto.setDuration(null);
        }
        return dto;
    }

    public static List<ChatMessageDTO> toMessageDTOs(List<ChatMessage> list) {
        return list.stream().map(ChatConvert::toDTO).collect(Collectors.toList());
    }

    public static ChatSessionDTO toDTO(ChatSession s) {
        ChatSessionDTO dto = new ChatSessionDTO();
        dto.setSessionId(s.getSessionId());
        dto.setUserA(s.getUserA());
        dto.setUserB(s.getUserB());
        dto.setLastMsgId(s.getLastMsgId());
        dto.setLastMsgTime(fmt(s.getLastMsgTime()));
        dto.setUnreadA(s.getUnreadA());
        dto.setUnreadB(s.getUnreadB());
        return dto;
    }

    public static List<ChatSessionDTO> toSessionDTOs(List<ChatSession> list) {
        return list.stream().map(ChatConvert::toDTO).collect(Collectors.toList());
    }
}

