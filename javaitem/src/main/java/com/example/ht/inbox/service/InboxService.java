package com.example.ht.inbox.service;

import com.example.ht.common.PageResult;
import com.example.ht.inbox.dto.InboxItemDTO;
import com.example.ht.inbox.dto.InboxItemOrderDTO;
import com.example.ht.inbox.dto.InboxQueryDTO;
import com.example.ht.inbox.entity.InboxItem;

import java.util.List;

/**
 * 信箱服务接口
 */
public interface InboxService {
    
    /**
     * 分页查询用户信箱消息
     */

    /**
     * 分页查询用户信箱消息
     */
    PageResult<InboxItemDTO> getInboxItems(Long userId, InboxQueryDTO queryDTO);

    /**
     * 获取信箱统计信息
     *
     * @param audience 公告对象（可选，1=买家公告 2=卖家公告）。
     *                 仅在 item_type=4（官方公告）的未读数上生效；null 表示不过滤，与改动前一致。
     */
    Object getInboxStats(Long userId, Integer audience);

    /**
     * 按类型获取未读消息数
     *
     * @param audience 公告对象（可选，1=买家公告 2=卖家公告）。
     *                 仅在 itemType=4（官方公告）时生效；null 表示不过滤，与改动前一致。
     */
    int getUnreadCountByType(Long userId, Integer itemType, Integer audience);

    /**
     * 标记消息已读
     */
    void markAsRead(Long userId, List<Long> ids);

    /**
     * 删除消息
     */
    void deleteItems(Long userId, List<Long> ids);
    /**
     * 创建系统通知
     */
    Long createSystemNotification(Long userId, String title, String content, Integer priority);

    /**
     * 创建系统通知（指定业务类型）
     */
    Long createSystemNotification(Long userId, String title, String content, Integer priority, String bizType);

    /**
     * 创建订单消息
     */
    Long createOrderMessage(Long userId, String title, String content, String orderNo, Integer priority);

    /**
     * 创建订单消息（指定业务类型）
     */
    Long createOrderMessage(Long userId, String title, String content, String orderNo, Integer priority, String bizType);

    /**
     * 创建聊天消息通知
     */
    Long createChatNotification(Long userId, Long senderId, String title, String content, String sessionId);

    /**
     * 创建官方公告（默认按买家公告处理）
     */
    Long createAnnouncement(Long userId, String title, String content, Integer priority);

    /**
     * 创建官方公告（指定公告对象）
     *
     * @param audience 公告对象：1=买家公告，2=卖家公告；为空时按买家公告处理
     */
    Long createAnnouncement(Long userId, String title, String content, Integer priority, Integer audience);


    /**
     * 批量创建消息
     */
    void batchCreateMessages(List<InboxItem> items);

    /**
     * 获取未读消息数
     */
    int getUnreadCount(Long userId);

    /**
     * 清理过期消息
     */
    int cleanExpiredItems();
    /**
     * 异步发送消息
     */
    void asyncSendMessage(InboxItem message);

    /**
     * 获取订单消息
     * @param userId 用户id
     * @return 结果
     */
    PageResult<InboxItemOrderDTO> findOrderMessage(Long userId, InboxQueryDTO query);
}