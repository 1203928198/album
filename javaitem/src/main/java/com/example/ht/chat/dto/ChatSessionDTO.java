package com.example.ht.chat.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(name = "ChatSessionDTO", description = "聊天会话出参")
public class ChatSessionDTO {
    private String sessionId;
    private Long userA;
    private Long userB;
    private Long lastMsgId;
    private String lastMsgTime;
    private Integer unreadA;
    private Integer unreadB;
    
    // 对方用户信息（扩展字段）
    @Schema(description = "对方用户ID")
    private Long otherUserId;
    
    @Schema(description = "对方用户昵称")
    private String otherUserNickname;
    
    @Schema(description = "对方用户头像")
    private String otherUserAvatar;
    
    @Schema(description = "最后一条消息内容")
    private String lastMessageContent;
    
    @Schema(description = "最后一条消息类型")
    private Integer lastMessageType;
    
    @Schema(description = "最后一条消息是否已撤回：0-正常，1-已撤回（此时 lastMessageContent 为 null，预览显示「消息已撤回」）")
    private Integer lastMessageRecalled;
    
    @Schema(description = "当前用户的未读数")
    private Integer myUnreadCount;
    
    // 管理端扩展字段
    @Schema(description = "用户A昵称")
    private String userANickname;
    
    @Schema(description = "用户A头像")
    private String userAAvatar;
    
    @Schema(description = "用户B昵称")
    private String userBNickname;
    
    @Schema(description = "用户B头像")
    private String userBAvatar;
}

