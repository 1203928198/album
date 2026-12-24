package com.example.ht.user.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("delivery_template")
public class DeliveryTemplate {
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String name;

    private String type;

    private BigDecimal fixedPrice;

    private String expressCompany;

    private Integer isDefault;

    private Integer requireIdCard;

    private String notDeliveryAreas;

    /** 支持快递开关（快递/快运/物流/跑腿），null 视为支持 */
    private Integer expressEnabled;

    /** 支持自提开关 */
    private Integer pickupEnabled;

    /** 快递下单提示语 */
    private String expressOrderTip;

    /** 自提下单提示语 */
    private String pickupOrderTip;

    /** 自提时客户姓名/手机号必填开关 */
    private Integer pickupNeedContact;

    @TableField(exist = false)
    private java.util.List<ShippingArea> shippingAreas;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}