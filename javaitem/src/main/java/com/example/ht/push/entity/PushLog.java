package com.example.ht.push.entity;


import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;


@Data
@TableName("push_log")
public class PushLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("user_id")
    private Long userId;

    @TableField("push_type")
    private String pushType; // NEW_PRODUCT, DYNAMIC 等推送类型

    @TableField("product_ids")
    private String productIds;

    @TableField("subscriber_count")
    private Integer subscriberCount;

    @TableField("success_count")
    private Integer successCount;

    @TableField("fail_count")
    private Integer failCount;

    @TableField("status")
    private Integer status; // 1-成功 0-失败 2-部分成功

    @TableField("remark")
    private String remark;

    @TableField("product_count")
    private Integer productCount;

    @TableField("visibility")
    private Integer visibility;

    @TableField("push_time")
    private LocalDateTime pushTime;

    @TableField("expire_time")
    private LocalDateTime expireTime;

    @TableField("notify_count")
    private Integer notifyCount;

    @TableField("notify_success_count")
    private Integer notifySuccessCount;

    @TableField("create_time")
    private LocalDateTime createTime;
}
