package com.example.ht.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.entity.MessageInfo;
import com.example.ht.mapper.MessageInfoMapper;
import com.example.ht.service.MessageInfoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

import static com.example.ht.entity.MessageInfo.MessageType.SYSTEM_NOTICE;

@Slf4j
@Service
@RequiredArgsConstructor
public class MessageInfoServiceImpl extends ServiceImpl<MessageInfoMapper, MessageInfo> implements MessageInfoService {

    private final MessageInfoMapper messageInfoMapper;

    @Override
    @Transactional
    public boolean sendMessage(MessageInfo messageInfo) {
        try {
            if (messageInfo.getSenderId() == null) {
                messageInfo.setSenderId(0L); // 默认系统发送
            }
            if (messageInfo.getIsRead() == null) {
                messageInfo.setIsRead(MessageInfo.ReadStatus.UNREAD.getCode());
            }
            return save(messageInfo);
        } catch (Exception e) {
            log.error("发送消息失败: {}", e.getMessage(), e);
            return false;
        }
    }

    @Override
    public boolean sendSystemMessage(Long userId, String title, String content,int type) {
        MessageInfo message = new MessageInfo()
                .setUserId(userId)
                .setSenderId(0L)
                .setMessageType(type)
                .setTitle(title)
                .setContent(content)
                .setIsRead(MessageInfo.ReadStatus.UNREAD.getCode());
        return sendMessage(message);
    }

    @Override
    public Page<MessageInfo> getUserMessages(Long userId, Integer page, Integer size) {
        Page<MessageInfo> pageParam = new Page<>(page, size);
        return messageInfoMapper.selectByUserId(pageParam, userId);
    }

    @Override
    public List<MessageInfo> getUserMessagesByType(Long userId, Integer messageType) {
        return messageInfoMapper.selectByUserIdAndType(userId, messageType);
    }

    @Override
    public Integer getUnreadCount(Long userId) {
        return messageInfoMapper.countUnreadMessages(userId);
    }

    @Override
    public Integer getUnreadCountByType(Long userId, Integer messageType) {
        return messageInfoMapper.countUnreadMessagesByType(userId, messageType);
    }

    @Override
    @Transactional
    public boolean markAsRead(Long userId, Long messageId) {
        try {
            MessageInfo message = getById(messageId);
            if (message != null && message.getUserId().equals(userId)) {
                message.setIsRead(MessageInfo.ReadStatus.READ.getCode());
                message.setReadTime(LocalDateTime.now());
                return updateById(message);
            }
            return false;
        } catch (Exception e) {
            log.error("标记消息为已读失败: {}", e.getMessage(), e);
            return false;
        }
    }

    @Override
    @Transactional
    public boolean batchMarkAsRead(Long userId, List<Long> messageIds) {
        try {
            int affected = messageInfoMapper.batchMarkAsRead(userId, messageIds);
            return affected > 0;
        } catch (Exception e) {
            log.error("批量标记消息为已读失败: {}", e.getMessage(), e);
            return false;
        }
    }

    @Override
    @Transactional
    public boolean markAllAsRead(Long userId) {
        try {
            int affected = messageInfoMapper.markAllAsRead(userId);
            return affected > 0;
        } catch (Exception e) {
            log.error("标记所有消息为已读失败: {}", e.getMessage(), e);
            return false;
        }
    }

    @Override
    @Transactional
    public boolean deleteMessage(Long userId, Long messageId) {
        try {
            MessageInfo message = getById(messageId);
            if (message != null && message.getUserId().equals(userId)) {
                return removeById(messageId);
            }
            return false;
        } catch (Exception e) {
            log.error("删除消息失败: {}", e.getMessage(), e);
            return false;
        }
    }

    @Override
    @Scheduled(cron = "0 0 2 * * ?") // 每天凌晨2点执行
    public void cleanupExpiredMessages() {
        int days = 30; // 默认清理30天前的消息
        try {
            LocalDateTime expireTime = LocalDateTime.now().minusDays(days);
            int deleted = messageInfoMapper.deleteExpiredMessages(expireTime);
            log.info("清理了 {} 条过期消息", deleted);
        } catch (Exception e) {
            log.error("清理过期消息失败: {}", e.getMessage(), e);
        }
    }
}