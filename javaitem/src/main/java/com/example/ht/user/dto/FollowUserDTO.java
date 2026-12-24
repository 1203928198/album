package com.example.ht.user.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class FollowUserDTO {
    private Long id;
    private String username;
    private String nickname;
    private String avatarName;
    private String avatarUrl;
    private Long avatarDocId;
    private Integer gender;
    private String country;
    private String province;
    private String city;
    private Integer isVip;
    private String memo;
    // 在线状态相关字段。显式写出 JSON 键，避免 Jackson 把 isOnline 序列化成 online。
    @JsonProperty("isOnline")
    private Integer isOnline; // 0-离线，1-在线
    private Integer onlineStatus; // 详细状态：0-离线，1-在线，2-忙碌，3-隐身
    private LocalDateTime lastActiveTime; // 最后活跃时间

    // 关注关系字段
    private LocalDateTime followTime; // 关注时间
    private String remark; // 备注
    private Integer isMutual;// 是否互相关注
    private Boolean isFollowing; // 我是否关注了该用户（前端需要）
}