package com.example.ht.user.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = false)
@TableName("user_online_status")
public class UserOnlineStatus {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("user_id")
    private Long userId;

    @TableField("session_key")
    private String sessionKey;

    @TableField("online_status")
    private Integer onlineStatus;

    @TableField("last_active_time")
    private LocalDateTime lastActiveTime;

    @TableField("client_type")
    private String clientType; // 客户端类型

    @TableField("client_info")
    private String clientInfo; // 客户端信息

    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}