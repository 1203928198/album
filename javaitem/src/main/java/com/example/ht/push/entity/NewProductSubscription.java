package com.example.ht.push.entity;


import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("new_product_subscription")
public class NewProductSubscription {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("user_id")
    private Long userId;

    @TableField("shop_user_id")
    private Long shopUserId;

    @TableField("status")
    private Integer status; // 1-已订阅 0-已取消

    @TableField("remain_count")
    private Integer remainCount; // 剩余通知次数

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_time")
    private LocalDateTime updateTime;
}
