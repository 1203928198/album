package com.example.ht.productsync.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 产品同步明细记录
 */
@Data
@TableName("product_sync_record")
public class ProductSyncRecord {

    public static final String STATUS_PENDING = "pending";
    public static final String STATUS_SUCCESS = "success";
    public static final String STATUS_FAILED = "failed";

    public static final String TYPE_CREATE = "create";
    public static final String TYPE_UPDATE = "update";
    public static final String TYPE_REMOVE = "remove";

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 同步服务ID，0表示默认 */
    private Long serviceId;

    /** 产品ID */
    private Long productId;

    /** 产品名 */
    private String productName;

    /** 店铺（卖家用户）ID */
    private Long shopId;

    /** 店铺（卖家）名 */
    private String shopName;

    /** 同步类型：create-新增，update-更新，remove-下架 */
    private String syncType;

    /** 同步状态：pending-待同步，success-成功，failed-失败 */
    private String syncStatus;

    /** 同步时间 */
    private LocalDateTime syncTime;

    /** 失败类型 */
    private String errorType;

    /** 失败原因 */
    private String errorMessage;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
