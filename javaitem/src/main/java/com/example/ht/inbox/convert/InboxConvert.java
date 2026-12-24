package com.example.ht.inbox.convert;

import com.example.ht.inbox.dto.InboxItemDTO;
import com.example.ht.inbox.entity.InboxItem;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 信箱数据转换工具
 */
public class InboxConvert {
    
    private static final ThreadLocal<SimpleDateFormat> SDF = ThreadLocal.withInitial(() -> 
            new SimpleDateFormat("yyyy-MM-dd HH:mm:ss"));
    
    private static String formatDate(Date date) {
        return date == null ? null : SDF.get().format(date);
    }
    
    private static String getItemTypeText(Integer itemType) {
        if (itemType == null) return "未知";
        switch (itemType) {
            case 1: return "系统通知";
            case 2: return "订单消息";
            case 3: return "聊天消息";
            case 4: return "官方公告";
            default: return "未知";
        }
    }
    
    private static String getPriorityText(Integer priority) {
        if (priority == null) return "普通";
        switch (priority) {
            case 1: return "普通";
            case 2: return "重要";
            case 3: return "紧急";
            default: return "普通";
        }
    }
    
    public static InboxItemDTO toDTO(InboxItem entity) {
        if (entity == null) {
            return null;
        }
        
        InboxItemDTO dto = new InboxItemDTO();
        dto.setId(entity.getId());
        dto.setSenderId(entity.getSenderId());
        dto.setItemType(entity.getItemType());
        dto.setItemTypeText(getItemTypeText(entity.getItemType()));
        dto.setAudience(entity.getAudience());
        dto.setTitle(entity.getTitle());
        dto.setContent(entity.getContent());
        dto.setExtraData(entity.getExtraData());
        dto.setRelatedId(entity.getRelatedId());
        dto.setIsRead(entity.getIsRead());
        dto.setPriority(entity.getPriority());
        dto.setPriorityText(getPriorityText(entity.getPriority()));
        dto.setCreateTime(formatDate(entity.getCreateTime()));
        dto.setReadTime(formatDate(entity.getReadTime()));
        dto.setExpireTime(formatDate(entity.getExpireTime()));
        
        // TODO: 如果需要发送者昵称，可以在这里查询用户信息
        // dto.setSenderNickname(getSenderNickname(entity.getSenderId()));
        
        return dto;
    }
    
    public static List<InboxItemDTO> toDTOList(List<InboxItem> entities) {
        if (entities == null) {
            return null;
        }
        return entities.stream()
                .map(InboxConvert::toDTO)
                .collect(Collectors.toList());
    }
}