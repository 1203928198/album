package com.example.ht.product.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("product_spec")
public class ProductSpec {
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("product_id")
    private Long productId;

    @TableField("spec_key")
    private String specKey;

    @TableField("spec_name")
    private String specName;

    @TableField("spec_value")
    private String specValue;

    @TableField("sub_spec_name")
    private String subSpecName;

    @TableField("sub_spec_value")
    private String subSpecValue;

    @TableField("price")
    private BigDecimal price;

    @TableField("price1")
    private BigDecimal price1;

    @TableField("price2")
    private BigDecimal price2;

    @TableField("price3")
    private BigDecimal price3;

    @TableField("price4")
    private BigDecimal price4;

    @TableField("stock")
    private Integer stock;

    @TableField("weight")
    private BigDecimal weight;

    @TableField("image")
    private String image;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_time")
    private LocalDateTime updateTime;
}