package com.example.ht.config.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 客服配置实体类
 *
 * @author ht
 * @since 2024-12-02
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("customer_service_config")
public class CustomerServiceConfig implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 客服类型：QQ, WECHAT, PHONE, EMAIL
     */
    @TableField("service_type")
    private String serviceType;

    /**
     * 客服信息（QQ号、微信号、手机号、邮箱）
     */
    @TableField("service_value")
    private String serviceValue;

    /**
     * 客服名称
     */
    @TableField("service_name")
    private String serviceName;

    /**
     * 是否启用：0=禁用，1=启用
     */
    @TableField("is_enabled")
    private Integer isEnabled;

    /**
     * 排序顺序
     */
    @TableField("sort_order")
    private Integer sortOrder;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_time")
    private LocalDateTime updateTime;

    @TableLogic
    @TableField("deleted")
    private Integer deleted;
}
