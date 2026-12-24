package com.example.ht.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.example.ht.entity.MessageInfo;

import java.util.List;

/**
 * 消息信息服务接口
 */
public interface MessageInfoService extends IService<MessageInfo> {

    /**
     * 发送消息
     */
    boolean sendMessage(MessageInfo messageInfo);

    /**
     * 发送系统消息
     */
    boolean sendSystemMessage(Long userId, String title, String content,int type);

    /**
     * 分页获取用户消息
     */
    Page<MessageInfo> getUserMessages(Long userId, Integer page, Integer size);

    /**
     * 获取用户某种类型的消息
     */
    List<MessageInfo> getUserMessagesByType(Long userId, Integer messageType);

    /**
     * 获取未读消息数量
     */
    Integer getUnreadCount(Long userId);

    /**
     * 获取某种类型的未读消息数量
     */
    Integer getUnreadCountByType(Long userId, Integer messageType);

    /**
     * 标记消息为已读
     */
    boolean markAsRead(Long userId, Long messageId);

    /**
     * 批量标记消息为已读
     */
    boolean batchMarkAsRead(Long userId, List<Long> messageIds);

    /**
     * 标记所有消息为已读
     */
    boolean markAllAsRead(Long userId);

    /**
     * 删除消息
     */
    boolean deleteMessage(Long userId, Long messageId);

    /**
     * 清理过期消息
     */
    void cleanupExpiredMessages();
}