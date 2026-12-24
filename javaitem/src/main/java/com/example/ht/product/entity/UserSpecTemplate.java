package com.example.ht.product.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("user_spec_template")
@EqualsAndHashCode(callSuper = false)
public class UserSpecTemplate {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String templateName;

    private String description;

    // 规格字段（与ProductSpec完全一致）
    private String specKey;
    private String specName;
    private String specValue;
    private String subSpecName;
    private String subSpecValue;
    private BigDecimal price;
    private BigDecimal price1;
    private BigDecimal price2;
    private BigDecimal price3;
    private BigDecimal price4;
    private Integer stock;
    private BigDecimal weight;
    private String image; // JSON字符串

    // 模板特有字段
    private Integer isDefault;
    private Integer useCount;
    private LocalDateTime lastUsedTime;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    private Integer deleted;
}