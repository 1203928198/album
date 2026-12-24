package com.example.ht.product.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * @ClassName MoveConfig
 * @Description TODO
 * @Author xiaguqian
 * @Date 2026/4/10 21:31
 * @Version 1.0
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("move_config")
public class MoveConfig {
    private static final long serialVersionUID = 1L;

    @TableField(value = "user_id")
    private Long userId;

    @TableField(value = "resource_url")
    private String resourceUrl;

    @TableField("json_config")
    private String jsonConfig;

    @TableField("config_type")
    private Integer configType;

}
