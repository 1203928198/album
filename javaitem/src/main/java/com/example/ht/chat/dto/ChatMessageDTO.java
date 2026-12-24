package com.example.ht.chat.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(name = "ChatMessageDTO", description = "聊天消息出参")
public class ChatMessageDTO {
    private Long id;
    private String sessionId;
    private Long fromUserId;
    private Long toUserId;
    private String serverMsgId;
    private Integer messageType;
    private String content;
    private String mediaUrl;
    private Integer duration;
    private Integer isRead;
    private String createTime;
    private String readTime;
    /**
     * 是否已撤回：0=正常，1=已撤回。前端据此把气泡替换为「消息已撤回」。
     */
    @Schema(description = "是否已撤回：0-正常，1-已撤回")
    private Integer isRecalled;
    @Schema(description = "撤回时间")
    private String recallTime;
}

