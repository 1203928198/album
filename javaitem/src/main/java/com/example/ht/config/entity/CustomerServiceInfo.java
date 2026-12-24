package com.example.ht.config.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 客服信息实体类
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("customer_service_info")
public class CustomerServiceInfo implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @NotBlank(message = "客服类型不能为空")
    @Pattern(regexp = "^(QQ|WECHAT|QQ_GROUP)$", message = "客服类型必须是QQ、WECHAT或QQ_GROUP")
    @TableField("type")
    private String type;

    @NotBlank(message = "客服名称不能为空")
    @TableField("name")
    private String name;

    @TableField("account")
    private String account;

    @TableField("qr_code_url")
    private String qrCodeUrl;

    @TableField("qr_code_base64")
    private String qrCodeBase64;

    @TableField("quick_link")
    private String quickLink;

    @TableField("display_order")
    private Integer displayOrder = 0;

    @TableField("is_enabled")
    private Integer isEnabled = 1;

    @TableField("description")
    private String description;

    @TableField(value = "created_time", fill = FieldFill.INSERT)
    private LocalDateTime createdTime;

    @TableField(value = "updated_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedTime;

    @TableField("deleted")
    @TableLogic
    private Integer deleted = 0;
}