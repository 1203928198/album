package com.example.ht.inbox.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * 信箱消息实体
 */
@Data
@TableName("inbox_item")
public class InboxItem {
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 接收用户ID
     */
    private Long userId;

    /**
     * 发送用户ID，NULL表示系统消息
     */
    private Long senderId;

    /**
     * 消息类型：1-系统通知，2-订单消息，3-聊天消息，4-官方公告
     */
    private Integer itemType;

    /**
     * 公告对象：1-买家公告，2-卖家公告（仅 itemType=4 官方公告使用，其它类型恒为 1）
     */
    private Integer audience;

    /**
     * 业务类型（细分消息来源）
     * system-系统通知, order_status-订单状态变更, order_ship-发货通知,
     * vip_expire-会员到期提醒, commission-佣金通知, benefit-权益开通,
     * chat-聊天, announcement-公告
     */
    private String bizType;

    /**
     * 消息标题
     */
    private String title;

    /**
     * 消息内容
     */
    private String content;

    /**
     * 扩展数据（JSON格式）
     */
    private String extraData;

    /**
     * 关联ID（订单ID、聊天消息ID等）
     */
    private String relatedId;

    /**
     * 是否已读：0-未读，1-已读
     */
    private Integer isRead;

    /**
     * 优先级：1-普通，2-重要，3-紧急
     */
    private Integer priority;

    /**
     * 创建时间
     */
    private Date createTime;

    /**
     * 阅读时间
     */
    private Date readTime;

    /**
     * 过期时间
     */
    private Date expireTime;
}