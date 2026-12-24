package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("card_package")
public class CardPackage implements Serializable {
    private static final long serialVersionUID = 1L;

    public static final int STATUS_DISABLED = 0;
    public static final int STATUS_ENABLED = 1;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("package_name")
    private String packageName;

    @TableField("package_desc")
    private String packageDesc;

    @TableField("price")
    private BigDecimal price;

    @TableField("duration_days")
    private Integer durationDays;

    @TableField("benefits")
    private String benefits; // JSON 字符串

    @TableField("status")
    private Integer status;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_time")
    private LocalDateTime updateTime;
}
