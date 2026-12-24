package com.example.ht.chat.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 「清空/删除会话」入参。
 *
 * <p>与小程序 <code>my-shop/subpages/mailbox/chatList.vue</code> 中
 * <code>this.$post('/chat/session/delete', { sessionId })</code>
 * 的请求形状保持一致，前端无需改动。</p>
 */
@Data
@Schema(name = "ChatSessionDeleteDTO", description = "删除（按用户隐藏）会话入参")
public class ChatSessionDeleteDTO {

    @NotBlank(message = "会话ID不能为空")
    @Schema(description = "会话ID，形如 S{小用户ID}_{大用户ID}", example = "S1_2")
    private String sessionId;
}
