package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 消息信息实体类
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("message_info")
public class MessageInfo implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 接收用户ID
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 发送用户ID，0表示系统消息
     */
    @TableField("sender_id")
    private Long senderId;

    /**
     * 消息类型：1-系统通知，2-订单消息，3-聊天消息，4-官方公告
     */
    @TableField("message_type")
    private Integer messageType;

    /**
     * 消息标题
     */
    @TableField("title")
    private String title;

    /**
     * 消息内容
     */
    @TableField("content")
    private String content;

    /**
     * 是否已读：0-未读，1-已读
     */
    @TableField("is_read")
    private Integer isRead;

    /**
     * 创建时间
     */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 阅读时间
     */
    @TableField("read_time")
    private LocalDateTime readTime;

    // 消息类型枚举
    public enum MessageType {
        SYSTEM_NOTICE(1, "系统通知"),
        ORDER_MESSAGE(2, "订单消息"),
        CHAT_MESSAGE(3, "聊天消息"),
        OFFICIAL_ANNOUNCEMENT(4, "官方公告");

        private final int code;
        private final String desc;

        MessageType(int code, String desc) {
            this.code = code;
            this.desc = desc;
        }

        public int getCode() {
            return code;
        }

        public String getDesc() {
            return desc;
        }

        public static MessageType fromCode(int code) {
            for (MessageType type : values()) {
                if (type.code == code) {
                    return type;
                }
            }
            return SYSTEM_NOTICE;
        }
    }

    // 阅读状态枚举
    public enum ReadStatus {
        UNREAD(0, "未读"),
        READ(1, "已读");

        private final int code;
        private final String desc;

        ReadStatus(int code, String desc) {
            this.code = code;
            this.desc = desc;
        }

        public int getCode() {
            return code;
        }

        public String getDesc() {
            return desc;
        }
    }
}