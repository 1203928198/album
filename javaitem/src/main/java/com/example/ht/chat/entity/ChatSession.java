package com.example.ht.chat.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

@Data
@TableName("chat_session")
public class ChatSession {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String sessionId;
    private Long userA;
    private Long userB;
    private Long lastMsgId;
    private Date lastMsgTime;
    private Integer unreadA;
    private Integer unreadB;
    /**
     * 用户A侧是否已"删除"（隐藏）该会话：0=正常显示，1=已隐藏（仅对A隐藏，不影响B）。
     * 由 V20260921__chat_session_hidden_flags.sql 添加，NOT NULL DEFAULT 0。
     */
    private Integer hiddenA;
    /**
     * 用户B侧是否已"删除"（隐藏）该会话：0=正常显示，1=已隐藏（仅对B隐藏，不影响A）。
     */
    private Integer hiddenB;
    private Date createTime;
    private Date updateTime;
}

