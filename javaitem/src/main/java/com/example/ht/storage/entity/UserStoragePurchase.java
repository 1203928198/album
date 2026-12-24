package com.example.ht.storage.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户存储扩容购买记录
 */
@Data
@TableName("user_storage_purchase")
public class UserStoragePurchase {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 用户ID */
    @TableField("user_id")
    private Long userId;

    /** 套餐ID */
    @TableField("package_id")
    private Long packageId;

    /** 套餐名称（冗余） */
    @TableField("package_name")
    private String packageName;

    /** 扩容字节数 */
    @TableField("storage_bytes")
    private Long storageBytes;

    /** 订单号 */
    @TableField("order_no")
    private String orderNo;

    /** 购买时间 */
    @TableField("purchase_time")
    private LocalDateTime purchaseTime;

    /** 到期时间 */
    @TableField("expire_time")
    private LocalDateTime expireTime;

    /** 状态：1=生效中,0=已过期 */
    private Integer status;

    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
