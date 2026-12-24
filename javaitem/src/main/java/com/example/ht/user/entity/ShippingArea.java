package com.example.ht.user.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("shipping_area")
public class ShippingArea {
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long templateId;

    private String name;

    private String provinces;

    private String type;

    private BigDecimal fixedPrice;

    private BigDecimal freeThreshold;

    private Boolean conditionFree;

    /** 条件包邮件数阈值（满X件包邮），0=不按件数 */
    private Integer freeQuantity;

    private Integer maxQuantity;

    private BigDecimal baseFee;

    private Integer addQuantity;

    private BigDecimal addFee;

    private BigDecimal maxWeight;

    private BigDecimal addWeight;

    private Integer sortOrder;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}