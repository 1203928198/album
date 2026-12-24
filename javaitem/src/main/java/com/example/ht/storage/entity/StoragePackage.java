package com.example.ht.storage.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 存储扩容套餐
 */
@Data
@TableName("storage_package")
public class StoragePackage {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 套餐名称 */
    private String name;

    /** 存储容量(GB) */
    @TableField("storage_gb")
    private Integer storageGb;

    /** 售价(元) */
    private BigDecimal price;

    /** 原价(元) */
    @TableField("original_price")
    private BigDecimal originalPrice;

    /** 套餐描述 */
    private String description;

    /** 排序(越小越靠前) */
    @TableField("sort_order")
    private Integer sortOrder;

    /** 状态 1=启用 0=禁用 */
    private Integer status;

    /** 时长类型：1=周,2=月,3=季,4=半年,5=年,6=2年,7=3年 */
    @TableField("duration_type")
    private Integer durationType;

    /** 时长天数（根据durationType自动计算） */
    @TableField("duration_value")
    private Integer durationValue;

    @TableLogic
    private Integer deleted;

    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 微信虚拟支付商品ID */
    @TableField("mp_product_id")
    private String mpProductId;
}
