package com.example.ht.chat.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Data
public class ReadDTO {
    @NotBlank
    private String sessionId;
    private Long lastReadMessageId; // server-side id
}

