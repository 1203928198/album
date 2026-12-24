package com.example.ht.entity;


import lombok.Data;
import java.time.LocalDateTime;

@Data
public class FollowEvent {
    private Long followerId; // 关注者ID
    private Long followingId; //被关注者ID
    private String action; //  操作类型  "follow" or "unfollow"
    private LocalDateTime eventTime; //  事件时间
    private String remark; //备注信息
}