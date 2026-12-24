package com.example.ht.chat.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

@Data
@TableName("chat_message")
public class ChatMessage {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String sessionId;
    private Long fromUserId;
    private Long toUserId;
    private String clientMsgId;
    private String serverMsgId;
    private Integer messageType; // 1文字2图片3视频4语音
    private String content;
    private String mediaUrl;
    private Integer duration;
    private Integer isRead;
    private Date createTime;
    private Date readTime;
    /**
     * 是否已撤回：0=正常，1=已撤回。
     * 由 V20261022__chat_message_add_recall.sql 添加，NOT NULL DEFAULT 0。
     */
    private Integer isRecalled;
    /**
     * 撤回时间，NULL 表示未撤回。
     */
    private Date recallTime;
}

