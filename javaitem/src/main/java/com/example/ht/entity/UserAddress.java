package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户收货地址
 */
@Data
@TableName("sys_user_address")
public class UserAddress implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 用户ID */
    @TableField("user_id")
    private Long userId;

    /** 收货人姓名 */
    @TableField(insertStrategy = FieldStrategy.NOT_NULL, updateStrategy = FieldStrategy.NOT_NULL)
    private String name;

    /** 手机号 */
    @TableField(insertStrategy = FieldStrategy.NOT_NULL, updateStrategy = FieldStrategy.NOT_NULL)
    private String phone;

    /** 省、市、区（或县） */
    private String province;
    private String city;
    private String area;

    /** 详细地址 */
    private String address;

    /** 是否默认：0-否 1-是 */
    @TableField("is_default")
    private Integer isDefault;

    /** 地址类型：0-收货地址(买家) 1-发货/退货地址(卖家) */
    @TableField("address_type")
    private Integer addressType;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_time")
    private LocalDateTime updateTime;

    /** 逻辑删除 */
    @TableLogic
    private Integer deleted;
}

