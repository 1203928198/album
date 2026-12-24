package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 快递公司实体
 */
@Data
@TableName("delivery_company")
public class DeliveryCompany implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 微信运力公司编码，如 SF、ZTO、YTO
     */
    @TableField("delivery_id")
    private String deliveryId;

    /**
     * 运力公司名称，如 顺丰速运、中通快递
     */
    @TableField("delivery_name")
    private String deliveryName;

    /**
     * 排序值，越小越靠前
     */
    @TableField("sort_order")
    private Integer sortOrder;

    /**
     * 状态：1-正常，0-下线
     */
    @TableField("status")
    private Integer status;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_time")
    private LocalDateTime updateTime;
}
