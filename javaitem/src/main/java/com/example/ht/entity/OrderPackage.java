package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@TableName("order_package")
public class OrderPackage implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("order_no")
    private String orderNo;

    @TableField("logistics_company")
    private String logisticsCompany;

    @TableField("tracking_no")
    private String trackingNo;

    /**
     * 微信物流查询token
     */
    @TableField("waybill_token")
    private String waybillToken;

    /**
     * 微信运力公司编码，如 SF、ZTO
     */
    @TableField("delivery_id")
    private String deliveryId;

    /**
     * 物流状态：0-未知,1-已揽件,2-运输中,3-派件中,4-已签收,5-异常,6-代签收
     */
    @TableField("logistics_status")
    private Integer logisticsStatus;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_time")
    private LocalDateTime updateTime;

    @TableField("deleted")
    private Integer deleted;
}

