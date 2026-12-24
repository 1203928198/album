package com.example.ht.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class UserOnlineStatusEvent {
    private Long userId;
    private boolean online;
    private Integer onlineStatus;
    private LocalDateTime lastActiveTime;
    private String sessionKey;
}
