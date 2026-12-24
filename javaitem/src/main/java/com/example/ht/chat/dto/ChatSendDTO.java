package com.example.ht.chat.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Data
public class ChatSendDTO {
    @NotNull
    private Long toUserId;
    @NotBlank
    private String clientMsgId;
    @NotNull
    private Integer messageType; // 1文字2图片...
    private String content;
    private String mediaUrl;
    private Integer duration;
    private String sessionId; // 可选
}

