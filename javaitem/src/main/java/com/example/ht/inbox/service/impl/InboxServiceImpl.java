package com.example.ht.inbox.service.impl;

import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.common.PageResult;
import com.example.ht.entity.OrderInfo;
import com.example.ht.inbox.convert.InboxConvert;
import com.example.ht.inbox.dto.InboxItemDTO;
import com.example.ht.inbox.dto.InboxItemOrderDTO;
import com.example.ht.inbox.dto.InboxQueryDTO;
import com.example.ht.inbox.entity.InboxItem;
import com.example.ht.inbox.mapper.InboxMapper;
import com.example.ht.inbox.service.InboxService;
import com.example.ht.mapper.OrderInfoMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * 信箱服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InboxServiceImpl implements InboxService {
    
    private final InboxMapper inboxMapper;

    private final OrderInfoMapper orderInfoMapper;

    /**
     * ✅ P0 #10修复：添加搜索功能
     * 支持通过关键词搜索标题和内容
     */
    @Override
    public PageResult<InboxItemDTO> getInboxItems(Long userId, InboxQueryDTO queryDTO) {
        Integer page = queryDTO.getPage() != null ? queryDTO.getPage() : 1;
        Integer size = queryDTO.getSize() != null ? queryDTO.getSize() : 20;

        // 需求 50.1-4（缺口2）：官方公告(itemType=4)按「公告对象」过滤，买家只看买家公告、卖家只看卖家公告。
        // 仅在调用方显式传入 audience 时生效；不传时不做任何过滤，结果与改动前完全一致（兼容老客户端）。
        boolean filterByAudience = queryDTO.getAudience() != null
                && queryDTO.getItemType() != null
                && queryDTO.getItemType() == 4;

        LambdaQueryWrapper<InboxItem> wrapper = Wrappers.<InboxItem>lambdaQuery()
                .eq(userId != null, InboxItem::getUserId, userId)  // 只有userId不为null时才添加此条件
                .eq(queryDTO.getItemType() != null, InboxItem::getItemType, queryDTO.getItemType())
                .eq(queryDTO.getIsRead() != null, InboxItem::getIsRead, queryDTO.getIsRead())
                .eq(queryDTO.getPriority() != null, InboxItem::getPriority, queryDTO.getPriority())
                .eq(filterByAudience, InboxItem::getAudience, queryDTO.getAudience())
                // ✅ P0 #10修复：添加关键词搜索（搜索标题或内容）
                .and(StringUtils.isNotBlank(queryDTO.getKeyword()), w -> w
                        .like(InboxItem::getTitle, queryDTO.getKeyword())
                        .or()
                        .like(InboxItem::getContent, queryDTO.getKeyword()))
                .orderByDesc(InboxItem::getPriority)
                .orderByDesc(InboxItem::getCreateTime);

        IPage<InboxItem> pageObj = new Page<>(page, size);
        IPage<InboxItem> result = inboxMapper.selectPage(pageObj, wrapper);

        List<InboxItemDTO> dtoList = InboxConvert.toDTOList(result.getRecords());

        log.debug("[信箱查询] userId={}, keyword={}, itemType={}, total={}",
                userId, queryDTO.getKeyword(), queryDTO.getItemType(), result.getTotal());

        return new PageResult<>(dtoList, result.getTotal(), page, size);
    }

    @Override
    public Object getInboxStats(Long userId, Integer audience) {
        // 需求 50.1-4（缺口2）：官方公告(item_type=4)的未读数同样按「公告对象」过滤，
        // 口径与 /inbox/list 一致：只有显式传入 audience 时才过滤，不传＝不过滤（与改动前逐字一致）。
        // 过滤只作用于 announcementUnreadCount，totalCount/unreadCount/其它分类未读数完全不变。
        Map<String, Object> stats = inboxMapper.getUserInboxStats(userId, audience);
        Map<String, Object> result = new HashMap<>();
        result.put("totalCount", getIntValue(stats, "totalCount"));
        result.put("unreadCount", getIntValue(stats, "unreadCount"));
        result.put("systemUnreadCount", getIntValue(stats, "systemUnreadCount"));
        result.put("orderUnreadCount", getIntValue(stats, "orderUnreadCount"));
        result.put("chatUnreadCount", getIntValue(stats, "chatUnreadCount"));
        result.put("announcementUnreadCount", getIntValue(stats, "announcementUnreadCount"));
        return result;
    }

    @Override
    public int getUnreadCountByType(Long userId, Integer itemType, Integer audience) {
        // 与 getInboxItems 同一口径：仅当 itemType=4（官方公告）且显式传入 audience 时才过滤；
        // 条件为 false 时 MyBatis-Plus 不会拼接该条件，因此不传 audience 时与改动前逐字一致。
        boolean filterByAudience = audience != null
                && itemType != null
                && itemType == 4;
        return Math.toIntExact(inboxMapper.selectCount(Wrappers.<InboxItem>lambdaQuery()
                .eq(InboxItem::getUserId, userId)
                .eq(InboxItem::getItemType, itemType)
                .eq(InboxItem::getIsRead, 0)
                .eq(filterByAudience, InboxItem::getAudience, audience)));
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void markAsRead(Long userId, List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        inboxMapper.batchMarkAsRead(userId, ids);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void deleteItems(Long userId, List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        inboxMapper.delete(Wrappers.<InboxItem>lambdaQuery()
                .eq(InboxItem::getUserId, userId)
                .in(InboxItem::getId, ids));
    }

    @Override
    @Async("taskExecutor")
    public void asyncSendMessage(InboxItem message) {
        if (message.getId() == null) {
            message.setId(IdUtil.getSnowflakeNextId());
        }
        if (message.getCreateTime() == null) {
            message.setCreateTime(new Date());
        }
        if (message.getIsRead() == null) {
            message.setIsRead(0);
        }
        if (message.getPriority() == null) {
            message.setPriority(1);
        }
        if (message.getBizType() == null) {
            message.setBizType("system");
        }

        inboxMapper.insert(message);
        log.info("异步发送消息成功，消息ID: {}", message.getId());
    }

    @Override
    public Long createSystemNotification(Long userId, String title, String content, Integer priority) {
        return createSystemNotification(userId, title, content, priority, "system");
    }

    @Override
    public Long createSystemNotification(Long userId, String title, String content, Integer priority, String bizType) {
        InboxItem item = new InboxItem();
        item.setUserId(userId);
        item.setSenderId(null);
        item.setItemType(1);
        item.setBizType(bizType);
        item.setTitle(title);
        item.setContent(content);
        item.setPriority(priority != null ? priority : 1);

        asyncSendMessage(item);
        return item.getId();
    }

    @Override
    public Long createOrderMessage(Long userId, String title, String content, String orderNo, Integer priority) {
        return createOrderMessage(userId, title, content, orderNo, priority, "order_status");
    }

    @Override
    public Long createOrderMessage(Long userId, String title, String content, String orderNo, Integer priority, String bizType) {
        InboxItem item = new InboxItem();
        item.setUserId(userId);
        item.setSenderId(null);
        item.setItemType(2);
        item.setBizType(bizType);
        item.setTitle(title);
        item.setContent(content);
        item.setRelatedId(orderNo);
        item.setPriority(priority != null ? priority : 1);

        asyncSendMessage(item);
        return item.getId();
    }

    @Override
    public Long createChatNotification(Long userId, Long senderId, String title, String content, String sessionId) {
        InboxItem item = new InboxItem();
        item.setUserId(userId);
        item.setSenderId(senderId);
        item.setItemType(3);
        item.setBizType("chat");
        item.setTitle(title);
        item.setContent(content);
        item.setExtraData(sessionId);
        item.setPriority(1);

        asyncSendMessage(item);
        return item.getId();
    }

    @Override
    public Long createAnnouncement(Long userId, String title, String content, Integer priority) {
        return createAnnouncement(userId, title, content, priority, 1);
    }

    @Override
    public Long createAnnouncement(Long userId, String title, String content, Integer priority, Integer audience) {
        InboxItem item = new InboxItem();
        item.setUserId(userId);
        item.setSenderId(null);
        item.setItemType(4);
        item.setBizType("announcement");
        // 公告对象缺省按买家公告处理（1=买家，2=卖家），与 admin_article.audience 语义一致
        item.setAudience(audience != null ? audience : 1);
        item.setTitle(title);
        item.setContent(content);
        item.setPriority(priority != null ? priority : 2);

        asyncSendMessage(item);
        return item.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void batchCreateMessages(List<InboxItem> items) {
        if (items == null || items.isEmpty()) {
            return;
        }
        Date now = new Date();
        for (InboxItem item : items) {
            if (item.getCreateTime() == null) {
                item.setCreateTime(now);
            }
            if (item.getIsRead() == null) {
                item.setIsRead(0);
            }
            if (item.getPriority() == null) {
                item.setPriority(1);
            }
            if (item.getBizType() == null) {
                item.setBizType("system");
            }
            if (item.getId() == null) {
                item.setId(IdUtil.getSnowflakeNextId());
            }
            inboxMapper.insert(item);
        }
    }

    @Override
    public int getUnreadCount(Long userId) {
        return Math.toIntExact(inboxMapper.selectCount(Wrappers.<InboxItem>lambdaQuery()
                .eq(InboxItem::getUserId, userId)
                .eq(InboxItem::getIsRead, 0)));
    }

    @Override
    public int cleanExpiredItems() {
        return inboxMapper.cleanExpiredItems();
    }

    private Integer getIntValue(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        return 0;
    }

    @Override
    public PageResult<InboxItemOrderDTO> findOrderMessage(Long userId, InboxQueryDTO query) {
        int page = query.getPage() != null ? query.getPage() : 1;
        int size = query.getSize() != null ? query.getSize() : 20;
        
        log.info("查询订单消息, userId: {}, page: {}, size: {}, itemType: {}", userId, page, size, query.getItemType());

        LambdaQueryWrapper<InboxItem> wrapper = Wrappers.<InboxItem>lambdaQuery()
                .eq(InboxItem::getUserId, userId)
                .eq(query.getItemType() != null, InboxItem::getItemType, 2)
                .eq(query.getIsRead() != null, InboxItem::getIsRead, query.getIsRead())
                .eq(query.getPriority() != null, InboxItem::getPriority, query.getPriority())
                .orderByDesc(InboxItem::getPriority)
                .orderByDesc(InboxItem::getCreateTime);
        IPage<InboxItem> pageObj = new Page<>(page, size);
        IPage<InboxItem> result = inboxMapper.selectPage(pageObj, wrapper);
        
        log.info("查询到 {} 条记录, 总数: {}", result.getRecords().size(), result.getTotal());

        List<InboxItemDTO> dtoList = InboxConvert.toDTOList(result.getRecords());

        List<InboxItemOrderDTO> list = new ArrayList<>();
        for (InboxItemDTO inboxItem : dtoList) {
            InboxItemOrderDTO inboxItemOrder = JSON.parseObject(JSON.toJSONString(inboxItem), InboxItemOrderDTO.class);
            if (StringUtils.isNotEmpty(inboxItem.getRelatedId())) {
                try {
                    OrderInfo order = orderInfoMapper.selectByOrderNo(inboxItem.getRelatedId());
                    if (order != null && StringUtils.isNotEmpty(order.getProductImage())) {
                        // 处理商品图片，可能是JSON数组格式
                        String productImage = order.getProductImage();
                        if (productImage.startsWith("[") && productImage.endsWith("]")) {
                            // 如果是JSON数组格式，直接使用（前端会解析）
                            inboxItemOrder.setProductImage(productImage);
                        } else {
                            // 如果是单个图片URL，包装成数组格式
                            inboxItemOrder.setProductImage("[\"" + productImage + "\"]");
                        }
                    } else {
                        // 设置默认商品图片
                        inboxItemOrder.setProductImage("[\"https://static.adidas.com.cn/t395/8c1174fbb495429f9ff3013f0a78df94.jpg?im=Resize=(500,500)\"]");
                    }
                } catch (Exception e) {
                    log.warn("获取订单商品图片失败, orderNo: {}, error: {}", inboxItem.getRelatedId(), e.getMessage());
                    // 设置默认商品图片
                    inboxItemOrder.setProductImage("[\"https://static.adidas.com.cn/t395/8c1174fbb495429f9ff3013f0a78df94.jpg?im=Resize=(500,500)\"]");
                }
            } else {
                // 设置默认商品图片
                inboxItemOrder.setProductImage("[\"https://static.adidas.com.cn/t395/8c1174fbb495429f9ff3013f0a78df94.jpg?im=Resize=(500,500)\"]");
            }
            list.add(inboxItemOrder);
        }
        return new PageResult<>(list, result.getTotal(), page, size);
    }
}